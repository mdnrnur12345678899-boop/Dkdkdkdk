package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppProxyEngine
import com.example.data.Z
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.TreeMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class FbLiteVpnService : VpnService() {

    @Volatile
    private var tunInterface: ParcelFileDescriptor? = null
    @Volatile
    private var tunOut: FileOutputStream? = null
    private val writeLock = Any()

    private val running = AtomicBoolean(false)
    private var readerThread: Thread? = null
    private var cleanerThread: Thread? = null
    private val workerExecutor = Executors.newCachedThreadPool()

    private val sessions = ConcurrentHashMap<TunPacketCodec.FlowKey, TcpSession>()
    private val dnsCache = ConcurrentHashMap<DnsCacheKey, DnsCacheEntry>()
    private val ipPacketId = AtomicInteger(1000)

    private data class DnsCacheKey(val qname: String, val qtype: Int)
    private data class DnsCacheEntry(val responsePayload: ByteArray, val expiresAtMs: Long)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }

        val state = AppProxyEngine.runtimeState.value
        if (!state.isEnabled || !state.isConnected || !state.activeProfile.isValid) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        startVpnForeground(state.activeProfile.displayTitle())

        if (!running.get() || tunInterface == null) {
            if (!startTunnel()) {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        workerExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun startVpnForeground(proxyLabel: String) {
        val tapIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(this, 4102, tapIntent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_vp_phone_call)
            .setContentTitle("${Z.APP_TITLE} App Proxy VPN")
            .setContentText("Routing FB, Messenger & Clones via $proxyLabel")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {}
        }
    }

    @Synchronized
    private fun startTunnel(): Boolean {
        stopTunnelInternal(updateEngine = false)
        return try {
            val builder = Builder()
                .setSession("${Z.APP_TITLE} App Proxy")
                .setMtu(MTU)
                .addAddress("10.8.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("8.8.8.8")
                .addDnsServer("1.1.1.1")
                .addAddress("fd00:2:0:1::2", 128)
                .addRoute("::", 0)

            var allowedCount = 0
            val discoveredTargets = FbLiteAccessibilityService.discoverInstalledTargetPackages(this)
            val allTargets = (discoveredTargets + TARGET_PACKAGES).distinct()
            for (pkg in allTargets) {
                try {
                    builder.addAllowedApplication(pkg)
                    allowedCount++
                } catch (_: PackageManager.NameNotFoundException) {
                } catch (_: Throwable) {}
            }
            if (allowedCount == 0) {
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: Throwable) {}
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            val fd = builder.establish() ?: return false
            tunInterface = fd
            tunOut = FileOutputStream(fd.fileDescriptor)
            running.set(true)
            activeServiceRef = this
            AppProxyEngine.setVpnTunnelState(active = true, permissionMissing = false)

            readerThread = Thread({ runPacketLoop(fd) }, "RcVpnTunReader").apply {
                priority = Thread.MAX_PRIORITY
                start()
            }
            cleanerThread = Thread({ runSessionCleanerLoop() }, "RcVpnCleaner").apply {
                isDaemon = true
                start()
            }
            true
        } catch (_: Throwable) {
            stopTunnelInternal(updateEngine = true)
            false
        }
    }

    @Synchronized
    private fun stopTunnel() {
        stopTunnelInternal(updateEngine = true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Throwable) {}
    }

    private fun stopTunnelInternal(updateEngine: Boolean) {
        running.set(false)
        if (activeServiceRef === this) {
            activeServiceRef = null
        }
        sessions.values.toList().forEach { it.closeQuietly(sendRst = false) }
        sessions.clear()
        dnsCache.clear()
        try { readerThread?.interrupt() } catch (_: Throwable) {}
        readerThread = null
        try { cleanerThread?.interrupt() } catch (_: Throwable) {}
        cleanerThread = null
        try { tunOut?.close() } catch (_: Throwable) {}
        tunOut = null
        try { tunInterface?.close() } catch (_: Throwable) {}
        tunInterface = null
        if (updateEngine) {
            AppProxyEngine.setVpnTunnelState(active = false)
        }
    }

    private fun runPacketLoop(fd: ParcelFileDescriptor) {
        val inp = FileInputStream(fd.fileDescriptor)
        val buffer = ByteArray(32768)
        while (running.get()) {
            try {
                val len = inp.read(buffer)
                if (len < 0) break
                if (len < 20) continue
                val version = (buffer[0].toInt() ushr 4) and 0x0F
                if (version == 4) {
                    handleIpv4Packet(buffer, len)
                } else if (version == 6) {
                    handleIpv6Packet(buffer, len)
                }
            } catch (_: Throwable) {
                if (!running.get()) break
            }
        }
    }

    private fun handleIpv4Packet(packet: ByteArray, len: Int) {
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || len < ihl) return
        val totalLen = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val pktLen = minOf(len, totalLen).takeIf { it >= ihl } ?: return
        val proto = packet[9].toInt() and 0xFF
        val srcIp = TunPacketCodec.readInt32(packet, 12)
        val dstIp = TunPacketCodec.readInt32(packet, 16)

        when (proto) {
            TunPacketCodec.PROTO_TCP -> handleIpv4Tcp(packet, ihl, pktLen, srcIp, dstIp)
            TunPacketCodec.PROTO_UDP -> handleIpv4Udp(packet, ihl, pktLen, srcIp, dstIp)
        }
    }

    private fun handleIpv6Packet(packet: ByteArray, len: Int) {
        if (len < 40) return
        val nextHdr = packet[6].toInt() and 0xFF
        if (nextHdr == TunPacketCodec.PROTO_TCP && len >= 60) {
            val tcpFlags = packet[53].toInt() and 0xFF
            if ((tcpFlags and TunPacketCodec.TCP_SYN) != 0 && (tcpFlags and TunPacketCodec.TCP_ACK) == 0) {
                // Reject IPv6 TCP SYNs immediately with TCP RST so FB Lite falls back to IPv4 cleanly
                val srcPort = ((packet[40].toInt() and 0xFF) shl 8) or (packet[41].toInt() and 0xFF)
                val dstPort = ((packet[42].toInt() and 0xFF) shl 8) or (packet[43].toInt() and 0xFF)
                val seq = TunPacketCodec.readUInt32(packet, 44)
                val rstPkt = TunPacketCodec.buildIpv6TcpRstPacket(
                    clientSrcIp16 = packet.copyOfRange(8, 24),
                    clientDstIp16 = packet.copyOfRange(24, 40),
                    clientPort = srcPort,
                    serverPort = dstPort,
                    ackForClientSyn = (seq + 1L) and 0xFFFFFFFFL
                )
                writePacketToTun(rstPkt)
            }
        }
    }

    private fun handleIpv4Udp(packet: ByteArray, ipHeaderLen: Int, pktLen: Int, srcIp: Int, dstIp: Int) {
        if (pktLen < ipHeaderLen + 8) return
        val srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 1].toInt() and 0xFF)
        val dstPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 3].toInt() and 0xFF)
        val udpLen = ((packet[ipHeaderLen + 4].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 5].toInt() and 0xFF)
        val payloadOffset = ipHeaderLen + 8
        val payloadLen = minOf(pktLen - payloadOffset, udpLen - 8)
        if (payloadLen <= 0) return

        if (dstPort == 53) {
            val dnsQuery = packet.copyOfRange(payloadOffset, payloadOffset + payloadLen)
            workerExecutor.execute {
                processDnsQuery(srcIp, srcPort, dstIp, dstPort, dnsQuery)
            }
        } else {
            // Non-DNS UDP (e.g. QUIC UDP 443): send ICMP Port Unreachable so FB Lite falls back to TCP 443 immediately
            val icmp = TunPacketCodec.buildIcmpPortUnreachable(
                origPacket = packet,
                origLen = pktLen,
                packetId = nextIpId()
            )
            if (icmp != null) {
                writePacketToTun(icmp)
            }
        }
    }

    private fun processDnsQuery(
        clientIp: Int,
        clientPort: Int,
        dnsServerIp: Int,
        dnsServerPort: Int,
        query: ByteArray
    ) {
        if (!running.get()) return
        val question = TunPacketCodec.parseDnsQuestion(query)
        if (question != null && question.qtype == DNS_TYPE_AAAA) {
            // Suppress IPv6 AAAA records so FB Lite never stalls on broken IPv6 paths
            val emptyResp = TunPacketCodec.buildEmptyDnsNoErrorResponse(query)
            if (emptyResp != null) {
                sendUdpResponseToTun(clientIp, clientPort, dnsServerIp, dnsServerPort, emptyResp)
                return
            }
        }

        val now = System.currentTimeMillis()
        if (question != null) {
            val cached = dnsCache[DnsCacheKey(question.qname, question.qtype)]
            if (cached != null && now < cached.expiresAtMs && cached.responsePayload.size >= 12 && query.size >= 2) {
                val rewritten = cached.responsePayload.copyOf()
                rewritten[0] = query[0]
                rewritten[1] = query[1]
                sendUdpResponseToTun(clientIp, clientPort, dnsServerIp, dnsServerPort, rewritten)
                return
            }
        }

        val dnsServerStr = TunPacketCodec.intToIpString(dnsServerIp)
        var response: ByteArray? = resolveDnsOverTcpViaProxy(dnsServerStr, dnsServerPort, query)
        if (response == null) {
            response = resolveDnsOverHttpsViaProxy(query)
        }
        if (response == null) {
            response = resolveDnsDirectProtectedUdp(dnsServerStr, dnsServerPort, query)
        }
        if (response != null && running.get()) {
            if (question != null && response.size >= 12) {
                dnsCache[DnsCacheKey(question.qname, question.qtype)] =
                    DnsCacheEntry(response.copyOf(), System.currentTimeMillis() + 45_000L)
            }
            sendUdpResponseToTun(clientIp, clientPort, dnsServerIp, dnsServerPort, response)
        }
    }

    private fun resolveDnsOverTcpViaProxy(dnsIp: String, dnsPort: Int, query: ByteArray): ByteArray? {
        var sock: Socket? = null
        return try {
            sock = AppProxyEngine.openTunUpstreamSocket(
                targetHost = dnsIp,
                targetPort = dnsPort,
                timeoutMs = 3500,
                trackTelemetry = false,
                socketProtector = { s -> protect(s) }
            )
            sock.soTimeout = 3500
            val out = sock.getOutputStream()
            val inp = sock.getInputStream()
            val lenHdr = byteArrayOf(((query.size ushr 8) and 0xFF).toByte(), (query.size and 0xFF).toByte())
            out.write(lenHdr)
            out.write(query)
            out.flush()

            val b0 = inp.read()
            val b1 = inp.read()
            if (b0 < 0 || b1 < 0) return null
            val respLen = ((b0 and 0xFF) shl 8) or (b1 and 0xFF)
            if (respLen !in 12..4096) return null
            val resp = ByteArray(respLen)
            var off = 0
            while (off < respLen) {
                val r = inp.read(resp, off, respLen - off)
                if (r < 0) return null
                off += r
            }
            resp
        } catch (_: Throwable) {
            null
        } finally {
            try { sock?.close() } catch (_: Throwable) {}
        }
    }

    private fun resolveDnsOverHttpsViaProxy(query: ByteArray): ByteArray? {
        var tunnel: Socket? = null
        var ssl: SSLSocket? = null
        return try {
            tunnel = AppProxyEngine.openTunUpstreamSocket(
                targetHost = "1.1.1.1",
                targetPort = 443,
                timeoutMs = 4000,
                trackTelemetry = false,
                socketProtector = { s -> protect(s) }
            )
            ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(tunnel, "1.1.1.1", 443, true) as SSLSocket
            ssl.soTimeout = 4000
            ssl.startHandshake()

            val header = buildString {
                append("POST /dns-query HTTP/1.1\r\n")
                append("Host: 1.1.1.1\r\n")
                append("Accept: application/dns-message\r\n")
                append("Content-Type: application/dns-message\r\n")
                append("Content-Length: ").append(query.size).append("\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(StandardCharsets.US_ASCII)

            val out = ssl.getOutputStream()
            out.write(header)
            out.write(query)
            out.flush()

            val raw = ssl.getInputStream().readBytes()
            val hdrEnd = TunPacketCodec.indexOfBytes(raw, byteArrayOf(13, 10, 13, 10))
            if (hdrEnd < 0) return null
            val headStr = String(raw, 0, hdrEnd, StandardCharsets.US_ASCII)
            if (!headStr.contains(" 200 ")) return null
            val bodyStart = hdrEnd + 4
            if (bodyStart >= raw.size) return null
            if (headStr.contains("Transfer-Encoding: chunked", ignoreCase = true)) {
                decodeChunkedBody(raw, bodyStart)
            } else {
                raw.copyOfRange(bodyStart, raw.size)
            }
        } catch (_: Throwable) {
            null
        } finally {
            try { ssl?.close() } catch (_: Throwable) {}
            try { tunnel?.close() } catch (_: Throwable) {}
        }
    }

    private fun decodeChunkedBody(raw: ByteArray, start: Int): ByteArray? {
        return try {
            val out = ByteArrayOutputStream()
            var pos = start
            while (pos < raw.size) {
                var lineEnd = pos
                while (lineEnd + 1 < raw.size && !(raw[lineEnd] == 13.toByte() && raw[lineEnd + 1] == 10.toByte())) {
                    lineEnd++
                }
                val chunkHex = String(raw, pos, lineEnd - pos, StandardCharsets.US_ASCII).substringBefore(';').trim()
                val chunkSize = chunkHex.toIntOrNull(16) ?: break
                pos = lineEnd + 2
                if (chunkSize == 0 || pos + chunkSize > raw.size) break
                out.write(raw, pos, chunkSize)
                pos += chunkSize + 2
            }
            out.toByteArray().takeIf { it.size >= 12 }
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveDnsDirectProtectedUdp(dnsIp: String, dnsPort: Int, query: ByteArray): ByteArray? {
        var ds: DatagramSocket? = null
        return try {
            ds = DatagramSocket()
            protect(ds)
            ds.soTimeout = 3000
            val addr = InetAddress.getByName(dnsIp)
            val req = DatagramPacket(query, query.size, addr, dnsPort)
            ds.send(req)
            val buf = ByteArray(2048)
            val resp = DatagramPacket(buf, buf.size)
            ds.receive(resp)
            buf.copyOf(resp.length)
        } catch (_: Throwable) {
            null
        } finally {
            try { ds?.close() } catch (_: Throwable) {}
        }
    }

    private fun sendUdpResponseToTun(
        clientIp: Int,
        clientPort: Int,
        serverIp: Int,
        serverPort: Int,
        payload: ByteArray
    ) {
        val pkt = TunPacketCodec.buildIpv4UdpPacket(
            srcIp = serverIp,
            dstIp = clientIp,
            srcPort = serverPort,
            dstPort = clientPort,
            payload = payload,
            packetId = nextIpId()
        )
        writePacketToTun(pkt)
    }

    private fun handleIpv4Tcp(packet: ByteArray, ipHeaderLen: Int, pktLen: Int, srcIp: Int, dstIp: Int) {
        if (pktLen < ipHeaderLen + 20) return
        val tcpDataOff = ((packet[ipHeaderLen + 12].toInt() ushr 4) and 0x0F) * 4
        if (tcpDataOff < 20 || ipHeaderLen + tcpDataOff > pktLen) return

        val srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 1].toInt() and 0xFF)
        val dstPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 3].toInt() and 0xFF)
        val seq = TunPacketCodec.readUInt32(packet, ipHeaderLen + 4)
        val ack = TunPacketCodec.readUInt32(packet, ipHeaderLen + 8)
        val flags = packet[ipHeaderLen + 13].toInt() and 0xFF
        val window = ((packet[ipHeaderLen + 14].toInt() and 0xFF) shl 8) or (packet[ipHeaderLen + 15].toInt() and 0xFF)
        val payloadStart = ipHeaderLen + tcpDataOff
        val payloadLen = pktLen - payloadStart
        val payload = if (payloadLen > 0) packet.copyOfRange(payloadStart, payloadStart + payloadLen) else EMPTY_BYTES

        val key = TunPacketCodec.FlowKey(srcIp, srcPort, dstIp, dstPort)
        val isSyn = (flags and TunPacketCodec.TCP_SYN) != 0
        val isAck = (flags and TunPacketCodec.TCP_ACK) != 0
        val isRst = (flags and TunPacketCodec.TCP_RST) != 0
        val isFin = (flags and TunPacketCodec.TCP_FIN) != 0

        if (isSyn && !isAck) {
            sessions.remove(key)?.closeQuietly(sendRst = false)
            val session = TcpSession(key, seq, window)
            sessions[key] = session
            session.startConnect()
            return
        }

        val session = sessions[key]
        if (session == null) {
            if (!isRst) {
                val rstSeq = if (isAck) ack else 0L
                val rstAck = (seq + payload.size.toLong() + (if (isFin) 1L else 0L)) and 0xFFFFFFFFL
                val rstFlags = if (isAck) TunPacketCodec.TCP_RST else (TunPacketCodec.TCP_RST or TunPacketCodec.TCP_ACK)
                val rst = TunPacketCodec.buildIpv4TcpPacket(
                    srcIp = dstIp,
                    dstIp = srcIp,
                    srcPort = dstPort,
                    dstPort = srcPort,
                    seq = rstSeq,
                    ack = rstAck,
                    flags = rstFlags,
                    window = 0,
                    payload = EMPTY_BYTES,
                    packetId = nextIpId()
                )
                writePacketToTun(rst)
            }
            return
        }

        session.onClientSegment(seq, ack, flags, window, payload)
    }

    private fun writePacketToTun(packet: ByteArray) {
        if (!running.get()) return
        val out = tunOut ?: return
        synchronized(writeLock) {
            try {
                out.write(packet)
            } catch (_: Throwable) {}
        }
    }

    private fun nextIpId(): Int = ipPacketId.incrementAndGet() and 0xFFFF

    private fun runSessionCleanerLoop() {
        while (running.get()) {
            try {
                Thread.sleep(5_000L)
                val now = System.currentTimeMillis()
                val stale = sessions.values.filter { it.isStale(now) }
                stale.forEach { it.closeQuietly(sendRst = false) }
                dnsCache.entries.removeIf { it.value.expiresAtMs < now }
            } catch (_: InterruptedException) {
                break
            } catch (_: Throwable) {}
        }
    }

    private inner class TcpSession(
        val key: TunPacketCodec.FlowKey,
        clientIsn: Long,
        initialWindow: Int
    ) {
        private val lock = Object()
        @Volatile
        private var closed = false
        @Volatile
        private var handshakeCompleted = false
        @Volatile
        private var finSentToClient = false
        @Volatile
        private var finReceivedFromClient = false
        @Volatile
        private var upstreamShutdownOut = false
        @Volatile
        private var telemetryOpened = false

        private var nextExpectedClientSeq: Long = (clientIsn + 1L) and 0xFFFFFFFFL
        private val serverIsn: Long = (System.nanoTime() and 0x7FFFFFFFL)
        private var serverSeq: Long = (serverIsn + 1L) and 0xFFFFFFFFL
        private var lastClientAck: Long = serverIsn
        private var clientWindow: Int = initialWindow.coerceIn(1024, 65535)
        private val lastActivityMs = AtomicLong(System.currentTimeMillis())

        private val outOfOrder = TreeMap<Long, ByteArray>()
        private var bufferedOobBytes = 0
        private val uploadQueue = LinkedBlockingQueue<ByteArray>(512)

        @Volatile
        private var upstreamSocket: Socket? = null

        fun isStale(now: Long): Boolean {
            if (closed) return true
            val idleLimit = if (!handshakeCompleted) 20_000L else 120_000L
            return now - lastActivityMs.get() > idleLimit
        }

        fun startConnect() {
            workerExecutor.execute {
                val dstHost = TunPacketCodec.intToIpString(key.dstIp)
                var sock: Socket? = null
                try {
                    sock = AppProxyEngine.openTunUpstreamSocket(
                        targetHost = dstHost,
                        targetPort = key.dstPort,
                        timeoutMs = 10_000,
                        trackTelemetry = true,
                        socketProtector = { s -> protect(s) }
                    )
                    if (closed || !running.get()) {
                        try { sock.close() } catch (_: Throwable) {}
                        return@execute
                    }
                    sock.tcpNoDelay = true
                    sock.soTimeout = 120_000
                    upstreamSocket = sock
                    telemetryOpened = true
                    lastActivityMs.set(System.currentTimeMillis())

                    val synAck = synchronized(lock) {
                        handshakeCompleted = true
                        TunPacketCodec.buildIpv4TcpPacket(
                            srcIp = key.dstIp,
                            dstIp = key.srcIp,
                            srcPort = key.dstPort,
                            dstPort = key.srcPort,
                            seq = serverIsn,
                            ack = nextExpectedClientSeq,
                            flags = TunPacketCodec.TCP_SYN or TunPacketCodec.TCP_ACK,
                            window = 65535,
                            mss = MAX_TCP_MSS,
                            payload = EMPTY_BYTES,
                            packetId = nextIpId()
                        )
                    }
                    writePacketToTun(synAck)

                    workerExecutor.execute { runUploadLoop(sock) }
                    runDownloadLoop(sock)
                } catch (_: Throwable) {
                    try { sock?.close() } catch (_: Throwable) {}
                    closeQuietly(sendRst = true)
                }
            }
        }

        fun onClientSegment(seq: Long, ack: Long, flags: Int, window: Int, payload: ByteArray) {
            lastActivityMs.set(System.currentTimeMillis())
            if ((flags and TunPacketCodec.TCP_RST) != 0) {
                closeQuietly(sendRst = false)
                return
            }

            var sendAckNow = false
            synchronized(lock) {
                if (closed) return
                if ((flags and TunPacketCodec.TCP_ACK) != 0) {
                    val ackAdvance = ((ack - lastClientAck) and 0xFFFFFFFFL).toInt()
                    val unacked = ((serverSeq - lastClientAck) and 0xFFFFFFFFL).toInt()
                    if (ackAdvance in 0..unacked) {
                        lastClientAck = ack
                        clientWindow = window.coerceAtLeast(0)
                        lock.notifyAll()
                    } else if (ack == lastClientAck) {
                        clientWindow = window.coerceAtLeast(0)
                        lock.notifyAll()
                    }
                }

                if (payload.isNotEmpty() && handshakeCompleted) {
                    val diff = ((seq - nextExpectedClientSeq) and 0xFFFFFFFFL).toInt()
                    when {
                        diff == 0 -> {
                            enqueueUploadChunk(payload)
                            nextExpectedClientSeq = (nextExpectedClientSeq + payload.size.toLong()) and 0xFFFFFFFFL
                            drainContiguousOutOfOrder()
                            sendAckNow = true
                        }
                        diff < 0 -> {
                            val overlap = -diff
                            if (overlap < payload.size) {
                                val tail = payload.copyOfRange(overlap, payload.size)
                                enqueueUploadChunk(tail)
                                nextExpectedClientSeq = (nextExpectedClientSeq + tail.size.toLong()) and 0xFFFFFFFFL
                                drainContiguousOutOfOrder()
                            }
                            sendAckNow = true
                        }
                        diff in 1..262144 -> {
                            if (bufferedOobBytes + payload.size <= 262144 && !outOfOrder.containsKey(seq)) {
                                outOfOrder[seq] = payload
                                bufferedOobBytes += payload.size
                            }
                            sendAckNow = true
                        }
                    }
                }

                if ((flags and TunPacketCodec.TCP_FIN) != 0 && !finReceivedFromClient) {
                    val finSeq = (seq + payload.size.toLong()) and 0xFFFFFFFFL
                    if (finSeq == nextExpectedClientSeq) {
                        finReceivedFromClient = true
                        nextExpectedClientSeq = (nextExpectedClientSeq + 1L) and 0xFFFFFFFFL
                        sendAckNow = true
                        if (!upstreamShutdownOut) {
                            upstreamShutdownOut = true
                            uploadQueue.offer(FIN_SENTINEL)
                        }
                    }
                }

                if (finSentToClient && finReceivedFromClient && ((lastClientAck - serverSeq) and 0xFFFFFFFFL) == 0L) {
                    closeQuietly(sendRst = false)
                    return
                }
            }

            if (sendAckNow) {
                sendControlPacket(TunPacketCodec.TCP_ACK)
            }
        }

        private fun drainContiguousOutOfOrder() {
            while (true) {
                val nextChunk = outOfOrder.remove(nextExpectedClientSeq) ?: break
                bufferedOobBytes = (bufferedOobBytes - nextChunk.size).coerceAtLeast(0)
                enqueueUploadChunk(nextChunk)
                nextExpectedClientSeq = (nextExpectedClientSeq + nextChunk.size.toLong()) and 0xFFFFFFFFL
            }
        }

        private fun enqueueUploadChunk(bytes: ByteArray) {
            if (bytes.isEmpty()) return
            if (!uploadQueue.offer(bytes)) {
                closeQuietly(sendRst = true)
            }
        }

        private fun runUploadLoop(sock: Socket) {
            try {
                val out = sock.getOutputStream()
                while (!closed && running.get()) {
                    val item = uploadQueue.poll(1500L, TimeUnit.MILLISECONDS) ?: continue
                    if (item === FIN_SENTINEL) {
                        try { sock.shutdownOutput() } catch (_: Throwable) {}
                        break
                    }
                    out.write(item)
                    out.flush()
                    lastActivityMs.set(System.currentTimeMillis())
                    AppProxyEngine.recordTunBytes(sent = item.size.toLong(), received = 0L)
                }
            } catch (_: Throwable) {
                if (!closed) closeQuietly(sendRst = true)
            }
        }

        private fun runDownloadLoop(sock: Socket) {
            val buf = ByteArray(16384)
            try {
                val inp = sock.getInputStream()
                while (!closed && running.get()) {
                    val read = inp.read(buf)
                    if (read < 0) break
                    if (read == 0) continue
                    lastActivityMs.set(System.currentTimeMillis())
                    AppProxyEngine.recordTunBytes(sent = 0L, received = read.toLong())

                    var off = 0
                    while (off < read && !closed && running.get()) {
                        val chunkSize = minOf(MAX_TCP_MSS, read - off)
                        val chunk = buf.copyOfRange(off, off + chunkSize)
                        waitForSendWindow(chunk.size)
                        if (closed || !running.get()) break

                        val pkt = synchronized(lock) {
                            if (closed) return@synchronized null
                            val seqToSend = serverSeq
                            val ackToSend = nextExpectedClientSeq
                            serverSeq = (serverSeq + chunk.size.toLong()) and 0xFFFFFFFFL
                            TunPacketCodec.buildIpv4TcpPacket(
                                srcIp = key.dstIp,
                                dstIp = key.srcIp,
                                srcPort = key.dstPort,
                                dstPort = key.srcPort,
                                seq = seqToSend,
                                ack = ackToSend,
                                flags = TunPacketCodec.TCP_PSH or TunPacketCodec.TCP_ACK,
                                window = 65535,
                                payload = chunk,
                                packetId = nextIpId()
                            )
                        }
                        if (pkt != null) {
                            writePacketToTun(pkt)
                        }
                        off += chunkSize
                    }
                }
                if (!closed && running.get()) {
                    sendFinAckToClient()
                }
            } catch (_: Throwable) {
                if (!closed) closeQuietly(sendRst = true)
            }
        }

        private fun waitForSendWindow(needed: Int) {
            synchronized(lock) {
                var waitedMs = 0L
                while (!closed && running.get() && waitedMs < 15_000L) {
                    val inFlight = ((serverSeq - lastClientAck) and 0xFFFFFFFFL).toInt()
                    val effectiveWin = maxOf(clientWindow, MAX_TCP_MSS * 2)
                    if (inFlight + needed <= effectiveWin) {
                        return
                    }
                    try {
                        lock.wait(100L)
                        waitedMs += 100L
                    } catch (_: InterruptedException) {
                        return
                    }
                }
            }
        }

        private fun sendFinAckToClient() {
            val pkt = synchronized(lock) {
                if (closed || finSentToClient) return
                finSentToClient = true
                val seqToSend = serverSeq
                val ackToSend = nextExpectedClientSeq
                serverSeq = (serverSeq + 1L) and 0xFFFFFFFFL
                TunPacketCodec.buildIpv4TcpPacket(
                    srcIp = key.dstIp,
                    dstIp = key.srcIp,
                    srcPort = key.dstPort,
                    dstPort = key.srcPort,
                    seq = seqToSend,
                    ack = ackToSend,
                    flags = TunPacketCodec.TCP_FIN or TunPacketCodec.TCP_ACK,
                    window = 65535,
                    payload = EMPTY_BYTES,
                    packetId = nextIpId()
                )
            }
            writePacketToTun(pkt)
        }

        private fun sendControlPacket(flags: Int) {
            val pkt = synchronized(lock) {
                if (closed) return
                TunPacketCodec.buildIpv4TcpPacket(
                    srcIp = key.dstIp,
                    dstIp = key.srcIp,
                    srcPort = key.dstPort,
                    dstPort = key.srcPort,
                    seq = serverSeq,
                    ack = nextExpectedClientSeq,
                    flags = flags,
                    window = 65535,
                    payload = EMPTY_BYTES,
                    packetId = nextIpId()
                )
            }
            writePacketToTun(pkt)
        }

        fun closeQuietly(sendRst: Boolean) {
            val shouldSendRst: Boolean
            val seqRst: Long
            val ackRst: Long
            synchronized(lock) {
                if (closed) return
                closed = true
                shouldSendRst = sendRst && running.get()
                seqRst = serverSeq
                ackRst = nextExpectedClientSeq
                outOfOrder.clear()
                lock.notifyAll()
            }
            sessions.remove(key, this)
            uploadQueue.clear()
            uploadQueue.offer(FIN_SENTINEL)
            try { upstreamSocket?.close() } catch (_: Throwable) {}
            upstreamSocket = null
            if (telemetryOpened) {
                telemetryOpened = false
                AppProxyEngine.onTunConnectionClosed()
            }
            if (shouldSendRst) {
                val rstPkt = TunPacketCodec.buildIpv4TcpPacket(
                    srcIp = key.dstIp,
                    dstIp = key.srcIp,
                    srcPort = key.dstPort,
                    dstPort = key.srcPort,
                    seq = seqRst,
                    ack = ackRst,
                    flags = TunPacketCodec.TCP_RST or TunPacketCodec.TCP_ACK,
                    window = 0,
                    payload = EMPTY_BYTES,
                    packetId = nextIpId()
                )
                writePacketToTun(rstPkt)
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "App Proxy VPN",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(ch)
        }
    }

    companion object {
        private const val CHANNEL_ID = "rc_fb_lite_vpn_channel"
        private const val NOTIFICATION_ID = 4102
        private const val MTU = 1500
        private const val MAX_TCP_MSS = 1360
        private const val DNS_TYPE_AAAA = 28

        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"

        private val TARGET_PACKAGES = listOf(
            "com.facebook.lite",
            "com.facebook.katana",
            "com.facebook.orca",
            "com.facebook.mlite"
        )
        private val EMPTY_BYTES = ByteArray(0)
        private val FIN_SENTINEL = ByteArray(0)

        @Volatile
        private var activeServiceRef: FbLiteVpnService? = null

        fun isPermissionGranted(context: Context): Boolean {
            return try {
                prepare(context) == null
            } catch (_: Throwable) {
                false
            }
        }

        fun prepareIntent(context: Context): Intent? {
            return try {
                prepare(context)
            } catch (_: Throwable) {
                null
            }
        }

        fun protectSocketIfRunning(socket: Socket) {
            try {
                activeServiceRef?.protect(socket)
            } catch (_: Throwable) {}
        }

        fun start(context: Context): Boolean {
            if (!isPermissionGranted(context)) {
                AppProxyEngine.setVpnTunnelState(active = false, permissionMissing = true)
                return false
            }
            return try {
                val intent = Intent(context, FbLiteVpnService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Throwable) {
                false
            }
        }

        fun stop(context: Context) {
            try {
                activeServiceRef?.let { svc ->
                    svc.stopTunnel()
                    svc.stopSelf()
                }
            } catch (_: Throwable) {}
            try {
                context.stopService(Intent(context, FbLiteVpnService::class.java))
            } catch (_: Throwable) {}
            AppProxyEngine.setVpnTunnelState(active = false)
        }
    }
}

internal object TunPacketCodec {

    const val PROTO_ICMP = 1
    const val PROTO_TCP = 6
    const val PROTO_UDP = 17

    const val TCP_FIN = 0x01
    const val TCP_SYN = 0x02
    const val TCP_RST = 0x04
    const val TCP_PSH = 0x08
    const val TCP_ACK = 0x10

    data class FlowKey(val srcIp: Int, val srcPort: Int, val dstIp: Int, val dstPort: Int)
    data class DnsQuestion(val qname: String, val qtype: Int)

    fun readInt32(buf: ByteArray, off: Int): Int {
        return ((buf[off].toInt() and 0xFF) shl 24) or
            ((buf[off + 1].toInt() and 0xFF) shl 16) or
            ((buf[off + 2].toInt() and 0xFF) shl 8) or
            (buf[off + 3].toInt() and 0xFF)
    }

    fun readUInt32(buf: ByteArray, off: Int): Long {
        return readInt32(buf, off).toLong() and 0xFFFFFFFFL
    }

    fun writeInt32(buf: ByteArray, off: Int, value: Int) {
        buf[off] = ((value ushr 24) and 0xFF).toByte()
        buf[off + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[off + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 3] = (value and 0xFF).toByte()
    }

    fun writeInt16(buf: ByteArray, off: Int, value: Int) {
        buf[off] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 1] = (value and 0xFF).toByte()
    }

    fun intToIpString(ip: Int): String {
        return "${(ip ushr 24) and 0xFF}.${(ip ushr 16) and 0xFF}.${(ip ushr 8) and 0xFF}.${ip and 0xFF}"
    }

    fun ipStringToInt(ip: String): Int {
        val parts = ip.split('.')
        if (parts.size != 4) return 0
        return ((parts[0].toInt() and 0xFF) shl 24) or
            ((parts[1].toInt() and 0xFF) shl 16) or
            ((parts[2].toInt() and 0xFF) shl 8) or
            (parts[3].toInt() and 0xFF)
    }

    fun onesComplementChecksum(buf: ByteArray, offset: Int, length: Int, initialSum: Long = 0L): Int {
        var sum = initialSum
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += ((buf[i].toInt() and 0xFF) shl 8)
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.toInt().inv()) and 0xFFFF
    }

    private fun ipv4PseudoHeaderSum(srcIp: Int, dstIp: Int, proto: Int, transportLen: Int): Long {
        var sum = 0L
        sum += ((srcIp ushr 16) and 0xFFFF).toLong()
        sum += (srcIp and 0xFFFF).toLong()
        sum += ((dstIp ushr 16) and 0xFFFF).toLong()
        sum += (dstIp and 0xFFFF).toLong()
        sum += (proto and 0xFF).toLong()
        sum += (transportLen and 0xFFFF).toLong()
        return sum
    }

    fun buildIpv4TcpPacket(
        srcIp: Int,
        dstIp: Int,
        srcPort: Int,
        dstPort: Int,
        seq: Long,
        ack: Long,
        flags: Int,
        window: Int,
        payload: ByteArray,
        packetId: Int,
        mss: Int? = null
    ): ByteArray {
        val tcpHeaderLen = if (mss != null) 24 else 20
        val totalLen = 20 + tcpHeaderLen + payload.size
        val pkt = ByteArray(totalLen)

        // IPv4 Header
        pkt[0] = 0x45.toByte()
        pkt[1] = 0x00
        writeInt16(pkt, 2, totalLen)
        writeInt16(pkt, 4, packetId)
        writeInt16(pkt, 6, 0x4000) // Don't Fragment
        pkt[8] = 64.toByte() // TTL
        pkt[9] = PROTO_TCP.toByte()
        writeInt16(pkt, 10, 0)
        writeInt32(pkt, 12, srcIp)
        writeInt32(pkt, 16, dstIp)
        writeInt16(pkt, 10, onesComplementChecksum(pkt, 0, 20))

        // TCP Header
        val tcpOff = 20
        writeInt16(pkt, tcpOff, srcPort)
        writeInt16(pkt, tcpOff + 2, dstPort)
        writeInt32(pkt, tcpOff + 4, seq.toInt())
        writeInt32(pkt, tcpOff + 8, ack.toInt())
        pkt[tcpOff + 12] = (((tcpHeaderLen / 4) and 0x0F) shl 4).toByte()
        pkt[tcpOff + 13] = (flags and 0xFF).toByte()
        writeInt16(pkt, tcpOff + 14, window)
        writeInt16(pkt, tcpOff + 16, 0) // checksum placeholder
        writeInt16(pkt, tcpOff + 18, 0) // urgent pointer
        if (mss != null) {
            pkt[tcpOff + 20] = 0x02
            pkt[tcpOff + 21] = 0x04
            writeInt16(pkt, tcpOff + 22, mss)
        }
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, pkt, tcpOff + tcpHeaderLen, payload.size)
        }

        val pseudo = ipv4PseudoHeaderSum(srcIp, dstIp, PROTO_TCP, tcpHeaderLen + payload.size)
        writeInt16(pkt, tcpOff + 16, onesComplementChecksum(pkt, tcpOff, tcpHeaderLen + payload.size, pseudo))
        return pkt
    }

    fun buildIpv4UdpPacket(
        srcIp: Int,
        dstIp: Int,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
        packetId: Int
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val pkt = ByteArray(totalLen)

        pkt[0] = 0x45.toByte()
        pkt[1] = 0x00
        writeInt16(pkt, 2, totalLen)
        writeInt16(pkt, 4, packetId)
        writeInt16(pkt, 6, 0x4000)
        pkt[8] = 64.toByte()
        pkt[9] = PROTO_UDP.toByte()
        writeInt16(pkt, 10, 0)
        writeInt32(pkt, 12, srcIp)
        writeInt32(pkt, 16, dstIp)
        writeInt16(pkt, 10, onesComplementChecksum(pkt, 0, 20))

        val udpOff = 20
        writeInt16(pkt, udpOff, srcPort)
        writeInt16(pkt, udpOff + 2, dstPort)
        writeInt16(pkt, udpOff + 4, udpLen)
        writeInt16(pkt, udpOff + 6, 0)
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, pkt, udpOff + 8, payload.size)
        }
        val pseudo = ipv4PseudoHeaderSum(srcIp, dstIp, PROTO_UDP, udpLen)
        val csum = onesComplementChecksum(pkt, udpOff, udpLen, pseudo)
        writeInt16(pkt, udpOff + 6, if (csum == 0) 0xFFFF else csum)
        return pkt
    }

    fun buildIcmpPortUnreachable(origPacket: ByteArray, origLen: Int, packetId: Int): ByteArray? {
        val ihl = (origPacket[0].toInt() and 0x0F) * 4
        if (ihl < 20 || origLen < ihl + 8) return null
        val quoteLen = minOf(origLen, ihl + 8)
        val icmpLen = 8 + quoteLen
        val totalLen = 20 + icmpLen
        val pkt = ByteArray(totalLen)

        val srcIp = readInt32(origPacket, 16)
        val dstIp = readInt32(origPacket, 12)
        pkt[0] = 0x45.toByte()
        writeInt16(pkt, 2, totalLen)
        writeInt16(pkt, 4, packetId)
        writeInt16(pkt, 6, 0x4000)
        pkt[8] = 64.toByte()
        pkt[9] = PROTO_ICMP.toByte()
        writeInt32(pkt, 12, srcIp)
        writeInt32(pkt, 16, dstIp)
        writeInt16(pkt, 10, onesComplementChecksum(pkt, 0, 20))

        val icmpOff = 20
        pkt[icmpOff] = 3.toByte() // Destination Unreachable
        pkt[icmpOff + 1] = 3.toByte() // Port Unreachable
        System.arraycopy(origPacket, 0, pkt, icmpOff + 8, quoteLen)
        writeInt16(pkt, icmpOff + 2, onesComplementChecksum(pkt, icmpOff, icmpLen))
        return pkt
    }

    fun buildIpv6TcpRstPacket(
        clientSrcIp16: ByteArray,
        clientDstIp16: ByteArray,
        clientPort: Int,
        serverPort: Int,
        ackForClientSyn: Long
    ): ByteArray {
        val tcpLen = 20
        val pkt = ByteArray(40 + tcpLen)
        pkt[0] = 0x60.toByte()
        writeInt16(pkt, 4, tcpLen)
        pkt[6] = PROTO_TCP.toByte()
        pkt[7] = 64.toByte()
        System.arraycopy(clientDstIp16, 0, pkt, 8, 16)
        System.arraycopy(clientSrcIp16, 0, pkt, 24, 16)

        val tcpOff = 40
        writeInt16(pkt, tcpOff, serverPort)
        writeInt16(pkt, tcpOff + 2, clientPort)
        writeInt32(pkt, tcpOff + 4, 0)
        writeInt32(pkt, tcpOff + 8, ackForClientSyn.toInt())
        pkt[tcpOff + 12] = 0x50.toByte()
        pkt[tcpOff + 13] = (TCP_RST or TCP_ACK).toByte()
        writeInt16(pkt, tcpOff + 14, 0)

        var pseudo = 0L
        for (i in 8 until 40 step 2) {
            pseudo += (((pkt[i].toInt() and 0xFF) shl 8) or (pkt[i + 1].toInt() and 0xFF)).toLong()
        }
        pseudo += tcpLen.toLong()
        pseudo += PROTO_TCP.toLong()
        writeInt16(pkt, tcpOff + 16, onesComplementChecksum(pkt, tcpOff, tcpLen, pseudo))
        return pkt
    }

    fun parseDnsQuestion(dns: ByteArray): DnsQuestion? {
        if (dns.size < 17) return null
        val qdCount = ((dns[4].toInt() and 0xFF) shl 8) or (dns[5].toInt() and 0xFF)
        if (qdCount < 1) return null
        var pos = 12
        val nameSb = StringBuilder()
        while (pos < dns.size) {
            val labelLen = dns[pos].toInt() and 0xFF
            pos++
            if (labelLen == 0) break
            if ((labelLen and 0xC0) != 0 || pos + labelLen > dns.size) return null
            if (nameSb.isNotEmpty()) nameSb.append('.')
            nameSb.append(String(dns, pos, labelLen, StandardCharsets.US_ASCII))
            pos += labelLen
        }
        if (pos + 4 > dns.size) return null
        val qtype = ((dns[pos].toInt() and 0xFF) shl 8) or (dns[pos + 1].toInt() and 0xFF)
        return DnsQuestion(nameSb.toString().lowercase(), qtype)
    }

    fun buildEmptyDnsNoErrorResponse(query: ByteArray): ByteArray? {
        if (query.size < 17) return null
        var pos = 12
        while (pos < query.size) {
            val len = query[pos].toInt() and 0xFF
            pos++
            if (len == 0) break
            if ((len and 0xC0) != 0 || pos + len > query.size) return null
            pos += len
        }
        if (pos + 4 > query.size) return null
        val questionEnd = pos + 4
        val resp = ByteArray(questionEnd)
        System.arraycopy(query, 0, resp, 0, questionEnd)
        resp[2] = (0x81 or (query[2].toInt() and 0x01)).toByte() // QR=1, keep RD
        resp[3] = 0x80.toByte() // RA=1, RCODE=0 (NOERROR)
        writeInt16(resp, 4, 1) // QDCOUNT=1
        writeInt16(resp, 6, 0) // ANCOUNT=0
        writeInt16(resp, 8, 0) // NSCOUNT=0
        writeInt16(resp, 10, 0) // ARCOUNT=0
        return resp
    }

    fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}

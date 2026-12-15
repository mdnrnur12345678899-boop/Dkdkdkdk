const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const OTHER_ADMIN_UID = "other_admin_002";
const AGENT_USER_UID = "agent_user_003";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot list or write protected collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("admins").doc(ADMIN_UID).collection("agents").get());
  await assertSucceeds(unauthDb.collection("agent_locks").doc("agent_1").get());
  await assertFails(unauthDb.collection("agent_locks").get());
  await assertFails(unauthDb.collection("users").doc(AGENT_USER_UID).collection("used_photos").get());
  await assertFails(
    unauthDb.collection("agent_locks").doc("agent_1").set({
      adminUid: ADMIN_UID,
      agentName: "Rahim",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin can create, list, update status, and delete own agent and agent lock", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const agentId = "ag_rahim_101";

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "Rahim",
      stexApiKey: "stex_secret_123",
      mkApiKey: "mk_secret_456",
      slApiKey: "",
      arzenApiKey: "",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("agent_locks").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "Rahim",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").get()
  );

  await assertSucceeds(
    adminDb.collection("agent_locks").where("adminUid", "==", ADMIN_UID).get()
  );

  // Block agent (partial update)
  const updatedTime = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).update({
      status: "BLOCKED",
      updatedAt: updatedTime,
    })
  );
  await assertSucceeds(
    adminDb.collection("agent_locks").doc(agentId).update({
      status: "BLOCKED",
      updatedAt: updatedTime,
    })
  );

  // Reject mutating createdAt or adminUid
  await assertFails(
    adminDb.collection("agent_locks").doc(agentId).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: updatedTime,
    })
  );
  await assertFails(
    adminDb.collection("agent_locks").doc(agentId).update({
      adminUid: OTHER_ADMIN_UID,
      updatedAt: updatedTime,
    })
  );

  // Reject storing @DocumentId "id" inside document body
  await assertFails(
    adminDb.collection("agent_locks").doc("ag_bad_id").set({
      id: "ag_bad_id",
      adminUid: ADMIN_UID,
      agentName: "Bad",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    adminDb.collection("agent_locks").doc("ag_future").set({
      adminUid: ADMIN_UID,
      agentName: "Future",
      status: "ACTIVE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Admin can delete agent & lock
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).delete()
  );
  await assertSucceeds(
    adminDb.collection("agent_locks").doc(agentId).delete()
  );
});

test("Cross-user isolation: agents cannot read API keys or list locks or modify locks", async () => {
  const created = new Date(Date.now() - 5000);
  const agentId = "ag_karim_202";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "Karim",
      stexApiKey: "top_secret_key",
      mkApiKey: "mk_secret",
      slApiKey: "",
      arzenApiKey: "",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("agent_locks").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "Karim",
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    });
  });

  const agentDb = testEnv.authenticatedContext(AGENT_USER_UID).firestore();
  const otherAdminDb = testEnv.authenticatedContext(OTHER_ADMIN_UID).firestore();

  // Signed-in Agent CAN read their specific agent_locks/{agentId} status doc
  await assertSucceeds(agentDb.collection("agent_locks").doc(agentId).get());

  // Agent CANNOT list all locks, CANNOT modify lock, CANNOT delete lock
  await assertFails(agentDb.collection("agent_locks").get());
  await assertFails(
    agentDb.collection("agent_locks").doc(agentId).update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(agentDb.collection("agent_locks").doc(agentId).delete());

  // Agent and other admin CANNOT read or write admin's private API keys
  await assertFails(agentDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).get());
  await assertFails(otherAdminDb.collection("admins").doc(ADMIN_UID).collection("agents").get());
  await assertFails(otherAdminDb.collection("agent_locks").doc(agentId).update({ status: "BLOCKED", updatedAt: created }));
});

test("User used_photos collection enforces ownership and schema", async () => {
  const userDb = testEnv.authenticatedContext(AGENT_USER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    userDb.collection("users").doc(AGENT_USER_UID).collection("used_photos").doc("male_12").set({
      photoKey: "male_12",
      category: "male",
      photoIndex: 12,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    userDb.collection("users").doc(AGENT_USER_UID).collection("used_photos").get()
  );

  // Cross-user read/write blocked
  await assertFails(
    otherDb.collection("users").doc(AGENT_USER_UID).collection("used_photos").get()
  );
  await assertFails(
    otherDb.collection("users").doc(AGENT_USER_UID).collection("used_photos").doc("male_13").set({
      photoKey: "male_13",
      category: "male",
      photoIndex: 13,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin security credentials enforce owner isolation and valid schema", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_ADMIN_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("admins").doc(ADMIN_UID).collection("security").doc("credentials").get()
  );
  await assertFails(
    adminDb.collection("admins").doc(ADMIN_UID).collection("security").doc("wrong_doc").set({
      adminUid: ADMIN_UID,
      username: "admin1",
      passwordSalt: "1234567890123456",
      passwordHash: "12345678901234567890123456789012",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("security").doc("credentials").set({
      adminUid: ADMIN_UID,
      username: "admin1",
      passwordSalt: "123456789012345678901234",
      passwordHash: "abcdefghijklmnopqrstuvwxyz0123456789ABCDEFGH",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("security").doc("credentials").update({
      username: "admin2",
      updatedAt: updated,
    })
  );

  await assertFails(
    otherDb.collection("admins").doc(ADMIN_UID).collection("security").doc("credentials").get()
  );
  await assertFails(
    otherDb.collection("admins").doc(ADMIN_UID).collection("security").doc("credentials").update({
      username: "hijack",
      updatedAt: updated,
    })
  );
});

test("Admin can publish and delete broadcast notices and manage app_settings channel links", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const otherAdminDb = testEnv.authenticatedContext(OTHER_ADMIN_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Admin can write app_settings/{adminUid}; others cannot write or list
  await assertSucceeds(
    adminDb.collection("app_settings").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      channelEnabled: true,
      channelUrl: "https://t.me/customchannel",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("app_settings").doc(ADMIN_UID).update({
      channelEnabled: false,
      channelUrl: "",
      updatedAt: updated,
    })
  );
  await assertSucceeds(unauthDb.collection("app_settings").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("app_settings").get());
  await assertFails(
    otherAdminDb.collection("app_settings").doc(ADMIN_UID).update({
      channelEnabled: true,
      channelUrl: "https://evil.example",
      updatedAt: updated,
    })
  );

  // Broadcast notices: admin creates/deletes, user apps read, others cannot tamper
  const noticeId = "ntc_test_001";
  await assertSucceeds(
    adminDb.collection("broadcast_notices").doc(noticeId).set({
      adminUid: ADMIN_UID,
      noticeSeqId: 1797134741234,
      title: "Server Maintenance",
      message: "All servers running normally.",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(unauthDb.collection("broadcast_notices").get());
  await assertFails(
    otherAdminDb.collection("broadcast_notices").doc(noticeId).delete()
  );
  await assertFails(
    unauthDb.collection("broadcast_notices").doc("ntc_bad").set({
      adminUid: ADMIN_UID,
      noticeSeqId: 123,
      title: "Spam",
      message: "Fake",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("broadcast_notices").doc(noticeId).delete()
  );
});

test("Agent broadcast notices validate schema, immutability, list, and delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const agentId = "ag_rahim_101";
  const noticeId = "ag_nt_test_001";
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Create with optional empty title succeeds
  await assertSucceeds(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc(noticeId).set({
      agentId,
      noticeSeqId: 1797134741234,
      title: "",
      message: "OTP rate updated for BD & GN ranges.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create with custom title succeeds
  await assertSucceeds(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc("ag_nt_test_002").set({
      agentId,
      noticeSeqId: 1797134749999,
      title: "Rate Boost",
      message: "Extra bonus active today.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List succeeds
  await assertSucceeds(
    unauthDb.collection("agents").doc(agentId).collection("notices").get()
  );

  // Reject empty message or oversized message or extra field
  await assertFails(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc("ag_nt_bad_empty").set({
      agentId,
      noticeSeqId: 123,
      title: "Bad",
      message: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc("ag_nt_bad_extra").set({
      agentId,
      noticeSeqId: 123,
      title: "Bad",
      message: "Valid",
      extraField: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc("ag_nt_bad_agent").set({
      agentId: "other_agent_999",
      noticeSeqId: 123,
      title: "Bad",
      message: "Cross agent attempt",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid update succeeds
  await assertSucceeds(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc(noticeId).update({
      title: "Updated Notice",
      message: "Updated message body.",
      updatedAt: updated,
    })
  );

  // Reject mutating immutable agentId or createdAt
  await assertFails(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc(noticeId).update({
      agentId: "other_agent_999",
      updatedAt: updated,
    })
  );
  await assertFails(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc(noticeId).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: updated,
    })
  );

  // Delete succeeds
  await assertSucceeds(
    unauthDb.collection("agents").doc(agentId).collection("notices").doc(noticeId).delete()
  );
});

test("Admin can toggle individual agent panels and publish app updates securely", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const otherAdminDb = testEnv.authenticatedContext(OTHER_ADMIN_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);
  const agentId = "ag_panel_toggle_01";

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "PanelAgent",
      stexApiKey: "k1",
      mkApiKey: "k2",
      slApiKey: "k3",
      arzenApiKey: "k4",
      status: "ACTIVE",
      stexActive: true,
      mkActive: false,
      slActive: true,
      arzenActive: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("agent_locks").doc(agentId).set({
      adminUid: ADMIN_UID,
      agentName: "PanelAgent",
      status: "ACTIVE",
      stexActive: true,
      mkActive: false,
      slActive: true,
      arzenActive: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).collection("agents").doc(agentId).update({
      stexActive: false,
      mkActive: true,
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    adminDb.collection("agent_locks").doc(agentId).update({
      stexActive: false,
      mkActive: true,
      updatedAt: updated,
    })
  );

  // App updates: owner can publish, update, delete; user can get; cannot list or spoof
  await assertSucceeds(
    adminDb.collection("app_updates").doc(ADMIN_UID).set({
      adminUid: ADMIN_UID,
      versionCode: 2,
      versionName: "2.0",
      apkUrl: "https://example.com/releases/rc-update-v2.apk",
      notes: "Smooth FB create, strict IP shield & update",
      mandatory: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(unauthDb.collection("app_updates").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("app_updates").get());
  await assertFails(
    otherAdminDb.collection("app_updates").doc(ADMIN_UID).update({
      versionCode: 99,
      versionName: "99.0",
      apkUrl: "https://evil.example/a.apk",
      mandatory: true,
      updatedAt: updated,
    })
  );
  await assertFails(
    adminDb.collection("app_updates").doc("bad_update").set({
      adminUid: ADMIN_UID,
      versionCode: 2,
      versionName: "2.0",
      apkUrl: "ftp://invalid-scheme/app.apk",
      mandatory: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("app_updates").doc(ADMIN_UID).update({
      versionCode: 3,
      versionName: "2.1",
      apkUrl: "https://example.com/releases/rc-update-v3.apk",
      notes: "Patch release",
      mandatory: true,
      updatedAt: updated,
    })
  );
  await assertSucceeds(adminDb.collection("app_updates").doc(ADMIN_UID).delete());

  // Targeted per-user updates: owner can write/list/delete; specific user can get; others cannot list or tamper
  const targetUserUid = "worker_ali_1";
  const userUpdateRef = adminDb.collection("app_updates").doc(ADMIN_UID).collection("user_updates").doc(targetUserUid);
  await assertSucceeds(
    userUpdateRef.set({
      adminUid: ADMIN_UID,
      versionCode: 4,
      versionName: "2.2-vip",
      apkUrl: "https://example.com/releases/rc-user-v4.apk",
      notes: "Custom build for worker_ali_1",
      mandatory: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    unauthDb.collection("app_updates").doc(ADMIN_UID).collection("user_updates").doc(targetUserUid).get()
  );
  await assertSucceeds(
    adminDb.collection("app_updates").doc(ADMIN_UID).collection("user_updates").get()
  );
  await assertFails(
    unauthDb.collection("app_updates").doc(ADMIN_UID).collection("user_updates").get()
  );
  await assertFails(
    otherAdminDb.collection("app_updates").doc(ADMIN_UID).collection("user_updates").doc(targetUserUid).delete()
  );
  await assertSucceeds(userUpdateRef.delete());
});


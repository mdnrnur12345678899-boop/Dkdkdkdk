package com.example.data

import java.util.Locale

data class CountryDialInfo(
    val isoCode: String,
    val name: String,
    val flag: String,
    val callingCode: String
)

object CountryDialCodeHelper {

    private val prefixEntries: List<Pair<String, CountryDialInfo>> = listOf(
        // NANP (+1) specific islands/territories before default US
        "1242" to CountryDialInfo("BS", "Bahamas", "🇧🇸", "1242"),
        "1246" to CountryDialInfo("BB", "Barbados", "🇧🇧", "1246"),
        "1264" to CountryDialInfo("AI", "Anguilla", "🇦🇮", "1264"),
        "1268" to CountryDialInfo("AG", "Antigua", "🇦🇬", "1268"),
        "1284" to CountryDialInfo("VG", "British Virgin Islands", "🇻🇬", "1284"),
        "1345" to CountryDialInfo("KY", "Cayman Islands", "🇰🇾", "1345"),
        "1441" to CountryDialInfo("BM", "Bermuda", "🇧🇲", "1441"),
        "1473" to CountryDialInfo("GD", "Grenada", "🇬🇩", "1473"),
        "1649" to CountryDialInfo("TC", "Turks & Caicos", "🇹🇨", "1649"),
        "1664" to CountryDialInfo("MS", "Montserrat", "🇲🇸", "1664"),
        "1670" to CountryDialInfo("MP", "Northern Mariana", "🇲🇵", "1670"),
        "1671" to CountryDialInfo("GU", "Guam", "🇬🇺", "1671"),
        "1684" to CountryDialInfo("AS", "American Samoa", "🇦🇸", "1684"),
        "1721" to CountryDialInfo("SX", "Sint Maarten", "🇸🇽", "1721"),
        "1758" to CountryDialInfo("LC", "Saint Lucia", "🇱🇨", "1758"),
        "1767" to CountryDialInfo("DM", "Dominica", "🇩🇲", "1767"),
        "1784" to CountryDialInfo("VC", "St. Vincent", "🇻🇨", "1784"),
        "1787" to CountryDialInfo("PR", "Puerto Rico", "🇵🇷", "1787"),
        "1809" to CountryDialInfo("DO", "Dominican Rep.", "🇩🇴", "1809"),
        "1829" to CountryDialInfo("DO", "Dominican Rep.", "🇩🇴", "1829"),
        "1849" to CountryDialInfo("DO", "Dominican Rep.", "🇩🇴", "1849"),
        "1868" to CountryDialInfo("TT", "Trinidad & Tobago", "🇹🇹", "1868"),
        "1869" to CountryDialInfo("KN", "St. Kitts", "🇰🇳", "1869"),
        "1876" to CountryDialInfo("JM", "Jamaica", "🇯🇲", "1876"),
        "1939" to CountryDialInfo("PR", "Puerto Rico", "🇵🇷", "1939"),

        // 3-digit & 2-digit & 1-digit ITU codes
        "998" to CountryDialInfo("UZ", "Uzbekistan", "🇺🇿", "998"),
        "996" to CountryDialInfo("KG", "Kyrgyzstan", "🇰🇬", "996"),
        "995" to CountryDialInfo("GE", "Georgia", "🇬🇪", "995"),
        "994" to CountryDialInfo("AZ", "Azerbaijan", "🇦🇿", "994"),
        "993" to CountryDialInfo("TM", "Turkmenistan", "🇹🇲", "993"),
        "992" to CountryDialInfo("TJ", "Tajikistan", "🇹🇯", "992"),
        "977" to CountryDialInfo("NP", "Nepal", "🇳🇵", "977"),
        "976" to CountryDialInfo("MN", "Mongolia", "🇲🇳", "976"),
        "975" to CountryDialInfo("BT", "Bhutan", "🇧🇹", "975"),
        "974" to CountryDialInfo("QA", "Qatar", "🇶🇦", "974"),
        "973" to CountryDialInfo("BH", "Bahrain", "🇧🇭", "973"),
        "972" to CountryDialInfo("IL", "Israel", "🇮🇱", "972"),
        "971" to CountryDialInfo("AE", "UAE", "🇦🇪", "971"),
        "970" to CountryDialInfo("PS", "Palestine", "🇵🇸", "970"),
        "968" to CountryDialInfo("OM", "Oman", "🇴🇲", "968"),
        "967" to CountryDialInfo("YE", "Yemen", "🇾🇪", "967"),
        "966" to CountryDialInfo("SA", "Saudi Arabia", "🇸🇦", "966"),
        "965" to CountryDialInfo("KW", "Kuwait", "🇰🇼", "965"),
        "964" to CountryDialInfo("IQ", "Iraq", "🇮🇶", "964"),
        "963" to CountryDialInfo("SY", "Syria", "🇸🇾", "963"),
        "962" to CountryDialInfo("JO", "Jordan", "🇯🇴", "962"),
        "961" to CountryDialInfo("LB", "Lebanon", "🇱🇧", "961"),
        "960" to CountryDialInfo("MV", "Maldives", "🇲🇻", "960"),
        "886" to CountryDialInfo("TW", "Taiwan", "🇹🇼", "886"),
        "880" to CountryDialInfo("BD", "Bangladesh", "🇧🇩", "880"),
        "856" to CountryDialInfo("LA", "Laos", "🇱🇦", "856"),
        "855" to CountryDialInfo("KH", "Cambodia", "🇰🇭", "855"),
        "853" to CountryDialInfo("MO", "Macau", "🇲🇴", "853"),
        "852" to CountryDialInfo("HK", "Hong Kong", "🇭🇰", "852"),
        "692" to CountryDialInfo("MH", "Marshall Islands", "🇲🇭", "692"),
        "691" to CountryDialInfo("FM", "Micronesia", "🇫🇲", "691"),
        "689" to CountryDialInfo("PF", "French Polynesia", "🇵🇫", "689"),
        "685" to CountryDialInfo("WS", "Samoa", "🇼🇸", "685"),
        "679" to CountryDialInfo("FJ", "Fiji", "🇫🇯", "679"),
        "678" to CountryDialInfo("VU", "Vanuatu", "🇻🇺", "678"),
        "677" to CountryDialInfo("SB", "Solomon Islands", "🇸🇧", "677"),
        "676" to CountryDialInfo("TO", "Tonga", "🇹🇴", "676"),
        "675" to CountryDialInfo("PG", "Papua New Guinea", "🇵🇬", "675"),
        "674" to CountryDialInfo("NR", "Nauru", "🇳🇷", "674"),
        "673" to CountryDialInfo("BN", "Brunei", "🇧🇳", "673"),
        "672" to CountryDialInfo("NF", "Norfolk Island", "🇳🇫", "672"),
        "670" to CountryDialInfo("TL", "Timor-Leste", "🇹🇱", "670"),
        "598" to CountryDialInfo("UY", "Uruguay", "🇺🇾", "598"),
        "597" to CountryDialInfo("SR", "Suriname", "🇸🇷", "597"),
        "595" to CountryDialInfo("PY", "Paraguay", "🇵🇾", "595"),
        "593" to CountryDialInfo("EC", "Ecuador", "🇪🇨", "593"),
        "592" to CountryDialInfo("GY", "Guyana", "🇬🇾", "592"),
        "591" to CountryDialInfo("BO", "Bolivia", "🇧🇴", "591"),
        "509" to CountryDialInfo("HT", "Haiti", "🇭🇹", "509"),
        "507" to CountryDialInfo("PA", "Panama", "🇵🇦", "507"),
        "506" to CountryDialInfo("CR", "Costa Rica", "🇨🇷", "506"),
        "505" to CountryDialInfo("NI", "Nicaragua", "🇳🇮", "505"),
        "504" to CountryDialInfo("HN", "Honduras", "🇭🇳", "504"),
        "503" to CountryDialInfo("SV", "El Salvador", "🇸🇻", "503"),
        "502" to CountryDialInfo("GT", "Guatemala", "🇬🇹", "502"),
        "501" to CountryDialInfo("BZ", "Belize", "🇧🇿", "501"),
        "423" to CountryDialInfo("LI", "Liechtenstein", "🇱🇮", "423"),
        "421" to CountryDialInfo("SK", "Slovakia", "🇸🇰", "421"),
        "420" to CountryDialInfo("CZ", "Czechia", "🇨🇿", "420"),
        "389" to CountryDialInfo("MK", "North Macedonia", "🇲🇰", "389"),
        "387" to CountryDialInfo("BA", "Bosnia", "🇧🇦", "387"),
        "386" to CountryDialInfo("SI", "Slovenia", "🇸🇮", "386"),
        "385" to CountryDialInfo("HR", "Croatia", "🇭🇷", "385"),
        "383" to CountryDialInfo("XK", "Kosovo", "🇽🇰", "383"),
        "382" to CountryDialInfo("ME", "Montenegro", "🇲🇪", "382"),
        "381" to CountryDialInfo("RS", "Serbia", "🇷🇸", "381"),
        "380" to CountryDialInfo("UA", "Ukraine", "🇺🇦", "380"),
        "378" to CountryDialInfo("SM", "San Marino", "🇸🇲", "378"),
        "377" to CountryDialInfo("MC", "Monaco", "🇲🇨", "377"),
        "376" to CountryDialInfo("AD", "Andorra", "🇦🇩", "376"),
        "375" to CountryDialInfo("BY", "Belarus", "🇧🇾", "375"),
        "374" to CountryDialInfo("AM", "Armenia", "🇦🇲", "374"),
        "373" to CountryDialInfo("MD", "Moldova", "🇲🇩", "373"),
        "372" to CountryDialInfo("EE", "Estonia", "🇪🇪", "372"),
        "371" to CountryDialInfo("LV", "Latvia", "🇱🇻", "371"),
        "370" to CountryDialInfo("LT", "Lithuania", "🇱🇹", "370"),
        "359" to CountryDialInfo("BG", "Bulgaria", "🇧🇬", "359"),
        "358" to CountryDialInfo("FI", "Finland", "🇫🇮", "358"),
        "357" to CountryDialInfo("CY", "Cyprus", "🇨🇾", "357"),
        "356" to CountryDialInfo("MT", "Malta", "🇲🇹", "356"),
        "355" to CountryDialInfo("AL", "Albania", "🇦🇱", "355"),
        "354" to CountryDialInfo("IS", "Iceland", "🇮🇸", "354"),
        "353" to CountryDialInfo("IE", "Ireland", "🇮🇪", "353"),
        "352" to CountryDialInfo("LU", "Luxembourg", "🇱🇺", "352"),
        "351" to CountryDialInfo("PT", "Portugal", "🇵🇹", "351"),
        "350" to CountryDialInfo("GI", "Gibraltar", "🇬🇮", "350"),
        "299" to CountryDialInfo("GL", "Greenland", "🇬🇱", "299"),
        "298" to CountryDialInfo("FO", "Faroe Islands", "🇫🇴", "298"),
        "297" to CountryDialInfo("AW", "Aruba", "🇦🇼", "297"),
        "291" to CountryDialInfo("ER", "Eritrea", "🇪🇷", "291"),
        "269" to CountryDialInfo("KM", "Comoros", "🇰🇲", "269"),
        "268" to CountryDialInfo("SZ", "Eswatini", "🇸🇿", "268"),
        "267" to CountryDialInfo("BW", "Botswana", "🇧🇼", "267"),
        "266" to CountryDialInfo("LS", "Lesotho", "🇱🇸", "266"),
        "265" to CountryDialInfo("MW", "Malawi", "🇲🇼", "265"),
        "264" to CountryDialInfo("NA", "Namibia", "🇳🇦", "264"),
        "263" to CountryDialInfo("ZW", "Zimbabwe", "🇿🇼", "263"),
        "262" to CountryDialInfo("RE", "Reunion", "🇷🇪", "262"),
        "261" to CountryDialInfo("MG", "Madagascar", "🇲🇬", "261"),
        "260" to CountryDialInfo("ZM", "Zambia", "🇿🇲", "260"),
        "258" to CountryDialInfo("MZ", "Mozambique", "🇲🇿", "258"),
        "257" to CountryDialInfo("BI", "Burundi", "🇧🇮", "257"),
        "256" to CountryDialInfo("UG", "Uganda", "🇺🇬", "256"),
        "255" to CountryDialInfo("TZ", "Tanzania", "🇹🇿", "255"),
        "254" to CountryDialInfo("KE", "Kenya", "🇰🇪", "254"),
        "253" to CountryDialInfo("DJ", "Djibouti", "🇩🇯", "253"),
        "252" to CountryDialInfo("SO", "Somalia", "🇸🇴", "252"),
        "251" to CountryDialInfo("ET", "Ethiopia", "🇪🇹", "251"),
        "250" to CountryDialInfo("RW", "Rwanda", "🇷🇼", "250"),
        "249" to CountryDialInfo("SD", "Sudan", "🇸🇩", "249"),
        "248" to CountryDialInfo("SC", "Seychelles", "🇸🇨", "248"),
        "246" to CountryDialInfo("IO", "Diego Garcia", "🇮🇴", "246"),
        "245" to CountryDialInfo("GW", "Guinea-Bissau", "🇬🇼", "245"),
        "244" to CountryDialInfo("AO", "Angola", "🇦🇴", "244"),
        "243" to CountryDialInfo("CD", "DR Congo", "🇨🇩", "243"),
        "242" to CountryDialInfo("CG", "Congo", "🇨🇬", "242"),
        "241" to CountryDialInfo("GA", "Gabon", "🇬🇦", "241"),
        "240" to CountryDialInfo("GQ", "Eq. Guinea", "🇬🇶", "240"),
        "239" to CountryDialInfo("ST", "Sao Tome", "🇸🇹", "239"),
        "238" to CountryDialInfo("CV", "Cape Verde", "🇨🇻", "238"),
        "237" to CountryDialInfo("CM", "Cameroon", "🇨🇲", "237"),
        "236" to CountryDialInfo("CF", "CAR", "🇨🇫", "236"),
        "235" to CountryDialInfo("TD", "Chad", "🇹🇩", "235"),
        "234" to CountryDialInfo("NG", "Nigeria", "🇳🇬", "234"),
        "233" to CountryDialInfo("GH", "Ghana", "🇬🇭", "233"),
        "232" to CountryDialInfo("SL", "Sierra Leone", "🇸🇱", "232"),
        "231" to CountryDialInfo("LR", "Liberia", "🇱🇷", "231"),
        "230" to CountryDialInfo("MU", "Mauritius", "🇲🇺", "230"),
        "229" to CountryDialInfo("BJ", "Benin", "🇧🇯", "229"),
        "228" to CountryDialInfo("TG", "Togo", "🇹🇬", "228"),
        "227" to CountryDialInfo("NE", "Niger", "🇳🇪", "227"),
        "226" to CountryDialInfo("BF", "Burkina Faso", "🇧🇫", "226"),
        "225" to CountryDialInfo("CI", "Ivory Coast", "🇨🇮", "225"),
        "224" to CountryDialInfo("GN", "Guinea", "🇬🇳", "224"),
        "223" to CountryDialInfo("ML", "Mali", "🇲🇱", "223"),
        "222" to CountryDialInfo("MR", "Mauritania", "🇲🇷", "222"),
        "221" to CountryDialInfo("SN", "Senegal", "🇸🇳", "221"),
        "220" to CountryDialInfo("GM", "Gambia", "🇬🇲", "220"),
        "218" to CountryDialInfo("LY", "Libya", "🇱🇾", "218"),
        "216" to CountryDialInfo("TN", "Tunisia", "🇹🇳", "216"),
        "213" to CountryDialInfo("DZ", "Algeria", "🇩🇿", "213"),
        "212" to CountryDialInfo("MA", "Morocco", "🇲🇦", "212"),
        "211" to CountryDialInfo("SS", "South Sudan", "🇸🇸", "211"),

        // 2-digit ITU codes
        "98" to CountryDialInfo("IR", "Iran", "🇮🇷", "98"),
        "95" to CountryDialInfo("MM", "Myanmar", "🇲🇲", "95"),
        "94" to CountryDialInfo("LK", "Sri Lanka", "🇱🇰", "94"),
        "93" to CountryDialInfo("AF", "Afghanistan", "🇦🇫", "93"),
        "92" to CountryDialInfo("PK", "Pakistan", "🇵🇰", "92"),
        "91" to CountryDialInfo("IN", "India", "🇮🇳", "91"),
        "90" to CountryDialInfo("TR", "Turkey", "🇹🇷", "90"),
        "86" to CountryDialInfo("CN", "China", "🇨🇳", "86"),
        "84" to CountryDialInfo("VN", "Vietnam", "🇻🇳", "84"),
        "82" to CountryDialInfo("KR", "South Korea", "🇰🇷", "82"),
        "81" to CountryDialInfo("JP", "Japan", "🇯🇵", "81"),
        "66" to CountryDialInfo("TH", "Thailand", "🇹🇭", "66"),
        "65" to CountryDialInfo("SG", "Singapore", "🇸🇬", "65"),
        "64" to CountryDialInfo("NZ", "New Zealand", "🇳🇿", "64"),
        "63" to CountryDialInfo("PH", "Philippines", "🇵🇭", "63"),
        "62" to CountryDialInfo("ID", "Indonesia", "🇮🇩", "62"),
        "61" to CountryDialInfo("AU", "Australia", "🇦🇺", "61"),
        "60" to CountryDialInfo("MY", "Malaysia", "🇲🇾", "60"),
        "58" to CountryDialInfo("VE", "Venezuela", "🇻🇪", "58"),
        "57" to CountryDialInfo("CO", "Colombia", "🇨🇴", "57"),
        "56" to CountryDialInfo("CL", "Chile", "🇨🇱", "56"),
        "55" to CountryDialInfo("BR", "Brazil", "🇧🇷", "55"),
        "54" to CountryDialInfo("AR", "Argentina", "🇦🇷", "54"),
        "53" to CountryDialInfo("CU", "Cuba", "🇨🇺", "53"),
        "52" to CountryDialInfo("MX", "Mexico", "🇲🇽", "52"),
        "51" to CountryDialInfo("PE", "Peru", "🇵🇪", "51"),
        "49" to CountryDialInfo("DE", "Germany", "🇩🇪", "49"),
        "48" to CountryDialInfo("PL", "Poland", "🇵🇱", "48"),
        "47" to CountryDialInfo("NO", "Norway", "🇳🇴", "47"),
        "46" to CountryDialInfo("SE", "Sweden", "🇸🇪", "46"),
        "45" to CountryDialInfo("DK", "Denmark", "🇩🇰", "45"),
        "44" to CountryDialInfo("GB", "United Kingdom", "🇬🇧", "44"),
        "43" to CountryDialInfo("AT", "Austria", "🇦🇹", "43"),
        "41" to CountryDialInfo("CH", "Switzerland", "🇨🇭", "41"),
        "40" to CountryDialInfo("RO", "Romania", "🇷🇴", "40"),
        "39" to CountryDialInfo("IT", "Italy", "🇮🇹", "39"),
        "36" to CountryDialInfo("HU", "Hungary", "🇭🇺", "36"),
        "34" to CountryDialInfo("ES", "Spain", "🇪🇸", "34"),
        "33" to CountryDialInfo("FR", "France", "🇫🇷", "33"),
        "32" to CountryDialInfo("BE", "Belgium", "🇧🇪", "32"),
        "31" to CountryDialInfo("NL", "Netherlands", "🇳🇱", "31"),
        "30" to CountryDialInfo("GR", "Greece", "🇬🇷", "30"),
        "27" to CountryDialInfo("ZA", "South Africa", "🇿🇦", "27"),
        "20" to CountryDialInfo("EG", "Egypt", "🇪🇬", "20"),

        // 1-digit ITU codes (Kazakhstan +77/+76 checked before Russia +7)
        "77" to CountryDialInfo("KZ", "Kazakhstan", "🇰🇿", "7"),
        "76" to CountryDialInfo("KZ", "Kazakhstan", "🇰🇿", "7"),
        "7" to CountryDialInfo("RU", "Russia", "🇷🇺", "7"),
        "1" to CountryDialInfo("US", "United States", "🇺🇸", "1")
    ).sortedByDescending { it.first.length }

    private val knownIsoCodes: Set<String> by lazy {
        val set = Locale.getISOCountries().map { it.uppercase(Locale.US) }.toMutableSet()
        prefixEntries.forEach { set.add(it.second.isoCode.uppercase(Locale.US)) }
        set.add("UK")
        set.add("XK")
        set
    }

    fun isKnownIsoCode(code: String): Boolean {
        val clean = code.trim().uppercase(Locale.US)
        return clean.length == 2 && knownIsoCodes.contains(clean)
    }

    fun detectFromPhoneNumber(rawNumber: String): CountryDialInfo? {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        for ((prefix, info) in prefixEntries) {
            if (digits.startsWith(prefix)) {
                return info
            }
        }
        return null
    }

    fun flagForIso(isoCode: String): String {
        val code = isoCode.trim().uppercase(Locale.US)
        if (code.length != 2 || !code[0].isLetter() || !code[1].isLetter()) return "🌐"
        val first = Character.codePointAt(code, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun countryNameForIso(isoCode: String): String {
        val code = isoCode.trim().uppercase(Locale.US)
        if (code.length != 2) return code
        return prefixEntries.firstOrNull { it.second.isoCode == code }?.second?.name
            ?: Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }
    }
}

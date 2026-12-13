package com.shohayok.pos.util

private val BN_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

/** ইংরেজি অঙ্ক → বাংলা অঙ্ক */
fun bn(v: Any): String {
    val s = v.toString()
    val sb = StringBuilder(s.length)
    for (c in s) sb.append(if (c in '0'..'9') BN_DIGITS[c - '0'] else c)
    return sb.toString()
}

/** ৳১,২৩৪ */
fun taka(n: Double): String {
    val r = Math.round(n)
    val neg = r < 0
    val digits = Math.abs(r).toString()
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    return (if (neg) "-" else "") + "৳" + bn(grouped)
}

fun taka(n: Int): String = taka(n.toDouble())

/** বাংলা/ইংরেজি অঙ্ক থেকে শুধু ইংরেজি সংখ্যা (কল / SMS এর জন্য) */
fun phoneDigits(s: String): String {
    val sb = StringBuilder()
    for (c in s) {
        val i = BN_DIGITS.indexOf(c)
        when {
            i >= 0 -> sb.append(i)
            c in '0'..'9' || c == '+' -> sb.append(c)
        }
    }
    return sb.toString()
}

/** বাংলা অঙ্ক সহ যেকোনো টেক্সটকে ইংরেজি অঙ্কে */
fun toAsciiDigits(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) {
        val i = BN_DIGITS.indexOf(c)
        sb.append(if (i >= 0) ('0' + i) else c)
    }
    return sb.toString()
}

private val MONTHS = listOf("জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে")

/** "আজ · সকাল ১০:১৬" বা "২৫ নভে · দুপুর ১২:৪০" */
fun fmtDate(ms: Long): String {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val now = java.util.Calendar.getInstance()
    val sameDay = cal.get(java.util.Calendar.YEAR) == now.get(java.util.Calendar.YEAR) &&
        cal.get(java.util.Calendar.DAY_OF_YEAR) == now.get(java.util.Calendar.DAY_OF_YEAR)
    val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
    val m = cal.get(java.util.Calendar.MINUTE)
    val period = when {
        h < 5 -> "রাত"
        h < 12 -> "সকাল"
        h < 15 -> "দুপুর"
        h < 18 -> "বিকাল"
        h < 20 -> "সন্ধ্যা"
        else -> "রাত"
    }
    val h12 = if (h % 12 == 0) 12 else h % 12
    val time = "$period ${bn(h12)}:${bn(m.toString().padStart(2, '0'))}"
    val day = if (sameDay) "আজ" else "${bn(cal.get(java.util.Calendar.DAY_OF_MONTH))} ${MONTHS[cal.get(java.util.Calendar.MONTH)]}"
    return "$day · $time"
}

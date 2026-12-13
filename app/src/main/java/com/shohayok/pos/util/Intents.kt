package com.shohayok.pos.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

private fun Context.startSafe(intent: Intent, failMsg: String) {
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(this, failMsg, Toast.LENGTH_SHORT).show()
    }
}

fun Context.dial(phone: String) =
    startSafe(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phoneDigits(phone))), "কল করা যায়নি")

fun Context.sendSms(phone: String, body: String) {
    val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phoneDigits(phone))).putExtra("sms_body", body)
    startSafe(i, "SMS অ্যাপ খোলা যায়নি")
}

/** 01712… → 8801712… (বাংলাদেশ) */
private fun intlNumber(phone: String): String {
    val d = phoneDigits(phone).removePrefix("+")
    return if (d.startsWith("0")) "88$d" else d
}

fun Context.openWhatsApp(phone: String, text: String = "") =
    startSafe(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${intlNumber(phone)}?text=" + Uri.encode(text))),
        "WhatsApp খোলা যায়নি"
    )

fun Context.openImo(phone: String) =
    startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("https://imo.im/")), "imo খোলা যায়নি")

fun Context.openMessenger(userOrLink: String) {
    val url = if (userOrLink.startsWith("http")) userOrLink else "https://m.me/$userOrLink"
    startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(url)), "Messenger খোলা যায়নি")
}

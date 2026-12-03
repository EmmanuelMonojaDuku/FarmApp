package com.example.ui.notifications

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.NotificationPrefsEntity

/**
 * Configurable external channels. No provider credentials are needed: each channel hands the
 * message to the matching app on the device (SMS, email, WhatsApp), where the user confirms sending.
 * A server-side provider (Twilio, SendGrid, WhatsApp Business API) can replace [send] later.
 */
enum class Channel(val label: String) { SMS("SMS"), EMAIL("Email"), WHATSAPP("WhatsApp") }

object ExternalChannels {
    fun isConfigured(prefs: NotificationPrefsEntity?, channel: Channel): Boolean = when (channel) {
        Channel.SMS -> prefs?.smsEnabled == true && prefs.smsNumber.isNotBlank()
        Channel.EMAIL -> prefs?.emailEnabled == true && prefs.emailAddress.isNotBlank()
        Channel.WHATSAPP -> prefs?.whatsappEnabled == true && prefs.whatsappNumber.isNotBlank()
    }

    fun digits(number: String): String = number.filter { it.isDigit() }

    fun buildIntent(prefs: NotificationPrefsEntity, channel: Channel, subject: String, body: String): Intent? {
        if (!isConfigured(prefs, channel)) return null
        return when (channel) {
            Channel.SMS -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${prefs.smsNumber.trim()}")).putExtra("sms_body", body)
            Channel.EMAIL -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${prefs.emailAddress.trim()}"))
                .putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, body)
            Channel.WHATSAPP -> Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${digits(prefs.whatsappNumber)}?text=${Uri.encode(body)}"))
        }
    }

    /** Returns false when the channel is not configured or no app can handle it. */
    fun send(context: Context, prefs: NotificationPrefsEntity?, channel: Channel, subject: String, body: String): Boolean {
        val intent = prefs?.let { buildIntent(it, channel, subject, body) } ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}

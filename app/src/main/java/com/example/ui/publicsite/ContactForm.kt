package com.example.ui.publicsite

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class ContactInput(val name: String = "", val email: String = "", val subject: String = "", val message: String = "")

/** Same rules as the website and firestore.rules. */
object ContactForm {
    const val NAME_MAX = 100; const val EMAIL_MAX = 200; const val SUBJECT_MAX = 150; const val MESSAGE_MIN = 10; const val MESSAGE_MAX = 2000
    const val COOLDOWN_MS = 60_000L
    private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")

    /** Field key -> error message; empty when valid. */
    fun validate(i: ContactInput): Map<String, String> {
        val e = linkedMapOf<String, String>()
        val name = i.name.trim(); val email = i.email.trim(); val subject = i.subject.trim(); val message = i.message.trim()
        if (name.isEmpty()) e["name"] = "Please enter your name" else if (name.length > NAME_MAX) e["name"] = "Name must be at most $NAME_MAX characters"
        if (email.isEmpty()) e["email"] = "Please enter your email address" else if (email.length > EMAIL_MAX || !EMAIL.matches(email)) e["email"] = "Please enter a valid email address"
        if (subject.isEmpty()) e["subject"] = "Please enter a subject" else if (subject.length > SUBJECT_MAX) e["subject"] = "Subject must be at most $SUBJECT_MAX characters"
        if (message.isEmpty()) e["message"] = "Please enter a message"
        else if (message.length < MESSAGE_MIN) e["message"] = "Message must be at least $MESSAGE_MIN characters"
        else if (message.length > MESSAGE_MAX) e["message"] = "Message must be at most $MESSAGE_MAX characters"
        return e
    }

    /** Milliseconds still to wait before another message may be sent, or 0. */
    fun cooldownRemaining(lastSentAt: Long?, now: Long): Long =
        if (lastSentAt == null || lastSentAt <= 0) 0 else (COOLDOWN_MS - (now - lastSentAt)).coerceAtLeast(0)

    private const val PREFS = "public_site"; private const val LAST = "contact_last_sent"
    fun lastSent(context: Context): Long? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(LAST, 0L).takeIf { it > 0 }
    fun markSent(context: Context, now: Long) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(LAST, now).apply() }

    /** True when Firebase is configured in this build (google-services.json present). */
    fun isAvailable(context: Context): Boolean = runCatching { FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)); true }.getOrDefault(false)

    /** Stores the message and the rate-limit stamp in one batch, as firestore.rules requires. */
    suspend fun submit(context: Context, i: ContactInput) {
        val auth = Firebase.auth
        val user = auth.currentUser ?: auth.signInAnonymously().await().user ?: error("Could not start a session")
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val batch = db.batch()
        batch.set(db.collection("contactLimits").document(user.uid), mapOf("lastAt" to FieldValue.serverTimestamp()))
        batch.set(
            db.collection("contactMessages").document(),
            mapOf("uid" to user.uid, "name" to i.name.trim(), "email" to i.email.trim(), "subject" to i.subject.trim(),
                "message" to i.message.trim(), "source" to "app", "createdAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
    }
}

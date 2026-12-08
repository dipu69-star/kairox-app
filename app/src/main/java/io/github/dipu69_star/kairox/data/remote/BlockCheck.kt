package io.github.dipu69_star.kairox.data.remote

import android.content.Context
import io.github.dipu69_star.kairox.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Admin user-blocking check (1.4.3). The admin panel writes
 * blockedUsers/{uid} documents; a document's existence means the
 * account is blocked. The app only ever READS the signed-in user's own
 * document — the rules allow a signed-in user to get
 * blockedUsers/{their own uid} and deny list, so this is deliberately
 * a one-shot get(): no listener, no query.
 *
 * Fail-open on error: any exception (offline, timeout, permission
 * hiccup) returns false, i.e. "not blocked". The result is kept only
 * in memory by the caller and is never persisted, so a failed check is
 * simply retried on the next app start / next sign-in: a network
 * hiccup never permanently locks a user out, and a blocked user is
 * caught by the next successful check.
 */
object BlockCheck {

    suspend fun isBlocked(context: Context, uid: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val db = FirebaseFirestore.getInstance(
                    context.getString(R.string.firestore_database_id)
                )
                db.collection("blockedUsers").document(uid).get().await().exists()
            } catch (e: Exception) {
                false
            }
        }
}

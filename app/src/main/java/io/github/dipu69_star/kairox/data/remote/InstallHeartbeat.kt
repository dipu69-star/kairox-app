package io.github.dipu69_star.kairox.data.remote

import android.content.Context
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.data.local.UserPreferencesDataStore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Anonymous audience heartbeat (1.4.2). On app start, at most once per
 * 6 hours (tracked in DataStore):
 *  - first ever run: generate a UUID, persist it, and CREATE
 *    installs/{id} with exactly {firstSeen, lastSeen} (server timestamps);
 *  - later runs: update ONLY lastSeen via a field update — a merge-set
 *    containing firstSeen is denied by the rules, and firstSeen must
 *    never move.
 * Works signed-out (the rules allow anyone to create/update these docs;
 * only admins can read them). Fire-and-forget on IO, silent on failure,
 * no UI. The local timestamp is only stamped after a successful write,
 * so a failed ping is retried on the next launch.
 */
object InstallHeartbeat {

    private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L

    fun record(context: Context, preferences: UserPreferencesDataStore) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                if (now - preferences.lastHeartbeatMs() < SIX_HOURS_MS) {
                    return@launch
                }
                val db = FirebaseFirestore.getInstance(
                    appContext.getString(R.string.firestore_database_id)
                )
                val existingId = preferences.installId()
                if (existingId.isNullOrBlank()) {
                    val id = UUID.randomUUID().toString()
                    db.collection("installs").document(id)
                        .set(
                            mapOf(
                                "firstSeen" to FieldValue.serverTimestamp(),
                                "lastSeen" to FieldValue.serverTimestamp()
                            )
                        )
                        .await()
                    preferences.setInstallId(id)
                } else {
                    db.collection("installs").document(existingId)
                        .update("lastSeen", FieldValue.serverTimestamp())
                        .await()
                }
                preferences.setLastHeartbeatMs(now)
            } catch (e: Exception) {
                // Silent by design: audience counting must never disturb
                // the user. The timestamp stays unstamped, so the next
                // launch retries.
            }
        }
    }
}

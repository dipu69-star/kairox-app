package io.github.dipu69_star.kairox.desktop.data

import io.github.dipu69_star.kairox.desktop.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.Properties

class AuthException(message: String) : Exception(message)

data class Session(
    val userId: String,
    val email: String,
    val refreshToken: String
)

/**
 * Persists the signed-in session (refresh token only — never the password,
 * never a long-lived ID token) in ~/.kairox/session.properties, the desktop
 * equivalent of the Android app's on-device auth state.
 */
class SessionStore {
    private val file: File = File(System.getProperty("user.home"), ".kairox/session.properties")

    fun load(): Session? = runCatching {
        if (!file.isFile) return null
        val props = Properties()
        file.inputStream().use { props.load(it) }
        val userId = props.getProperty("userId") ?: return null
        val refreshToken = props.getProperty("refreshToken") ?: return null
        Session(userId = userId, email = props.getProperty("email") ?: "", refreshToken = refreshToken)
    }.getOrNull()

    fun save(session: Session) {
        runCatching {
            file.parentFile?.mkdirs()
            val props = Properties().apply {
                setProperty("userId", session.userId)
                setProperty("email", session.email)
                setProperty("refreshToken", session.refreshToken)
            }
            file.outputStream().use { props.store(it, "KaiRox desktop session") }
        }
    }

    fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }
}

/**
 * Email/password auth via the Firebase Auth REST API
 * (identitytoolkit.googleapis.com), the same accounts as the Android app.
 * Google sign-in is Phase 2 (browser loopback OAuth) — see PLAN.md.
 */
class AuthRepository(private val store: SessionStore = SessionStore()) {

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    var session: Session? = store.load()
        private set

    @Volatile
    private var idToken: String? = null

    @Volatile
    private var idTokenExpiryMs: Long = 0L

    /** The current ID token if one is already minted and still fresh. */
    fun currentToken(): String? {
        val token = idToken ?: return null
        return if (System.currentTimeMillis() < idTokenExpiryMs - 30_000) token else null
    }

    /** A usable ID token, refreshing from the stored session when needed. */
    suspend fun validToken(): String? {
        currentToken()?.let { return it }
        val current = session ?: return null
        return try {
            refresh(current)
        } catch (e: Exception) {
            // Refresh token rejected (revoked/expired): the session is dead.
            signOut()
            null
        }
    }

    suspend fun signIn(email: String, password: String): Session =
        passwordAuth("signInWithPassword", email, password)

    suspend fun signUp(email: String, password: String): Session =
        passwordAuth("signUp", email, password)

    fun signOut() {
        session = null
        idToken = null
        idTokenExpiryMs = 0L
        store.clear()
    }

    private suspend fun passwordAuth(endpoint: String, email: String, password: String): Session {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }
        val response = postJson("${Config.IDENTITY_TOOLKIT_BASE}/accounts:$endpoint?key=${Config.API_KEY}", body)
        val newSession = Session(
            userId = response.str("localId"),
            email = response.str("email", email.trim()),
            refreshToken = response.str("refreshToken")
        )
        if (newSession.userId.isBlank() || newSession.refreshToken.isBlank()) {
            throw AuthException("Sign-in failed: the server sent back an incomplete answer. Please try again.")
        }
        applyToken(response.str("idToken"), response.str("expiresIn").toLongOrNull() ?: 3600L)
        session = newSession
        store.save(newSession)
        return newSession
    }

    private suspend fun refresh(current: Session): String {
        val form = "grant_type=refresh_token&refresh_token=${urlEncode(current.refreshToken)}"
        val request = HttpRequest.newBuilder()
            .uri(URI.create("${Config.SECURE_TOKEN_URL}?key=${Config.API_KEY}"))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()
        val response = send(request)
        val refreshed = Session(
            userId = response.str("user_id", current.userId),
            email = current.email,
            refreshToken = response.str("refresh_token", current.refreshToken)
        )
        applyToken(response.str("id_token"), response.str("expires_in").toLongOrNull() ?: 3600L)
        session = refreshed
        store.save(refreshed)
        return idToken ?: throw AuthException("Could not refresh the sign-in session.")
    }

    private fun applyToken(token: String, expiresInSec: Long) {
        if (token.isNotBlank()) {
            idToken = token
            idTokenExpiryMs = System.currentTimeMillis() + expiresInSec * 1000L
        }
    }

    private suspend fun postJson(url: String, body: JsonObject): JsonObject {
        val request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()
        return send(request)
    }

    private suspend fun send(request: HttpRequest): JsonObject = withContext(Dispatchers.IO) {
        val response = try {
            http.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw AuthException("Could not reach the sign-in server. Check your internet connection and try again.")
        }
        val parsed = runCatching { json.parseToJsonElement(response.body()).jsonObject }.getOrNull()
        if (response.statusCode() != 200 || parsed == null) {
            val code = parsed?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            throw AuthException(friendlyAuthError(code))
        }
        parsed
    }

    private fun JsonObject.str(name: String, default: String = ""): String =
        this[name]?.jsonPrimitive?.contentOrNull ?: default

    private fun urlEncode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8)

    private fun friendlyAuthError(code: String?): String = when {
        code == null -> "Sign-in failed. Please try again."
        code == "EMAIL_NOT_FOUND" || code == "INVALID_PASSWORD" ||
            code == "INVALID_LOGIN_CREDENTIALS" -> "Wrong email or password."
        code == "EMAIL_EXISTS" -> "An account with this email already exists. Try signing in instead."
        code == "INVALID_EMAIL" -> "That email address doesn't look right."
        code.startsWith("WEAK_PASSWORD") -> "That password is too weak — use at least 6 characters."
        code.startsWith("TOO_MANY_ATTEMPTS_TRY_LATER") -> "Too many attempts in a row. Please wait a little and try again."
        code == "USER_DISABLED" -> "This account has been disabled."
        code == "OPERATION_NOT_ALLOWED" -> "Email/password sign-in is not enabled for KaiRox right now."
        else -> "Sign-in failed ($code). Please try again."
    }
}

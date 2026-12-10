package io.github.dipu69_star.kairox.desktop.data

import io.github.dipu69_star.kairox.desktop.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant

class FirestoreException(message: String) : Exception(message)

/** Firestore REST "Value" builders for query filters. */
fun fsString(value: String): JsonObject = buildJsonObject { put("stringValue", value) }
fun fsBool(value: Boolean): JsonObject = buildJsonObject { put("booleanValue", value) }

/**
 * Read access to a document's `fields` object in Firestore REST format
 * ({"stringValue": ...}, {"integerValue": "123"}, ...). Missing or mistyped
 * fields fall back to the defaults — the same tolerance the Android app's
 * Firestore mapper has via its model defaults.
 */
class DocFields(private val fields: JsonObject?) {
    private fun value(name: String): JsonObject? = fields?.get(name)?.jsonObject

    fun str(name: String, default: String = ""): String =
        value(name)?.get("stringValue")?.jsonPrimitive?.contentOrNull ?: default

    fun long(name: String, default: Long = 0L): Long =
        value(name)?.get("integerValue")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
            ?: value(name)?.get("doubleValue")?.jsonPrimitive?.doubleOrNull?.toLong()
            ?: default

    fun dbl(name: String, default: Double = 0.0): Double =
        value(name)?.get("doubleValue")?.jsonPrimitive?.doubleOrNull
            ?: value(name)?.get("integerValue")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
            ?: default

    fun bool(name: String, default: Boolean = false): Boolean =
        value(name)?.get("booleanValue")?.jsonPrimitive?.booleanOrNull ?: default

    fun strList(name: String): List<String> {
        val values = value(name)?.get("arrayValue")?.jsonObject?.get("values")?.jsonArray
            ?: return emptyList()
        return values.mapNotNull { it.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull }
    }

    fun timestampMs(name: String): Long {
        val raw = value(name)?.get("timestampValue")?.jsonPrimitive?.contentOrNull ?: return 0L
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrDefault(0L)
    }
}

/** Document id = last path segment of the REST `name`. */
fun JsonObject.docId(): String =
    this["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/') ?: ""

fun JsonObject.docFields(): DocFields = DocFields(this["fields"]?.jsonObject)

/**
 * Minimal Firestore REST client (guest-first).
 *
 * Queries mirror the Android app's CatalogRepository exactly — same
 * collections, same `published == true` constraint — because the live
 * Firestore rules (v14) allow guests to read the published catalog, and a
 * query is only permitted when the rules can prove every returned document
 * is readable. When a user is signed in, the ID token is attached as a
 * Bearer token; catalog reads work either way.
 */
class FirestoreClient(private val tokenProvider: () -> String?) {

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Runs a structured query with EQUAL field filters (ANDed) and returns
     * the matched documents as raw JSON objects. Throws [FirestoreException]
     * with a plain-words message on any failure.
     */
    suspend fun runQuery(
        collectionId: String,
        filters: List<Pair<String, JsonObject>>,
        limit: Int
    ): List<JsonObject> = withContext(Dispatchers.IO) {
        val fieldFilters: List<JsonObject> = filters.map { (path, value) ->
            buildJsonObject {
                put("fieldFilter", buildJsonObject {
                    put("field", buildJsonObject { put("fieldPath", path) })
                    put("op", "EQUAL")
                    put("value", value)
                })
            }
        }
        val body = buildJsonObject {
            put("structuredQuery", buildJsonObject {
                put("from", buildJsonArray {
                    add(buildJsonObject { put("collectionId", collectionId) })
                })
                when {
                    fieldFilters.size == 1 -> put("where", fieldFilters.single())
                    fieldFilters.size > 1 -> put("where", buildJsonObject {
                        put("compositeFilter", buildJsonObject {
                            put("op", "AND")
                            put("filters", buildJsonArray { fieldFilters.forEach { add(it) } })
                        })
                    })
                }
                put("limit", limit)
            })
        }

        val request = HttpRequest.newBuilder()
            .uri(URI.create("${Config.FIRESTORE_BASE}:runQuery?key=${Config.API_KEY}"))
            .timeout(Duration.ofSeconds(45))
            .header("Content-Type", "application/json")
            .apply {
                tokenProvider()?.let { header("Authorization", "Bearer $it") }
            }
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()

        val response = try {
            http.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw FirestoreException("Could not reach the KaiRox catalog. Check your internet connection and try again.")
        }
        if (response.statusCode() != 200) {
            throw FirestoreException("The catalog server answered with an error (HTTP ${response.statusCode()}). Please try again.")
        }
        val results: JsonArray = try {
            json.parseToJsonElement(response.body()).jsonArray
        } catch (e: Exception) {
            throw FirestoreException("The catalog sent back data KaiRox could not read.")
        }
        val documents = mutableListOf<JsonObject>()
        for (element in results) {
            val obj = element.jsonObject
            obj["error"]?.let {
                val message = it.jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: "unknown error"
                throw FirestoreException("The catalog query was refused: $message")
            }
            obj["document"]?.jsonObject?.let { documents.add(it) }
        }
        documents
    }
}

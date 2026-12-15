package dev.savar.regista

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Sync with your own Google Drive: one small file, `regista.json`, in the app's hidden folder (scope drive.appdata:
 * only apps of the same Google Cloud project can see it, and it counts against your own Drive storage). The website
 * (apps.savar.is-a.dev/regista-web, `web/js/drive.js`) reads and writes the same file.
 *
 * The file holds your choices only (follows, big teams, mutes, settings), never fixtures: [Store.snapshot]. Each
 * section carries the time it last changed; a sync downloads the file, keeps the newer side of each section
 * ([Store.merge]) and uploads if this phone had anything newer.
 *
 * Needs an Android OAuth client for dev.savar.regista with the release key's SHA-1 in the same Cloud project as the
 * website's client (Rivedi's); without it Google answers DEVELOPER_ERROR and [error] says so.
 */
object Drive {
    private const val APPDATA = "https://www.googleapis.com/auth/drive.appdata"
    private const val EMAIL = "email"
    private const val API = "https://www.googleapis.com/drive/v3"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    const val FILE = "regista.json"

    var on by mutableStateOf(false); private set
    var email by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var lastSync by mutableLongStateOf(0L); private set
    /** Size of regista.json at the last sync. */
    var size by mutableLongStateOf(0L); private set
    /** Google wants the user to approve again (in Testing, approvals end after 7 days): Settings shows Reconnect. */
    var needsConsent by mutableStateOf(false); private set

    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val lock = Mutex()
    private var soonJob: Job? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("drive", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (app != null) return
        app = ctx.applicationContext
        val p = prefs(ctx)
        on = p.getBoolean("on", false)
        email = p.getString("email", "") ?: ""
        lastSync = p.getLong("lastSync", 0)
        size = p.getLong("size", 0)
    }

    // ---------- access ----------

    private fun request(): AuthorizationRequest =
        AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(APPDATA), Scope(EMAIL))).build()

    sealed interface Step {
        data class Consent(val intent: PendingIntent) : Step
        data object Done : Step
        data class Failed(val message: String) : Step
    }

    /** First step of signing in, from Settings: Google's account picker and consent when needed. */
    suspend fun connect(ctx: Context): Step = try {
        val r = Identity.getAuthorizationClient(ctx).authorize(request()).await()
        if (r.hasResolution()) Step.Consent(r.pendingIntent!!) else finish(ctx, r)
    } catch (e: Exception) {
        Step.Failed(describe(e))
    }

    /** After the consent screen. */
    suspend fun connected(ctx: Context, data: Intent?): Step = try {
        finish(ctx, Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(data))
    } catch (e: Exception) {
        Step.Failed(describe(e))
    }

    private suspend fun finish(ctx: Context, r: AuthorizationResult): Step {
        val token = r.accessToken ?: return Step.Failed("Google didn't grant access")
        val mail = withContext(Dispatchers.IO) {
            runCatching { JSONObject(Http.get("https://www.googleapis.com/oauth2/v3/userinfo", auth(token))).optString("email") }.getOrDefault("")
        }
        if (email.isNotBlank() && mail.isNotBlank() && mail != email) prefs(ctx).edit().remove("fileId").apply()
        on = true
        email = mail
        error = null
        needsConsent = false
        prefs(ctx).edit().putBoolean("on", true).putString("email", mail).apply()
        syncSoon(ctx)
        return Step.Done
    }

    /** Stops syncing. Your choices stay on this phone, and in Drive for your other devices. */
    fun disconnect(ctx: Context) {
        on = false
        error = null
        needsConsent = false
        prefs(ctx).edit().putBoolean("on", false).remove("fileId").apply()
    }

    private suspend fun token(ctx: Context): String? = try {
        val r = Identity.getAuthorizationClient(ctx).authorize(request()).await()
        if (r.hasResolution()) {
            needsConsent = true
            null
        } else {
            r.accessToken
        }
    } catch (e: Exception) {
        error = describe(e)
        null
    }

    private fun describe(e: Throwable): String = when {
        e is ApiException && e.statusCode == 10 -> "Regista isn't registered in the Google Cloud project yet (Android client)"
        e is ApiException && e.statusCode == 16 -> "Cancelled"
        e is ApiException && e.statusCode == 7 -> "No connection"
        e is DriveException && e.code == 403 && "accessNotConfigured" in e.body -> "The Drive API isn't on in the Cloud project"
        e is DriveException -> "Drive answered ${e.code}"
        e is java.io.IOException -> "No connection"
        else -> e.message ?: "Sync failed"
    }

    private fun auth(token: String) = mapOf("Authorization" to "Bearer $token")

    // ---------- sync ----------

    /** A few seconds after an edit (edits come in bursts). */
    fun soon(ctx: Context) {
        load(ctx)
        if (!on) return
        soonJob?.cancel()
        soonJob = main.launch { delay(3_000); syncSoon(ctx) }
    }

    /** On opening the app, if the last sync is more than two minutes old. */
    fun syncIfStale(ctx: Context) {
        load(ctx)
        if (on && System.currentTimeMillis() - lastSync > 2 * 60_000L) syncSoon(ctx)
    }

    /** Sync in the background; runs one at a time. */
    fun syncSoon(ctx: Context? = app) {
        val c = ctx?.applicationContext ?: return
        if (!on) return
        scope.launch { run(c) }
    }

    /** Pull, merge, push. For [SyncJob] too. Never throws. */
    suspend fun run(ctx: Context) {
        load(ctx)
        if (!on || lock.isLocked) return
        lock.withLock {
            withContext(Dispatchers.Main) { busy = true }
            val r = runCatching { syncNow(ctx) }
            withContext(Dispatchers.Main) {
                busy = false
                error = r.exceptionOrNull()?.let(::describe)
            }
        }
    }

    private suspend fun syncNow(ctx: Context) {
        val token = withContext(Dispatchers.Main) { token(ctx) } ?: return
        val p = prefs(ctx)
        val q = URLEncoder.encode("name = '$FILE' and trashed = false", "UTF-8")
        val files = JSONObject(send("GET", "$API/files?spaces=appDataFolder&q=$q&fields=files(id,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=10", token))
            .optJSONArray("files").mapObjects { it.optString("id").ifBlank { null } }
        val id = files.firstOrNull()
        var remote: JSONObject? = null
        if (id != null) {
            remote = runCatching { JSONObject(send("GET", "$API/files/$id?alt=media", token)) }.getOrNull()
            remote?.let { r -> withContext(Dispatchers.Main) { Store.merge(ctx, r) } }
        }
        val local = withContext(Dispatchers.Main) { Store.snapshot() }
        val body = local.toString()
        if (newer(local, remote)) {
            if (id != null) {
                send("POST", "$UPLOAD/files/$id?uploadType=media", token, body, "application/json", override = "PATCH")
            } else {
                val boundary = "regista" + System.nanoTime()
                val meta = JSONObject().put("name", FILE).put("parents", org.json.JSONArray().put("appDataFolder")).put("mimeType", "application/json")
                val multipart = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/json\r\n\r\n$body\r\n--$boundary--"
                send("POST", "$UPLOAD/files?uploadType=multipart&fields=id", token, multipart, "multipart/related; boundary=$boundary")
            }
        }
        // Two devices may each have created one before they saw the other's: the newest has everything now.
        files.drop(1).forEach { runCatching { send("DELETE", "$API/files/$it", token) } }
        val now = System.currentTimeMillis()
        val bytes = body.toByteArray().size.toLong()
        withContext(Dispatchers.Main) {
            lastSync = now
            size = bytes
            needsConsent = false
        }
        p.edit().putLong("lastSync", now).putLong("size", bytes).apply()
    }

    private fun newer(local: JSONObject, remote: JSONObject?): Boolean {
        if (remote == null) return true
        return Store.SECTIONS.any { k -> (local.optJSONObject(k)?.optLong("at") ?: 0) > (remote.optJSONObject(k)?.optLong("at") ?: 0) }
    }

    class DriveException(val code: Int, val body: String) : java.io.IOException("HTTP $code")

    /** HttpURLConnection has no PATCH: Google takes POST with a method override. */
    private fun send(method: String, url: String, token: String, body: String? = null, type: String? = null, override: String? = null): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = method
            setRequestProperty("Authorization", "Bearer $token")
            if (override != null) setRequestProperty("X-HTTP-Method-Override", override)
        }
        try {
            if (body != null) {
                val bytes = body.toByteArray()
                c.doOutput = true
                c.setRequestProperty("Content-Type", type ?: "application/json")
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            val ok = c.responseCode in 200..299
            val text = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!ok) throw DriveException(c.responseCode, text)
            return text
        } finally {
            c.disconnect()
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }

    /** Screenshot tests. */
    internal fun seed(on: Boolean, email: String = "", lastSync: Long = 0) {
        this.on = on
        this.email = email
        this.lastSync = lastSync
        error = null
    }
}

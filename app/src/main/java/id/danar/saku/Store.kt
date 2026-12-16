package id.danar.saku

import android.content.Context
import androidx.work.*
import org.json.*
import java.net.*
import java.io.IOException


private const val key = "sb_publishable_sngkXz2fOkBhA7m_L1twzw_8KmrPiSF"

private fun Store.request(path: String, body: String? = null, token: String? = null): String {
    val c = URL(base + path).openConnection() as HttpURLConnection
    val start = android.os.SystemClock.elapsedRealtime()
    val label = (if(body==null) "GET " else "POST ") + endpoint(path)
    var status = "…"
    var detail = ""
    HttpTrace.show(context,"$status · $label")
    try {
        c.connectTimeout = 12000
        c.readTimeout = 18000
        c.instanceFollowRedirects = false
        c.setRequestProperty("apikey",key)
        c.setRequestProperty("Content-Type","application/json")
        if (token != null) c.setRequestProperty("Authorization","Bearer $token")
        if (body != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Prefer","resolution=merge-duplicates,return=minimal")
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val http = c.responseCode
        status = http.toString()
        if (http !in 200..299) {
            val error = runCatching { c.errorStream?.bufferedReader()?.use { JSONObject(it.readText()) } }.getOrNull()
            val code = safeCode(error?.optString("error_code")?.ifBlank { error.optString("code") }.orEmpty())
            val retry = c.getHeaderField("Retry-After")?.toLongOrNull()?.takeIf { it>=0 }
            detail = listOfNotNull(code.ifBlank { null },retry?.let { "Retry-After: ${it}s" }).joinToString(" · ")
            throw ApiFailure(http,code,retry)
        }
        return c.inputStream.bufferedReader().use { it.readText() }
    } catch(e: IOException) {
        if(e !is ApiFailure) status = e.javaClass.simpleName
        throw e
    } finally {
        c.disconnect()
        val ms = android.os.SystemClock.elapsedRealtime()-start
        HttpTrace.show(context,listOf(status,label,"${ms} ms",detail).filter { it.isNotBlank() }.joinToString(" · "))
    }
}

class Store(val context: Context) {
    val session = context.getSharedPreferences("session",0)
    val uid get() = session.getString("uid","").orEmpty()
    fun data(user: String) = context.getSharedPreferences("ledger-$user",0)
    private val otp = context.getSharedPreferences("confirmation",0)
    val resendAt get() = otp.getLong("until",0)
    val pendingEmail get() = otp.getString("pending","").orEmpty()

    fun rememberPending(email:String) {
        otp.edit().putString("pending",email.trim()).apply()
    }

    fun cooldown(seconds:Long?) {
        val end = System.currentTimeMillis() + (seconds ?: 60L).coerceIn(60L,86400L)*1000
        otp.edit().putLong("until",maxOf(end,resendAt)).apply()
    }

    fun resend(email:String) = synchronized(network) {
        if(remainingSeconds(resendAt,System.currentTimeMillis())>0) return@synchronized false
        request("/auth/v1/resend", JSONObject().put("email",email.trim()).put("type","signup").toString())
        rememberPending(email)
        cooldown(null)
        true
    }

    fun verify(email:String, code:String) = synchronized(network) {
        val body = if(validOtp(code)) {
            JSONObject().put("email",email.trim()).put("token",code).put("type","email")
        } else {
            JSONObject().put("token_hash",requireNotNull(signupHash(code))).put("type","email")
        }
        val sessionData = JSONObject(request("/auth/v1/verify",body.toString()))
        check(sessionData.optString("access_token").isNotEmpty())
        require(sessionData.getJSONObject("user").getString("email").equals(email.trim(),ignoreCase=true))
        saveSession(sessionData)
    }


    fun login(email: String, password: String, register: Boolean): Boolean = synchronized(network) {
        val path = if(register) "signup" else "token?grant_type=password"
        val response = JSONObject(request("/auth/v1/$path",JSONObject()
            .put("email",email.trim()).put("password",password).toString()))
        if (!response.has("access_token")) {
            rememberPending(email)
            cooldown(null)
            return@synchronized false
        }
        saveSession(response)
        true
    }

    private fun saveSession(response: JSONObject) {
        check(session.edit().putString("uid",response.getJSONObject("user").getString("id"))
            .putString("email",response.getJSONObject("user").optString("email"))
            .putString("access",Vault.seal(response.getString("access_token")))
            .putString("refresh",Vault.seal(response.getString("refresh_token")))
            .putLong("expiry",System.currentTimeMillis()+response.getLong("expires_in")*1000).commit())
        otp.edit().clear().apply()
    }

    fun entries(user: String) = data(user).all.filterKeys { it.startsWith("row:") }
        .values.map { JSONObject(it.toString()) }.filterNot { it.getBoolean("removed") }

    fun save(user: String, row: JSONObject) {
        val id = row.getString("id")
        if(user == DEVICE) {
            val edit = data(DEVICE).edit()
            if(row.optBoolean("removed")) edit.remove("row:$id")
            else edit.putString("row:$id",row.toString())
            edit.apply()
            return
        }
        synchronized(local) {
            data(user).edit().putString("row:$id",row.put("owner",user).toString())
                .putBoolean("pending:$id",true).apply()
        }
        if(canSync(user,uid)) enqueue()
    }

    fun enqueue() {
        if(!canSync(uid,uid)) return
        val job = OneTimeWorkRequest.Builder(Sync::class.java)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(context).enqueueUniqueWork("saku",ExistingWorkPolicy.APPEND_OR_REPLACE,job)
    }

    fun sync() = synchronized(network) {
        val user = uid
        if (!canSync(user,uid)) return@synchronized
        val db = data(user)
        if (session.getLong("expiry",0) < System.currentTimeMillis()+60000) {
            val result = JSONObject(request("/auth/v1/token?grant_type=refresh_token",
                JSONObject().put("refresh_token",Vault.open(session.getString("refresh","").orEmpty())).toString()))
            if(uid != user) return@synchronized
            saveSession(result)
        }
        val token = Vault.open(session.getString("access","").orEmpty())
        val path = "/rest/v1/saku_entries"
        val snapshot = db.all
        val dirty = snapshot.keys.filter { it.startsWith("pending:") }.map { it.substringAfter(':') }
        for (batch in dirty.chunked(100)) {
            val rows = JSONArray()
            batch.forEach { rows.put(JSONObject(snapshot["row:$it"].toString())) }
            request("$path?on_conflict=owner,id",rows.toString(),token)
            synchronized(local) {
                val edit = db.edit()
                batch.forEach { if(db.getString("row:$it",null)==snapshot["row:$it"]) edit.remove("pending:$it") }
                edit.commit()
            }
        }
        var offset = 0
        do {
            val rows = JSONArray(request("$path?owner=eq.$user&order=id.asc&limit=500&offset=$offset",token=token))
            synchronized(local) {
                val edit = db.edit()
                for(i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val id = row.getString("id")
                    if(!db.contains("pending:$id")) edit.putString("row:$id",row.toString())
                }
                edit.commit()
            }
            offset += rows.length()
        } while(rows.length()==500)
        db.edit().putLong("last",System.currentTimeMillis()).remove("failed").apply()
    }

    fun logout() = synchronized(network) { session.edit().clear().commit() }
    companion object { private val network = Any(); private val local = Any() }
}

class Sync(context: Context, params: WorkerParameters): Worker(context,params) {
    override fun doWork(): Result {
        val store = Store(applicationContext)
        val user = store.uid
        return try { store.sync(); Result.success() }
        catch (_: Exception) {
            store.data(user).edit().putBoolean("failed",true).apply()
            if(runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }
}

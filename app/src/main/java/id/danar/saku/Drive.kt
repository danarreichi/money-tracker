package id.danar.saku

import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

// Available for builds registered with Android OAuth. Never persist bearer tokens.
class Drive(private val app:Context) {
    companion object {
    val request get() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata"))).build()

    fun silent(context:Context):String {
        val result=Tasks.await(Identity.getAuthorizationClient(context).authorize(request),30,TimeUnit.SECONDS)
        return requireNotNull(result.accessToken)
    }

    }

    private fun call(token:String,path:String,method:String="GET",data:ByteArray?=null,
                     type:String="application/octet-stream"):ByteArray {
        val c=URL("https://www.googleapis.com/$path").openConnection() as HttpURLConnection
        val started=android.os.SystemClock.elapsedRealtime()
        var status="Gagal"
        try {
            c.requestMethod=method
            c.instanceFollowRedirects=false
            c.connectTimeout=15000
            c.readTimeout=45000
            c.setRequestProperty("Authorization","Bearer $token")
            if(data!=null) {
                c.doOutput=true
                c.setRequestProperty("Content-Type",type)
                c.setFixedLengthStreamingMode(data.size)
                c.outputStream.use { it.write(data) }
            }
            status=c.responseCode.toString()
            check(c.responseCode in 200..299)
            return c.inputStream.use(Archive::read)
        } finally {
            c.disconnect()
            HttpTrace.show(app,"$status · $method Drive · ${android.os.SystemClock.elapsedRealtime()-started} ms")
        }
    }

    fun create(token:String,bytes:ByteArray):String {
        val boundary="saku-"+UUID.randomUUID()
        val meta="""{"name":"Saku.saku","parents":["appDataFolder"]}"""
        val head="--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n"
        val data=head.toByteArray()+bytes+"\r\n--$boundary--\r\n".toByteArray()
        return JSONObject(String(call(token,"upload/drive/v3/files?uploadType=multipart","POST",
            data,"multipart/related; boundary=$boundary"))).getString("id")
    }

    fun update(token:String,id:String,bytes:ByteArray) {
        require(id.matches(Regex("[a-zA-Z0-9_-]+")))
        call(token,"upload/drive/v3/files/$id?uploadType=media","PATCH",bytes)
    }

    fun latest(token:String):ByteArray {
        val q=URLEncoder.encode("name = 'Saku.saku' and trashed = false","UTF-8")
        val list=JSONObject(String(call(token,"drive/v3/files?spaces=appDataFolder&q=$q&orderBy=modifiedTime%20desc&pageSize=1")))
        val id=list.getJSONArray("files").getJSONObject(0).getString("id")
        require(id.matches(Regex("[a-zA-Z0-9_-]+")))
        return call(token,"drive/v3/files/$id?alt=media")
    }
}

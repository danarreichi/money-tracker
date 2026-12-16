package id.danar.saku

import org.json.*
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*

object Archive {
    private val header="SAKU01".toByteArray()
    const val MAX=16*1024*1024
    private fun cipher(mode:Int,pass:String,salt:ByteArray,iv:ByteArray):Cipher {
        val spec=PBEKeySpec(pass.toCharArray(),salt,600000,256)
        val key=try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally {spec.clearPassword()}
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv))
            updateAAD(header)
            key.fill(0)
        }
    }
    fun json(rows:List<Entry>):ByteArray {
        val data=JSONArray()
        rows.forEach {data.put(it.json())}
        return JSONObject().put("schema",1).put("created",System.currentTimeMillis())
            .put("entries",data).toString().toByteArray()
    }
    fun seal(rows:List<Entry>,pass:String):ByteArray {
        require(pass.length>=10 && rows.isNotEmpty())
        val random=SecureRandom()
        val salt=ByteArray(16).also(random::nextBytes)
        val iv=ByteArray(12).also(random::nextBytes)
        val data=json(rows)
        require(data.size<=MAX-50)
        return header+salt+iv+cipher(Cipher.ENCRYPT_MODE,pass,salt,iv).doFinal(data)
    }
    fun read(input:InputStream):ByteArray {
        val out=ByteArrayOutputStream()
        val block=ByteArray(8192)
        while(true) {
            val n=input.read(block)
            if(n<0) break
            require(out.size()+n<=MAX)
            out.write(block,0,n)
        }
        return out.toByteArray()
    }
    fun open(bytes:ByteArray,pass:String,book:String):List<Entry> {
        require(bytes.size in 51..MAX && bytes.copyOfRange(0,6).contentEquals(header))
        val data=cipher(Cipher.DECRYPT_MODE,pass,bytes.copyOfRange(6,22),bytes.copyOfRange(22,34))
            .doFinal(bytes,34,bytes.size-34)
        val root=JSONObject(String(data,Charsets.UTF_8))
        require(root.getInt("schema")==1)
        val arr=root.getJSONArray("entries")
        val rows=List(arr.length()) {Entry.parse(book,arr.getJSONObject(it))}
        require(rows.isNotEmpty() && rows.distinctBy {it.id}.size==rows.size)
        return rows
    }
    fun csv(rows:List<Entry>):ByteArray {
        fun cell(s:String):String {
            val safe=if(s.trimStart().firstOrNull() in listOf('=','+','-','@')) "'$s" else s
            return "\""+safe.replace("\"","\"\"")+"\""
        }
        return buildString {
            append("\uFEFFTanggal,Gaji,Nominal,Tagihan,Kategori,Catatan\r\n")
            rows.forEach {append("${it.day},${it.salary},${it.amount},${it.fixed},${cell(it.category)},${cell(it.note)}\r\n")}
        }.toByteArray()
    }
}

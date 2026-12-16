package id.danar.saku

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.*
import java.util.concurrent.TimeUnit

class Backup(private val app:Context,val book:String) {
    val settings=app.getSharedPreferences("backup-$book",0)
    private val job="saku-backup-$book"
    private val resolver=app.contentResolver
    private val flags=Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val target get()=settings.getString("target",null)
    val account get()=settings.getString("account",null)
    val configured get()=target!=null
    val automatic get()=settings.getBoolean("auto",false)
    val last get()=settings.getLong("last",0)
    val failed get()=settings.getBoolean("failed",false)
    val destination get()=when {
        !configured -> "Belum terhubung"
        target!!.startsWith("drive:") -> "Google Drive · ${account ?: "Hubungkan ulang"}"
        Uri.parse(target).authority?.contains("google.android.apps.docs")==true -> "Google Drive"
        else -> "Dokumen Android"
    }

    private val fallback=android.util.AtomicFile(java.io.File(app.noBackupFilesDir,"previous-$book.saku"))
    val hasFallback get()=fallback.baseFile.exists()
    fun readFallback():ByteArray = synchronized(lock) { fallback.openRead().use(Archive::read) }
    private fun protect(previous:ByteArray) {
        val out=fallback.startWrite()
        try {
            out.write(previous)
            fallback.finishWrite(out)
        } catch(e:Exception) {
            fallback.failWrite(out)
            throw e
        }
    }

    private fun snapshot()=Ledger.open(app).dao().snapshot(book)
    fun read(uri:Uri)=requireNotNull(resolver.openInputStream(uri)).use(Archive::read)
    private fun write(uri:Uri,bytes:ByteArray) {
        require(uri.scheme=="content")
        requireNotNull(resolver.openOutputStream(uri,"wt")).use { it.write(bytes) }
    }

    fun export(uri:Uri,csv:Boolean) {
        val rows=snapshot()
        write(uri,if(csv) Archive.csv(rows) else Archive.json(rows))
    }

    fun setup(uri:Uri?,pass:String,token:String?=null,email:String?=null):Boolean = synchronized(lock) {
        val bytes=Archive.seal(snapshot(),pass)
        val wrapped=Vault.seal(pass)
        val location=if(uri!=null) {
            write(uri,bytes)
            val persisted=runCatching {
                resolver.takePersistableUriPermission(uri,flags)
                resolver.persistedUriPermissions.any { it.uri==uri && it.isReadPermission && it.isWritePermission }
            }.getOrDefault(false)
            if(!persisted) return@synchronized false
            uri.toString()
        } else {
            require(!email.isNullOrBlank())
            "drive:"+Drive(app).create(requireNotNull(token),bytes,book)
        }
        val old=target
        check(settings.edit().putString("account",if(uri==null) email else null).putString("target",location).putString("key",wrapped)
            .putLong("last",System.currentTimeMillis()).putBoolean("failed",false)
            .putBoolean("auto",false).commit())
        if(old!=location) release(old)
        schedule(true)
        true
    }

    fun runNow(scheduled:Boolean=false) = synchronized(lock) {
        if(scheduled && !automatic) return@synchronized
        val location=target ?: return@synchronized
        try {
            val rows=snapshot()
            check(rows.isNotEmpty())
            val pass=Vault.open(requireNotNull(settings.getString("key",null)))
            val bytes=Archive.seal(rows,pass)
            if(location.startsWith("drive:")) {
                val drive=Drive(app)
                val token=Drive.silent(app,requireNotNull(account))
                val id=location.removePrefix("drive:")
                val previous=drive.download(token,id)
                Archive.open(previous,pass,book)
                protect(previous)
                drive.update(token,id,bytes)
            } else {
                val uri=Uri.parse(location)
                // Never overwrite a different or unreadable document.
                val previous=read(uri)
                Archive.open(previous,pass,book)
                protect(previous)
                write(uri,bytes)
            }
            settings.edit().putLong("last",System.currentTimeMillis()).putBoolean("failed",false).commit()
        } catch(e:Exception) {
            settings.edit().putBoolean("failed",true).commit()
            throw e
        }
    }

    fun schedule(enable:Boolean) {
        val manager=WorkManager.getInstance(app)
        if(enable && configured) {
            val task=PeriodicWorkRequest.Builder(BackupWorker::class.java,1,TimeUnit.DAYS)
                .setInitialDelay(1,TimeUnit.DAYS)
                .setInputData(workDataOf("book" to book))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            manager.enqueueUniquePeriodicWork(job,ExistingPeriodicWorkPolicy.UPDATE,task)
        } else manager.cancelUniqueWork(job)
        settings.edit().putBoolean("auto",enable && configured).apply()
    }
    private fun release(location:String?) {
        if(location?.startsWith("content:")==true) runCatching {
            resolver.releasePersistableUriPermission(Uri.parse(location),flags)
        }
    }
    fun disconnect() = synchronized(lock) {
        schedule(false)
        release(target)
        settings.edit().clear().commit()
    }
    companion object { private val lock=Any() }
}

class BackupWorker(context:Context,params:WorkerParameters):Worker(context,params) {
    override fun doWork():Result {
        val book=inputData.getString("book") ?: return Result.failure()
        return try {
            Backup(applicationContext,book).runNow(true)
            Result.success()
        } catch(_:Exception) { if(runAttemptCount<3) Result.retry() else Result.failure() }
    }
}

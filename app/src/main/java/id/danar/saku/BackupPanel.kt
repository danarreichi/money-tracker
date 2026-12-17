package id.danar.saku

import android.net.Uri
import android.accounts.AccountManager
import com.google.android.gms.common.AccountPicker
import com.google.android.gms.common.api.ApiException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date

private enum class Mode { CREATE, OPEN, PREVIOUS, DRIVE_CREATE, DRIVE_OPEN, JSON, CSV, DISCONNECT }

@Composable private fun Group(title:String,content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(23.dp))
        .padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Text(title,fontWeight=FontWeight.Bold,fontSize=19.sp)
        content()
    }
}

@Composable fun BackupPanel(db:Ledger,book:String,old:Boolean,switch:()->Unit,close:()->Unit) {
    val context=LocalContext.current
    val app=context.applicationContext
    LaunchedEffect(Unit) {
        if(BuildConfig.DRIVE_OAUTH && context is android.app.Activity) HttpTrace.setup(context)
    }
    val backup=remember(book){Backup(app,book)}
    val scope=rememberCoroutineScope()
    var mode by remember {mutableStateOf<Mode?>(null)}
    var pass by remember {mutableStateOf("")}
    var confirm by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    var status by remember {mutableStateOf("")}
    var preview by remember {mutableStateOf<List<Entry>?>(null)}
    var email by remember { mutableStateOf("") }
    var driveRestore by remember {mutableStateOf(false)}
    var choices by remember {mutableStateOf<List<Drive.Remote>>(emptyList())}
    var access by remember {mutableStateOf<String?>(null)}
    val stamp=SimpleDateFormat("yyyyMMdd-HHmmss",indonesia).format(Date())
    val rows by remember(book){db.dao().observe(book)}.collectAsState(initial=emptyList())
    fun reset() { mode=null;pass="";confirm="" }
    fun task(error:String,work:()->String) {
        if(busy) return
        busy=true
        status=""
        scope.launch {
            try { status=withContext(Dispatchers.IO) {work()} }
            catch(e:CancellationException) {throw e}
            catch(_:Exception) {status=error}
            finally {busy=false}
        }
    }
    fun save(uri:Uri?,token:String?=null) {
        val phrase=pass
        reset()
        if(uri==null && token==null) return
        if(phrase.length<10) {status="Masukkan ulang kata sandi untuk melanjutkan.";return}
        task("Backup gagal. Pastikan ada catatan dan lokasi bisa ditulis. Batas file 16 MiB.") {
            if(backup.setup(uri,phrase,token,email)) "Backup terenkripsi dibuat. Jadwal harian aktif."
            else "File dibuat sekali. Penyedia ini tidak memberikan izin untuk pembaruan otomatis."
        }
    }
    fun restore(uri:Uri?,token:String?=null,previous:Boolean=false,id:String?=null) {
        val phrase=pass
        reset()
        if(!previous && uri==null && token==null) return
        busy=true
        status=""
        scope.launch {
            try {
                preview=withContext(Dispatchers.IO) {
                    val bytes=if(previous) backup.readFallback() else if(uri!=null) backup.read(uri) else Drive(app).download(requireNotNull(token),requireNotNull(id))
                    Archive.open(bytes,phrase,book)
                }
            } catch(_:Exception) {status="Tidak dapat membuka backup. Periksa kata sandi, file .saku, dan koneksi."}
            finally {busy=false}
        }
    }
    val create=rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) {save(it)}
    val open=rememberLauncherForActivityResult(OpenDocument()) {restore(it)}
    val json=rememberLauncherForActivityResult(CreateDocument("application/json")) {uri->
        if(uri!=null) task("Ekspor gagal.") {backup.export(uri,false);"JSON berhasil diekspor."}
    }
    val csv=rememberLauncherForActivityResult(CreateDocument("text/csv")) {uri->
        if(uri!=null) task("Ekspor gagal.") {backup.export(uri,true);"CSV berhasil diekspor."}
    }
    fun denied(code:Int?=null) {
        busy=false
        reset()
        status=when(code) {
            10 -> "Konfigurasi OAuth tidak cocok. Periksa paket Android dan SHA-1 di Google Cloud."
            7 -> "Tidak ada koneksi ke Google. Coba lagi saat online."
            null,16 -> "Akses Google Drive dibatalkan atau tidak tersedia."
            else -> "Akses Drive gagal (kode $code). Periksa akun penguji dan izin Google."
        }
    }
    fun authorized(token:String?) {
        busy=false
        if(token.isNullOrBlank() || email.isBlank() || pass.isBlank()) return denied()
        if(!driveRestore) return save(null,token)
        busy=true
        scope.launch {
            try {
                val files=withContext(Dispatchers.IO) {Drive(app).backups(token)}
                if(files.isEmpty()) {
                    reset()
                    status="Tidak ada backup privat di $email. Untuk file v0.11, pilih Pulihkan dari file .saku."
                } else {
                    access=token
                    choices=files
                }
            } catch(_:Exception) {reset();status="Gagal membaca Drive. Periksa koneksi dan izin Drive API."}
            finally {busy=false}
        }
    }
    val consent=rememberLauncherForActivityResult(StartIntentSenderForResult()) {result->
        if(result.resultCode!=android.app.Activity.RESULT_OK) denied()
        else try {
            authorized(Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data).accessToken)
        } catch(e:Exception) {denied((e as? ApiException)?.statusCode)}
    }
    fun authorize() {
        busy=true
        status=""
        Identity.getAuthorizationClient(context).authorize(Drive.request(email)).addOnSuccessListener { result->
            if(!scope.isActive) return@addOnSuccessListener
            val pending=result.pendingIntent
            if(pending!=null) consent.launch(IntentSenderRequest.Builder(pending).build())
            else authorized(result.accessToken)
        }.addOnFailureListener {denied((it as? ApiException)?.statusCode)}
         .addOnCanceledListener {denied()}
    }
    val picker=rememberLauncherForActivityResult(StartActivityForResult()) { result->
        busy=false
        email=result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME).orEmpty()
        if(result.resultCode!=android.app.Activity.RESULT_OK || email.isBlank()) denied()
        else mode=if(driveRestore) Mode.DRIVE_OPEN else Mode.DRIVE_CREATE
    }
    fun chooseAccount(restoreBackup:Boolean) {
        status=""
        busy=true
        driveRestore=restoreBackup
        try {
            val options=AccountPicker.AccountChooserOptions.Builder()
                .setAllowableAccountsTypes(listOf("com.google"))
                .setAlwaysShowAccountPicker(true).build()
            picker.launch(AccountPicker.newChooseAccountIntent(options))
        } catch(_:Exception) {
            denied()
            status="Pemilih akun tidak tersedia. Periksa Google Play Services atau gunakan file .saku."
        }
    }

    BackHandler { if(!busy) close() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical=10.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        PageHeader("Backup & pemulihan", onBack = close, backEnabled = !busy)
        Text((if(book==LEGACY) "Akun lama" else "HP ini")+"  ·  ${rows.size} catatan termasuk anggaran")
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(status.isNotEmpty()) Text(status,Modifier.background(lilac,RoundedCornerShape(15.dp)).padding(14.dp),color=chocolate)
        Group("Google Drive") {
            Text("Lokasi: ${backup.destination}",fontWeight=FontWeight.Bold)
            if(backup.configured) {
                Text("Terakhir ditulis: "+SimpleDateFormat("dd MMM yyyy, HH:mm",indonesia).format(Date(backup.last)))
                if(backup.failed) Text("Backup terakhir gagal. Coba lagi atau pilih file baru.",color=MaterialTheme.colorScheme.error)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Otomatis setiap hari",Modifier.weight(1f))
                    SakuSwitch(backup.automatic,{ backup.schedule(it);status=if(it) "Jadwal harian aktif." else "Jadwal dimatikan." },enabled=!busy)
                }
                SakuButton({task("Backup gagal. Cek izin dan koneksi atau buat file baru.") {
                    backup.runNow();"File backup diperbarui."
                }},Modifier.fillMaxWidth(),enabled=!busy && rows.isNotEmpty()) {Text("Backup sekarang")}
            }
            if(backup.hasFallback) {
                SakuTextButton({ mode=Mode.PREVIOUS },enabled=!busy) {Text("Pulihkan salinan sebelumnya di HP")}
            }
            if(BuildConfig.DRIVE_OAUTH) {
                Text("Backup terenkripsi disimpan di folder privat Saku pada akun yang kamu pilih.",fontSize=14.sp)
                if(rows.isNotEmpty()) SakuButton({chooseAccount(false)},Modifier.fillMaxWidth(),enabled=!busy,
                    colors=ButtonDefaults.buttonColors(containerColor=acid,contentColor=chocolate)) {
                    Text(if(backup.account==null) "Hubungkan Google Drive" else "Buat backup baru atau ganti akun")
                } else Text("Tambahkan anggaran atau pulihkan backup terlebih dahulu.",fontSize=14.sp)
                SakuOutlinedButton({chooseAccount(true)},Modifier.fillMaxWidth(),enabled=!busy){Text("Pulihkan dari Google Drive")}
            }
            if(backup.configured) SakuTextButton({mode=Mode.DISCONNECT},enabled=!busy){Text("Putuskan tujuan backup")}
        }
        Group("File .saku") {
            Text("Pilih lokasi sendiri lewat Android. File dari v0.11 dapat dipulihkan di sini.",fontSize=14.sp)
            SakuOutlinedButton({mode=Mode.CREATE},Modifier.fillMaxWidth(),enabled=!busy && rows.isNotEmpty()) {
                Text("Buat backup terenkripsi")
            }
            SakuOutlinedButton({mode=Mode.OPEN},Modifier.fillMaxWidth(),enabled=!busy){Text("Pulihkan dari file .saku")}
        }
        Group("Ekspor data") {
            Text("Untuk dibaca di aplikasi lain. File ekspor tidak dienkripsi dan tidak dapat dipulihkan sebagai backup.",fontSize=14.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                SakuOutlinedButton({mode=Mode.JSON},Modifier.weight(1f),enabled=!busy && rows.isNotEmpty()){Text("JSON")}
                SakuOutlinedButton({mode=Mode.CSV},Modifier.weight(1f),enabled=!busy && rows.isNotEmpty()){Text("CSV · Excel")}
            }
        }
        if(old) Group("Data versi sebelumnya") {
            Text("Catatan akun yang aktif sebelum migrasi dan catatan lokal disimpan terpisah. Masing-masing memiliki backup sendiri.")
            SakuOutlinedButton(switch,enabled=!busy) {Text(if(book==DEVICE)"Buka data akun lama" else "Kembali ke data lokal")}
        }
    }

    if(choices.isNotEmpty()) {
        fun cancelChoice() { choices=emptyList();access=null;reset() }
        AlertDialog(onDismissRequest={cancelChoice()},title={Text("Pilih backup")},
            text={Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(email)
                choices.forEach { file->
                    SakuTextButton({
                        choices=emptyList()
                        restore(null,access,id=file.id)
                        access=null
                    }) { Text(file.label) }
                }
            }},confirmButton={SakuTextButton({cancelChoice()}) {Text("Batal")}})
    }
    preview?.let { list->
        val ids=rows.map {it.id}.toSet()
        val added=list.count {it.id !in ids}
        AlertDialog(onDismissRequest={preview=null},title={Text("Pulihkan catatan?")},
            text={Text("Ditemukan ${list.size} catatan. $added akan ditambahkan. ${list.size-added} dengan ID yang sudah ada dilewati. Backup ini tidak mengganti tujuan jadwal harian.")},
            confirmButton={SakuTextButton({
                preview=null
                task("Pemulihan gagal. Data lama tetap tersedia.") {
                    val n=db.dao().merge(list).count { it!=-1L }
                    "$n catatan dipulihkan."
                }
            },enabled=added>0){Text("Pulihkan")}},dismissButton={SakuTextButton({preview=null}){Text("Tutup")}})
    }
    mode?.let { action->
        val creating=action==Mode.CREATE || action==Mode.DRIVE_CREATE
        val restoring=action==Mode.PREVIOUS || action==Mode.OPEN || action==Mode.DRIVE_OPEN
        AlertDialog(onDismissRequest={reset()},title={Text(when {
            creating->"Kata sandi backup"
            restoring->"Pulihkan backup"
            action==Mode.DISCONNECT->"Putuskan backup?"
            else->"Ekspor tanpa enkripsi?"
        })},text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if(action==Mode.DRIVE_CREATE || action==Mode.DRIVE_OPEN) Text(email,fontWeight=FontWeight.Bold)
                if(creating && backup.configured) Text("Backup baru akan menggantikan tujuan jadwal harian. File lama tetap ada.")
                if(creating || restoring) {
                    Text(if(creating) "Minimal 10 karakter. Simpan kata sandi untuk HP baru. Saku tidak bisa memulihkannya. Backup harian akan diaktifkan jika izin tersedia."
                        else "Gunakan kata sandi saat file dibuat.")
                    OutlinedTextField(pass,{pass=it},label={Text("Kata sandi")},singleLine=true,
                        visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                    if(creating) OutlinedTextField(confirm,{confirm=it},label={Text("Ulangi kata sandi")},singleLine=true,
                        visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                } else Text(if(action==Mode.DISCONNECT) "Jadwal dihentikan. File tujuan tidak dihapus. Salinan sebelumnya di HP tetap terenkripsi."
                    else "File berisi semua nominal, tanggal dan catatan di buku aktif. Simpan di lokasi pribadi.")
            }
        },confirmButton={SakuTextButton({
            mode=null
            when(action) {
                Mode.CREATE -> create.launch("Saku-$stamp.saku")
                Mode.PREVIOUS -> restore(null,previous=true)
                Mode.OPEN -> open.launch(arrayOf("*/*"))
                Mode.JSON -> json.launch("Saku-$stamp.json")
                Mode.CSV -> csv.launch("Saku-$stamp.csv")
                Mode.DISCONNECT -> task("Gagal memutus tujuan backup.") {backup.disconnect();"Tujuan backup dilepas."}
                else -> {driveRestore=restoring;authorize()}
            }
        },enabled=when {creating->pass.trim().length>=10 && pass==confirm;restoring->pass.isNotEmpty();else->true}){Text("Lanjutkan")}},
            dismissButton={SakuTextButton({reset()}){Text("Batal")}})
    }
}

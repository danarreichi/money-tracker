package id.danar.saku

import android.os.Bundle
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.*

val indonesia = Locale("id","ID")
fun rp(n: Long) = (if(n<0) "−" else "")+"Rp"+String.format(indonesia,"%,d",kotlin.math.abs(n))
val pine = Color(0xff103d36)
val lime = Color(0xffc5f582)

class MainActivity : ComponentActivity() {
    val store by lazy { Store(applicationContext) }
    override fun onResume() {
        super.onResume()
        if(store.uid.isNotBlank()) store.enqueue()
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        setContent {
            val colors = if(isSystemInDarkTheme()) darkColorScheme(primary=lime,onPrimary=pine)
                else lightColorScheme(primary=pine,background=Color(0xfff6f8f2),surface=Color(0xfff6f8f2))
            MaterialTheme(colorScheme=colors) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=20.dp)) {
                        var user by remember { mutableStateOf(ledgerFor(store.uid)) }
                        var showLogin by rememberSaveable { mutableStateOf(false) }
                        if(user!=DEVICE || showLogin) LaunchedEffect(Unit) { HttpTrace.setup(this@MainActivity) }
                        if(showLogin && user==DEVICE) {
                            Login(store, cancel={showLogin=false}) {
                                user=ledgerFor(store.uid)
                                showLogin=false
                            }
                        } else key(user) {
                            Home(store,user,signIn={showLogin=true},exit={user=DEVICE})
                        }
                    }
                }
            }
        }
    }
}

private enum class Action { Login, Signup, Verify, Resend }

@Composable fun Login(store:Store, cancel:()->Unit, done:()->Unit) {
    var email by rememberSaveable { mutableStateOf(store.pendingEmail) }
    var confirming by rememberSaveable { mutableStateOf(email.isNotEmpty()) }
    var password by remember { mutableStateOf("") }
    var useLink by remember { mutableStateOf(true) }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while(true) { now=System.currentTimeMillis(); delay(500) }
    }
    val wait=remainingSeconds(store.resendAt,now)
    fun enterConfirmation() {
        password=""
        confirming=true
        store.rememberPending(email)
    }
    fun back() {
        if(busy) return
        confirming=false
        store.rememberPending("")
        code=""
        status=""
    }
    androidx.activity.compose.BackHandler { if(!busy) { if(confirming) back() else cancel() } }
    fun submit(action:Action) {
        if(busy) return
        busy=true
        status="Menghubungkan…"
        val address=email.trim()
        val secret=password
        val token=code
        scope.launch {
            try {
                when(action) {
                    Action.Login, Action.Signup -> {
                        if(withContext(Dispatchers.IO) { store.login(address,secret,action==Action.Signup) }) done()
                        else {
                            enterConfirmation()
                            status="Cek inbox atau spam untuk konfirmasi."
                        }
                    }
                    Action.Verify -> {
                        withContext(Dispatchers.IO) { store.verify(address,token) }
                        code=""
                        done()
                    }
                    Action.Resend -> {
                        if(withContext(Dispatchers.IO) { store.resend(address) }) {
                            code=""
                            status="Cek email terbaru. Konfirmasi lama mungkin sudah tidak berlaku."
                        } else status="Tunggu sampai hitung mundur selesai."
                    }
                }
            } catch(e:ApiFailure) {
                if(e.status==429) store.cooldown(e.retry)
                if(e.code=="email_not_confirmed" || e.code=="over_email_send_rate_limit") enterConfirmation()
                status=e.message.orEmpty()
            } catch(e:IllegalArgumentException) {
                status="Periksa apakah email dan tautan konfirmasi cocok."
            } catch(e:CancellationException) {
                throw e
            } catch(e:Exception) {
                status="Gagal terhubung. Periksa koneksi lalu coba lagi."
            } finally {
                now=System.currentTimeMillis()
                busy=false
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=44.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Saku",fontSize=42.sp,fontWeight=FontWeight.Black)
        if(confirming) {
            Text("Konfirmasi email",style=MaterialTheme.typography.headlineSmall)
            Text(email.trim(),fontWeight=FontWeight.SemiBold)
            Text(if(useLink) "Tekan lama tombol Confirm email address di email terbaru, pilih Salin tautan, lalu tempel di sini. Jangan buka tautannya."
                else "Masukkan kode angka dari email terbaru.")
            OutlinedTextField(code,{value->
                val input=value.trim()
                if(input.length<=4096) code=input
            },Modifier.fillMaxWidth(),enabled=!busy,label={Text(if(useLink) "Tautan konfirmasi" else "Kode verifikasi")},singleLine=true,
                visualTransformation=if(useLink) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions=KeyboardOptions(keyboardType=if(useLink) KeyboardType.Password else KeyboardType.NumberPassword))
            val correct=if(useLink) signupHash(code)!=null else validOtp(code)
            if(code.isNotEmpty() && !correct && useLink) Text("Gunakan tautan asli dari email Saku, bukan alamat localhost.")
            TextButton({useLink=!useLink;code="";status=""},enabled=!busy){
                Text(if(useLink) "Gunakan kode OTP" else "Gunakan tautan email")
            }
            Button({submit(Action.Verify)},Modifier.fillMaxWidth(),enabled=!busy && correct){Text("Verifikasi dan masuk")}
            OutlinedButton({submit(Action.Resend)},Modifier.fillMaxWidth(),enabled=!busy && wait==0L){
                Text(if(wait>0) "Kirim ulang dalam $wait detik" else "Kirim ulang email")
            }
            TextButton({back()},enabled=!busy){Text("Kembali ke halaman masuk")}
        } else {
            Text("Atur gaji bulanan. Pantau jatah belanja hari ini.",style=MaterialTheme.typography.titleLarge)
            OutlinedTextField(email,{email=it},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Email")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email))
            OutlinedTextField(password,{password=it},Modifier.fillMaxWidth(),enabled=!busy,label={Text("Kata sandi")},singleLine=true,
                visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
            val valid=!busy && android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
            val ready=valid && password.length>=6
            Button({submit(Action.Login)},Modifier.fillMaxWidth(),enabled=ready){Text("Masuk")}
            OutlinedButton({submit(Action.Signup)},Modifier.fillMaxWidth(),enabled=ready && wait==0L){
                Text(if(wait>0) "Daftar lagi dalam $wait detik" else "Buat akun")
            }
            TextButton({status="";enterConfirmation()},enabled=valid){Text("Sudah daftar? Konfirmasi email")}
        }
        TextButton(cancel,enabled=!busy){Text("Kembali ke mode lokal")}
        if(status.isNotEmpty()) Text(status)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable fun PairLine(label:String,value:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.weight(1f))
        Text(value,fontWeight=FontWeight.SemiBold)
    }
}

@Composable fun ColumnScope.Home(store:Store,user:String,signIn:()->Unit,exit:()->Unit) {
    val db=remember {store.data(user)}
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(db) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,_->revision++ }
        db.registerOnSharedPreferenceChangeListener(listener)
        if(canSync(user,store.uid)) store.enqueue()
        onDispose {db.unregisterOnSharedPreferenceChangeListener(listener)}
    }
    var date by remember {mutableStateOf(LocalDate.now())}
    LaunchedEffect(Unit) { while(true) { date=LocalDate.now(); delay(15000) } }
    var offset by remember {mutableLongStateOf(0L)}
    val month=YearMonth.from(date).plusMonths(offset)
    val current=offset==0L
    val rows=remember(revision,month) {store.entries(user).filter { it.getString("day").startsWith(month.toString()) }}
    val plan=rows.find { it.getLong("salary")>0 }
    val expenses=rows.filter { it.getLong("salary")==0L }.sortedByDescending { it.getString("day") }
    val total=expenses.sumOf { it.getLong("amount") }
    val today=expenses.filter { it.getString("day")==date.toString() }.sumOf { it.getLong("amount") }
    var dialog by remember(month) { mutableStateOf("") }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    val scope=rememberCoroutineScope()
    val pending=db.all.keys.count { it.startsWith("pending:") }
    val last=db.getLong("last",0)
    val sync=when {
        db.getBoolean("failed",false)->"Gagal sinkron · Coba lagi"
        pending>0->"$pending menunggu sinkron"
        last==0L->"Belum sinkron"
        else->"Sinkron · "+java.text.SimpleDateFormat("dd MMM HH:mm",indonesia).format(Date(last))
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text("Saku",Modifier.weight(1f),fontWeight=FontWeight.Black,fontSize=26.sp)
        if(user==DEVICE) Text("Lokal · HP ini",fontSize=12.sp)
        else TextButton({store.enqueue()}){Text(sync,fontSize=12.sp)}
        TextButton({dialog="account"}){Text("Akun")}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        OutlinedButton({offset--}) { Text("‹") }
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",indonesia)),fontWeight=FontWeight.Bold)
        OutlinedButton({offset++},enabled=!current) { Text("›") }
    }
    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(vertical=14.dp)) {
        item {
            if(plan==null) {
                Text(if(current) "Mulai dari gaji bulan ini" else "Belum ada anggaran",style=MaterialTheme.typography.headlineSmall)
                Text("Atur batas pengeluaran dan sisihkan tagihan wajib. Sisa uang dibagi sampai akhir bulan.",Modifier.padding(vertical=14.dp))
                Button({dialog="plan"}) { Text("Atur anggaran") }
            } else {
                val limit=plan.getLong("amount")
                val fixed=plan.getLong("fixed_cost")
                val days=if(current) month.lengthOfMonth()-date.dayOfMonth+1 else 1
                val b=budget(limit-fixed,total-today,today,days)
                val value=if(current) b.available else b.balance
                Column(Modifier.fillMaxWidth().background(pine,RoundedCornerShape(26.dp)).padding(21.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        Text(if(!current) "Saldo akhir" else if(value<0) "Melebihi jatah hari ini" else "Boleh dipakai hari ini")
                        Text(rp(kotlin.math.abs(value)).let { if(!current) rp(value) else it },fontSize=32.sp,fontWeight=FontWeight.Bold,color=if(value<0) Color(0xffffb59f) else lime)
                        if(current) {
                            PairLine("Terpakai hari ini",rp(today))
                            PairLine("Estimasi besok",b.tomorrow?.let {rp(it)}?:"Akhir bulan")
                        }
                        LinearProgressIndicator(progress={ ((total+fixed).toFloat()/limit.coerceAtLeast(1)).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),color=lime,trackColor=Color(0xff487167))
                        PairLine(if(current) "Sisa · $days hari" else "Sisa anggaran",rp(b.balance))
                    }
                }
                Column(Modifier.padding(top=16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    PairLine("Gaji",rp(plan.getLong("salary")))
                    PairLine("Target tabungan",rp(plan.getLong("salary")-limit))
                    PairLine("Batas bulanan",rp(limit))
                    PairLine("Tagihan disisihkan",rp(fixed))
                    PairLine("Belanja tercatat",rp(total))
                    TextButton({dialog="plan"}){Text("Ubah anggaran")}
                }
            }
        }
        item { Text("Riwayat pengeluaran",style=MaterialTheme.typography.titleMedium) }
        if(expenses.isEmpty()) item {Text("Belum ada pengeluaran.")}
        items(expenses,key={it.getString("id")}) { tx ->
            Column(Modifier.fillMaxWidth().clickable { selected=tx;dialog="expense" }.padding(vertical=5.dp)) {
                PairLine(tx.getString("category"),rp(tx.getLong("amount")))
                Text(listOf(tx.getString("day"),tx.getString("note")).filter {it.isNotBlank()}.joinToString("  ·  "),style=MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
        }
    }
    if(plan!=null) Button({selected=null;dialog="expense"},Modifier.fillMaxWidth().padding(bottom=10.dp).height(52.dp)) {Text("＋  Catat pengeluaran")}
    when(dialog) {
        "plan","expense" -> Editor(month,if(current) date else month.atEndOfMonth(),dialog=="plan",if(dialog=="plan") plan else selected,
            {dialog=""},{store.save(user,it);dialog=""})
        "account" -> if(user==DEVICE) AlertDialog(
            onDismissRequest={dialog=""},
            title={Text("Mode lokal")},
            text={Text("Catatan hanya disimpan di HP ini. Menghapus aplikasi atau datanya akan menghapus catatan lokal.\n\nAkun Supabase memiliki catatan terpisah. Masuk tidak mengunggah data lokal. Keluar untuk kembali ke catatan HP ini.")},
            confirmButton={TextButton({dialog=""}){Text("Tetap lokal")}},
            dismissButton={TextButton({dialog="";signIn()}){Text("Masuk ke akun")}}
        ) else AlertDialog(onDismissRequest={dialog=""},title={Text("Akun")},text={
            Text(store.session.getString("email","").orEmpty()+"\n\n$pending perubahan belum terkirim. Data lokal tetap tersimpan di HP setelah keluar.")
        },confirmButton={TextButton({scope.launch { withContext(Dispatchers.IO){store.logout()};exit() }}){Text("Keluar")}},
            dismissButton={TextButton({dialog=""}){Text("Tutup")}})
    }
}

@Composable fun NumberField(label:String,value:String,update:(String)->Unit) {
    OutlinedTextField(value,{ if(it.length<=12 && it.all { c->c in '0'..'9' }) update(it) },
        Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
}

@Composable fun Editor(month:YearMonth,end:LocalDate,plan:Boolean,old:JSONObject?,close:()->Unit,save:(JSONObject)->Unit) {
    var salary by remember {mutableStateOf(old?.optString("salary").orEmpty())}
    var amount by remember {mutableStateOf(old?.optString("amount").orEmpty())}
    var fixed by remember {mutableStateOf(old?.optString("fixed_cost").orEmpty())}
    var saving by remember {mutableStateOf(if(old==null) "" else (old.getLong("salary")-old.getLong("amount")).toString())}
    var category by remember {mutableStateOf(old?.optString("category")?:"Makanan")}
    var note by remember {mutableStateOf(old?.optString("note").orEmpty())}
    var day by remember {mutableStateOf((old?.let {LocalDate.parse(it.getString("day"))}?:end).dayOfMonth.toString())}
    var ask by remember {mutableStateOf(false)}
    val income=salary.toLongOrNull()?:0L
    val cost=amount.toLongOrNull()?:-1L
    val bills=fixed.toLongOrNull()?:0L
    val d=day.toIntOrNull()?:0
    val valid=if(plan) income>0 && cost in bills..income else cost>0 && d in 1..end.dayOfMonth
    if(ask) {
        AlertDialog(onDismissRequest={ask=false},title={Text("Hapus transaksi ini?")},
            confirmButton={TextButton({save(JSONObject(old.toString()).put("removed",true))}){Text("Hapus")}},
            dismissButton={TextButton({ask=false}){Text("Batal")}})
        return
    }
    AlertDialog(onDismissRequest=close,title={Text(if(plan) "Anggaran · $month" else "Pengeluaran")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                if(plan) {
                    NumberField("Gaji bersih (Rp)",salary) {
                        salary=it
                        saving=((it.toLongOrNull()?:0)-(amount.toLongOrNull()?:0)).takeIf{n->n>=0}?.toString().orEmpty()
                    }
                    NumberField("Target tabungan (Rp)",saving) {
                        saving=it
                        amount=(income-(it.toLongOrNull()?:0)).takeIf{n->n>=0}?.toString().orEmpty()
                    }
                    NumberField("Batas pengeluaran (Rp)",amount) {
                        amount=it
                        saving=(income-(it.toLongOrNull()?:0)).takeIf{n->n>=0}?.toString().orEmpty()
                    }
                    NumberField("Tagihan wajib (opsional)",fixed){fixed=it}
                    Text("Tagihan termasuk dalam batas bulanan. Jangan catat lagi saat dibayar.")
                    Text(if(valid) "Untuk belanja: "+rp(cost-bills) else "Isi gaji dan batas bulanan. Tagihan tidak boleh melebihi batas.")
                } else {
                    NumberField("Nominal (Rp)",amount){amount=it}
                    if(cost>0) Text(rp(cost))
                    NumberField("Tanggal (1–${end.dayOfMonth})",day){day=it}
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        listOf("Makanan","Transportasi","Hiburan","Belanja","Kesehatan","Lainnya").forEach {
                            FilterChip(category==it,{category=it},{Text(it)})
                        }
                    }
                    OutlinedTextField(note,{if(it.length<=160) note=it},label={Text("Catatan")})
                    if(old!=null) TextButton({ask=true}){Text("Hapus transaksi",color=MaterialTheme.colorScheme.error)}
                }
            }
        },confirmButton={
            Button({
                val id=if(plan) "plan-$month" else old?.getString("id")?:"tx-"+UUID.randomUUID()
                save(JSONObject().put("id",id).put("salary",if(plan) income else 0L)
                    .put("day",month.atDay(if(plan) 1 else d).toString()).put("amount",cost)
                    .put("fixed_cost",if(plan) bills else 0L).put("category",if(plan) "Anggaran" else category)
                    .put("note",note).put("removed",false))
            },enabled=valid){Text("Simpan")}
        },dismissButton={TextButton(close){Text("Batal")}})
}

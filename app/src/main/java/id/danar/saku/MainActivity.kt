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
        HttpTrace.setup(this)
        setContent {
            val colors = if(isSystemInDarkTheme()) darkColorScheme(primary=lime,onPrimary=pine)
                else lightColorScheme(primary=pine,background=Color(0xfff6f8f2),surface=Color(0xfff6f8f2))
            MaterialTheme(colorScheme=colors) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=20.dp)) {
                        var user by remember { mutableStateOf(store.uid) }
                        if(user.isEmpty()) Login(store) { user=store.uid }
                        else key(user) { Home(store,user) { user="" } }
                    }
                }
            }
        }
    }
}

@Composable fun Login(store:Store, done:()->Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun submit(register:Boolean) {
        busy=true
        status="Menghubungkan…"
        scope.launch {
            try {
                if(withContext(Dispatchers.IO) { store.login(email,password,register) }) done()
                else status="Cek email untuk konfirmasi akun, lalu masuk."
            } catch(e:Exception) {
                status=if(e is ApiFailure) e.message.orEmpty() else when(e.message) {
                    "HTTP 400","HTTP 422" -> "Periksa email, konfirmasi akun, dan kata sandi."
                    "HTTP 429" -> "Terlalu banyak permintaan. Coba lagi nanti."
                    else -> "Gagal terhubung. Periksa koneksi lalu coba lagi."
                }
            } finally { busy=false }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=52.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Saku",fontSize=42.sp,fontWeight=FontWeight.Black)
        Text("Atur gaji bulanan. Pantau jatah belanja hari ini.",style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(email,{email=it},Modifier.fillMaxWidth(),label={Text("Email")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email))
        OutlinedTextField(password,{password=it},Modifier.fillMaxWidth(),label={Text("Kata sandi")},singleLine=true,
            visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
        val ready = !busy && email.contains('@') && password.length>=6
        Button({submit(false)},Modifier.fillMaxWidth(),enabled=ready){Text("Masuk")}
        OutlinedButton({submit(true)},Modifier.fillMaxWidth(),enabled=ready){Text("Buat akun")}
        Text(status.ifEmpty { "Gunakan minimal 6 karakter untuk kata sandi." })
    }
}

@Composable fun PairLine(label:String,value:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.weight(1f))
        Text(value,fontWeight=FontWeight.SemiBold)
    }
}

@Composable fun ColumnScope.Home(store:Store,user:String,exit:()->Unit) {
    val db=remember {store.data(user)}
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(db) {
        val listener=SharedPreferences.OnSharedPreferenceChangeListener { _,_->revision++ }
        db.registerOnSharedPreferenceChangeListener(listener)
        store.enqueue()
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
        TextButton({store.enqueue()}){Text(sync,fontSize=12.sp)}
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
        "account" -> AlertDialog(onDismissRequest={dialog=""},title={Text("Akun")},text={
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

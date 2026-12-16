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
private val outfit=androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.outfit_400),
    androidx.compose.ui.text.font.Font(R.font.outfit_700,FontWeight.Bold)
)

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
            val colors = if(isSystemInDarkTheme()) darkColorScheme(primary=acid,onPrimary=chocolate,background=Color(0xff21181c),surface=Color(0xff33272c),onSurface=cream)
                else lightColorScheme(primary=chocolate,background=cream,surface=Color(0xfffffcfa),onSurface=Color(0xff2b1a20))
            MaterialTheme(colorScheme=colors) {
                Surface(Modifier.fillMaxSize(),color=colors.background) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge.copy(fontFamily=outfit)) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=15.dp)) {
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
    var dialog by rememberSaveable(month.toString()) { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scope=rememberCoroutineScope()
    val pending=db.all.keys.count { it.startsWith("pending:") }
    val last=db.getLong("last",0)
    val sync=when {
        db.getBoolean("failed",false)->"Gagal sinkron · Coba lagi"
        pending>0->"$pending menunggu sinkron"
        last==0L->"Belum sinkron"
        else->"Sinkron · "+java.text.SimpleDateFormat("dd MMM HH:mm",indonesia).format(Date(last))
    }
    val pages=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    if(dialog=="expense" || dialog=="plan") {
        Editor(month,if(current) date else month.atEndOfMonth(),dialog=="plan",
            if(dialog=="plan") plan else selected?.let { JSONObject(it) },
            {dialog=""},{store.save(user,it);dialog=""})
        return
    }
    pages.SaveableStateProvider("dashboard") {
        Dashboard(month,date,plan,expenses,total,today,
        if(user==DEVICE) null else store.session.getString("email",""),sync,
        shift={offset=(offset+it).coerceAtMost(0L)},edit={dialog="plan"},
        expense={selected=it?.toString();dialog="expense"},manage={dialog="account"},refresh={store.enqueue()})
    }
    when(dialog) {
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

package id.danar.saku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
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
                        val db=remember { Ledger.open(applicationContext) }
                        var loaded by remember { mutableStateOf<MigrationFlag?>(null) }
                        var error by remember {mutableStateOf(false)}
                        LaunchedEffect(Unit) {
                            try {
                                loaded=withContext(Dispatchers.IO) {
                                    db.migrate(applicationContext)
                                    db.dao().migrated()
                                }
                            } catch(e:Exception) { error=true }
                        }
                        when {
                            error -> Text("Data lama belum dapat dibuka. Jangan hapus data aplikasi. Tutup dan coba lagi.",Modifier.padding(24.dp))
                            loaded==null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=40.dp))
                            else -> {
                                val prefs=remember {getSharedPreferences("books",0)}
                                var book by remember {mutableStateOf(prefs.getString("active",if(loaded!!.previous) LEGACY else DEVICE)!!)}
                                key(book) {
                                    Home(db,book,loaded!!.previous) {
                                        book=if(book==DEVICE) LEGACY else DEVICE
                                        prefs.edit().putString("active",book).apply()
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable fun PairLine(label:String,value:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(label,Modifier.weight(1f))
        Text(value,fontWeight=FontWeight.SemiBold)
    }
}

@Composable fun ColumnScope.Home(db:Ledger,book:String,hasPrevious:Boolean,switchBook:()->Unit) {
    val stream=remember(db,book) { db.dao().observe(book) }
    val entries by stream.collectAsState(initial=null)
    if(entries==null) { LinearProgressIndicator(); return }
    var date by remember {mutableStateOf(LocalDate.now())}
    LaunchedEffect(Unit) { while(true) { date=LocalDate.now(); delay(15000) } }
    var offset by remember {mutableLongStateOf(0L)}
    val month=YearMonth.from(date).plusMonths(offset)
    val current=offset==0L
    val rows=remember(entries,month) {entries.orEmpty().filter { it.day.startsWith(month.toString()) }.map {it.json()} }
    val plan=rows.find { it.getLong("salary")>0 }
    val expenses=rows.filter { it.getLong("salary")==0L }.sortedByDescending { it.getString("day") }
    val total=expenses.sumOf { it.getLong("amount") }
    val today=expenses.filter { it.getString("day")==date.toString() }.sumOf { it.getLong("amount") }
    var dialog by rememberSaveable(month.toString()) { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val scope=rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val pages=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    if(failed) AlertDialog(onDismissRequest={failed=false},title={Text("Belum tersimpan")},
        text={Text("Periksa data dan ruang penyimpanan perangkat.")},
        confirmButton={TextButton({failed=false}){Text("Tutup")}})
    // Keep the tapped row alive while the expense editor enters over it.
    AnimatedContent(
        targetState = dialog,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState == "expense") {
                (slideInHorizontally(tween(300)) { it } + fadeIn(tween(170))) togetherWith
                    fadeOut(tween(150, delayMillis = 150))
            } else {
                fadeIn(tween(145)) togetherWith fadeOut(tween(110))
            }
        },
        label = "Halaman Saku"
    ) { screen ->
        if(screen=="expense" || screen=="plan") {
            Editor(month,if(current) date else month.atEndOfMonth(),screen=="plan",
                if(screen=="plan") plan else selected?.let { JSONObject(it) },{if(!saving) dialog=""}) { row ->
                if(!saving && dialog==screen) {
                    saving=true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                if(row.optBoolean("removed")) db.dao().remove(book,row.getString("id"))
                                else db.dao().put(Entry.parse(book,row))
                            }
                            dialog=""
                        } catch(e:Exception) { failed=true } finally { saving=false }
                    }
                }
            }
            return@AnimatedContent
        }
        if(screen=="backup") {
            BackupPanel(db,book,hasPrevious,switchBook){dialog=""}
            return@AnimatedContent
        }
        pages.SaveableStateProvider("dashboard") {
            Dashboard(month,date,plan,expenses,total,today,book,
                shift={if(dialog=="") offset=(offset+it).coerceAtMost(0L)},edit={if(dialog=="") dialog="plan"},
                expense={if(dialog==""){selected=it?.toString();dialog="expense"}},manage={if(dialog=="") dialog="backup"})
        }
    }
}

package id.danar.saku

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.hypot
import kotlinx.coroutines.launch

private val heavy=FontWeight.Bold
private val tile=RoundedCornerShape(18.dp)
private val paper @Composable get()=MaterialTheme.colorScheme.surface
private val textColor @Composable get()=MaterialTheme.colorScheme.onSurface

@Composable private fun Key(label:String,mod:Modifier,bg:Color=paper,fg:Color=textColor,
                            font:Int=24,description:String=label,press:()->Unit) {
    val haptic=LocalHapticFeedback.current
    Box(mod
        .semantics {contentDescription=description}
        .homePress { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);press() }
        .clip(RoundedCornerShape(if(font>20) 18.dp else 9.dp)).touchRipple().background(bg),
        contentAlignment=Alignment.Center) {
        Text(label,color=fg,fontSize=font.sp,lineHeight=(font+3).sp,fontWeight=heavy,maxLines=1)
    }
}

@Composable private fun Numpad(height:Dp,onKey:(String)->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
        listOf("1","2","3","4","5","6","7","8","9","000","0",ERASE).chunked(3).forEach { row ->
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Key(key,Modifier.weight(1f).height(height),
                        if(key==ERASE) lilac else paper,if(key==ERASE) chocolate else textColor,
                        if(key=="000") 21 else 25,if(key==ERASE) "Hapus satu angka" else key) { onKey(key) }
                }
            }
        }
    }
}

@Composable private fun NotePad(note:String,update:(String)->Unit,done:()->Unit) {
    var shift by rememberSaveable { mutableStateOf(note.isEmpty()) }
    var symbols by rememberSaveable { mutableStateOf(false) }
    val rows=if(symbols) listOf("1234567890","@#%&-+/()","!?':;=_" ) else listOf("qwertyuiop","asdfghjkl","zxcvbnm")
    fun add(value:String) {
        if(note.length+value.length<=160) { update(note+value);shift=false }
    }
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { i,letters ->
            Row(Modifier.fillMaxWidth().padding(horizontal=if(i==1) 12.dp else 0.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                if(i==2) Key("↑",Modifier.weight(1.4f).height(48.dp),if(shift) acid else lilac,chocolate,19,"Huruf kapital") {
                    shift=!shift;symbols=false
                }
                letters.forEach { c->
                    val label=if(shift) c.uppercase() else c.toString()
                    Key(label,Modifier.weight(1f).height(48.dp),font=17){add(label)}
                }
                if(i==2) Key(ERASE,Modifier.weight(1.4f).height(48.dp),lilac,chocolate,18,"Hapus huruf"){update(dropLastLetter(note))}
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            Key(if(symbols)"ABC" else "123",Modifier.weight(2f).height(48.dp),font=15){symbols=!symbols}
            Key(",",Modifier.weight(1f).height(48.dp),font=17){add(",")}
            Key("Spasi",Modifier.weight(4f).height(48.dp),font=15){add(" ")}
            Key(".",Modifier.weight(1f).height(48.dp),font=17){add(".")}
            Key("OK",Modifier.weight(2f).height(48.dp),acid,chocolate,16,press=done)
        }
    }
}

@Composable private fun CalendarGrid(month:YearMonth,last:Int,day:Int,choose:(Int)->Unit) {
    val start=month.atDay(1).dayOfWeek.value-1
    val days=month.lengthOfMonth()
    Row { listOf("Sen","Sel","Rab","Kam","Jum","Sab","Min").forEach {
        Text(it,Modifier.weight(1f),fontSize=13.sp,textAlign=TextAlign.Center)
    } }
    (1-start..days).chunked(7).forEach { week->
        Row {
            repeat(7) { i->
                val d=week.getOrNull(i)?:0
                val active=d in 1..last
                Box(Modifier.weight(1f).height(43.dp).clip(tile).background(if(d==day) acid else Color.Transparent)
                    .rippleClick(enabled=active){choose(d)},contentAlignment=Alignment.Center) {
                    if(d>0) Text("$d",color=if(d==day) chocolate else textColor.copy(if(active) 1f else .25f),fontWeight=heavy)
                }
            }
        }
    }
}

@Composable private fun CategoryLabel(name: String, color: Color, modifier: Modifier) {
    val tint = tintFor(name)
    Column(modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(30.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
            Glyph(name, if (tint == forest) Color.White else chocolate, Modifier.size(17.dp))
        }
        Text(name, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = heavy, textAlign = TextAlign.Center, color = color)
    }
}

@Composable private fun CategoryButton(name: String, active: Boolean, modifier: Modifier, choose: (String) -> Unit) {
    var origin by remember { mutableStateOf<Offset?>(null) }
    val spread = remember { Animatable(if (active) 1f else 0f) }
    val opacity = remember { Animatable(if (active) 1f else 0f) }
    LaunchedEffect(active) {
        if (active) {
            launch { opacity.animateTo(1f, tween(90)) }
            spread.animateTo(1f, tween(280, easing = LinearOutSlowInEasing))
        } else if (opacity.value > 0f) {
            opacity.animateTo(0f, tween(RIPPLE_FADE_MS, easing = LinearEasing))
            spread.snapTo(0f)
            origin = null
        }
    }
    val visible by remember { derivedStateOf { opacity.value > 0f } }
    Box(modifier.clip(tile).background(paper).semantics { selected = active }
        .pointerInput(active) {
            if (!active) awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!visible) origin = down.position
            }
        }
        .rippleClick { choose(name) }) {
        CategoryLabel(name, textColor, Modifier.fillMaxWidth())
        if (active || visible) {
            // Reveal the label and its background together so the text stays legible.
            val mask = remember { Path() }
            CategoryLabel(name, chocolate, Modifier.matchParentSize().clearAndSetSemantics {}
                .graphicsLayer { alpha = opacity.value }
                .drawWithContent {
                    val amount = spread.value
                    if (amount >= 1f) drawContent()
                    else if (amount > 0f) {
                        val start = origin ?: center
                        val radius = hypot(maxOf(start.x, size.width - start.x), maxOf(start.y, size.height - start.y))
                        mask.reset()
                        mask.addOval(Rect(start, radius * amount))
                        clipPath(mask) { this@drawWithContent.drawContent() }
                    }
                }.background(acid))
        }
    }
}

@Composable private fun Categories(category:String,choose:(String)->Unit) {
    val cats=listOf("Makanan","Transportasi","Hiburan","Belanja","Kesehatan","Lainnya")
    Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
        cats.chunked(3).forEach { row ->
            Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                row.forEach { name ->
                    CategoryButton(name, category == name, Modifier.weight(1f), choose)
                }
            }
        }
    }
}

@Composable fun Editor(month:YearMonth,end:LocalDate,plan:Boolean,old:JSONObject?,close:()->Unit,save:(JSONObject)->Unit) {
    var salary by rememberSaveable {mutableStateOf(old?.optString("salary").orEmpty())}
    var amount by rememberSaveable {mutableStateOf(old?.optString("amount").orEmpty())}
    var fixed by rememberSaveable {mutableStateOf(old?.optString("fixed_cost").orEmpty())}
    var saving by rememberSaveable {mutableStateOf(if(old==null || !plan) "" else difference(salary,amount))}
    var category by rememberSaveable {mutableStateOf(old?.optString("category")?:"Makanan")}
    var note by rememberSaveable {mutableStateOf(old?.optString("note").orEmpty())}
    var day by rememberSaveable {mutableIntStateOf((old?.let {LocalDate.parse(it.getString("day"))}?:end).dayOfMonth)}
    var field by rememberSaveable {mutableIntStateOf(0)}
    var replace by rememberSaveable {mutableStateOf(old!=null)}
    var panel by rememberSaveable {mutableStateOf("money")}
    var ask by remember {mutableStateOf(false)}
    val income=salary.toLongOrNull()?:0L
    val cost=amount.toLongOrNull()?:-1L
    val bills=fixed.toLongOrNull()?:0L
    val valid=if(plan) income>0 && cost in bills..income else cost>0 && day in 1..end.dayOfMonth
    fun back() { if(panel=="money") close() else panel="money" }
    BackHandler { back() }
    fun digit(key:String) {
        fun input(value:String)=if(key=="clear") "" else enterDigits(value,key,replace)
        if(!plan) amount=input(amount) else when(field) {
            0->{salary=input(salary);saving=difference(salary,amount)}
            1->{saving=input(saving);amount=difference(salary,saving)}
            2->{amount=input(amount);saving=difference(salary,amount)}
            3->fixed=input(fixed)
        }
        replace=false
    }
    fun commit() {
        if(!valid) return
        val id=if(plan) "plan-$month" else old?.getString("id")?:"tx-"+UUID.randomUUID()
        save(JSONObject().put("id",id).put("salary",if(plan) income else 0L)
            .put("day",month.atDay(if(plan) 1 else day).toString()).put("amount",cost)
            .put("fixed_cost",if(plan) bills else 0L).put("category",if(plan) "Anggaran" else category)
            .put("note",note).put("removed",false))
    }
    if(ask) AlertDialog(onDismissRequest={ask=false},title={Text("Hapus transaksi ini?")},
        confirmButton={SakuTextButton({save(JSONObject(old.toString()).put("removed",true))}){Text("Hapus")}},
        dismissButton={SakuTextButton({ask=false}){Text("Batal")}})
    ContainerPages(panel, "money") { shown ->
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val height=(maxHeight*.083f).coerceIn(48.dp,68.dp)
            val compact=maxHeight<560.dp
            val bodyScroll=rememberScrollState()
            val wholeScroll=rememberScrollState()
            Column(if(compact) Modifier.fillMaxWidth().verticalScroll(wholeScroll) else Modifier.fillMaxSize(),
                verticalArrangement=Arrangement.spacedBy(9.dp)) {
                PageHeader(
                    title = when {shown=="date"->"Pilih tanggal";shown=="note"->"Catatan";plan->"Anggaran";old!=null->"Edit pengeluaran";else->"Catat pengeluaran"},
                    onBack = { back() }
                ) {
                    if(shown=="money" && old!=null && !plan) SakuTextButton({ask=true}){Text("Hapus",color=MaterialTheme.colorScheme.error)}
                }
                val space=if(compact) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f).verticalScroll(bodyScroll)
                Column(space,verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    when {
                        shown=="note" -> {
                            Text("Catatan opsional   ·   ${note.length}/160",fontSize=14.sp)
                            Text(note+"│",Modifier.fillMaxWidth().clip(tile).background(paper).padding(16.dp),fontSize=19.sp)
                            SakuTextButton({note=""}){Text("Kosongkan catatan")}
                        }
                        shown=="date" -> {
                            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",indonesia)),fontWeight=heavy,fontSize=22.sp)
                            CalendarGrid(month,end.dayOfMonth,day){day=it;panel="money"}
                        }
                        plan -> {
                            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",indonesia)),fontWeight=heavy)
                            val values=listOf(salary,saving,amount,fixed)
                            listOf("Gaji bersih","Target tabungan","Batas bulanan","Tagihan wajib").forEachIndexed { i,label->
                                val active=field==i
                                Row(Modifier.fillMaxWidth().clip(tile).background(if(active) chocolate else paper)
                                    .semantics {selected=active}.rippleClick {field=i;replace=true}
                                    .padding(horizontal=14.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Text(label,Modifier.weight(1f),fontSize=14.sp,color=if(active) Color.White else textColor)
                                    Text(if(values[i].isBlank() && i!=3) "Rp—" else amountLabel(values[i]),fontWeight=heavy,
                                        fontSize=if(values[i].length>9) 15.sp else 18.sp,color=if(active) acid else textColor)
                                }
                            }
                            Text(when {
                                valid->"Untuk belanja: "+rp(cost-bills)+". Tagihan sudah disisihkan."
                                income==0L->"Isi gaji, lalu pilih target tabungan atau batas bulanan."
                                bills>cost && cost>=0->"Tagihan melebihi batas bulanan."
                                else->"Isi target tabungan atau batas bulanan maksimal sebesar gaji."
                            },fontSize=14.sp,lineHeight=18.sp)
                        }
                        else -> {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(chocolate).padding(horizontal=18.dp,vertical=12.dp)) {
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    Text("Nominal",Modifier.weight(1f),color=Color.White.copy(.8f),fontSize=14.sp)
                                    Text("Kosongkan",Modifier.rippleClick {digit("clear")}.padding(vertical=6.dp),color=acid,fontSize=13.sp,fontWeight=heavy)
                                }
                                Text(amountLabel(amount),fontSize=when {amount.length>10->25.sp;amount.length>7->32.sp;else->39.sp},
                                    color=Color.White,fontWeight=heavy,letterSpacing=(-.6).sp,lineHeight=44.sp)
                            }
                            Categories(category){category=it}
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                listOf("Tanggal" to month.atDay(day).format(DateTimeFormatter.ofPattern("d MMM yyyy",indonesia)),
                                    "Catatan" to note.ifBlank {"+ Tambah"}).forEachIndexed { i,(label,value)->
                                    val (track, openPanel) = launchPoint(paper) { panel=if(i==0) "date" else "note" }
                                    Column(Modifier.weight(1f).then(track).homePress(openPanel).clip(tile).touchRipple(onCard=true).background(paper)
                                        .padding(horizontal=13.dp,vertical=9.dp)) {
                                        Text(label,fontSize=12.sp,lineHeight=16.sp,color=textColor.copy(.66f))
                                        Text(value,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=heavy,fontSize=15.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                when(shown) {
                    "note" -> NotePad(note,{note=it},{back()})
                    "date" -> SakuTextButton({back()},Modifier.fillMaxWidth()){Text("Batal")}
                    else -> {
                        Numpad(height){digit(it)}
                        SakuButton({commit()},Modifier.fillMaxWidth().heightIn(min=54.dp),enabled=valid,shape=tile,
                            colors=ButtonDefaults.buttonColors(containerColor=acid,contentColor=chocolate)) {
                            Text(if(plan) "Simpan anggaran" else if(old==null) "Simpan pengeluaran" else "Simpan perubahan",fontWeight=heavy,fontSize=17.sp)
                        }
                    }
                }
                Spacer(Modifier.height(1.dp))
            }
        }
    }
}

package id.danar.saku

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import kotlin.math.roundToInt
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter

private val bold=FontWeight.Bold
private val round=RoundedCornerShape(24.dp)
private val pill=RoundedCornerShape(50)
private val paint=listOf(lilac,acid,forest,orange,Color(0xfffac0ce),Color(0xffb4dffc))
private val card @Composable get()=MaterialTheme.colorScheme.surface
private val ink @Composable get()=MaterialTheme.colorScheme.onSurface

fun tintFor(name:String)=paint[listOf("Makanan","Transportasi","Belanja","Hiburan","Kesehatan").indexOf(name).let{if(it<0) 5 else it}]
private fun Long.shortMoney()=when {
    kotlin.math.abs(this)>=1000000000 -> String.format(indonesia,"Rp%.1f M",this/1e9)
    kotlin.math.abs(this)>=1000000 -> String.format(indonesia,"Rp%.2f jt",this/1e6)
    else -> rp(this)
}

@Composable private fun ActionPill(label:String,bg:Color,modifier:Modifier=Modifier,click:()->Unit) {
    val (track, open) = launchPoint(bg,17f,click)
    Box(modifier.heightIn(min=50.dp).then(track).homePress(open).clip(RoundedCornerShape(17.dp)).touchRipple().background(bg).padding(horizontal=8.dp,vertical=12.dp),contentAlignment=Alignment.Center) {
        Text(label,color=chocolate,fontWeight=bold,textAlign=TextAlign.Center,fontSize=16.sp)
    }
}

@Composable private fun Header(clock:Animatable<Float,AnimationVector1D>,month:YearMonth,current:Boolean,days:Int,count:Int) {
    val hour=LocalTime.now().hour
    Row(Modifier.fillMaxWidth().arrive(clock,0).padding(top=12.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(if(!current) "Riwayat" else "Selamat "+when(hour){in 4..10->"pagi";in 11..14->"siang";in 15..17->"sore";else->"malam"},fontWeight=bold,fontSize=20.sp)
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",indonesia)),color=ink.copy(.65f),fontSize=14.sp)
        }
        listOf("coin" to count,"flame" to days).forEachIndexed { index,(icon,value)->
            Row(Modifier.clip(pill).background(card).semantics(mergeDescendants=true) {
                contentDescription=if(index==0) "$count transaksi" else "$days hari tersisa"
            }.padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                Glyph(icon,if(index==0) Color(0xffeea126) else Color(0xffff5722),Modifier.size(19.dp).graphicsLayer {
                    val t=((clock.value-120-index*70)/470f).coerceIn(0f,1f)
                    if(index==0) rotationY=360f*t
                    else {
                        transformOrigin=TransformOrigin(.5f,1f)
                        scaleY=1f+.22f*kotlin.math.sin(t*2*Math.PI).toFloat()
                    }
                })
                Text(if(index==0) "$value" else "$value hr",fontWeight=bold,fontSize=13.sp)
            }
        }
    }
}

@Composable private fun MonthBar(month:YearMonth,current:Boolean,shift:(Long)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        SakuTextButton({shift(-1)}){Text("‹",fontSize=26.sp)}
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy",indonesia)),fontWeight=bold,fontSize=17.sp)
        SakuTextButton({shift(1)},enabled=!current){Text("›",fontSize=26.sp)}
    }
}

@Composable private fun Hero(clock:Animatable<Float,AnimationVector1D>,b:Budget,ready:Boolean,current:Boolean,days:Int,add:()->Unit,edit:()->Unit) {
    val value=if(current) b.available else b.balance
    var previous by rememberSaveable { mutableLongStateOf(0L) }
    val animated=remember { Animatable(previous.toFloat()) }
    LaunchedEffect(value) {
        previous=value
        animated.animateTo(value.toFloat(),tween(540,easing=FastOutSlowInEasing))
    }
    val shown=if(animated.value==value.toFloat()) value else animated.value.toLong()
    Column(horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.clipToBounds()) { GreetingBuddy(clock) }
        Column(Modifier.fillMaxWidth().arrive(clock,40).clip(RoundedCornerShape(30.dp)).background(chocolate).padding(15.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Spacer(Modifier.height(6.dp))
            Text(when { !ready->"Anggaran harian"; !current->"Saldo akhir"; value<0->"Melebihi jatah hari ini";else->"Boleh dipakai hari ini" },color=Color.White,fontSize=16.sp)
            val finalLength=rp(value).length
            val amount=if(ready) rp(if(current) kotlin.math.abs(shown) else shown) else "Rp0"
            Text(amount,Modifier.padding(top=9.dp,bottom=2.dp),fontSize=when {finalLength>14->26.sp;finalLength>10->33.sp;else->42.sp},
                lineHeight=48.sp,letterSpacing=(-1).sp,fontWeight=bold,color=if(value<0) Color(0xffffb28f) else Color.White,textAlign=TextAlign.Center)
            Text(if(!ready) "Mulai dengan gaji dan target tabungan" else if(current) "Sisa ${rp(b.balance)}  ·  $days hari" else "Periode selesai",
                fontSize=14.sp,color=Color(0xffe3cdd3),textAlign=TextAlign.Center)
            Spacer(Modifier.height(23.dp))
            Row(Modifier.arrive(clock,155),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                if(ready) ActionPill("＋ Catat",Color(0xfffffcf8),Modifier.fillMaxWidth(),add)
                else ActionPill("Atur anggaran",acid,Modifier.fillMaxWidth(),edit)
            }
        }
    }
}

@Composable private fun Transaction(tx:JSONObject,click:()->Unit) {
    val name=tx.getString("category")
    val tint=tintFor(name)
    val note=tx.getString("note")
    val (track, open) = launchPoint(card,24f,click)
    Row(Modifier.fillMaxWidth().then(track).homePress(open).clip(round).touchRipple(onCard = true).background(card).padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)) {
        Box(Modifier.size(46.dp).background(tint,CircleShape),contentAlignment=Alignment.Center) {
            Glyph(name,if(tint==forest) Color.White else chocolate)
        }
        Column(Modifier.weight(1f)) {
            Text(rp(tx.getLong("amount")),fontWeight=bold,fontSize=18.sp)
            Text(if(note.isBlank()) name else "$name · $note",color=ink.copy(.65f),fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        Text(LocalDate.parse(tx.getString("day")).format(DateTimeFormatter.ofPattern("d MMM",indonesia)),
            Modifier.background(MaterialTheme.colorScheme.background,RoundedCornerShape(13.dp)).padding(horizontal=12.dp,vertical=9.dp),fontWeight=bold,fontSize=13.sp)
    }
}

@Composable private fun Dock(selected:Int,onTab:(Int)->Unit) {
    val labels=listOf("Beranda","Statistik","Profil")
    val motion=updateTransition(selected,label="Navigasi")
    val fontScale=androidx.compose.ui.platform.LocalDensity.current.fontScale
    val targetWidth=(260f+76f*(fontScale-1f).coerceIn(0f,1.5f)).dp
    BoxWithConstraints(Modifier.width(targetWidth).shadow(4.dp,pill,ambientColor=Color.Black.copy(.28f),spotColor=Color.Black.copy(.33f)).background(card,pill)
        .padding(horizontal=7.dp,vertical=6.dp)) {
        // Allocate one shared text slot so the dock stays centered as the tabs move.
        val iconSlot=minOf(52.dp,maxWidth/3)
        val extra=(maxWidth-iconSlot*3).coerceAtLeast(0.dp)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            listOf("home","stats","profile").forEachIndexed { i,name->
                val active=selected==i
                val fraction by motion.animateFloat(
                    transitionSpec={ tween(330,easing=FastOutSlowInEasing) },label=labels[i]
                ) { if(it==i) 1f else 0f }
                val interactions=remember { MutableInteractionSource() }
                val focused by interactions.collectIsFocusedAsState()
                val color=ink.copy(alpha=.42f+.58f*fraction)
                Row(
                    Modifier.width(iconSlot+extra*fraction).height(50.dp)
                        .selectable(selected=active,role=Role.Tab,interactionSource=interactions,
                            indication=null,onClick={onTab(i)})
                        .semantics { contentDescription=labels[i] }
                        // Keep the hit target fixed while the whole capsule compresses.
                        .touchScale(.035f)
                        .clip(pill).touchRipple()
                        .background(ink.copy(alpha=.075f*fraction))
                        .then(if(focused) Modifier.border(1.dp,ink.copy(alpha=.5f),pill) else Modifier),
                    verticalAlignment=Alignment.CenterVertically
                ) {
                    Box(Modifier.width(iconSlot).fillMaxHeight(),contentAlignment=Alignment.Center) {
                        Glyph(name,color,Modifier.size(23.dp).scale(.92f+.16f*fraction))
                    }
                    if(fraction>0f) {
                        Box(Modifier.weight(1f).clipToBounds(),contentAlignment=Alignment.CenterStart) {
                            Text(labels[i],Modifier.wrapContentWidth(Alignment.Start,unbounded=true)
                                .offset(x=((-7f)*(1f-fraction)).dp).alpha(fraction)
                                .clearAndSetSemantics { },fontWeight=bold,fontSize=15.sp,
                                lineHeight=19.sp,maxLines=1,softWrap=false,color=ink)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Sheet(modifier: Modifier = Modifier, content:@Composable ColumnScope.()->Unit) {
    Column(modifier.fillMaxWidth().clip(round).background(card).padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp),content=content)
}

private fun Modifier.revealProgress(clock: Animatable<Float, AnimationVector1D>, delay: Int) =
    graphicsLayer {
        transformOrigin = TransformOrigin(0f, .5f)
        scaleX = LinearOutSlowInEasing.transform(((clock.value - delay) / 500f).coerceIn(0f, 1f))
    }

@Composable private fun Chart(
    clock: Animatable<Float, AnimationVector1D>,
    expenses: List<JSONObject>, total: Long, month: YearMonth, comparison: SpendingComparison?
) {
    val daily = remember(expenses, month) {
        LongArray(month.lengthOfMonth()).apply {
            expenses.forEach { tx ->
                this[LocalDate.parse(tx.getString("day")).dayOfMonth - 1] += tx.getLong("amount")
            }
        }.toList()
    }
    val groups = remember(expenses) {
        expenses.groupBy { it.getString("category") }
            .mapValues { (_, rows) -> rows.sumOf { it.getLong("amount") } }
            .entries.sortedByDescending { it.value }
    }
    var weekly by rememberSaveable { mutableStateOf(false) }
    val values = remember(daily, weekly) { if (weekly) daily.chunked(7).map { it.sum() } else daily }
    var selected by rememberSaveable(values, weekly) { mutableIntStateOf(values.indices.maxBy { values[it] }) }
    val growth = remember(values, weekly) { Animatable(0f) }
    LaunchedEffect(growth) {
        growth.animateTo(1f, tween(680, easing = LinearEasing))
    }
    val peak = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val monthName = month.format(DateTimeFormatter.ofPattern("MMM", indonesia))
    fun label(i: Int): String {
        val start = i * 7 + 1
        val end = minOf(start + 6, daily.size)
        return when {
            !weekly -> (i + 1).toString()
            start == end -> start.toString()
            else -> "$start–$end"
        }
    }
    Sheet(Modifier.arrive(clock, 60)) {
        Text("Pengeluaran", color = ink.copy(.7f), fontWeight = bold)
        Text(rp(total), fontSize = 28.sp, fontWeight = bold)
        comparison?.let {
            val delta = it.difference
            val message = when {
                delta > 0 -> "Naik ${rp(delta)}"
                delta < 0 -> "Turun ${rp(-delta)}"
                else -> "Sama"
            }
            Text("$message dibanding ${it.period}", fontSize = 13.sp, color = ink.copy(.75f))
        }
        if (expenses.isEmpty()) {
            Text("Belum ada pengeluaran bulan ini.", color = ink.copy(.65f))
        } else {
            Row(Modifier.fillMaxWidth().background(ink.copy(.06f), pill).padding(4.dp).selectableGroup()) {
                listOf("Harian", "Mingguan").forEachIndexed { i, name ->
                    val active = weekly == (i == 1)
                    Text(name, Modifier.weight(1f).clip(pill)
                        .background(if (active) ink else Color.Transparent)
                        .selectable(active, interactionSource = remember { MutableInteractionSource() },
                            indication = null, role = Role.Tab, onClick = { weekly = i == 1 })
                        .touchRipple(onCard = true)
                        .padding(vertical = 10.dp), textAlign = TextAlign.Center, fontWeight = bold,
                        fontSize = 14.sp, color = if (active) card else ink)
                }
            }
            PairLine("${label(selected)} $monthName", rp(values[selected]))
            Row(Modifier.fillMaxWidth().height(104.dp).selectableGroup()) {
                values.forEachIndexed { i, amount ->
                    val active = i == selected
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .semantics { contentDescription = "${label(i)} $monthName, ${rp(amount)}" }
                        .selectable(active, interactionSource = remember { MutableInteractionSource() },
                            indication = null, onClick = { selected = i })
                        .clip(pill).touchRipple(onCard = true), contentAlignment = Alignment.BottomCenter) {
                        val color = when {
                            active -> ink
                            amount == 0L -> ink.copy(.12f)
                            else -> orange
                        }
                        val barColor by animateColorAsState(color, tween(230), label = "Pilihan batang")
                        Box(Modifier.fillMaxWidth(if (weekly) .58f else .7f)
                            .heightIn(min = 5.dp).fillMaxHeight(amount.toFloat() / peak)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(.5f, 1f)
                                val delay = .28f * i / values.size
                                scaleY = LinearOutSlowInEasing.transform(((growth.value - delay) / .72f).coerceIn(0f, 1f))
                            }
                            .background(barColor, RoundedCornerShape(7.dp)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (weekly) {
                    values.indices.forEach { i ->
                        Text(label(i), Modifier.weight(1f), textAlign = TextAlign.Center,
                            fontSize = 12.sp, color = ink.copy(.7f))
                    }
                } else {
                    listOf(1, 8, 15, 22, daily.size).forEach {
                        Text("$it", fontSize = 12.sp, color = ink.copy(.7f))
                    }
                }
            }
        }
    }
    if (groups.isNotEmpty()) Sheet(Modifier.arrive(clock, 165)) {
        Text("Per kategori", fontWeight = bold, fontSize = 18.sp)
        groups.forEachIndexed { index, (category, amount) ->
            val tint = tintFor(category)
            val fraction = amount.toFloat() / total.coerceAtLeast(1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(38.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                    Glyph(category, if (tint == forest) Color.White else chocolate, Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    PairLine(category, rp(amount))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).height(7.dp).background(ink.copy(.08f), pill)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).revealProgress(clock, 210 + 35 * index.coerceAtMost(5)).background(tint, pill))
                        }
                        Text("${(fraction * 100).roundToInt()}%", fontSize = 12.sp, fontWeight = bold)
                    }
                }
            }
        }
    }
}

@Composable private fun Metric(title:String,amount:Long,bg:Color,text:Color,modifier:Modifier,exact:Boolean=false) {
    Column(modifier.background(bg,round).padding(16.dp).heightIn(min=102.dp),verticalArrangement=Arrangement.SpaceBetween) {
        Text(title,color=text,fontSize=15.sp)
        Text(if (exact) rp(amount) else amount.shortMoney(),fontWeight=bold,fontSize=21.sp,color=text)
    }
}

@Composable fun ColumnScope.Dashboard(
    month:YearMonth,date:LocalDate,plan:JSONObject?,expenses:List<JSONObject>,total:Long,today:Long,
    book:String,comparison:SpendingComparison?,shift:(Long)->Unit,edit:()->Unit,expense:(JSONObject?)->Unit,manage:()->Unit
) {
    val homeScroll = rememberLazyListState()
    var entered by remember { mutableStateOf(false) }
    var tab by rememberSaveable {mutableIntStateOf(0)}
    var all by rememberSaveable(month.toString()) {mutableStateOf(false)}
    val current=month==YearMonth.from(date)
    val days=if(current) month.lengthOfMonth()-date.dayOfMonth+1 else 0
    val salary=plan?.getLong("salary")?:0L
    val limit=plan?.getLong("amount")?:0L
    val bills=plan?.getLong("fixed_cost")?:0L
    val b=budget(limit-bills,total-today,today,days.coerceAtLeast(1))
    androidx.activity.compose.BackHandler(enabled=tab!=0 || all || !current) {
        when {tab!=0->tab=0;all->all=false;else->shift(YearMonth.from(date).getLong(java.time.temporal.ChronoField.PROLEPTIC_MONTH)-month.getLong(java.time.temporal.ChronoField.PROLEPTIC_MONTH))}
    }
    Box(Modifier.fillMaxWidth().weight(1f)) {
        AnimatedContent(
            targetState=tab,
            modifier=Modifier.fillMaxSize().clipToBounds(),
            transitionSpec={
                val direction=if(targetState>initialState) 1 else -1
                val glide=tween<IntOffset>(350,easing=CubicBezierEasing(.22f,.75f,.25f,1f))
                val enter=slideInHorizontally(glide) { width -> direction*width } +
                    fadeIn(tween(210),initialAlpha=.78f)
                val exit=slideOutHorizontally(glide) { width -> -direction*width } +
                    fadeOut(tween(300),targetAlpha=.68f)
                enter togetherWith exit
            },
            label="Halaman"
        ) { page ->
            key(month) {
                val clock=remember { Animatable(if ((page == 0 && !entered) || page == 1) 0f else 900f) }
                LaunchedEffect(page) {
                    if (page == 0) entered = true
                    if (clock.value == 0f) {
                        val duration = if (page == 1) 900 else 700
                        clock.animateTo(duration.toFloat(), tween(duration, easing = LinearEasing))
                    }
                }
                // Only the last item needs clearance. Keep the viewport behind the floating dock.
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state=if(page==0) homeScroll else rememberLazyListState(),
                    verticalArrangement=Arrangement.spacedBy(10.dp),
                    contentPadding=PaddingValues(top=5.dp,bottom=96.dp)
                ) {
                    if(page==0) {
                        item {
                            Header(clock,month,current,days,expenses.size)
                            Hero(clock,b,plan!=null,current,days,{expense(null)},edit)
                        }
                        item {
                            Row(Modifier.fillMaxWidth().arrive(clock,200).padding(start=8.dp,top=6.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text("Pengeluaran",Modifier.weight(1f),fontSize=21.sp,fontWeight=bold)
                                if(expenses.size<=4 && plan!=null) {
                                    val (track, open) = launchPoint(MaterialTheme.colorScheme.surface,20f,edit)
                                    SakuTextButton(open,modifier=track){Text("Anggaran",fontWeight=bold)}
                                }
                                if(expenses.size>4) SakuTextButton({all=!all}) { Text(if(all) "Ringkas" else "Lihat semua",fontWeight=bold) }
                            }
                        }
                        if(expenses.isEmpty()) item {
                            Box(Modifier.arrive(clock,260)) { Sheet {
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(45.dp).background(lilac,CircleShape),contentAlignment=Alignment.Center){Glyph("Belanja",chocolate)}
                                    Column {
                                        Text("Belum ada pengeluaran",fontWeight=bold)
                                        Text(if(plan==null) "Atur anggaran untuk mulai mencatat." else "Ketuk + Catat untuk menambah transaksi.",fontSize=14.sp,color=ink.copy(.65f))
                                    }
                                }
                            }
                        } }
                        itemsIndexed(if(all) expenses else expenses.take(4),key={_,tx->tx.getString("id")}) { i,tx ->
                            Box(Modifier.animateItem().arrive(clock,240+40*i.coerceAtMost(3))) {
                                Transaction(tx){expense(tx)}
                            }
                        }
                        item { Box(Modifier.arrive(clock,340)) { MonthBar(month,current,shift) } }
                    } else if(page==1) {
                        item { Box(Modifier.arrive(clock, 0)) { MonthBar(month,current,shift) } }
                        item { Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { Chart(clock,expenses,total,month,comparison) } }
                        item {
                            Sheet(Modifier.arrive(clock, 270)) {
                                if (plan == null) {
                                    Text("Belum ada anggaran bulan ini", fontWeight = bold)
                                } else {
                                    val flexible = limit - bills
                                    val over = b.balance < 0
                                    val ratio = if (flexible > 0) total.toFloat() / flexible else if (over) 1f else 0f
                                    Text(if (over) "Melebihi anggaran" else "Sisa anggaran", fontWeight = bold, fontSize = 18.sp)
                                    Text(rp(kotlin.math.abs(b.balance)), fontWeight = bold, fontSize = 28.sp)
                                    Box(Modifier.fillMaxWidth().height(10.dp).background(ink.copy(.08f), pill)) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(ratio.coerceIn(0f, 1f))
                                            .revealProgress(clock, 340)
                                            .background(if (over) orange else acid, pill))
                                    }
                                    Text(if (flexible > 0) "${(ratio * 100).roundToInt()}% terpakai dari ${rp(flexible)}"
                                        else "Tidak ada anggaran belanja fleksibel", color = ink.copy(.7f), fontSize = 14.sp)
                                    if (current) {
                                        val exceeded = b.available < 0
                                        val remaining = kotlin.math.abs(b.available)
                                        val tomorrow = b.tomorrow
                                        val stack = maxOf(remaining, tomorrow ?: 0L) >= 1_000_000L
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Metric(
                                                    if (exceeded) "Melebihi jatah hari ini" else "Bisa dipakai hari ini",
                                                    remaining, Color(0xffffeee0),
                                                    if (exceeded) Color(0xffa51d22) else chocolate,
                                                    Modifier.weight(1f), exact = true
                                                )
                                                if (!stack && tomorrow != null) {
                                                    Metric("Estimasi besok", tomorrow, lilac, chocolate, Modifier.weight(1f), exact = true)
                                                }
                                            }
                                            if (stack && tomorrow != null) {
                                                Metric("Estimasi besok", tomorrow, lilac, chocolate, Modifier.fillMaxWidth(), exact = true)
                                            }
                                        }
                                    }
                                    var expanded by rememberSaveable { mutableStateOf(false) }
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth().clip(round).rippleClick { expanded = !expanded }.padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text("Rincian anggaran", Modifier.weight(1f), fontWeight = bold)
                                        Text(if (expanded) "Tutup" else "Lihat", fontSize = 14.sp)
                                    }
                                    AnimatedVisibility(
                                        visible = expanded,
                                        enter = expandVertically(tween(320)) + fadeIn(tween(260)),
                                        exit = shrinkVertically(tween(260)) + fadeOut(tween(200))
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                            PairLine("Gaji", rp(salary))
                                            PairLine("Target tabungan", rp(salary - limit))
                                            PairLine("Batas pengeluaran", rp(limit))
                                            PairLine("Tagihan wajib", rp(bills))
                                            PairLine("Anggaran fleksibel", rp(flexible))
                                            if (current) PairLine("Pengeluaran hari ini", rp(today))
                                        }
                                    }
                                }
                                ActionPill(if(plan==null) "Atur anggaran" else "Ubah anggaran",acid,Modifier.fillMaxWidth(),edit)
                            }
                        }
                    } else {
                        item {
                            Column(Modifier.fillMaxWidth().padding(top=18.dp,bottom=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Box(Modifier.size(112.dp).clip(CircleShape).background(lilac),contentAlignment=Alignment.BottomCenter) {
                                    Buddy(Modifier.width(110.dp))
                                }
                                Text("SAKU",Modifier.padding(top=12.dp),fontSize=32.sp,fontWeight=bold)
                                Text(if(book==DEVICE) "Mode lokal · HP ini" else "Data akun lama · HP ini",color=ink.copy(.7f))
                            }
                        }
                        item { Box(Modifier.arrive(clock, 0)) { MonthBar(month,current,shift) } }
                        item {
                            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Metric("Gaji",salary,card,ink,Modifier.weight(1f))
                                Metric("Sisa belanja",b.balance,chocolate,acid,Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Metric("Target tabungan",salary-limit,lilac,chocolate,Modifier.weight(1f))
                                Metric("Pengeluaran",total,card,ink,Modifier.weight(1f))
                            }
                        }
                        item { ActionPill(if(plan==null) "Atur anggaran" else "Ubah anggaran",acid,Modifier.fillMaxWidth(),edit) }
                        item {
                            Sheet {
                                Text("Penyimpanan",fontWeight=bold,fontSize=19.sp)
                                Text("Data disimpan di HP. Buat salinan terenkripsi di Google Drive agar bisa dipulihkan saat ganti HP.",fontSize=14.sp)
                                ActionPill("Backup & pemulihan",acid,Modifier.fillMaxWidth(),manage)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom=12.dp)) { Dock(tab){tab=it} }
    }
}

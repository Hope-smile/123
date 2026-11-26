package com.planner.ui

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import com.planner.data.*
import com.planner.util.Jalali
import com.planner.util.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Bg = Color(0xFF00010A); val Card = Color(0x0BFFFFFF); val Line = Color(0x1AFFFFFF)
val Fg = Color(0xFFEEF2FF); val Muted = Color(0xFF8B93A8); val Accent = Color(0xFF5B8CFF)
val Ok = Color(0xFF3DDC97); val Warn = Color(0xFFFFB64D); val Ann = Color(0xFFFF7AB6)
val Fri = Color(0xFFFF8F8F); val Del = Color(0xFFF87171)

fun kindColor(k: String) = when (k) { "once" -> Ok; "annual" -> Warn; else -> Ann }
fun kindName(k: String) = when (k) { "once" -> "یک‌بار"; "annual" -> "سالانه"; else -> "تولد" }

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Scheduler.changed(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Color(0xFF0A0F24), onSurface = Fg)) {
                    App()
                }
            }
        }
    }
}

@Composable
fun Glass(mod: Modifier = Modifier, click: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = mod.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card)
        .border(1.dp, Line, RoundedCornerShape(16.dp))
        .let { if (click != null) it.clickable { click() } else it }
    Column(m.padding(14.dp), content = content)
}

@Composable
fun T(t: String, c: Color = Fg, sz: Int = 14, w: FontWeight? = null, mod: Modifier = Modifier, a: TextAlign? = null) =
    Text(t, color = c, fontSize = sz.sp, fontWeight = w, modifier = mod, textAlign = a)

@Composable
fun App() {
    val c = LocalContext.current
    val dao = remember { Repo.dao(c) }
    val events by dao.eventsFlow().collectAsState(emptyList())
    val slots by dao.slotsFlow().collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Event?>(null) }
    var editingSlot by remember { mutableStateOf<Slot?>(null) }

    fun io(f: () -> Unit) = scope.launch { withContext(Dispatchers.IO) { f(); Scheduler.changed(c) } }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF00010A), Color(0xFF000308), Color.Black)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> DayPage(events, slots)
                    1 -> WeekPage(slots) { editingSlot = it }
                    2 -> CalendarPage(events) { editing = it }
                    else -> NotifPage()
                }
                if (tab != 3) FloatingActionButton(
                    onClick = { if (tab == 1) editingSlot = Slot(job = "teacher", day = 0, start = 8, end = 12)
                        else editing = Event(title = "", kind = "once", jy = Jalali.today().y, jm = Jalali.today().m, jd = Jalali.today().d) },
                    containerColor = Accent, contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                ) { Text("+", fontSize = 26.sp) }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF05060F)).border(1.dp, Line)) {
                listOf("امروز", "هفته", "تقویم", "اعلان‌ها").forEachIndexed { i, n ->
                    Box(Modifier.weight(1f).clickable { tab = i }.padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        T(n, if (tab == i) Accent else Muted, 14, if (tab == i) FontWeight.Bold else null)
                    }
                }
            }
        }
        editing?.let { e ->
            EventDialog(e, onDismiss = { editing = null },
                onSave = { io { dao.saveEvent(it) }; editing = null },
                onDelete = { io { dao.deleteEvent(it) }; editing = null })
        }
        editingSlot?.let { s ->
            SlotDialog(s, onDismiss = { editingSlot = null },
                onSave = { io { dao.saveSlot(it) }; editingSlot = null },
                onDelete = { io { dao.deleteSlot(it) }; editingSlot = null })
        }
    }
}

@Composable
fun EventRow(e: Event, year: Int, click: (() -> Unit)? = null) {
    Glass(Modifier.padding(vertical = 4.dp), click) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(kindColor(e.kind)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                T(e.title, Fg, 15, FontWeight.Bold)
                if (e.note.isNotBlank()) T(e.note, Muted, 12)
            }
            val extra = if (e.kind == "once") kindName(e.kind) else "${kindName(e.kind)} · ${Jalali.yearsText(e, year)}"
            T(extra, kindColor(e.kind), 12)
        }
    }
}

@Composable
fun DayPage(events: List<Event>, slots: List<Slot>) {
    val t = Jalali.today()
    val evs = Jalali.eventsOn(events, t)
    val sh = slots.filter { it.day == Jalali.weekIdx(t) }.sortedBy { it.start }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
        item {
            T(Jalali.title(t), Fg, 20, FontWeight.Bold)
            T(Jalali.gregorian(t), Muted, 12)
            Spacer(Modifier.height(12.dp))
            T("شیفت‌های امروز", Muted, 13)
        }
        if (sh.isEmpty()) item { T("شیفتی نیست", Muted, 13, mod = Modifier.padding(8.dp)) }
        items(sh) { s ->
            val j = Jobs.of(s.job)
            Glass(Modifier.padding(vertical = 4.dp)) {
                Row { T(j.name, Fg, 15, FontWeight.Bold, Modifier.weight(1f)); T("%02d:00 – %02d:00".format(s.start, s.end), Accent, 13) }
            }
        }
        item { Spacer(Modifier.height(12.dp)); T("رویدادهای امروز", Muted, 13) }
        if (evs.isEmpty()) item { T("رویدادی نیست", Muted, 13, mod = Modifier.padding(8.dp)) }
        items(evs) { EventRow(it, t.y) }
    }
}

const val WFROM = 8
const val WTO = 22
const val PXH = 28

@Composable
fun WeekPage(slots: List<Slot>, edit: (Slot) -> Unit) {
    val t = Jalali.today(); val ti = Jalali.weekIdx(t)
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        T("برنامهٔ هفتگی", Fg, 20, FontWeight.Bold)
        T("روی هر شیفت بزنید تا ویرایش شود", Muted, 12)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(30.dp))
            Jalali.wdShort.forEachIndexed { i, d ->
                T(d, if (i == ti) Accent else if (i == 6) Fri else Muted, 13, FontWeight.Bold, Modifier.weight(1f), TextAlign.Center)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height((PXH * (WTO - WFROM)).dp)) {
                for (h in WFROM..WTO) {
                    Row(Modifier.offset(y = ((h - WFROM) * PXH).dp).fillMaxWidth()) {
                        T("%02d".format(h), Muted, 10, mod = Modifier.width(30.dp))
                        Box(Modifier.weight(1f).height(1.dp).background(Line))
                    }
                }
                Row(Modifier.fillMaxSize().padding(start = 30.dp)) {
                    for (d in 0..6) Box(Modifier.weight(1f).fillMaxHeight()) {
                        slots.filter { it.day == d }.forEach { s ->
                            val j = Jobs.of(s.job)
                            val a = s.start.coerceAtLeast(WFROM); val b = s.end.coerceAtMost(WTO)
                            if (b > a) Box(
                                Modifier.offset(y = ((a - WFROM) * PXH).dp).padding(1.dp).fillMaxWidth()
                                    .height(((b - a) * PXH).dp - 2.dp)
                                    .clip(RoundedCornerShape(6.dp)).background(j.color)
                                    .border(1.dp, Line, RoundedCornerShape(6.dp))
                                    .clickable { edit(s) },
                                contentAlignment = Alignment.Center
                            ) { T(j.name, Fg, 9, a = TextAlign.Center) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Jobs.all.forEach { j ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(j.color).border(1.dp, Line, RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(4.dp)); T(j.name, Muted, 11)
                }
            }
        }
        Spacer(Modifier.height(70.dp))
    }
}

@Composable
fun CalendarPage(events: List<Event>, edit: (Event) -> Unit) {
    val now = Jalali.today()
    var cur by remember { mutableStateOf(Jalali.D(now.y, now.m, 1)) }
    var sel by remember { mutableStateOf(now) }
    val first = Jalali.weekIdx(cur.y, cur.m, 1); val len = Jalali.monthLen(cur.y, cur.m)
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ cur = Jalali.plusMonths(cur, -1) }) { Text("‹", fontSize = 24.sp) }
                T("${Jalali.months[cur.m - 1]} ${cur.y}", Fg, 18, FontWeight.Bold, Modifier.weight(1f), TextAlign.Center)
                TextButton({ cur = Jalali.plusMonths(cur, 1) }) { Text("›", fontSize = 24.sp) }
                TextButton({ cur = Jalali.D(now.y, now.m, 1); sel = now }) { Text("امروز") }
            }
            Row(Modifier.fillMaxWidth()) {
                Jalali.wdShort.forEachIndexed { i, d -> T(d, if (i == 6) Fri else Muted, 12, mod = Modifier.weight(1f), a = TextAlign.Center) }
            }
            Spacer(Modifier.height(4.dp))
            for (r in 0 until 6) Row(Modifier.fillMaxWidth()) {
                for (cI in 0 until 7) {
                    val day = r * 7 + cI - first + 1
                    Box(Modifier.weight(1f).height(46.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..len) {
                            val dt = Jalali.D(cur.y, cur.m, day)
                            val isToday = dt == now; val isSel = dt == sel
                            val es = Jalali.eventsOn(events, dt)
                            Column(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                                    .background(if (isToday) Accent.copy(alpha = .25f) else Color.Transparent)
                                    .border(if (isSel) 1.dp else 0.dp, if (isSel) Accent else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { sel = dt },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                            ) {
                                T(day.toString(), if (cI == 6) Fri else Fg, 14)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    es.map { it.kind }.distinct().take(3).forEach {
                                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(kindColor(it)))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            T(Jalali.title(sel), Fg, 15, FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
        }
        val es = Jalali.eventsOn(events, sel)
        if (es.isEmpty()) item { T("رویدادی نیست", Muted, 13) }
        items(es) { EventRow(it, sel.y) { edit(it) } }
    }
}

@Composable
fun Stepper(label: String, v: Int, min: Int, max: Int, unit: String, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        T(label, Muted, 13, mod = Modifier.weight(1f))
        TextButton({ if (v > min) set(v - 1) }) { Text("−", fontSize = 20.sp) }
        T("$v $unit", Fg, 14, a = TextAlign.Center, mod = Modifier.widthIn(min = 56.dp))
        TextButton({ if (v < max) set(v + 1) }) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
fun NotifPage() {
    val c = LocalContext.current
    fun b(k: String, d: Boolean) = mutableStateOf(Settings.bool(c, k, d))
    fun n(k: String, d: Int) = mutableStateOf(Settings.int(c, k, d))
    var annOn by remember { b(Settings.ANN_ON, true) }; var annDays by remember { n(Settings.ANN_DAYS, 3) }
    var annHour by remember { n(Settings.ANN_HOUR, 9) }
    var wkOn by remember { b(Settings.WK_ON, true) }; var wkHours by remember { n(Settings.WK_HOURS, 2) }
    var digOn by remember { b(Settings.DIG_ON, true) }; var digHour by remember { n(Settings.DIG_HOUR, 8) }
    val scope = rememberCoroutineScope()
    fun apply() { scope.launch(Dispatchers.IO) { Scheduler.changed(c) } }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("اعلان‌ها", Fg, 20, FontWeight.Bold)
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("یادآوری مناسبت‌ها و تولدها", Fg, 15, FontWeight.Bold, Modifier.weight(1f))
                Switch(annOn, { annOn = it; Settings.put(c, Settings.ANN_ON, it); apply() })
            }
            Stepper("چند روز قبل", annDays, 0, 30, "روز") { annDays = it; Settings.put(c, Settings.ANN_DAYS, it); apply() }
            Stepper("ساعت اعلان", annHour, 0, 23, ":00") { annHour = it; Settings.put(c, Settings.ANN_HOUR, it); apply() }
        }
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("یادآوری شیفت", Fg, 15, FontWeight.Bold, Modifier.weight(1f))
                Switch(wkOn, { wkOn = it; Settings.put(c, Settings.WK_ON, it); apply() })
            }
            Stepper("چند ساعت قبل از شروع", wkHours, 0, 24, "ساعت") { wkHours = it; Settings.put(c, Settings.WK_HOURS, it); apply() }
        }
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("خلاصهٔ روزانه", Fg, 15, FontWeight.Bold, Modifier.weight(1f))
                Switch(digOn, { digOn = it; Settings.put(c, Settings.DIG_ON, it); apply() })
            }
            Stepper("ساعت اعلان", digHour, 0, 23, ":00") { digHour = it; Settings.put(c, Settings.DIG_HOUR, it); apply() }
        }
        T("هر اعلان فقط یک بار نمایش داده می‌شود و بعد از ری‌استارت گوشی هم فعال می‌ماند.", Muted, 12)
    }
}

@Composable
fun Chips(items: List<Pair<String, String>>, sel: String, color: (String) -> Color = { Accent }, pick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (id, name) ->
            val on = id == sel
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) color(id).copy(alpha = .3f) else Card)
                .border(1.dp, if (on) color(id) else Line, RoundedCornerShape(20.dp))
                .clickable { pick(id) }.padding(horizontal = 12.dp, vertical = 6.dp)) { T(name, Fg, 13) }
        }
    }
}

@Composable
fun NumField(label: String, v: Int, w: Dp = 70.dp, set: (Int) -> Unit) {
    var s by remember(v) { mutableStateOf(v.toString()) }
    OutlinedTextField(s, { s = it; it.toIntOrNull()?.let(set) }, label = { Text(label, fontSize = 11.sp) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(w))
}
typealias Dp = androidx.compose.ui.unit.Dp

@Composable
fun EventDialog(e0: Event, onDismiss: () -> Unit, onSave: (Event) -> Unit, onDelete: (Event) -> Unit) {
    var e by remember { mutableStateOf(e0) }
    val ok = e.title.isNotBlank() && e.jm in 1..12 && e.jd in 1..31
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color(0xFF0A0F24),
        title = { T(if (e0.id == 0L) "رویداد جدید" else "ویرایش رویداد", Fg, 17, FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(e.title, { e = e.copy(title = it) }, label = { Text("عنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Chips(listOf("once" to "یک‌بار", "annual" to "سالانه", "birthday" to "تولد"), e.kind, ::kindColor) { e = e.copy(kind = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NumField(if (e.kind == "birthday") "سال تولد" else "سال", e.jy, 90.dp) { e = e.copy(jy = it) }
                    NumField("ماه", e.jm) { e = e.copy(jm = it) }
                    NumField("روز", e.jd) { e = e.copy(jd = it) }
                }
                if (e.jm in 1..12) T("${e.jd} ${Jalali.months[e.jm - 1]}", Muted, 12)
                OutlinedTextField(e.note, { e = e.copy(note = it) }, label = { Text("یادداشت") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton({ if (ok) onSave(e) }) { Text("ذخیره") } },
        dismissButton = {
            Row {
                if (e0.id != 0L) TextButton({ onDelete(e0) }) { Text("حذف", color = Del) }
                TextButton(onDismiss) { Text("انصراف") }
            }
        })
}

@Composable
fun SlotDialog(s0: Slot, onDismiss: () -> Unit, onSave: (Slot) -> Unit, onDelete: (Slot) -> Unit) {
    var s by remember { mutableStateOf(s0) }
    val ok = s.start in 0..23 && s.end in 1..24 && s.end > s.start
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color(0xFF0A0F24),
        title = { T(if (s0.id == 0L) "شیفت جدید" else "ویرایش شیفت", Fg, 17, FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chips(Jobs.all.map { it.id to it.name }, s.job, { Jobs.of(it).color.copy(alpha = 1f).let { c -> if (c == Color(0xFF041A10)) Ok else if (it == "observ") Accent else Ann } }) { s = s.copy(job = it) }
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Chips(Jalali.wdShort.indices.map { it.toString() to Jalali.wdShort[it] }, s.day.toString()) { s = s.copy(day = it.toInt()) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("شروع", s.start) { s = s.copy(start = it) }
                    NumField("پایان", s.end) { s = s.copy(end = it) }
                }
            }
        },
        confirmButton = { TextButton({ if (ok) onSave(s) }) { Text("ذخیره") } },
        dismissButton = {
            Row {
                if (s0.id != 0L) TextButton({ onDelete(s0) }) { Text("حذف", color = Del) }
                TextButton(onDismiss) { Text("انصراف") }
            }
        })
}

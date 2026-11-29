package ir.konkur.coach

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate

fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
fun Int.fa() = toString().fa()
fun pickTime(c: Context, cur: Int, set: (Int) -> Unit) =
    TimePickerDialog(c, { _, h, m -> set(h * 60 + m) }, cur / 60, cur % 60, true).show()

val Indigo = Color(0xFF5B5BD6)
val Violet = Color(0xFF8E6CF0)
val WD = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(primary = Indigo, secondary = Color(0xFFFF8A4C), background = Color(0xFFF5F6FB),
        surface = Color(0xFFF5F6FB), primaryContainer = Color(0xFFE6E4FF), secondaryContainer = Color(0xFFE6E4FF)),
    content = content)

@Composable
fun Pane(modifier: Modifier = Modifier, full: Boolean = true, content: @Composable ColumnScope.() -> Unit) = Card(
    modifier = if (full) modifier.fillMaxWidth() else modifier, shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)
) { Column(Modifier.padding(14.dp), content = content) }

@Composable
fun Hero(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Indigo, Violet)), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).padding(20.dp),
    content = content)

@Composable
fun Footer() = Text("سازنده: مهدی آرام", Modifier.fillMaxWidth().padding(6.dp), textAlign = TextAlign.Center, fontSize = 11.sp)

@Composable
fun RowScope.Stat(e: String, t: String, v: String) = Pane(Modifier.weight(1f), false) {
    Text(e, fontSize = 20.sp); Text(t, fontSize = 11.sp); Text(v, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

@Composable
fun ChipRow(items: List<String>, sel: String, on: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { FilterChip(it == sel, { on(it) }, { Text(it) }) }
    }

@Composable
fun PTime(key: String, def: Int, label: String, ch: () -> Unit) {
    val c = LocalContext.current; val p = Store.p(c)
    var v by remember { mutableIntStateOf(p.getInt(key, def)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        FilledTonalButton({ pickTime(c, v) { v = it; p.edit().putInt(key, it).apply(); ch() } }) { Text(hm(v)) }
    }
}

@Composable
fun PStep(key: String, def: Int, label: String, unit: String, min: Int, max: Int, step: Int, ch: () -> Unit) {
    val p = Store.p(LocalContext.current)
    var v by remember { mutableIntStateOf(p.getInt(key, def)) }
    fun set(x: Int) { v = x; p.edit().putInt(key, x).apply(); ch() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton({ set((v - step).coerceAtLeast(min)) }, Modifier.size(38.dp), contentPadding = PaddingValues(0.dp)) { Text("−") }
        Text("${v.fa()} $unit", Modifier.widthIn(min = 70.dp), textAlign = TextAlign.Center)
        OutlinedButton({ set((v + step).coerceAtMost(max)) }, Modifier.size(38.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
    }
}

@Composable
fun PSwitch(key: String, def: Boolean, label: String, ch: () -> Unit) {
    val p = Store.p(LocalContext.current)
    var v by remember { mutableStateOf(p.getBoolean(key, def)) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(v, { v = it; p.edit().putBoolean(key, it).apply(); ch() })
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AppTheme { Surface(Modifier.fillMaxSize()) { App() } }
            }
        }
    }
}

@Composable
fun App() {
    val c = LocalContext.current
    var ready by remember { mutableStateOf(Store.p(c).getBoolean("ready", false)) }
    if (!ready) Onboarding { ready = true } else Home()
}

@Composable
fun SetupForm() {
    val c = LocalContext.current; val p = Store.p(c)
    LaunchedEffect(Unit) {
        val e = p.edit()
        if (!p.contains("exam")) e.putString("exam", LocalDate.now().plusDays(200).toString())
        if (!p.contains("grade")) e.putString("grade", "دوازدهم").putString("track", "هنرستان کامپیوتر")
        e.apply()
    }
    var name by remember { mutableStateOf(p.getString("name", "") ?: "") }
    var days by remember { mutableStateOf(if (p.contains("exam")) Store.daysLeft(c).toString() else "200") }
    var grade by remember { mutableStateOf(PlanStore.grade(c)) }
    var track by remember { mutableStateOf(PlanStore.track(c)) }
    var konkur by remember { mutableStateOf(PlanStore.konkur(c)) }
    Column {
        OutlinedTextField(name, { name = it.take(20); p.edit().putString("name", name.trim()).apply() }, label = { Text("اسم کوچکت چیه؟") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(days, { days = it.filter(Char::isDigit).take(3); p.edit().putString("exam", LocalDate.now().plusDays(days.toLongOrNull() ?: 0).toString()).apply() },
            label = { Text("چند روز تا آزمون/کنکور مانده؟ (هر روز خودکار کم می‌شود)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Text("پایه", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
        ChipRow(Curriculum.GRADES, grade) {
            grade = it
            track = if (Curriculum.tracksFor(it).isEmpty()) "" else if (track.isBlank()) "تجربی" else track
            p.edit().putString("grade", it).putString("track", track).apply()
        }
        if (Curriculum.tracksFor(grade).isNotEmpty()) {
            Text("رشته", fontWeight = FontWeight.Bold)
            ChipRow(Curriculum.TRACKS, track) { track = it; p.edit().putString("track", it).apply() }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("کنکوری هستم (اهداف و وزن دروس بر اساس کنکور)", Modifier.weight(1f))
            Switch(konkur, { konkur = it; p.edit().putBoolean("konkur", it).apply() })
        }
        if (konkur) Text("برای کنکور، رشتهٔ تجربی یا انسانی را انتخاب کن (برای مقطع ۷ تا ۹ رشته نیست؛ پایه را روی دهم یا بالاتر بگذار).", fontSize = 11.sp)
    }
}

@Composable
fun RingPicker() {
    val c = LocalContext.current; val p = Store.p(c)
    var label by remember { mutableStateOf(if (p.getString("ring", null) == null) "پیش‌فرض" else "انتخاب‌شده") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION")
        val u = r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (r.resultCode == android.app.Activity.RESULT_OK) { p.edit().putString("ring", u?.toString()).apply(); label = if (u == null) "پیش‌فرض" else "انتخاب‌شده" }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("صدای زنگ: $label", Modifier.weight(1f))
        FilledTonalButton({
            launcher.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false))
        }) { Text("انتخاب") }
    }
}

@Composable
fun DaysPicker(ch: () -> Unit) {
    val p = Store.p(LocalContext.current)
    var days by remember { mutableStateOf(p.getString("days", "0123456") ?: "0123456") }
    Text("آلارم جلسه‌ها در این روزها تکرار شود", fontSize = 12.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        WD.forEachIndexed { i, n ->
            FilterChip(i.toString() in days, {
                days = if (i.toString() in days) days.replace(i.toString(), "") else days + i
                p.edit().putString("days", days).apply(); ch()
            }, { Text(n) })
        }
    }
}

@Composable
fun TimeForm(ch: () -> Unit) {
    val c = LocalContext.current
    var rev by remember { mutableIntStateOf(0) }
    val bump = { rev++; ch() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PTime("wake", 390, "ساعت بیداری", bump); PTime("sleep", 1350, "ساعت خواب", bump)
        PSwitch("school_on", true, "مدرسه دارم (شنبه تا چهارشنبه)", bump)
        PTime("ss", 450, "شروع مدرسه", bump); PTime("se", 780, "پایان مدرسه", bump)
        PSwitch("act_on", false, "کلاس یا فعالیت شخصی دارم", bump)
        PTime("as", 1020, "شروع کلاس/فعالیت", bump); PTime("ae", 1110, "پایان کلاس/فعالیت", bump)
        PStep("goal", 4, "هدف مطالعهٔ روزانه", "ساعت", 1, 12, 1, bump)
        PStep("len", 45, "طول هر جلسه", "دقیقه", 20, 90, 5, bump)
        PStep("brk", 10, "استراحت بین درس‌ها", "دقیقه", 5, 30, 5, bump)
        PStep("pre", 10, "هشدار قبل از شروع (۰ = خاموش)", "دقیقه", 0, 15, 5, bump)
        PSwitch("alarms_on", true, "آلارم جلسه‌ها", bump)
        PSwitch("sleep_alarm", true, "آلارم خواب و بیداری", bump)
        PSwitch("goal_alarm", true, "یادآوری هدف روزانه", bump)
        DaysPicker(bump)
        RingPicker()
        val cs = remember(rev) { PlanStore.cap(c, 0) }; val co = remember(rev) { PlanStore.cap(c, 5) }
        val goal = remember(rev) { Store.p(c).getInt("goal", 4) * 60 }
        Text("ظرفیت واقعی مطالعه: روز مدرسه ${fmt(cs)}، روز تعطیل ${fmt(co)}", fontSize = 12.sp)
        if (goal > maxOf(cs, co)) Text("هدفت از ظرفیت بیشتر است؛ برنامه خودش واقع‌بینانه می‌چیند.", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun Onboarding(done: () -> Unit) {
    val c = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(Store.p(c).getString("name", "") ?: "") }
    Column(Modifier.fillMaxSize()) {
        Hero { Text("مربی مطالعه 👋", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold); Text(if (step == 0) "اول خودت و پایه‌ات را معرفی کن" else "ساعت‌های روزت را بگو تا برنامه بچینم", color = Color.White.copy(alpha = 0.85f)) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            if (step == 0) SetupForm() else TimeForm {}
            Button({
                if (step == 0) { name = Store.p(c).getString("name", "") ?: ""; if (name.isNotBlank()) step = 1 }
                else {
                    Store.p(c).edit().putBoolean("ready", true).apply()
                    PlanStore.rebuild(c); Store.scheduleAll(c); done()
                }
            }, Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (step == 0) "بعدی" else "ساخت برنامه") }
            if (step == 0) Text("برای ادامه اسمت را وارد کن.", fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Footer()
    }
}

@Composable
fun Home() {
    var tab by remember { mutableIntStateOf(0) }
    val items = listOf("🏠" to "خانه", "🗓" to "برنامه من", "⏱" to "تایمر", "🧠" to "مشاور", "👤" to "پروفایل")
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        Column {
            Footer()
            NavigationBar(containerColor = Color.White) {
                items.forEachIndexed { i, it -> NavigationBarItem(tab == i, { tab = i }, { Text(it.first, fontSize = 20.sp) }, label = { Text(it.second, fontSize = 10.sp) }) }
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeTab { tab = it }
                1 -> PlanTab()
                2 -> TimerTab()
                3 -> AdvisorTab()
                else -> ProfileTab()
            }
        }
    }
}

@Composable
fun HomeTab(go: (Int) -> Unit) {
    val c = LocalContext.current
    val today = remember { PlanStore.todaySessions(c) }
    val nm = nowMin()
    val planned = today.filter { it.status != 2 }.sumOf { it.end - it.start }
    val doneM = today.filter { it.status == 1 }.sumOf { it.end - it.start }
    val next = today.firstOrNull { it.status == 0 && it.end > nm }
    val (jy, jm, jd) = jalali(LocalDate.now())
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hero {
            Text("سلام ${Store.who(c)} 👋", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("${jd.fa()} ${MONTHS[jm - 1]} ${jy.fa()}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Text(Store.daysLeft(c).fa(), fontSize = 60.sp, color = Color.White, fontWeight = FontWeight.Bold)
                Text("  روز تا ${if (PlanStore.konkur(c)) "کنکور" else "آزمون"}", color = Color.White, modifier = Modifier.padding(bottom = 14.dp))
            }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("📚", "مطالعهٔ امروز", fmt(planned)); Stat("🕊", "زمان آزاد", fmt(PlanStore.freeToday(c))); Stat("🔥", "زنجیره", "${Store.streak(c).fa()} روز")
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (next != null) Pane {
                Text("جلسهٔ بعدی", fontSize = 12.sp)
                Text(next.subject, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${hm(next.start)} – ${hm(next.end)}  (${fmt(next.end - next.start)})")
                Button({ Store.startTimer(c, next.subject, next.end - next.start); go(2) }, Modifier.padding(top = 8.dp)) { Text("شروع تایمر") }
            } else Pane { Text(if (today.isEmpty()) "برای امروز جلسه‌ای نیست؛ روز استراحت یا بیرون از ساعت‌های آزاد." else "جلسه‌های امروز تمام شد 🎉") }
            Pane {
                Text("اجرای امروز: ${(doneM * 100 / planned.coerceAtLeast(1)).fa()}٪", fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { doneM / planned.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            GameHome()
            OutlinedButton({ go(3) }, Modifier.fillMaxWidth()) { Text("😮‍💨 امروز خسته‌ام") }
        }
    }
}

@Composable
fun PlanTab() {
    val c = LocalContext.current
    var mode by remember { mutableIntStateOf(0) }
    var rev by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(0) }
    fun apply() { Store.scheduleAll(c); rev++ }
    Column(Modifier.fillMaxSize()) {
        Hero {
            Text("برنامهٔ من", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(mode == 0, { mode = 0 }, { Text("برنامهٔ هفتگی") }); FilterChip(mode == 1, { mode = 1 }, { Text("دروس") })
            }
        }
        if (mode == 0) {
            val all = remember(rev) { PlanStore.sessions(c) }
            val todayE = LocalDate.now().toEpochDay()
            val list = all.filter { it.day == todayE + sel }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..6).forEach { k ->
                    val d = LocalDate.now().plusDays(k.toLong())
                    FilterChip(sel == k, { sel = k }, { Text(WD[(d.dayOfWeek.value + 1) % 7] + " " + jalali(d).third.fa()) })
                }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                if (list.isEmpty()) item { Text("برای این روز جلسه‌ای نیست.") }
                itemsIndexed(list) { i, s ->
                    Pane(Modifier.padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (s.day == todayE) Checkbox(s.status == 1, { PlanStore.setDone(c, s, it); apply() })
                            Column(Modifier.weight(1f)) {
                                Text(s.subject, fontWeight = FontWeight.Bold)
                                Text("${hm(s.start)} – ${hm(s.end)} (${fmt(s.end - s.start)})" + if (s.status == 2) "  ⏭ جا ماند" else "", fontSize = 12.sp)
                            }
                            if (s.status == 0) {
                                TextButton({ if (i > 0) { PlanStore.swap(c, list[i - 1], s); apply() } }) { Text("↑") }
                                TextButton({ if (i < list.lastIndex) { PlanStore.swap(c, s, list[i + 1]); apply() } }) { Text("↓") }
                                TextButton({ PlanStore.delete(c, s); apply() }) { Text("✕") }
                            }
                        }
                    }
                }
                item {
                    Button({ PlanStore.rebuild(c); apply() }, Modifier.fillMaxWidth().padding(vertical = 12.dp)) { Text("بازچینی خودکار برنامه") }
                    Text("جلسه‌ای که انجام ندهی «جا می‌ماند» و برنامه خودش آن را در روزهای بعد جبران می‌کند.", fontSize = 11.sp)
                }
            }
        } else CoursesPane { apply() }
    }
}

@Composable
fun ColumnScope.CoursesPane(applied: () -> Unit) {
    val c = LocalContext.current
    var rev by remember { mutableIntStateOf(0) }
    var newName by remember { mutableStateOf("") }
    val cs = remember(rev) { PlanStore.courses(c) }
    val lv = listOf("ضعیف", "متوسط", "قوی")
    LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
        item {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newName, { newName = it.take(40) }, label = { Text("افزودن درس") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button({ if (newName.isNotBlank()) { PlanStore.addCustom(c, newName.trim()); newName = ""; rev++ } }) { Text("افزودن") }
            }
            Button({ PlanStore.rebuild(c); applied() }, Modifier.fillMaxWidth()) { Text("اعمال تغییرات و ساخت دوبارهٔ برنامه") }
        }
        itemsIndexed(cs) { _, k ->
            Pane(Modifier.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(k.name, fontWeight = FontWeight.Bold); Text(k.group, fontSize = 11.sp) }
                    Switch(k.on, { PlanStore.setCourse(c, k.copy(on = it)); rev++ })
                }
                if (k.on) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("اهمیت", fontSize = 12.sp)
                    OutlinedButton({ PlanStore.setCourse(c, k.copy(imp = (k.imp - 1).coerceAtLeast(1))); rev++ }, Modifier.size(34.dp), contentPadding = PaddingValues(0.dp)) { Text("−") }
                    Text(k.imp.fa())
                    OutlinedButton({ PlanStore.setCourse(c, k.copy(imp = (k.imp + 1).coerceAtMost(5))); rev++ }, Modifier.size(34.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
                    FilledTonalButton({ PlanStore.setCourse(c, k.copy(lvl = (k.lvl + 1) % 3)); rev++ }) { Text(lv[k.lvl]) }
                    var al by remember(k.name) { mutableStateOf(Store.p(c).getBoolean("al_" + k.name, true)) }
                    TextButton({ al = !al; Store.p(c).edit().putBoolean("al_" + k.name, al).apply() }) { Text(if (al) "🔔" else "🔕") }
                    if (k.group == "افزوده‌شده") TextButton({ PlanStore.removeCustom(c, k.name); rev++ }) { Text("حذف") }
                }
            }
        }
    }
}

@Composable
fun TimerTab() {
    val c = LocalContext.current; val p = Store.p(c)
    val names = remember { PlanStore.courses(c).filter { it.on }.map { it.name } }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tick by remember { mutableIntStateOf(0) }
    var subject by remember { mutableStateOf(names.firstOrNull() ?: "") }
    var min by remember { mutableStateOf("") }
    var lazy by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) }
    var swSeg by remember { mutableLongStateOf(0L) }
    var swAcc by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val refresh = tick
    val end = p.getLong("t_end", 0L)
    val paused = p.getLong("t_pause", 0L) != 0L
    val over = end != 0L && !paused && now >= end
    LaunchedEffect(over) { if (over) { Store.finishTimer(c); tick = refresh + 1 } }
    val kind = p.getInt("t_kind", 0)
    Column(Modifier.fillMaxSize()) {
        Hero {
            Text("تایمر مطالعه", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("مطالعهٔ مفید امروز: ${fmt(Store.total(c, Store.day()))}  |  استراحت: ${fmt(p.getInt("brk_" + Store.day(), 0))}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            if (end != 0L && !over) {
                val s = ((if (paused) end - p.getLong("t_pause", 0L) else end - now) / 1000).toInt().coerceAtLeast(0)
                Text(if (kind == 1) "☕ استراحت" else (p.getString("t_sub", "") ?: ""), fontSize = 20.sp)
                Text("%02d:%02d".format(s / 60, s % 60).fa(), fontSize = 72.sp, fontWeight = FontWeight.Bold, color = Indigo)
                Text(if (paused) "⏸ متوقف شده" else "با بستن برنامه هم آلارم پایان زنگ می‌خورد", fontSize = 12.sp)
                Row(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp)) {
                    Button({ if (paused) Store.resumeTimer(c) else Store.pauseTimer(c); tick = refresh + 1 }) { Text(if (paused) "ادامه" else "توقف") }
                    OutlinedButton({ Store.finishTimer(c); tick = refresh + 1 }) { Text(if (kind == 1) "پایان استراحت" else "پایان و ثبت") }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == 0, { mode = 0 }, { Text("پومودورو") }); FilterChip(mode == 1, { mode = 1 }, { Text("کرنومتر آزاد") })
                }
                Text("${Store.who(c)}، کدوم درس رو می‌خوای بخونی؟", Modifier.padding(top = 12.dp), fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton({ menu = true }) { Text(subject.ifBlank { "انتخاب درس" }) }
                    DropdownMenu(menu, { menu = false }) { names.forEach { n -> DropdownMenuItem({ Text(n) }, { subject = n; menu = false }) } }
                }
                if (mode == 0) {
                    ChipRow(listOf("25", "45", "60"), min) { min = it; lazy = false }
                    OutlinedTextField(min, { min = it.filter(Char::isDigit).take(3); lazy = false }, label = { Text("چند دقیقه وقت می‌ذاری؟") })
                    if (lazy) Text("${Store.who(c)}، زمان رو وارد نکردی؛ امروز تنبلی کردی! 😴", color = MaterialTheme.colorScheme.error)
                    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                        Button({
                            val m = min.toIntOrNull() ?: 0
                            if (m <= 0 || subject.isBlank()) lazy = true else { Store.startTimer(c, subject, m); tick = refresh + 1 }
                        }) { Text("شروع") }
                        OutlinedButton({ Store.startTimer(c, "استراحت", p.getInt("brk", 10), 1); tick = refresh + 1 }) { Text("☕ استراحت ${p.getInt("brk", 10).fa()} دقیقه‌ای") }
                    }
                } else {
                    val e = ((swAcc + (if (swSeg > 0) now - swSeg else 0L)) / 1000).toInt()
                    Text("%02d:%02d".format(e / 60, e % 60).fa(), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Indigo)
                    if (swSeg == 0L && swAcc == 0L) Button({ if (subject.isNotBlank()) swSeg = System.currentTimeMillis() }) { Text("شروع") }
                    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ if (swSeg > 0) { swAcc += System.currentTimeMillis() - swSeg; swSeg = 0L } else swSeg = System.currentTimeMillis() }) { Text(if (swSeg > 0) "توقف" else "ادامه") }
                        OutlinedButton({
                            val tot = swAcc + (if (swSeg > 0) System.currentTimeMillis() - swSeg else 0L)
                            Store.addLog(c, subject, (tot / 60000).toInt()); swSeg = 0L; swAcc = 0L
                        }) { Text("پایان و ثبت") }
                    }
                }
            }
        }
    }
}

@Composable
fun AdvisorTab() {
    val c = LocalContext.current
    var msg by remember { mutableStateOf("") }
    val pr = Store.p(c)
    val sleepH = (1440 - pr.getInt("sleep", 1350) + pr.getInt("wake", 390))
    val studyM = PlanStore.todaySessions(c).filter { it.status != 2 }.sumOf { it.end - it.start }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hero { Text("مشاور هوشمند 🧠", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Pane {
                Text("${Store.who(c)}، امروز چند ساعت می‌تونی بخونی؟", fontWeight = FontWeight.Bold)
                Text("برنامهٔ همین امروز را بر اساس اولویت درس‌ها کم می‌کنم.", fontSize = 12.sp)
                ChipRow(listOf("۰", "۱", "۲", "۳", "۴", "۵", "۶"), "") { h ->
                    PlanStore.setTired(c, h.map { it - '۰' }.joinToString("").toInt()); msg = "برنامهٔ امروز بازچینی شد ✅"
                }
                if (msg.isNotBlank()) Text(msg, color = Indigo)
            }
            Pane {
                Text("جلسه‌های جامانده", fontWeight = FontWeight.Bold)
                Button({ PlanStore.sync(c); PlanStore.rebuild(c); Store.scheduleAll(c); msg = "برنامه دوباره چیده شد ✅" }, Modifier.padding(top = 6.dp)) { Text("بازچینی خودکار") }
            }
            Pane {
                Text("تعادل خواب و مطالعه", fontWeight = FontWeight.Bold)
                Text("مدت خواب: ${fmt(sleepH)} | مطالعهٔ امروز: ${fmt(studyM)}")
                Text(if (sleepH < 420) "⚠️ کمتر از ۷ ساعت می‌خوابی؛ کم‌خوابی تمرکز را پایین می‌آورد." else "خوابت مناسب است 👍", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ProfileTab() {
    val c = LocalContext.current
    var done by remember { mutableStateOf(false) }
    val y = Store.total(c, Store.day(1))
    val week = (6L downTo 0L).map { Store.total(c, Store.day(it)) }
    val mx = week.max().coerceAtLeast(1)
    val pl = PlanStore.todaySessions(c).filter { it.status != 2 }.sumOf { it.end - it.start }
    val dn = PlanStore.todaySessions(c).filter { it.status == 1 }.sumOf { it.end - it.start }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Hero { Text("پروفایل و گزارش‌ها", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Pane {
                Text("گزارش امروز", fontWeight = FontWeight.Bold)
                Text(Store.summary(c), Modifier.padding(vertical = 4.dp))
                Text("دیروز: ${fmt(y)}  |  🔥 زنجیره: ${Store.streak(c).fa()} روز  |  اجرای برنامه: ${(dn * 100 / pl.coerceAtLeast(1)).fa()}٪", fontSize = 12.sp)
                Text("۷ روز اخیر (ساعت)", Modifier.padding(top = 12.dp), fontSize = 12.sp)
                Row(Modifier.fillMaxWidth().height(120.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
                    week.forEach { m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text((m / 60).fa(), fontSize = 10.sp)
                            Box(Modifier.fillMaxWidth().height((m * 90 / mx).coerceAtLeast(2).dp).background(Indigo, RoundedCornerShape(6.dp)))
                        }
                    }
                }
                Store.log(c, Store.day()).forEach { Text("• ${it.key}: ${fmt(it.value)}", fontSize = 12.sp) }
                (Store.p(c).getString("part_" + Store.day(), "") ?: "").split("|").filter { it.isNotBlank() }.forEach { Text("◐ نیمه‌تمام — $it", fontSize = 12.sp) }
                Text("استراحت امروز: ${fmt(Store.p(c).getInt("brk_" + Store.day(), 0))}", fontSize = 12.sp)
            }
            GameReport()
            Pane { SetupForm() }
            Pane { TimeForm { done = false } }
            Button({ PlanStore.rebuild(c); Store.scheduleAll(c); done = true }, Modifier.fillMaxWidth()) { Text("اعمال تغییرات و ساخت دوبارهٔ برنامه") }
            if (done) Text("برنامه و آلارم‌ها به‌روز شد ✅", color = Indigo)
            Text("برای اینکه گوشی (شیائومی، سامسونگ و...) آلارم‌ها را نبندد، بهینه‌سازی باتری را برای این برنامه خاموش کن.", fontSize = 12.sp)
            OutlinedButton({ c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text("باز کردن تنظیمات باتری") }
        }
    }
}

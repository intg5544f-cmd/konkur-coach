package ir.konkur.coach

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit

fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
fun Int.fa() = toString().fa()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33)
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme { Surface(Modifier.fillMaxSize()) { App() } }
            }
        }
    }
}

@Composable
fun App() {
    val c = LocalContext.current
    var ready by remember { mutableStateOf(Store.p(c).getBoolean("ready", false)) }
    if (!ready) Onboarding { ready = true } else Home { ready = false }
}

@Composable
fun Onboarding(done: () -> Unit) {
    val c = LocalContext.current
    var hours by remember { mutableStateOf("5") }
    var days by remember { mutableStateOf("200") }
    val levels = remember { mutableStateListOf(*Array(SUBJECTS.size) { 1 }) }
    val names = listOf("ضعیف", "متوسط", "قوی", "حذف")
    LazyColumn(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding()) {
        item {
            Text("خوش آمدی 👋", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("هنرستان کامپیوتر؛ دروس عمومی، تخصصی و شایستگی", Modifier.padding(bottom = 12.dp))
            OutlinedTextField(hours, { hours = it.filter(Char::isDigit).take(2) }, label = { Text("ساعت مطالعهٔ روزانه") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(days, { days = it.filter(Char::isDigit).take(3) }, label = { Text("چند روز تا امتحان/کنکور مانده؟") }, modifier = Modifier.fillMaxWidth())
            Text("سطح هر درس (برای تغییر لمس کن؛ درس‌های لازم‌نداشته را «حذف» کن)", Modifier.padding(top = 14.dp, bottom = 6.dp))
        }
        itemsIndexed(SUBJECTS) { i, s ->
            if (i == 0 || SUBJECTS[i - 1].group != s.group)
                Text("دروس ${s.group}", Modifier.padding(top = 10.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, Modifier.weight(1f))
                FilledTonalButton({ levels[i] = (levels[i] + 1) % 4 }) { Text(names[levels[i]]) }
            }
        }
        item {
            Button({
                Store.p(c).edit().putInt("hours", (hours.toIntOrNull() ?: 5).coerceIn(1, 16))
                    .putString("exam", LocalDate.now().plusDays(days.toLongOrNull() ?: 200).toString())
                    .putString("levels", levels.joinToString(",")).putBoolean("ready", true).apply()
                Store.scheduleAll(c); done()
            }, Modifier.fillMaxWidth().padding(vertical = 16.dp)) { Text("ساخت برنامه") }
        }
    }
}

@Composable
fun Home(reset: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val items = listOf("📅" to "امروز", "⏱" to "تایمر", "📊" to "گزارش", "⚙️" to "تنظیمات")
    Scaffold(bottomBar = {
        NavigationBar {
            items.forEachIndexed { i, it -> NavigationBarItem(tab == i, { tab = i }, { Text(it.first) }, label = { Text(it.second) }) }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> Today { tab = 1 }
                1 -> TimerTab()
                2 -> Report()
                else -> SettingsTab(reset)
            }
        }
    }
}

@Composable
fun Today(goTimer: () -> Unit) {
    val c = LocalContext.current; val p = Store.p(c)
    val exam = LocalDate.parse(p.getString("exam", LocalDate.now().toString()))
    val left = ChronoUnit.DAYS.between(LocalDate.now(), exam).toInt().coerceAtLeast(0)
    val lv = (p.getString("levels", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        .let { if (it.size == SUBJECTS.size) it else List(SUBJECTS.size) { 1 } }
    val blocks = Planner.plan(p.getInt("hours", 5) * 60, lv, left)
    val log = Store.log(c, Store.day())
    val total = blocks.sumOf { it.minutes }.coerceAtLeast(1)
    val done = blocks.sumOf { minOf(log[it.subject] ?: 0, it.minutes) }
    val (jy, jm, jd) = jalali(LocalDate.now())
    LazyColumn(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding()) {
        item {
            Text("${jd.fa()} ${MONTHS[jm - 1]} ${jy.fa()}", fontSize = 13.sp)
            Text("${left.fa()} روز مانده", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("پیشرفت امروز: ${(done * 100 / total).fa()}٪", Modifier.padding(top = 4.dp))
            LinearProgressIndicator(progress = { done / total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
        }
        itemsIndexed(blocks) { _, b ->
            val d = log[b.subject] ?: 0
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.subject, fontWeight = FontWeight.Bold)
                        Text("${fmt(d)} از ${fmt(b.minutes)}" + if (d >= b.minutes) " ✅" else "", fontSize = 12.sp)
                    }
                    Button({ Store.startTimer(c, b.subject, b.minutes); goTimer() }) { Text("شروع") }
                }
            }
        }
    }
}

@Composable
fun TimerTab() {
    val c = LocalContext.current; val p = Store.p(c)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tick by remember { mutableIntStateOf(0) }
    var subject by remember { mutableStateOf(SUBJECTS[0].name) }
    var min by remember { mutableStateOf("25") }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val refresh = tick
    val end = p.getLong("t_end", 0L)
    val over = end != 0L && now >= end
    LaunchedEffect(over) { if (over) { Store.finishTimer(c); tick = refresh + 1 } }
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        if (end != 0L && !over) {
            val s = ((end - now) / 1000).toInt().coerceAtLeast(0)
            Text(p.getString("t_sub", "") ?: "", fontSize = 20.sp)
            Text("%02d:%02d".format(s / 60, s % 60).fa(), fontSize = 72.sp, fontWeight = FontWeight.Bold)
            Text("با بستن برنامه هم آلارم پایان زنگ می‌خورد", fontSize = 12.sp)
            Button({ Store.finishTimer(c); tick = refresh + 1 }, Modifier.padding(top = 16.dp)) { Text("توقف و ثبت زمان خوانده‌شده") }
        } else {
            Text("تایمر درس", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.padding(top = 16.dp)) {
                OutlinedButton({ menu = true }) { Text(subject) }
                DropdownMenu(menu, { menu = false }) {
                    SUBJECTS.forEach { s -> DropdownMenuItem({ Text(s.name) }, { subject = s.name; menu = false }) }
                }
            }
            OutlinedTextField(min, { min = it.filter(Char::isDigit).take(3) }, label = { Text("مدت (دقیقه)") }, modifier = Modifier.padding(vertical = 12.dp))
            Button({ Store.startTimer(c, subject, (min.toIntOrNull() ?: 25).coerceAtLeast(1)); tick = refresh + 1 }) { Text("شروع") }
        }
    }
}

@Composable
fun Report() {
    val c = LocalContext.current
    val y = Store.total(c, Store.day(1))
    val week = (6L downTo 0L).map { Store.total(c, Store.day(it)) }
    val mx = week.max().coerceAtLeast(1)
    LazyColumn(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding()) {
        item {
            Text("گزارش امروز", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(Store.summary(c), Modifier.padding(vertical = 8.dp), fontSize = 17.sp)
            Text("دیروز: ${fmt(y)}   |   🔥 رکورد پیاپی: ${Store.streak(c).fa()} روز")
            Text("نمودار ۷ روز اخیر (عدد بالای ستون: ساعت)", Modifier.padding(top = 20.dp, bottom = 8.dp), fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(130.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
                week.forEach { m ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text((m / 60).fa(), fontSize = 10.sp)
                        Box(Modifier.fillMaxWidth().height((m * 100 / mx).coerceAtLeast(2).dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
                    }
                }
            }
            Text("به تفکیک درس (امروز)", Modifier.padding(top = 16.dp), fontWeight = FontWeight.Bold)
        }
        itemsIndexed(Store.log(c, Store.day()).toList()) { _, e -> Text("• ${e.first}: ${fmt(e.second)}") }
    }
}

@Composable
fun SettingsTab(reset: () -> Unit) {
    val c = LocalContext.current; val p = Store.p(c)
    var rem by remember { mutableStateOf(p.getBoolean("rem_on", true)) }
    var sum by remember { mutableStateOf(p.getBoolean("sum_on", true)) }
    var rt by remember { mutableStateOf(p.getInt("rem_h", 16) to p.getInt("rem_m", 0)) }
    var st by remember { mutableStateOf(p.getInt("sum_h", 21) to p.getInt("sum_m", 0)) }
    fun hm(x: Pair<Int, Int>) = "%02d:%02d".format(x.first, x.second).fa()
    fun pick(cur: Pair<Int, Int>, key: String, set: (Pair<Int, Int>) -> Unit) =
        TimePickerDialog(c, { _, h, m ->
            p.edit().putInt(key + "_h", h).putInt(key + "_m", m).apply(); set(h to m); Store.scheduleAll(c)
        }, cur.first, cur.second, true).show()
    Column(Modifier.fillMaxSize().padding(20.dp).statusBarsPadding()) {
        Text("تنظیمات", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("آلارم شروع مطالعه: ${hm(rt)}", Modifier.weight(1f))
            TextButton({ pick(rt, "rem") { rt = it } }) { Text("تغییر") }
            Switch(rem, { rem = it; p.edit().putBoolean("rem_on", it).apply(); Store.scheduleAll(c) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("گزارش پایان روز: ${hm(st)}", Modifier.weight(1f))
            TextButton({ pick(st, "sum") { st = it } }) { Text("تغییر") }
            Switch(sum, { sum = it; p.edit().putBoolean("sum_on", it).apply(); Store.scheduleAll(c) })
        }
        Text("برای اینکه گوشی (شیائومی، سامسونگ و...) آلارم‌ها را نبندد، بهینه‌سازی باتری را برای این برنامه خاموش کن.", Modifier.padding(top = 20.dp), fontSize = 13.sp)
        OutlinedButton({ c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text("باز کردن تنظیمات باتری") }
        TextButton(reset, Modifier.padding(top = 12.dp)) { Text("تغییر دروس/سطح‌ها و ساخت دوبارهٔ برنامه") }
    }
}

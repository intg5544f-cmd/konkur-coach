package ir.konkur.coach

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

data class Gs(val points: Int, val minutes: Int, val streak: Int, val best: Int, val perfect: Boolean)

object Game {
    /** (دقیقهٔ برنامه‌ریزی‌شده، دقیقهٔ انجام‌شده) یک روز */
    fun stat(c: Context, d: String): Pair<Int, Int> {
        val v = (Store.p(c).getString("stat_$d", "0:0") ?: "0:0").split(":")
        return (v[0].toIntOrNull() ?: 0) to (v.getOrNull(1)?.toIntOrNull() ?: 0)
    }
    fun planned(c: Context, d: String): Map<String, Int> = (Store.p(c).getString("plan_$d", "") ?: "").split("|").filter { it.contains(":") }
        .associate { it.substringBefore(":") to (it.substringAfter(":").toIntOrNull() ?: 0) }

    /** ثبت آمار برنامه و اجرای امروز؛ پایهٔ امتیاز و گزارش هفتگی. */
    fun record(c: Context) {
        val t = PlanStore.todaySessions(c)
        Store.p(c).edit().putString("stat_" + Store.day(), "${t.sumOf { it.end - it.start }}:${t.filter { it.status == 1 }.sumOf { it.end - it.start }}")
            .putString("plan_" + Store.day(), t.groupBy { it.subject }.map { "${it.key}:${it.value.sumOf { s -> s.end - s.start }}" }.joinToString("|")).apply()
    }

    /** امتیاز = مطالعهٔ واقعی + کیفیت اجرای برنامه + استمرار (نه فقط ساعت). */
    fun compute(c: Context): Gs {
        var pts = 0; var mins = 0; var best = 0; var run = 0; var perfect = false
        for (k in 180 downTo 0) {
            val d = Store.day(k.toLong()); val m = Store.total(c, d); val (pl, dn) = stat(c, d)
            mins += m; pts += m / 5 + (if (pl > 0) dn * 100 / pl / 5 else 0)
            if (m >= 30) { run++; best = maxOf(best, run) } else run = 0
            if (pl > 0 && dn >= pl) perfect = true
        }
        val st = Store.streak(c)
        return Gs(pts + st * 5, mins, st, maxOf(best, st), perfect)
    }

    private val LEVELS = listOf(0 to "تازه‌کار 🌱", 150 to "مبتدی 📘", 500 to "پیگیر 🔥", 1200 to "حرفه‌ای ⚡", 2500 to "استاد 🏆", 5000 to "افسانه 👑")
    fun level(pts: Int): Triple<String, Float, String> {
        val i = LEVELS.indexOfLast { pts >= it.first }; val nx = LEVELS.getOrNull(i + 1)
        return if (nx == null) Triple(LEVELS[i].second, 1f, "به بالاترین سطح رسیدی!")
        else Triple(LEVELS[i].second, (pts - LEVELS[i].first) / (nx.first - LEVELS[i].first).toFloat(), "${(nx.first - pts).fa()} امتیاز تا ${nx.second}")
    }
    fun tree(pts: Int) = when { pts < 30 -> "🌱"; pts < 120 -> "🌿"; pts < 400 -> "🪴"; pts < 1000 -> "🌳"; else -> "🌳🍎" }

    fun coach(c: Context): String {
        val w = Store.who(c); val t = Store.total(c, Store.day()); val y = Store.total(c, Store.day(1))
        val (pl, dn) = stat(c, Store.day()); val ex = if (pl > 0) dn * 100 / pl else 0; val st = Store.streak(c)
        return when {
            pl > 0 && ex >= 90 -> "$w، عالی! امروز تقریباً همهٔ برنامه‌ات را اجرا کردی 🌟"
            st >= 7 -> "$w، ${st.fa()} روز پیاپی! این استمرار از هر ساعت مطالعه‌ای باارزش‌تره 🔥"
            t == 0 && y > 0 -> "$w، دیروز خوب بودی؛ امروز با یک جلسهٔ کوتاه شروع کن."
            t == 0 -> "$w، شروع کردن از همه چیز سخت‌تره؛ فقط یک جلسهٔ ۲۵ دقیقه‌ای!"
            ex in 1..49 -> "$w، هنوز نیمی از برنامه مانده؛ وقت داری 💪"
            t > y -> "$w، از دیروز بهتر شدی 👏"
            else -> "$w، ادامه بده؛ هر جلسه یک قدم است."
        }
    }
}

@Composable
fun Challenge(title: String, v: Int, n: Int) {
    Text("$title: ${minOf(v, n).fa()} از ${n.fa()} روز" + if (v >= n) " ✅" else "", fontSize = 13.sp)
    LinearProgressIndicator(progress = { minOf(v, n) / n.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp))
}

@Composable
fun GameHome() {
    val c = LocalContext.current
    val g = remember { Game.compute(c) }
    val lv = Game.level(g.points)
    Pane {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Game.tree(g.points), fontSize = 52.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(lv.first, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${g.points.fa()} امتیاز", fontSize = 12.sp)
                LinearProgressIndicator(progress = { lv.second }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                Text(lv.third, fontSize = 11.sp)
            }
        }
    }
    Pane { Text(Game.coach(c)) }
    Pane {
        Text("چالش‌ها", fontWeight = FontWeight.Bold)
        Challenge("چالش ۷ روزهٔ مطالعه", g.streak, 7)
        Challenge("چالش ۳۰ روزهٔ استمرار", g.streak, 30)
        Text("هر روزِ بالای ۳۰ دقیقه مطالعه به زنجیره اضافه می‌شود.", fontSize = 11.sp)
    }
}

@Composable
fun GameReport() {
    val c = LocalContext.current; val pr = Store.p(c)
    val g = remember { Game.compute(c) }
    val wk = remember { (0..6).map { Store.total(c, Store.day(it.toLong())) } }
    val prev = remember { (7..13).sumOf { Store.total(c, Store.day(it.toLong())) } }
    val goalD = pr.getInt("goal", 4) * 60
    val goalW = goalD * (pr.getString("days", "0123456") ?: "0123456").length.coerceAtLeast(1)
    val plannedW = remember {
        val m = mutableMapOf<String, Int>()
        (0..6).forEach { k -> Game.planned(c, Store.day(k.toLong())).forEach { (n, v) -> m[n] = (m[n] ?: 0) + v } }; m
    }
    val realW = remember {
        val m = mutableMapOf<String, Int>()
        (0..6).forEach { k -> Store.log(c, Store.day(k.toLong())).forEach { (n, v) -> m[n] = (m[n] ?: 0) + v } }; m
    }
    val badges = listOf(
        "اولین جلسه ثبت شد" to (g.minutes > 0), "۳ روز پیاپی" to (g.best >= 3), "هفتهٔ آهنین (۷ روز)" to (g.best >= 7),
        "۳۰ روز استمرار" to (g.best >= 30), "۱۰ ساعت مطالعه" to (g.minutes >= 600), "۵۰ ساعت مطالعه" to (g.minutes >= 3000),
        "۱۰۰ ساعت مطالعه" to (g.minutes >= 6000), "یک روز با ۱۰۰٪ اجرا" to g.perfect
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Pane {
            val today = Store.total(c, Store.day())
            Text("اهداف", fontWeight = FontWeight.Bold)
            Text("هدف روزانه: ${fmt(today)} از ${fmt(goalD)}", Modifier.padding(top = 6.dp), fontSize = 13.sp)
            LinearProgressIndicator(progress = { (today / goalD.toFloat()).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
            Text("هدف هفتگی: ${fmt(wk.sum())} از ${fmt(goalW)}", fontSize = 13.sp)
            LinearProgressIndicator(progress = { (wk.sum() / goalW.toFloat()).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
        }
        Pane {
            Text("نمودار استمرار (۳۰ روز اخیر)", fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(26.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (k in 29 downTo 0) {
                    val m = Store.total(c, Store.day(k.toLong()))
                    Box(Modifier.weight(1f).fillMaxHeight().background(when { m >= 120 -> Violet; m >= 30 -> Indigo; m > 0 -> Color(0xFFC7C9F5); else -> Color(0xFFE5E7EB) }, RoundedCornerShape(3.dp)))
                }
            }
            Text("خاکستری: بدون مطالعه • پررنگ‌تر: مطالعهٔ بیشتر", fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Pane {
            Text("گزارش هفتگی به تفکیک درس", fontWeight = FontWeight.Bold)
            if (plannedW.isEmpty()) Text("هنوز دادهٔ کافی نیست؛ بعد از چند روز استفاده پر می‌شود.", fontSize = 12.sp)
            plannedW.entries.sortedByDescending { it.value }.take(12).forEach { e ->
                val r = realW[e.key] ?: 0; val ex = minOf(100, r * 100 / e.value.coerceAtLeast(1))
                Text("${e.key}: برنامه ${fmt(e.value)} | واقعی ${fmt(r)} | اجرا ${ex.fa()}٪", Modifier.padding(top = 4.dp), fontSize = 12.sp)
            }
            Text("این هفته ${fmt(wk.sum())} | هفتهٔ قبل ${fmt(prev)}", Modifier.padding(top = 10.dp), fontSize = 13.sp)
            val bi = wk.indices.maxByOrNull { wk[it] } ?: 0
            if (wk[bi] > 0) Text("بهترین روز: ${WD[(LocalDate.now().minusDays(bi.toLong()).dayOfWeek.value + 1) % 7]} (${fmt(wk[bi])})", fontSize = 13.sp)
            val low = plannedW.filter { (realW[it.key] ?: 0) * 100 / it.value.coerceAtLeast(1) < 70 }.keys
            if (low.isNotEmpty()) Text("درس‌های کم‌اجرا: " + low.take(4).joinToString("، "), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            val carry = PlanStore.carryMap(c)
            if (carry.isNotEmpty()) Text("منتقل‌شده به روزهای بعد: " + carry.entries.sortedByDescending { it.value }.take(4).joinToString("، ") { "${it.key} (${fmt(it.value)})" }, fontSize = 13.sp)
            Text("جلسه‌های انجام‌نشده خودکار در برنامهٔ روزهای بعد جبران می‌شوند.", fontSize = 11.sp)
        }
        Pane {
            Text("نشان‌ها", fontWeight = FontWeight.Bold)
            badges.forEach { Text((if (it.second) "🏅 " else "🔒 ") + it.first, Modifier.padding(top = 4.dp), fontSize = 13.sp, color = if (it.second) Indigo else Color.Gray) }
        }
    }
}

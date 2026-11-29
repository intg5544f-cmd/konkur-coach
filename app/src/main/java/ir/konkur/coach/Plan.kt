package ir.konkur.coach

import android.content.Context
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.roundToInt

data class Course(val name: String, val group: String, val imp: Int = 3, val on: Boolean = true)
data class CS(val name: String, val group: String, val on: Boolean, val imp: Int, val lvl: Int)
/** status: 0 در انتظار، 1 انجام شد، 2 جا ماند */
data class Session(val day: Long, val subject: String, val start: Int, val end: Int, val status: Int)

fun nowMin() = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

object Curriculum {
    val GRADES = listOf("هفتم", "هشتم", "نهم", "دهم", "یازدهم", "دوازدهم")
    val TRACKS = listOf("تجربی", "انسانی", "هنرستان کامپیوتر")
    fun tracksFor(g: String) = if (g in GRADES.take(3)) emptyList() else TRACKS
    private fun c(vararg n: String, g: String = "عمومی", imp: Int = 3) = n.map { Course(it, g, imp) }

    fun courses(grade: String, track: String, konkur: Boolean): List<Course> {
        if (konkur) return when (track) {
            "انسانی" -> c("ادبیات فارسی", "عربی", imp = 4) + c("ریاضی و آمار", "اقتصاد", "جامعه‌شناسی", "تاریخ", "جغرافیا", "فلسفه و منطق", "روان‌شناسی", "دین و زندگی", "زبان انگلیسی")
            "هنرستان کامپیوتر" -> courses("دوازدهم", track, false)
            else -> c("ریاضی", "فیزیک", "شیمی", "زیست‌شناسی", imp = 5) + c("ادبیات فارسی", "دین و زندگی", "زبان انگلیسی") + c("عربی", "زمین‌شناسی", imp = 2)
        }
        if (grade in GRADES.take(3)) return c("ریاضی", "علوم تجربی", imp = 4) +
            c("فارسی", "نگارش", "عربی", "مطالعات اجتماعی", "پیام‌های آسمان", "زبان انگلیسی", "قرآن") + c("تفکر و سبک زندگی", "کار و فناوری", "تربیت بدنی", imp = 1)
        // طبق چارت هنرستان رشتهٔ کامپیوتر
        if (track == "هنرستان کامپیوتر") return when (grade) {
            "دهم" -> c("نگهداری سیستم‌های رایانه‌ای", "ارائه‌دهنده خدمات رایانه‌ای", "دانش فنی پایه", "نقشه‌کشی فنی رایانه‌ای", g = "تخصصی", imp = 4) +
                listOf(Course("هوش مصنوعی (انتخابی)", "تخصصی", 3, false)) +
                c("ریاضی ۱", "فیزیک", "تعلیمات دینی ۱", "فارسی و نگارش ۱", "عربی، زبان قرآن ۱", "زبان خارجی ۱", "جغرافیای عمومی و استان‌شناسی") + c("تربیت بدنی ۱", imp = 1)
            "یازدهم" -> c("توسعه برنامه‌سازی و پایگاه داده", "پیاده‌سازی سیستم‌های اطلاعاتی و طراحی وب", g = "تخصصی", imp = 5) +
                c("ریاضی ۲", "شیمی", "تعلیمات دینی ۲", "فارسی و نگارش ۲", "عربی، زبان قرآن ۲", "زبان خارجی ۲", "انسان و محیط زیست", "کارگاه نوآوری و کارآفرینی", "الزامات محیط کار") + c("تربیت بدنی ۲", imp = 1)
            else -> c("دانش فنی تخصصی", "نصب و نگهداری تجهیزات شبکه و سخت‌افزار", "تجارت الکترونیک و امنیت شبکه", g = "تخصصی", imp = 5) +
                c("ریاضی ۳", "تعلیمات دینی ۳", "فارسی و نگارش ۳", "عربی، زبان قرآن ۳", "زبان خارجی ۳", "تاریخ معاصر", "سلامت و بهداشت مدیریت خانواده و سبک زندگی", "آمادگی دفاعی", "اخلاق حرفه‌ای") + c("تربیت بدنی ۳", imp = 1)
        }
        val k = mapOf("دهم" to "۱", "یازدهم" to "۲", "دوازدهم" to "۳")[grade] ?: "۱"
        return if (track == "انسانی")
            c("ریاضی و آمار $k", "علوم و فنون ادبی $k", "عربی $k", "جامعه‌شناسی $k", "تاریخ $k", "جغرافیا $k") +
                c("فارسی $k", "نگارش $k", "دین و زندگی $k", "زبان انگلیسی $k") +
                (when (grade) { "دهم" -> c("منطق", "اقتصاد"); "یازدهم" -> c("فلسفه ۱", "روان‌شناسی"); else -> c("فلسفه ۲") }) + c("تربیت بدنی $k", imp = 1)
        else
            c("ریاضی $k", "فیزیک $k", "شیمی $k", "زیست‌شناسی $k", imp = 4) + c("فارسی $k", "نگارش $k", "عربی $k", "دین و زندگی $k", "زبان انگلیسی $k") +
                (if (grade == "دهم") c("زمین‌شناسی", imp = 2) else emptyList()) + c("تربیت بدنی $k", imp = 1)
    }
}

object PlanStore {
    private fun p(c: Context) = Store.p(c)
    fun grade(c: Context) = p(c).getString("grade", "دوازدهم") ?: "دوازدهم"
    fun track(c: Context) = p(c).getString("track", "هنرستان کامپیوتر") ?: ""
    fun konkur(c: Context) = p(c).getBoolean("konkur", false)

    // ---- دروس
    fun courses(c: Context): List<CS> {
        val pr = p(c)
        val tr = if (grade(c) in Curriculum.GRADES.take(3)) "" else track(c)
        val custom = (pr.getString("custom", "") ?: "").split("\n").filter { it.isNotBlank() }.map { Course(it, "افزوده‌شده") }
        return (Curriculum.courses(grade(c), tr, konkur(c)) + custom).map { k ->
            val v = pr.getString("c_" + k.name, null)?.split(",")
            CS(k.name, k.group, v?.getOrNull(0)?.let { it == "1" } ?: k.on, v?.getOrNull(1)?.toIntOrNull() ?: k.imp, v?.getOrNull(2)?.toIntOrNull() ?: 1)
        }
    }
    fun setCourse(c: Context, k: CS) = p(c).edit().putString("c_" + k.name, "${if (k.on) 1 else 0},${k.imp},${k.lvl}").apply()
    fun addCustom(c: Context, n: String) { val l = (p(c).getString("custom", "") ?: ""); p(c).edit().putString("custom", if (l.isBlank()) n else "$l\n$n").apply() }
    fun removeCustom(c: Context, n: String) = p(c).edit().putString("custom", (p(c).getString("custom", "") ?: "").split("\n").filter { it != n }.joinToString("\n")).apply()

    // ---- ظرفیت روز
    fun segments(c: Context, wd: Int): List<Pair<Int, Int>> {
        val pr = p(c); val w = pr.getInt("wake", 390); val s = pr.getInt("sleep", 1350)
        val busy = mutableListOf<Pair<Int, Int>>()
        if (pr.getBoolean("school_on", true) && wd in 0..4) busy += pr.getInt("ss", 450) to pr.getInt("se", 780)
        if (pr.getBoolean("act_on", false)) busy += pr.getInt("as", 1020) to pr.getInt("ae", 1110)
        var free = listOf(w + 45 to s - 45)
        for (b in busy.sortedBy { it.first }) free = free.flatMap { f ->
            if (b.second <= f.first || b.first >= f.second) listOf(f)
            else listOfNotNull((f.first to b.first).takeIf { b.first - f.first >= 25 }, (b.second + 20 to f.second).takeIf { f.second - (b.second + 20) >= 25 })
        }
        return free.filter { it.second - it.first >= 25 }
    }
    fun cap(c: Context, wd: Int) = segments(c, wd).sumOf { it.second - it.first }

    // ---- ذخیرهٔ جلسه‌ها
    fun sessions(c: Context): List<Session> = (p(c).getString("plan", "") ?: "").split("\n").mapNotNull {
        val f = it.split("|"); if (f.size < 5) null else Session(f[0].toLong(), f[1], f[2].toInt(), f[3].toInt(), f[4].toInt())
    }.sortedWith(compareBy({ it.day }, { it.start }))
    private fun save(c: Context, l: List<Session>) = p(c).edit().putString("plan", l.joinToString("\n") { "${it.day}|${it.subject}|${it.start}|${it.end}|${it.status}" }).apply()
    fun todaySessions(c: Context) = sessions(c).filter { it.day == LocalDate.now().toEpochDay() }

    fun carryMap(c: Context): Map<String, Int> = (p(c).getString("carry", "") ?: "").split("|").filter { it.contains(":") }
        .associate { it.substringBefore(":") to (it.substringAfter(":").toIntOrNull() ?: 0) }
    private fun saveCarry(c: Context, m: Map<String, Int>) = p(c).edit().putString("carry", m.filter { it.value > 0 }.entries.joinToString("|") { "${it.key}:${it.value}" }).apply()

    /** ساخت برنامهٔ ۷ روز آینده؛ دقیقه‌های جا‌مانده (carry) سهم بیشتری می‌گیرند. */
    fun rebuild(c: Context) {
        val pr = p(c); val today = LocalDate.now(); val nm = (nowMin() + 4) / 5 * 5
        val cs = courses(c).filter { it.on }
        val out = sessions(c).filter { it.day == today.toEpochDay() && it.end <= nm }.toMutableList()
        if (cs.isNotEmpty()) {
            val goal = pr.getInt("goal", 4) * 60; val brk = pr.getInt("brk", 10); val len = pr.getInt("len", 45)
            val urgent = if (Store.daysLeft(c) < 60) 1 else 0
            val w = cs.map { (it.imp * (3 - it.lvl + urgent)).coerceAtLeast(1) }
            val carry = carryMap(c)
            for (k in 0..6) {
                val day = today.plusDays(k.toLong()); val wd = (day.dayOfWeek.value + 1) % 7
                var segs = segments(c, wd)
                if (k == 0) segs = segs.mapNotNull { val s = maxOf(it.first, nm); if (it.second - s >= 25) s to it.second else null }
                var target = minOf(goal, segs.sumOf { it.second - it.first })
                if (k == 0 && pr.getLong("tired_day", -1) == today.toEpochDay()) target = minOf(target, pr.getInt("tired_min", 0))
                val budget = target * len / (len + brk)
                if (budget < 15) continue
                val sum = w.sum().toDouble()
                val raw = cs.mapIndexed { i, s -> w[i] / sum * budget + (carry[s.name] ?: 0) / 7.0 }
                val scale = budget / raw.sum()
                val pieces = cs.indices.sortedByDescending { cs[it].imp }.flatMapIndexed { o, i ->
                    val m = raw[i] * scale
                    val n = ceil(m / len).toInt().coerceAtLeast(1)
                    val each = (m / n / 5).roundToInt() * 5
                    if (each < 15) emptyList<Triple<Int, Int, Pair<String, Int>>>() else List(n) { j -> Triple(j, o, cs[i].name to each) }
                }.sortedWith(compareBy({ it.first }, { it.second }))
                var si = 0; var cur = segs.firstOrNull()?.first ?: 0
                for (pc in pieces) {
                    val (name, dur) = pc.third
                    while (si < segs.size && cur + dur > segs[si].second) { si++; if (si < segs.size) cur = segs[si].first }
                    if (si >= segs.size) break
                    out.add(Session(day.toEpochDay(), name, cur, cur + dur, 0)); cur += dur + brk
                }
            }
        }
        save(c, out); pr.edit().putLong("plan_gen", today.toEpochDay()).apply(); Game.record(c)
    }

    /** جلسه‌های گذشته‌ٔ انجام‌نشده را «جا مانده» می‌کند و برنامه را خودکار دوباره می‌چیند. */
    fun sync(c: Context) {
        val today = LocalDate.now().toEpochDay(); val nm = nowMin()
        val carry = carryMap(c).toMutableMap(); var missed = false
        val l = sessions(c).map { s ->
            if (s.status == 0 && (s.day < today || (s.day == today && s.end <= nm))) {
                carry[s.subject] = (carry[s.subject] ?: 0) + s.end - s.start; missed = true; s.copy(status = 2)
            } else s
        }
        save(c, l); saveCarry(c, carry)
        if (missed || p(c).getLong("plan_gen", 0) != today) rebuild(c)
    }

    fun setDone(c: Context, s: Session, on: Boolean) {
        val past = s.day < LocalDate.now().toEpochDay() || s.end <= nowMin()
        val carry = carryMap(c).toMutableMap(); val m = s.end - s.start; val cur = carry[s.subject] ?: 0
        carry[s.subject] = if (on) (cur - m).coerceAtLeast(0) else if (past) cur + m else cur
        val ns = if (on) 1 else if (past) 2 else 0
        save(c, sessions(c).map { if (it.day == s.day && it.start == s.start && it.subject == s.subject) it.copy(status = ns) else it })
        saveCarry(c, carry); Store.addLog(c, s.subject, if (on) m else -m); Game.record(c)
    }
    fun swap(c: Context, a: Session, b: Session) {
        if (a.status != 0 || b.status != 0) return
        save(c, sessions(c).map { when { it.day == a.day && it.start == a.start -> it.copy(subject = b.subject); it.day == b.day && it.start == b.start -> it.copy(subject = a.subject); else -> it } })
    }
    fun delete(c: Context, s: Session) { save(c, sessions(c).filterNot { it.day == s.day && it.start == s.start && it.subject == s.subject }); Game.record(c) }
    fun setTired(c: Context, hours: Int) {
        p(c).edit().putLong("tired_day", LocalDate.now().toEpochDay()).putInt("tired_min", hours * 60).apply()
        rebuild(c); Store.scheduleAll(c)
    }
    fun freeToday(c: Context): Int {
        val pr = p(c); val wd = (LocalDate.now().dayOfWeek.value + 1) % 7
        var busy = 0
        if (pr.getBoolean("school_on", true) && wd in 0..4) busy += pr.getInt("se", 780) - pr.getInt("ss", 450)
        if (pr.getBoolean("act_on", false)) busy += pr.getInt("ae", 1110) - pr.getInt("as", 1020)
        val t = todaySessions(c).filter { it.status != 2 }
        val study = t.sumOf { it.end - it.start } + (t.size - 1).coerceAtLeast(0) * pr.getInt("brk", 10)
        return (pr.getInt("sleep", 1350) - pr.getInt("wake", 390) - busy - study).coerceAtLeast(0)
    }
}

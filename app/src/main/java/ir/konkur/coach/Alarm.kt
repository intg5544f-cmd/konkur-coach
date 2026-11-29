package ir.konkur.coach

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.RingtoneManager
import java.time.LocalDate
import java.util.Calendar

fun jalali(d: LocalDate): Triple<Int, Int, Int> {
    val gy = d.year; val gm = d.monthValue; val gd = d.dayOfMonth
    val g = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + g[gm - 1]
    var jy = -1595 + 33 * (days / 12053); days %= 12053
    jy += 4 * (days / 1461); days %= 1461
    if (days > 365) { jy += (days - 1) / 365; days = (days - 1) % 365 }
    val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
    val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
    return Triple(jy, jm, jd)
}
val MONTHS = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
fun fmt(m: Int): String = when {
    m < 60 -> "$m دقیقه"
    m % 60 == 0 -> "${m / 60} ساعت"
    else -> "${m / 60} ساعت و ${m % 60} دقیقه"
}.fa()

fun hm(m: Int) = "%02d:%02d".format(m / 60, m % 60).fa()

val QUOTES = listOf(
    "هر دقیقهٔ امروز، یک پله به آیندهٔ تو نزدیک‌تره.",
    "سخت‌ترین قدم شروع کردنه؛ تو شروع کردی، ادامه بده!",
    "پیروزی مال کسیه که امروز خسته نمی‌شه.",
    "کم‌کم می‌شه زیاد؛ فقط ول نکن.",
    "تو از دیروزت قوی‌تری و فردا از امروزت قوی‌تر می‌شی.",
    "رؤیاهات ارزش تلاش کردن دارن.",
    "تمرکز کن؛ نتیجه‌اش رو توی امتحان می‌بینی.",
    "یه متخصص کامپیوتر خوب با تمرین ساخته می‌شه، نه با شانس.",
    "نظم امروزت، موفقیت فردای توئه.",
    "به خودت افتخار کن، یه قدم دیگه جلو رفتی!"
)

object Store {
    fun p(c: Context): SharedPreferences = c.getSharedPreferences("coach", Context.MODE_PRIVATE)
    fun day(offset: Long = 0) = LocalDate.now().minusDays(offset).toString()
    fun who(c: Context) = (p(c).getString("name", "") ?: "").ifBlank { "دوست من" }
    fun winS(c: Context) = p(c).getInt("win_s", 960)
    fun winE(c: Context) = p(c).getInt("win_e", 1260)
    fun daysLeft(c: Context) = (LocalDate.parse(p(c).getString("exam", day())).toEpochDay() - LocalDate.now().toEpochDay()).toInt().coerceAtLeast(0)
    fun levels(c: Context) = (p(c).getString("levels", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }
        .let { if (it.size == SUBJECTS.size) it else List(SUBJECTS.size) { 1 } }
    fun slots(c: Context) = buildSlots(winS(c), winE(c), levels(c), daysLeft(c))

    fun log(c: Context, d: String): Map<String, Int> =
        (p(c).getString("log_$d", "") ?: "").split("|").filter { it.contains(":") }
            .associate { it.substringBefore(":") to (it.substringAfter(":").toIntOrNull() ?: 0) }
    fun total(c: Context, d: String) = log(c, d).values.sum()
    fun addLog(c: Context, subject: String, min: Int) {
        val m = log(c, day()).toMutableMap()
        val v = ((m[subject] ?: 0) + min).coerceAtLeast(0)
        if (v == 0) m.remove(subject) else m[subject] = v
        p(c).edit().putString("log_" + day(), m.entries.joinToString("|") { "${it.key}:${it.value}" }).apply()
    }
    fun doneSet(c: Context): Set<Int> = (p(c).getString("sd_" + day(), "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.toSet()
    fun setDone(c: Context, i: Int, s: Slot, on: Boolean) {
        val d = doneSet(c).toMutableSet(); if (on) d.add(i) else d.remove(i)
        p(c).edit().putString("sd_" + day(), d.joinToString(",")).apply()
        addLog(c, s.subject, if (on) s.end - s.start else -(s.end - s.start))
    }
    fun streak(c: Context): Int {
        var s = 0; var o = if (total(c, day()) >= 30) 0L else 1L
        while (total(c, day(o)) >= 30) { s++; o++ }
        return s
    }
    fun summary(c: Context): String {
        val t = total(c, day()); val y = total(c, day(1)); val d = t - y; val w = who(c)
        if (t == 0) return "$w، امروز تنبلی کردی 😴 فردا جبران کن!"
        val cmp = when {
            y == 0 -> "دیروز مطالعه‌ای ثبت نشده بود."
            d > 0 -> "${fmt(d)} بیشتر از دیروز 👏"
            d < 0 -> "${fmt(-d)} کمتر از دیروز؛ فردا جبران کن 💪"
            else -> "برابر با دیروز."
        }
        return "$w، امروز ${fmt(t)} درس خواندی. $cmp"
    }

    fun startTimer(c: Context, subject: String, min: Int, kind: Int = 0) {
        val now = System.currentTimeMillis()
        p(c).edit().putLong("t_seg", now).putLong("t_acc", 0L).putLong("t_end", now + min * 60000L).putLong("t_pause", 0L)
            .putString("t_sub", subject).putInt("t_min", min).putInt("t_kind", kind).apply()
        Sched.set(c, 1, now + min * 60000L, "timer")
    }
    fun pauseTimer(c: Context) {
        val pr = p(c); val now = System.currentTimeMillis(); val end = pr.getLong("t_end", 0L)
        if (end == 0L || pr.getLong("t_pause", 0L) != 0L) return
        pr.edit().putLong("t_acc", pr.getLong("t_acc", 0L) + minOf(now, end) - pr.getLong("t_seg", 0L)).putLong("t_pause", now).apply()
        Sched.cancel(c, 1)
    }
    fun resumeTimer(c: Context) {
        val pr = p(c); val now = System.currentTimeMillis(); val paused = pr.getLong("t_pause", 0L)
        if (paused == 0L) return
        val end = now + (pr.getLong("t_end", 0L) - paused)
        pr.edit().putLong("t_end", end).putLong("t_seg", now).putLong("t_pause", 0L).apply()
        Sched.set(c, 1, end, "timer")
    }
    /** پایان تایمر (طبیعی یا زودتر). زمان واقعی ثبت می‌شود؛ جلسهٔ ناقص جدا ثبت می‌شود. */
    fun finishTimer(c: Context) {
        val pr = p(c); val end = pr.getLong("t_end", 0L); if (end == 0L) return
        val running = pr.getLong("t_pause", 0L) == 0L
        val ms = pr.getLong("t_acc", 0L) + (if (running) (minOf(System.currentTimeMillis(), end) - pr.getLong("t_seg", 0L)).coerceAtLeast(0L) else 0L)
        val m = (ms / 60000L).toInt(); val planned = pr.getInt("t_min", 0); val sub = pr.getString("t_sub", "") ?: ""
        if (pr.getInt("t_kind", 0) == 1) pr.edit().putInt("brk_" + day(), pr.getInt("brk_" + day(), 0) + m).apply()
        else {
            addLog(c, sub, minOf(m, planned))
            if (m < planned) pr.edit().putString("part_" + day(), (pr.getString("part_" + day(), "") ?: "") + "$sub: $m از $planned دقیقه|").apply()
        }
        pr.edit().remove("t_end").putLong("t_pause", 0L).apply(); Sched.cancel(c, 1)
    }

    /** آلارم جلسه‌ها (شروع، پیش‌هشدار، پایان) + خواب/بیداری + هدف روزانه + جلسه‌های انجام‌نشده + گزارش + بازسازی نیمه‌شب */
    fun scheduleAll(c: Context) {
        for (id in 100..165) Sched.cancel(c, id)
        for (id in 3..7) Sched.cancel(c, id)
        Sched.set(c, 9, Sched.next(0, 5), "rebuild")
        val pr = p(c)
        PlanStore.sync(c)
        val sl = pr.getInt("sleep", 1350); val wk = pr.getInt("wake", 390)
        fun at(id: Int, t: Int, type: String) { val x = t.coerceIn(0, 1439); Sched.set(c, id, Sched.next(x / 60, x % 60), type) }
        at(3, sl - 45, "summary"); at(6, sl - 90, "missed")
        if (pr.getBoolean("goal_alarm", true)) at(7, wk + 30, "goal")
        if (pr.getBoolean("sleep_alarm", true)) { at(4, sl, "sleep"); at(5, wk, "wake") }
        if (!pr.getBoolean("alarms_on", true)) return
        val wd = (LocalDate.now().dayOfWeek.value + 1) % 7
        if (wd.toString() !in (pr.getString("days", "0123456") ?: "0123456")) return
        val now = System.currentTimeMillis()
        val mid = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        PlanStore.todaySessions(c).take(20).forEachIndexed { i, s ->
            if (s.status != 0 || !pr.getBoolean("al_" + s.subject, true)) return@forEachIndexed
            val st = mid + s.start * 60000L; val en = mid + s.end * 60000L; val pre = pr.getInt("pre", 10)
            if (st > now) Sched.set(c, 100 + 3 * i, st, "start", s.subject, i)
            if (en > now) Sched.set(c, 101 + 3 * i, en, "end", s.subject, i)
            if (pre > 0 && st - pre * 60000L > now) Sched.set(c, 102 + 3 * i, st - pre * 60000L, "pre", s.subject, i)
        }
    }
}

object Sched {
    private fun pi(c: Context, id: Int, type: String, sub: String = "", idx: Int = 0) =
        PendingIntent.getBroadcast(c, id, Intent(c, AlarmReceiver::class.java).putExtra("type", type).putExtra("sub", sub).putExtra("idx", idx),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun set(c: Context, id: Int, at: Long, type: String, sub: String = "", idx: Int = 0) {
        val show = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi(c, id, type, sub, idx))
    }
    fun cancel(c: Context, id: Int) = c.getSystemService(AlarmManager::class.java).cancel(pi(c, id, ""))
    fun next(h: Int, m: Int): Long {
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val who = Store.who(c); val q = QUOTES.random()
        val s = i.getStringExtra("sub") ?: ""; val idx = i.getIntExtra("idx", 0)
        when (i.getStringExtra("type")) {
            "timer" -> {
                val kind = Store.p(c).getInt("t_kind", 0)
                val ts = Store.p(c).getString("t_sub", "") ?: ""; val m = Store.p(c).getInt("t_min", 0)
                Store.finishTimer(c)
                if (kind == 1) ring(c, 1, "$who، استراحت تمام شد ⏰", "برگرد سر درس. $q")
                else ring(c, 1, "$who، زمان $ts تمام شد؛ برو استراحت ⏰", "${fmt(m)} مطالعه ثبت شد. $q")
            }
            "missed" -> { val n = PlanStore.todaySessions(c).count { it.status != 1 }; if (n > 0) ring(c, 6, "$who، ${n.fa()} جلسهٔ امروز انجام نشده", "هنوز وقت داری؛ یک جلسهٔ کوتاه هم ارزشمنده 💪") }
            "goal" -> ring(c, 7, "$who، هدف امروزت 🎯", "امروز ${fmt(PlanStore.todaySessions(c).filter { it.status != 2 }.sumOf { it.end - it.start })} مطالعه در برنامه داری. $q")
            "start" -> ring(c, 200 + idx, if (idx == 0) "$who، الان وقت مطالعهٔ $s است 📖" else "$who، درس بعدی شروع شد: $s 🚀", q)
            "end" -> ring(c, 300 + idx, "$who، $s تمام شد! برو استراحت 😌", q)
            "summary" -> ring(c, 3, "گزارش امروز", Store.summary(c) + "\n" + Game.coach(c))
            "pre" -> ring(c, 400 + idx, "$who، ${fmt(Store.p(c).getInt("pre", 10))} دیگه وقت $s می‌شه ⏳", "آماده شو!")
            "sleep" -> { ring(c, 4, "$who، وقت خوابه 😴", "خوب بخواب تا فردا سرحال باشی."); Store.scheduleAll(c) }
            "wake" -> { ring(c, 5, "صبح بخیر $who ☀️", q); Store.scheduleAll(c) }
            "rebuild" -> Store.scheduleAll(c)
            else -> if (i.action == Intent.ACTION_BOOT_COMPLETED) Store.scheduleAll(c)
        }
    }
    private fun ring(c: Context, id: Int, title: String, text: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val uriS = Store.p(c).getString("ring", null)
        val uri = if (uriS != null) android.net.Uri.parse(uriS) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val chId = "alarm_" + (uriS ?: "default").hashCode()
        nm.createNotificationChannel(NotificationChannel(chId, "آلارم مطالعه", NotificationManager.IMPORTANCE_HIGH).apply { setSound(uri, attr); enableVibration(true) })
        val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, chId).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        nm.notify(id, n)
    }
}

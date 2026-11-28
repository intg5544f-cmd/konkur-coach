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

object Store {
    fun p(c: Context): SharedPreferences = c.getSharedPreferences("coach", Context.MODE_PRIVATE)
    fun day(offset: Long = 0) = LocalDate.now().minusDays(offset).toString()

    fun log(c: Context, d: String): Map<String, Int> =
        (p(c).getString("log_$d", "") ?: "").split("|").filter { it.contains(":") }
            .associate { it.substringBefore(":") to (it.substringAfter(":").toIntOrNull() ?: 0) }
    fun total(c: Context, d: String) = log(c, d).values.sum()
    fun addLog(c: Context, subject: String, min: Int) {
        if (min <= 0) return
        val m = log(c, day()).toMutableMap(); m[subject] = (m[subject] ?: 0) + min
        p(c).edit().putString("log_" + day(), m.entries.joinToString("|") { "${it.key}:${it.value}" }).apply()
    }
    fun streak(c: Context): Int {
        var s = 0; var o = if (total(c, day()) >= 30) 0L else 1L
        while (total(c, day(o)) >= 30) { s++; o++ }
        return s
    }
    fun summary(c: Context): String {
        val t = total(c, day()); val y = total(c, day(1)); val d = t - y
        val cmp = when {
            y == 0 && t > 0 -> "دیروز مطالعه‌ای ثبت نشده بود."
            d > 0 -> "${fmt(d)} بیشتر از دیروز 👏"
            d < 0 -> "${fmt(-d)} کمتر از دیروز؛ فردا جبران کن 💪"
            else -> "برابر با دیروز."
        }
        return "امروز ${fmt(t)} درس خواندی. $cmp"
    }

    fun startTimer(c: Context, subject: String, min: Int) {
        val now = System.currentTimeMillis()
        p(c).edit().putLong("t_start", now).putLong("t_end", now + min * 60000L)
            .putString("t_sub", subject).putInt("t_min", min).apply()
        Sched.set(c, 1, now + min * 60000L, "timer")
    }
    /** ثبت زمان؛ اگر زودتر متوقف شود فقط مقدار واقعی ثبت می‌شود. تکرارشدنی بدون ثبت دوباره. */
    fun finishTimer(c: Context) {
        val pr = p(c); val end = pr.getLong("t_end", 0L); if (end == 0L) return
        val planned = pr.getInt("t_min", 0)
        val el = ((minOf(System.currentTimeMillis(), end) - pr.getLong("t_start", 0L)) / 60000L).toInt()
        addLog(c, pr.getString("t_sub", "") ?: "", minOf(planned, el.coerceAtLeast(0)))
        pr.edit().remove("t_end").apply(); Sched.cancel(c, 1)
    }
    fun scheduleAll(c: Context) {
        val pr = p(c)
        if (pr.getBoolean("rem_on", true)) Sched.set(c, 2, Sched.next(pr.getInt("rem_h", 16), pr.getInt("rem_m", 0)), "remind") else Sched.cancel(c, 2)
        if (pr.getBoolean("sum_on", true)) Sched.set(c, 3, Sched.next(pr.getInt("sum_h", 21), pr.getInt("sum_m", 0)), "summary") else Sched.cancel(c, 3)
    }
}

object Sched {
    private fun pi(c: Context, id: Int, type: String) =
        PendingIntent.getBroadcast(c, id, Intent(c, AlarmReceiver::class.java).putExtra("type", type), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun set(c: Context, id: Int, at: Long, type: String) {
        val show = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        c.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi(c, id, type))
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
        when (i.getStringExtra("type")) {
            "timer" -> {
                val s = Store.p(c).getString("t_sub", "") ?: ""; val m = Store.p(c).getInt("t_min", 0)
                Store.finishTimer(c)
                ring(c, 1, "⏰ زمان $s تمام شد", "${fmt(m)} مطالعه ثبت شد. یک استراحت کوتاه بکن!")
            }
            "remind" -> { ring(c, 2, "وقت مطالعه است 📚", "برنامهٔ امروزت منتظرته."); Store.scheduleAll(c) }
            "summary" -> { ring(c, 3, "گزارش امروز", Store.summary(c)); Store.scheduleAll(c) }
            else -> if (i.action == Intent.ACTION_BOOT_COMPLETED) Store.scheduleAll(c)
        }
    }
    private fun ring(c: Context, id: Int, title: String, text: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        nm.createNotificationChannel(NotificationChannel("alarm", "آلارم مطالعه", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), attr); enableVibration(true)
        })
        val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, "alarm").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).build()
        n.flags = n.flags or Notification.FLAG_INSISTENT // تا لمس نکنی زنگ ادامه دارد
        nm.notify(id, n)
    }
}

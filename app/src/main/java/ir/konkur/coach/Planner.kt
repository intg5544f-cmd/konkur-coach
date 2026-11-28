package ir.konkur.coach

import kotlin.math.roundToInt

data class Subject(val name: String, val group: String, val coef: Int)
data class Block(val subject: String, val minutes: Int)

// دروس هنرستان رشتهٔ کامپیوتر؛ هر درس را می‌توانی در شروع «حذف» کنی
val SUBJECTS = listOf(
    Subject("فارسی", "عمومی", 4), Subject("دین و زندگی", "عمومی", 3),
    Subject("زبان انگلیسی", "عمومی", 3), Subject("ریاضی", "عمومی", 4),
    Subject("فیزیک", "عمومی", 3), Subject("شیمی", "عمومی", 2),
    Subject("تاریخ و جغرافیا", "عمومی", 2), Subject("سلامت و آمادگی دفاعی", "عمومی", 1),
    Subject("برنامه‌نویسی", "تخصصی", 5), Subject("پایگاه داده", "تخصصی", 4),
    Subject("طراحی صفحات وب", "تخصصی", 4), Subject("شبکه و سخت‌افزار", "تخصصی", 4),
    Subject("سیستم‌عامل", "تخصصی", 3), Subject("نرم‌افزارهای اداری", "تخصصی", 2),
    Subject("دانش فنی پایه", "تخصصی", 3),
    Subject("پودمان‌های کارگاهی", "شایستگی", 4), Subject("شایستگی‌های غیرفنی", "شایستگی", 2)
)

/** levels: 0 ضعیف، 1 متوسط، 2 قوی، 3 حذف. */
object Planner {
    fun plan(totalMin: Int, levels: List<Int>, daysLeft: Int): List<Block> {
        val urgent = if (daysLeft < 60) 1 else 0
        val act = SUBJECTS.indices.filter { levels[it] < 3 }
        if (act.isEmpty()) return emptyList()
        val w = act.associateWith { SUBJECTS[it].coef * (3 - levels[it] + urgent) }
        val sum = w.values.sum().toDouble()
        val review = (totalMin * 0.15 / 5).roundToInt() * 5
        val blocks = act.map { Block(SUBJECTS[it].name, ((totalMin - review) * w[it]!! / sum / 5).roundToInt() * 5) }
            .filter { it.minutes >= 15 }.sortedByDescending { it.minutes }.toMutableList()
        val weak = act.minByOrNull { levels[it] * 10 - SUBJECTS[it].coef }!!
        if (review >= 10) blocks.add(Block("مرور: " + SUBJECTS[weak].name, review))
        return blocks
    }
}

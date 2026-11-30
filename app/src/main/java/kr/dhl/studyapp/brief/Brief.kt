package kr.dhl.studyapp.brief

import kr.dhl.studyapp.data.CalEvent
import kr.dhl.studyapp.data.Prefs
import kr.dhl.studyapp.data.Snapshot
import kr.dhl.studyapp.data.TaskItem
import kr.dhl.studyapp.i18n.marketName
import kr.dhl.studyapp.i18n.tr
import java.time.LocalDate
import java.time.LocalDateTime

/** A course deadline that gets alarms; [taskIds] are the Todoist tasks behind it (none for calendar events). */
data class Deadline(
    val key: String,
    val course: String,
    val title: String,
    val at: LocalDateTime,
    val taskIds: List<String> = emptyList(),
)

/** One row in a list: time label, course and title; [taskId] when the row is a task. */
data class Line(val time: String, val course: String, val title: String, val taskId: String? = null)

/** "Now"/"Next"/"Due" line with a countdown. */
data class Upcoming(val label: String, val title: String, val course: String, val note: String, val isDeadline: Boolean)

/** What the briefing screen and notification show. */
object Brief {
    private val HW = Regex("hw\\s*0*(\\d+)", RegexOption.IGNORE_CASE)

    /** Tasks shown in the app (🤖 bookkeeping tasks hidden; optionally only `icampus`). */
    fun tasks(s: Snapshot, p: Prefs) = s.tasks.filter { !it.isBookkeeping && !it.isRoutine && (!p.onlyIcampus || it.isIcampus) }

    /** Today's routine items (label sleep/routine) on one quiet line: "01:00 Wind down · 18:00 Caffeine cutoff". */
    fun routine(s: Snapshot, today: LocalDate): String = s.tasks
        .filter { it.isRoutine && it.date != null && !it.date!!.isAfter(today) }
        .sortedBy { it.time }
        .joinToString(" · ") { t ->
            val name = t.title.dropWhile { !it.isLetterOrDigit() }.trim()
            (t.time?.let { Fmt.time(it) + " " } ?: "") + name
        }

    /** Today's to-dos, by time. */
    fun todayTasks(s: Snapshot, p: Prefs, today: LocalDate): List<Line> =
        tasks(s, p).filter { it.date == today }.sortedBy { it.planned }.map { taskLine(it, tr("오늘", "Today")) }

    /** Today's calendar events, by time. */
    fun todayEvents(s: Snapshot, today: LocalDate): List<Line> =
        s.events.filter { it.occursOn(today) }.sortedBy { it.start }.map { eventLine(it, today) }

    /**
     * Deadlines in (from, to]: open `icampus` tasks (real deadline) and calendar deadline events.
     * The same item in both (same course, day and hwNN or title) counts once.
     */
    fun deadlines(s: Snapshot, from: LocalDateTime, to: LocalDateTime): List<Deadline> {
        val fromTasks = s.tasks.filter { !it.isBookkeeping && it.isIcampus }
            .mapNotNull { t -> t.deadline?.let { Deadline("t:${t.id}", t.course, t.title, it, listOf(t.id)) } }
        val fromEvents = s.events.filter { it.isDeadline }
            .map { e -> Deadline("e:${e.uid}:${e.start}", e.course, e.title, e.dueAt) }
        return (fromTasks + fromEvents)
            .filter { it.at.isAfter(from) && !it.at.isAfter(to) }
            .distinctBy { "${it.course}|${it.at.toLocalDate()}|${HW.find(it.title)?.groupValues?.get(1) ?: it.title}" }
            .sortedBy { it.at }
    }

    /** Tasks whose real deadline has passed (a planned day in the past doesn't count). */
    fun overdue(s: Snapshot, p: Prefs, today: LocalDate): List<Line> =
        tasks(s, p).mapNotNull { t -> t.deadline?.let { t to it } }
            .filter { (_, due) -> due.toLocalDate().isBefore(today) }
            .sortedBy { (_, due) -> due }
            .map { (t, due) -> Line(Fmt.md(due.toLocalDate()), t.course, t.title) }

    fun todayLines(s: Snapshot, p: Prefs, today: LocalDate): List<Line> {
        return todayEvents(s, today) + todayTasks(s, p, today)
    }

    /** The 7 days after today: tasks, deadline events and other non-class events. */
    fun week(s: Snapshot, p: Prefs, today: LocalDate): List<Pair<String, List<Line>>> = (1L..7L).mapNotNull { n ->
        val d = today.plusDays(n)
        val events = s.events.filter { it.occursOn(d) && !it.isClass }.map { eventLine(it, d) }
        val tasks = tasks(s, p).filter { it.date == d }.sortedBy { it.planned }.map { taskLine(it, "") }
        val lines = events + tasks
        if (lines.isEmpty()) null else Fmt.day(d) to lines
    }

    private fun eventLine(e: CalEvent, d: LocalDate): Line {
        val time = when {
            e.allDay -> tr("종일", "All day")
            e.isDeadline -> "~" + Fmt.time(e.startAt.toLocalTime())
            e.startAt.toLocalDate() == d -> Fmt.time(e.startAt.toLocalTime()) + "–" + Fmt.time(e.endAt.toLocalTime())
            else -> "~" + Fmt.time(e.endAt.toLocalTime())
        }
        return Line(time, e.course, e.title)
    }

    private fun taskLine(t: TaskItem, allDayLabel: String): Line {
        val due = t.deadline?.takeIf { t.isPlanned }?.let { tr(" (마감 ", " (due ") + Fmt.md(it.toLocalDate()) + ")" } ?: ""
        return Line(t.time?.let { "~" + Fmt.time(it) } ?: allDayLabel, t.course, t.title + due, t.id)
    }

    /** What's on now or next today (timed events), and the next deadline within 7 days. */
    fun upcoming(s: Snapshot, now: LocalDateTime): List<Upcoming> {
        val out = mutableListOf<Upcoming>()
        val timed = s.events.filter { !it.allDay && !it.isDeadline && it.startAt != it.endAt }.sortedBy { it.start }
        val current = timed.firstOrNull { !it.startAt.isAfter(now) && it.endAt.isAfter(now) }
        val next = timed.firstOrNull { it.startAt.isAfter(now) && it.startAt.toLocalDate() == now.toLocalDate() }
        if (current != null) {
            out += Upcoming(tr("지금", "Now"), current.title, current.course, tr("~", "until ") + Fmt.time(current.endAt.toLocalTime()), false)
        }
        if (next != null) {
            out += Upcoming(tr("다음", "Next"), next.title, next.course, Fmt.until(now, next.startAt), false)
        }
        deadlines(s, now, now.plusDays(7)).firstOrNull()?.let {
            out += Upcoming(tr("마감", "Due"), it.title, it.course, Fmt.until(now, it.at), true)
        }
        return out
    }

    // ---- notification text ----

    fun headline(s: Snapshot, p: Prefs, today: LocalDate): String {
        val n = todayTasks(s, p, today).size
        val free = Fmt.duration(DaySlice.of(s, today).freeHours)
        val overdue = overdue(s, p, today).size
        return tr("할 일 ${n}개 · 빈 시간 $free", "$n to do · $free free") +
            if (overdue > 0) tr(" · 기한 지남 $overdue", " · $overdue overdue") else ""
    }

    fun summary(s: Snapshot, p: Prefs, today: LocalDate): List<String> {
        val out = mutableListOf<String>()
        val overdue = overdue(s, p, today)
        if (overdue.isNotEmpty()) out += tr("기한 지남: ", "Overdue: ") + overdue.take(4).joinToString(", ") { it.title }

        val lines = todayTasks(s, p, today) + todayEvents(s, today)
        if (lines.isEmpty()) out += tr("오늘 일정 없음", "Nothing today")
        lines.take(6).forEach { out += "${it.time}  ${withCourse(it.course, it.title)}" }

        val slice = DaySlice.of(s, today)
        out += if (slice.free.isEmpty()) tr("빈 시간 없음", "No free time")
        else tr("빈 시간 ${Fmt.duration(slice.freeHours)}: ", "Free ${Fmt.duration(slice.freeHours)}: ") +
            slice.free.joinToString(", ") { "${Fmt.clock(it.first)}–${Fmt.clock(it.second)}" }

        val markets = s.markets.filter { it.pct != null }
        if (markets.isNotEmpty()) out += markets.joinToString(" · ") { "${marketName(it.name)} %+.2f%%".format(it.pct) }

        val now = LocalDateTime.now()
        deadlines(s, now, now.plusDays(7)).take(4).forEach {
            out += tr("마감 ", "Due ") + "${Fmt.day(it.at.toLocalDate())} ${Fmt.time(it.at.toLocalTime())} ${withCourse(it.course, it.title)}"
        }
        return out
    }

    fun withCourse(course: String, title: String) = if (course.isNotEmpty()) "[$course] $title" else title
}

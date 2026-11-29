package kr.dhl.studyapp.wake

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When the wake-up alarm rings: a time per weekday (Mon..Sun, null = off), overridden by specific dates.
 * Date lines look like "12/24 off", "12/26 06:30" or "2027-01-02 9:00"; "M/D-M/D" covers a range.
 */
class WakePlan(val days: List<LocalTime?>, val dates: Map<LocalDate, LocalTime?>) {

    fun on(d: LocalDate): LocalTime? = if (d in dates) dates[d] else days[d.dayOfWeek.value - 1]

    /** The next ring strictly after [after] (plus a minute, so a just-fired alarm doesn't repeat). */
    fun next(after: LocalDateTime): LocalDateTime? {
        val from = after.plusMinutes(1)
        for (i in 0..400) {
            val d = from.toLocalDate().plusDays(i.toLong())
            val t = on(d) ?: continue
            val at = d.atTime(t)
            if (at.isAfter(from)) return at
        }
        return null
    }

    companion object {
        fun time(s: String): LocalTime? {
            // "7:00", "7.00" or number-pad "700" / "0700"
            val m = Regex("""^(\d{1,2})[:.]?(\d{2})$""").find(s.trim()) ?: return null
            val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
            return if (h in 0..23 && min in 0..59) LocalTime.of(h, min) else null
        }

        /** "07:00,07:00,,..." → seven times; a single time means every day. */
        fun days(s: String): List<LocalTime?> {
            val parts = s.split(',')
            if (parts.size == 1) return List(7) { time(parts[0]) }
            return List(7) { i -> parts.getOrNull(i)?.let { time(it) } }
        }

        /** Parses the date lines; unparseable lines are ignored. Past M/D dates mean next year. */
        fun dates(text: String, today: LocalDate): Map<LocalDate, LocalTime?> {
            val out = LinkedHashMap<LocalDate, LocalTime?>()
            for (raw in text.lines()) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                val parts = line.split(Regex("\\s+"), limit = 2)
                val value = parts.getOrNull(1)?.trim() ?: continue
                val t = time(value)
                if (t == null && value.lowercase() !in OFF) continue
                val range = parts[0].split(Regex("(?<=\\d)[-~](?=\\d{1,2}/)"))
                val start = date(range[0], today) ?: continue
                val end = range.getOrNull(1)?.let { date(it, start) } ?: start
                var d = start
                while (!d.isAfter(end) && d.isBefore(start.plusDays(366))) { out[d] = t; d = d.plusDays(1) }
            }
            return out
        }

        private fun date(s: String, ref: LocalDate): LocalDate? {
            Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""").find(s)?.let { m ->
                return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
            }
            val m = Regex("""^(\d{1,2})/(\d{1,2})$""").find(s) ?: return null
            val d = runCatching { LocalDate.of(ref.year, m.groupValues[1].toInt(), m.groupValues[2].toInt()) }.getOrNull() ?: return null
            return if (d.isBefore(ref)) d.plusYears(1) else d
        }

        private val OFF = setOf("off", "-", "x", "끔", "없음")
    }
}

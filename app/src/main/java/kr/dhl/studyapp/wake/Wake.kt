package kr.dhl.studyapp.wake

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kr.dhl.studyapp.MainActivity
import kr.dhl.studyapp.data.Prefs
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The daily wake-up alarm: an alarm-clock alarm that starts [WakeService]. */
object Wake {
    private const val CODE = 0x57414B45
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** True while the alarm is ringing; [WakeActivity] closes when it turns false. */
    val ringing = MutableStateFlow(false)

    /** Schedules the next wake-up, or cancels it when no time is set. */
    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val op = PendingIntent.getForegroundService(ctx, CODE, Intent(ctx, WakeService::class.java), FLAGS)
        val time = Prefs(ctx).wakeTime
        if (time == null) {
            am.cancel(op)
            return
        }
        var next = LocalDate.now().atTime(time)
        if (!next.isAfter(LocalDateTime.now().plusMinutes(1))) next = next.plusDays(1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val show = PendingIntent.getActivity(ctx, CODE, Intent(ctx, MainActivity::class.java), FLAGS)
        runCatching { am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), op) }
    }

    fun ringNow(ctx: Context) {
        ctx.startForegroundService(Intent(ctx, WakeService::class.java))
    }

    fun stop(ctx: Context) {
        ctx.stopService(Intent(ctx, WakeService::class.java))
        ringing.value = false
    }
}

package kr.dhl.studyapp.wake

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import kr.dhl.studyapp.R
import kr.dhl.studyapp.i18n.tr

/** Rings and vibrates until the problems are solved in [WakeActivity]; nothing else stops it. */
class WakeService : Service() {
    private var player: MediaPlayer? = null
    private var savedVolume = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("기상 알람", "Wake-up alarm"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(tr("일어나세요", "Wake up"))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(ID, n)
        }
        if (player == null) start()
        Wake.ringing.value = true
        Wake.schedule(this)  // tomorrow
        runCatching { startActivity(Intent(this, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return START_STICKY  // if Android kills the process, it comes back ringing
    }

    private fun start() {
        // Keep the alarm audible: at least 70% alarm volume while ringing, restored afterwards.
        val audio = getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val cur = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        val min = (max * 7 + 9) / 10
        if (cur < min) {
            savedVolume = cur
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, min, 0) }
        }
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                setDataSource(this@WakeService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
        vibrator()?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
    }

    @Suppress("DEPRECATION")
    private fun vibrator() = getSystemService(Vibrator::class.java)

    override fun onTaskRemoved(rootIntent: Intent?) = Unit  // swiping the app away doesn't stop it

    override fun onDestroy() {
        if (savedVolume >= 0) runCatching {
            getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, savedVolume, 0)
        }
        player?.runCatching { stop(); release() }
        player = null
        vibrator()?.cancel()
        Wake.ringing.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "wake"
        private const val ID = 3
    }
}

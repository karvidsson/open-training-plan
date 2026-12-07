package app.opentraining.training

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.opentraining.MainActivity
import app.opentraining.OpenTrainingApp
import app.opentraining.R
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps the rest timer alive with the screen off or the app in the background: an ongoing
 * notification with the countdown and Skip, and a partial wake lock so the end-of-rest
 * vibration fires on time. Runs only while a rest is running.
 */
class RestService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as OpenTrainingApp
        if (intent?.action == ACTION_SKIP) app.workout.stopRest()
        // Always enter the foreground first: Android requires it after startForegroundService.
        ServiceCompat.startForeground(this, ID, build(app), if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        if (job == null) job = scope.launch {
            while (true) {
                val r = app.workout.rest.value ?: break
                hold(r.remainingS())
                getSystemService(NotificationManager::class.java).notify(ID, build(app))
                delay(1000)
            }
            stop()
        }
        return START_NOT_STICKY
    }

    private fun hold(seconds: Int) {
        if (wake?.isHeld == true) return
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OpenTraining:rest").apply {
            setReferenceCounted(false)
            acquire((seconds + 60) * 1000L)
        }
    }

    private fun stop() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        job = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        scope.cancel()
        super.onDestroy()
    }

    private fun build(app: OpenTrainingApp): Notification {
        val r = app.workout.rest.value
        val d = app.workout.draft.value
        val left = r?.remainingS() ?: 0
        val next = r?.next?.let { n -> d?.exercises?.getOrNull(n.exercise)?.let { e ->
            val w = e.weight?.let { " × ${formatWeight(it)} ${d.units}" } ?: ""
            "Next: ${e.name}, set ${n.set + 1} of ${e.sets.size} · ${e.targetReps}$w"
        } } ?: "Rest"
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_WORKOUT).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val skip = PendingIntent.getService(this, 1, Intent(this, RestService::class.java).setAction(ACTION_SKIP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_rest)
            .setContentTitle("Rest ${YouTube.clock(left)}")
            .setContentText(next)
            .setSubText("rest")
            .setProgress(r?.totalS ?: 1, ((r?.totalS ?: 1) - left).coerceAtLeast(0), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .addAction(0, "Skip rest", skip)
            .build()
    }

    companion object {
        private const val ID = 42
        const val CHANNEL = "rest"
        private const val ACTION_SKIP = "app.opentraining.SKIP_REST"

        fun createChannel(c: Context) {
            val ch = NotificationChannel(CHANNEL, "Rest timer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "The countdown between sets, on the lock screen"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        fun start(c: Context) {
            runCatching { ContextCompat.startForegroundService(c, Intent(c, RestService::class.java)) }
        }
    }
}

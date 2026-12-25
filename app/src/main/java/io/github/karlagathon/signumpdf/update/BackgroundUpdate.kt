package io.github.karlagathon.signumpdf.update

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
import io.github.karlagathon.signumpdf.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 1.4.5 item 30 (owner: "the download must go on when I leave the Updates screen or the app"): the download runs in
 * an app-wide scope, kept alive by a small foreground service that shows the progress as a notification (with
 * Pause). When the file is checked (SHA-256 + SIGNUM's certificate) the install starts at once if SIGNUM is open,
 * otherwise a notification "Ready to install" opens it — Android always asks the user to confirm; nothing is silent.
 */
object BackgroundUpdate {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    val running: Boolean get() = job?.isActive == true

    fun start(ctx: Context) {
        if (running) return
        val app = ctx.applicationContext
        job = scope.launch {
            runCatching { app.startForegroundService(Intent(app, UpdateService::class.java)) }
            try {
                if (!SmartUpdate.canInstall(app)) {
                    io.github.karlagathon.signumpdf.ui.App.toast(app.getString(R.string.update_allow_install))
                    runCatching { app.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        android.net.Uri.parse("package:" + app.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    return@launch
                }
                val apk = SmartUpdate.download(app) ?: return@launch
                if (io.github.karlagathon.signumpdf.ui.App.activity != null && foreground) SmartUpdate.install(app, apk)
                else UpdateService.notifyReady(app)
            } finally {
                // 1.7.2: stopping a foreground service before it has shown its notification crashes the app
                // (ForegroundServiceDidNotStartInTimeException); a service that is not up yet stops itself
                val mine = job == null || job === coroutineContext[Job]
                if (mine && UpdateService.up) runCatching { app.stopService(Intent(app, UpdateService::class.java)) }
            }
        }
    }

    /** Pause keeps what was already downloaded; the next start continues from there */
    fun pause() { job?.cancel(); job = null }

    /** set by the activity (onResume / onPause) */
    @Volatile var foreground = false
}

class UpdateService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE) { BackgroundUpdate.pause(); stopSelf(); return START_NOT_STICKY }
        ensureChannel(this)
        val n = progress(this)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(ID, n)
        up = true
        if (!BackgroundUpdate.running) { stopSelf(); return START_NOT_STICKY }
        scope.launch {
            while (isActive) {
                delay(1000)
                runCatching { getSystemService(NotificationManager::class.java).notify(ID, progress(this@UpdateService)) }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { up = false; scope.cancel(); super.onDestroy() }

    companion object {
        /** true once the notification is shown: only then may somebody else stop the service */
        @Volatile var up = false
        private const val CHANNEL = "signum_updates"
        private const val ID = 4501
        private const val ID_READY = 4502
        const val ACTION_PAUSE = "io.github.karlagathon.signumpdf.update.PAUSE"

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null)
                nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.updates_title), NotificationManager.IMPORTANCE_LOW))
        }

        private fun openApp(ctx: Context): PendingIntent {
            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("open_updates", true)
            } ?: Intent()
            return PendingIntent.getActivity(ctx, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        fun progress(ctx: Context): Notification {
            val total = SmartUpdate.total; val done = SmartUpdate.bytes
            val pct = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0
            val text = if (total > 0) ctx.getString(R.string.u145_notif_progress, pct, done / 1048576, total / 1048576)
                else ctx.getString(R.string.update_verifying)
            val pause = PendingIntent.getService(ctx, 1, Intent(ctx, UpdateService::class.java).setAction(ACTION_PAUSE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return Notification.Builder(ctx, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(ctx.getString(R.string.u145_notif_title, SmartUpdate.info?.versionName ?: ""))
                .setContentText(text).setProgress(100, pct, total <= 0).setOngoing(true).setOnlyAlertOnce(true)
                .setContentIntent(openApp(ctx))
                .addAction(Notification.Action.Builder(null, ctx.getString(R.string.u145_pause), pause).build())
                .build()
        }

        fun notifyReady(ctx: Context) {
            ensureChannel(ctx)
            val n = Notification.Builder(ctx, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(ctx.getString(R.string.u145_ready_title))
                .setContentText(ctx.getString(R.string.u145_ready_text))
                .setAutoCancel(true).setContentIntent(openApp(ctx)).build()
            runCatching { ctx.getSystemService(NotificationManager::class.java).notify(ID_READY, n) }
        }
    }
}

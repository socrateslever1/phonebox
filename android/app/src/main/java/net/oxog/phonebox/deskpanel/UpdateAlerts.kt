package net.oxog.phonebox.deskpanel

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Opt-in periodic checks of public, stable releases. Not a push service and never installs an APK. */
internal object UpdateAlerts {
    const val PERMISSION_REQUEST = 7313
    const val DOWNLOADS = "https://socrateslever1.github.io/phonebox/#downloads"
    private const val API = "https://api.github.com/repos/socrateslever1/phonebox/releases/latest"
    private const val BASE = "https://github.com/socrateslever1/phonebox/releases/download/"
    private const val PREFS = "phonebox-release-alerts"
    private const val CHANNEL = "phonebox-updates"
    private const val PERIODIC = 73130
    private const val INITIAL = 73131
    private const val NOTICE = 73132
    private val versionPattern = Regex("""\d{1,6}\.\d{1,6}\.\d{1,6}""")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(ctx: Context): Boolean = prefs(ctx).getBoolean("enabled", false)

    fun configure(ctx: Context, enable: Boolean): Boolean {
        val scheduler = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return false
        if (!enable) {
            prefs(ctx).edit().putBoolean("enabled", false).apply()
            scheduler.cancel(PERIODIC); scheduler.cancel(INITIAL)
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTICE)
            return true
        }
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val component = ComponentName(ctx, UpdateCheckJob::class.java)
        val periodic = JobInfo.Builder(PERIODIC, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(60L * 60 * 1000)
            .setPersisted(true).build()
        return try {
            if (scheduler.schedule(periodic) != JobScheduler.RESULT_SUCCESS) return false
            prefs(ctx).edit().putBoolean("enabled", true).apply()
            // The one-shot check is best-effort; the persisted periodic job remains active.
            scheduler.schedule(JobInfo.Builder(INITIAL, component).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
            true
        } catch (_: RuntimeException) {
            scheduler.cancel(PERIODIC); scheduler.cancel(INITIAL)
            prefs(ctx).edit().putBoolean("enabled", false).apply()
            false
        }
    }

    internal fun isNewer(candidate: String, current: String): Boolean {
        if (!versionPattern.matches(candidate) || !versionPattern.matches(current)) return false
        val a = candidate.split('.').map(String::toInt)
        val b = current.split('.').map(String::toInt)
        for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    internal fun candidate(json: JSONObject, current: String): String? {
        if (!json.has("draft") || !json.has("prerelease") || json.optBoolean("draft", true) || json.optBoolean("prerelease", true)) return null
        val tag = json.optString("tag_name")
        if (!tag.startsWith("v")) return null
        val version = tag.substring(1)
        if (!isNewer(version, current)) return null
        val assets = json.optJSONArray("assets") ?: return null
        val required = setOf("PhoneBox-$version.apk", "SHA256SUMS-$version.txt", "signature.txt")
        val available = mutableSetOf<String>()
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name in required && asset.optString("browser_download_url") == "$BASE$tag/$name" &&
                asset.optString("state") == "uploaded" && asset.optLong("size") > 0) available.add(name)
        }
        return version.takeIf { available == required }
    }

    /** Fixed HTTPS host, no redirects, no credentials, bounded response size and network deadlines. */
    fun latest(): String? {
        val c = URL(API).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "PhoneBox/" + BuildConfig.VERSION_NAME)
            val status = c.responseCode
            if (status == 404) return null // no stable release yet
            if (status != 200) throw java.io.IOException("Release lookup failed: $status")
            val output = ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw InterruptedException()
                    val n = input.read(buf)
                    if (n < 0) break
                    if (output.size() + n > 512 * 1024) throw java.io.IOException("Release metadata too large")
                    output.write(buf, 0, n)
                }
            }
            return candidate(JSONObject(output.toString("UTF-8")), BuildConfig.VERSION_NAME)
        } finally { c.disconnect() }
    }

    @SuppressLint("MissingPermission")
    fun notifyVersion(ctx: Context, version: String) {
        if (!enabled(ctx) || prefs(ctx).getString("notified", "") == version) return
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= 24 && !manager.areNotificationsEnabled()) return
        val pt = ctx.resources.configuration.locale.language == "pt"
        val channelName = if (pt) "Atualizações do PhoneBox" else "PhoneBox updates"
        val title = if (pt) "Nova versão do PhoneBox" else "New PhoneBox version"
        val message = if (pt) "Versão $version disponível. Confira a assinatura e instale pela central oficial." else "Version $version available. Check the signing details and install from the official download center."
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, channelName, NotificationManager.IMPORTANCE_DEFAULT))
            if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return
            Notification.Builder(ctx, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(ctx)
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOADS)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val action = PendingIntent.getActivity(ctx, NOTICE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = builder.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title)
            .setContentText(message).setStyle(Notification.BigTextStyle().bigText(message)).setContentIntent(action).setAutoCancel(true).build()
        try {
            manager.notify(NOTICE, notification)
            prefs(ctx).edit().putString("notified", version).apply()
        } catch (_: SecurityException) { /* user revoked notification permission */ }
    }
}

/** JobService callbacks run on main; each worker is cancellable and stale results are ignored. */
class UpdateCheckJob : JobService() {
    private val workers = mutableMapOf<Int, Thread>()
    private val main = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
        if (!UpdateAlerts.enabled(this)) return false
        val id = params.jobId
        workers.remove(id)?.interrupt()
        val worker = Thread({
            var version: String? = null
            var retry = false
            try { version = UpdateAlerts.latest() }
            catch (_: InterruptedException) { }
            catch (_: Exception) { retry = true }
            val self = Thread.currentThread()
            main.post {
                if (workers[id] !== self) return@post
                workers.remove(id)
                if (UpdateAlerts.enabled(this)) version?.let { UpdateAlerts.notifyVersion(this, it) }
                jobFinished(params, retry && UpdateAlerts.enabled(this))
            }
        }, "phonebox-release-check")
        workers[id] = worker
        worker.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        workers.remove(params.jobId)?.interrupt()
        return UpdateAlerts.enabled(this)
    }

    override fun onDestroy() {
        workers.values.forEach { it.interrupt() }
        workers.clear()
        super.onDestroy()
    }
}

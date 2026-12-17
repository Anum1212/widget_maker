package dev.widgetmaker.app.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates from the app's GitHub releases: finds a newer release, downloads its APK and hands it
 * to Android's installer. Android asks the person to confirm the first time; once the app has
 * installed itself, later updates can go through without asking (Android 12+).
 */
object AppUpdater {
    private const val LATEST = "https://api.github.com/repos/Anum1212/widget_maker/releases/latest"

    data class Release(val version: String, val notes: String, val apkUrl: String, val size: Long)

    sealed interface State {
        data object Idle : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val progress: Float) : State
        data object Installing : State
        data class Failed(val message: String) : State
    }

    val state = MutableStateFlow<State>(State.Idle)

    fun installedVersion(c: Context): String =
        c.packageManager.getPackageInfo(c.packageName, 0).versionName.orEmpty()

    /** The latest release if it is newer than this app, else null. Network errors count as none. */
    suspend fun check(c: Context): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val json = conn.inputStream.use { JSONObject(it.bufferedReader().readText()) }
            val version = json.getString("tag_name").removePrefix("v")
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return@runCatching null
            if (!isNewer(version, installedVersion(c))) return@runCatching null
            Release(version, json.optString("body"), apk.getString("browser_download_url"), apk.optLong("size"))
        }.getOrNull()
    }

    /** Checks once and, if there is a newer release, offers it. */
    suspend fun checkAndOffer(c: Context) {
        if (state.value !is State.Idle) return
        check(c)?.let { state.value = State.Available(it) }
    }

    fun dismiss() { state.value = State.Idle }

    /** "1.11.0" is newer than "1.10.2"; a "-dev" suffix is ignored. */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(latest); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Downloads the release and starts installing it. */
    suspend fun update(c: Context, release: Release) {
        val app = c.applicationContext
        state.value = State.Downloading(release, 0f)
        val file = File(app.cacheDir, "updates/widget-studio.apk").apply { parentFile?.mkdirs() }
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                var url = URL(release.apkUrl)
                var conn: HttpURLConnection
                // GitHub sends release files through a redirect to its storage host.
                while (true) {
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000; readTimeout = 30_000; instanceFollowRedirects = false
                    }
                    if (conn.responseCode in 300..399) { url = URL(url, conn.getHeaderField("Location")); conn.disconnect() } else break
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.size
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) state.value = State.Downloading(release, (done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                true
            }.getOrElse { false }
        }
        if (!ok) { state.value = State.Failed("The download didn't finish. Check your connection and try again."); return }
        state.value = State.Installing
        withContext(Dispatchers.IO) { install(app, file) }
    }

    private fun install(c: Context, apk: File) {
        val installer = c.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(c.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        runCatching {
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { out -> input.copyTo(out); session.fsync(out) }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val status = PendingIntent.getBroadcast(c, id, Intent(c, InstallResultReceiver::class.java), flags)
                session.commit(status.intentSender)
            }
        }.onFailure { state.value = State.Failed("Android couldn't start the install.") }
    }
}

/** Hears back from Android's installer: asks the person to confirm, or reports a failure. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> AppUpdater.dismiss()
            PackageInstaller.STATUS_FAILURE_ABORTED -> AppUpdater.dismiss()
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                AppUpdater.state.value = AppUpdater.State.Failed("This update is signed differently from the installed app, so Android won't install it over it.")
            else -> AppUpdater.state.value = AppUpdater.State.Failed(
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "The update didn't install.",
            )
        }
    }
}

package com.mambamusic.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.content.FileProvider
import com.mambamusic.app.BuildConfig
import okhttp3.Request
import org.json.JSONObject
import java.io.File

data class UpdateInfo(val versionName: String, val versionCode: Int, val apkUrl: String, val notes: String)

/** Busca versiones nuevas en los Releases de GitHub y las instala. */
object Updater {
    private const val API = "https://api.github.com/repos/baskettv23/MambaMusic/releases/latest"

    val currentVersion: String get() = BuildConfig.VERSION_NAME
    val currentCode: Int get() = BuildConfig.VERSION_CODE

    /** Devuelve la versión nueva, o null si ya estás al día. Llamar fuera del hilo principal. */
    fun check(): UpdateInfo? {
        val req = Request.Builder().url(API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MambaMusic")
            .build()
        MusicRepo.http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("GitHub respondió ${resp.code}")
            val o = JSONObject(resp.body?.string() ?: "{}")
            val tag = o.optString("tag_name") // v1.0.N
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
            val assets = o.optJSONArray("assets") ?: return null
            var url: String? = null
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url")
            }
            if (url == null || code <= currentCode) return null
            return UpdateInfo(tag.removePrefix("v"), code, url, o.optString("body"))
        }
    }

    /** Baja el APK. progress va de 0 a 1. */
    fun download(context: Context, info: UpdateInfo, progress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "MambaMusic-${info.versionName}.apk")
        val req = Request.Builder().url(info.apkUrl).header("User-Agent", "MambaMusic").build()
        MusicRepo.http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Descarga falló (${resp.code})")
            val body = resp.body ?: throw IllegalStateException("Descarga vacía")
            val total = body.contentLength()
            body.byteStream().use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) progress(done.toFloat() / total)
                    }
                }
            }
        }
        progress(1f)
        return file
    }

    /** ¿Android deja instalar apps desde MambaMusic? */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        context.startActivity(
            Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

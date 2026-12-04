package com.junkfood.seal.util

import android.content.Context
import com.yausername.youtubedl_common.utils.ZipUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Installs the optional FFmpeg runtime outside the base APK.
 *
 * yt-dlp's Android wrapper looks for FFmpeg libraries in:
 * noBackupFilesDir/youtubedl-android/packages/ffmpeg/usr/lib
 */
object FFmpegSupport {
    private const val DOWNLOAD_URL =
        "https://github.com/nadimislamtest/Sealplus-by-shimul/releases/download/" +
            "ffmpeg-addon-v0.18.1-arm64/ffmpeg-arm64-v0.18.1.zip"
    private const val EXPECTED_SHA256 =
        "4664a895283f9f31786be39b0c484c1f96631f02c7c7f9c70a4a4a2da324a092"

    private fun installDirectory(context: Context): File =
        File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg")

    fun isInstalled(context: Context): Boolean =
        File(installDirectory(context), "usr/lib/libavcodec.so.61.19.101").isFile

    suspend fun install(context: Context) {
        withContext(Dispatchers.IO) {
            if (isInstalled(context)) return@withContext

            val archive = File(context.cacheDir, "ffmpeg-arm64-v0.18.1.zip")
            val connection = (URL(DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }

            try {
                connection.connect()
                if (connection.responseCode !in 200..299) {
                    throw IOException("FFmpeg download failed: HTTP ${connection.responseCode}")
                }

                connection.inputStream.use { input ->
                    FileOutputStream(archive).use { output -> input.copyTo(output) }
                }

                val digest = MessageDigest.getInstance("SHA-256")
                val actualSha256 = archive.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }
                if (!actualSha256.equals(EXPECTED_SHA256, ignoreCase = true)) {
                    throw IOException("FFmpeg package checksum mismatch")
                }

                val destination = installDirectory(context)
                destination.deleteRecursively()
                destination.mkdirs()
                ZipUtils.unzip(archive, destination)

                if (!isInstalled(context)) {
                    destination.deleteRecursively()
                    throw IOException("FFmpeg package is incomplete")
                }
            } finally {
                connection.disconnect()
                archive.delete()
            }
        }
    }
}

package com.nuvio.tv.updater

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApkDownloader @Inject constructor(
    private val okHttpClient: OkHttpClient
) {

    suspend fun download(
        url: String,
        destinationFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
        digest: String? = null
    ): Result<File> {
        return runCatching {
            destinationFile.parentFile?.mkdirs()
            // Resume only an exact, digest-identified release asset. The store verifies
            // the entire file and its signing certificate before handing it to Android.
            val identity = digest?.removePrefix("sha256:")?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
            val partial = File(destinationFile.parentFile, destinationFile.name + "." + (identity ?: "fresh") + ".part")
            val offset = if (identity == null) 0L else partial.length()
            val request = Request.Builder().url(url).header("Accept-Encoding", "identity")
                .apply { if (offset > 0) header("Range", "bytes=$offset-") }
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 416) partial.delete()
                if (response.code !in listOf(200, 206)) throw java.io.IOException("HTTP ${response.code}")
                val append = response.code == 206
                if (append && (offset <= 0 || response.header("Content-Range")?.startsWith("bytes $offset-") != true)) {
                    partial.delete()
                    throw java.io.IOException("Unexpected response range")
                }
                val body = response.body ?: error("Empty download body")
                val start = if (append) offset else 0L
                val total = body.contentLength().takeIf { it > 0 }?.plus(start)
                body.byteStream().use { input ->
                    FileOutputStream(partial, append).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var downloaded = start
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                        output.flush()
                    }
                }
            }

            check(partial.renameTo(destinationFile)) { "Could not save APK" }
            destinationFile
        }
    }
}

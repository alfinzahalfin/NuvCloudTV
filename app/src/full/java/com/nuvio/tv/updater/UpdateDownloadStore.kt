package com.nuvio.tv.updater

import android.content.Context
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.updater.model.AppUpdate
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the downloaded update APK in app storage and remembers which release it belongs to, so a download made in the
 * background can be installed later, from the banner or by the idle install job.
 */
@Singleton
class UpdateDownloadStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val updatePreferences: UpdatePreferences,
    private val apkDownloader: ApkDownloader
) {
    // Files storage instead of cache, which the system may clear before the update is installed.
    private val updatesDir: File get() = File(context.filesDir, "updates")

    // The banner and the background job can ask for the same download; the second one waits and reuses the file.
    private val downloadMutex = Mutex()

    fun destinationFor(update: AppUpdate): File {
        val safeName = update.assetName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(updatesDir, update.tag.replace(Regex("[^a-zA-Z0-9._-]"), "_") + "-" + safeName)
    }

    /** Returns the already downloaded APK for this release, or null when it is missing or incomplete. */
    suspend fun downloadedFileFor(update: AppUpdate): File? {
        val (tag, path) = updatePreferences.downloadedUpdate.first() ?: return null
        if (tag != update.tag) return null
        val file = File(path)
        val expectedSize = update.assetSizeBytes
        return file.takeIf { it == destinationFor(update) && it.exists() && (expectedSize == null || it.length() == expectedSize) }
    }

    /** Returns the downloaded APK when it is for a version newer than the installed one. */
    suspend fun pendingInstall(): Pair<String, File>? {
        val (tag, path) = updatePreferences.downloadedUpdate.first() ?: return null
        if (!ReleaseSelector.permitsTag(updatePreferences.updateChannel.first(), tag)) return null
        val file = File(path)
        if (!file.exists() || !VersionUtils.isRemoteNewer(tag, BuildConfig.VERSION_NAME)) return null
        return tag to file
    }

    suspend fun download(
        update: AppUpdate,
        channel: UpdateChannel,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit = { _, _ -> }
    ): Result<File> = downloadMutex.withLock {
        if (channel != updatePreferences.updateChannel.first() || !ReleaseSelector.permitsTag(channel, update.tag)) {
            return@withLock Result.failure(IllegalStateException("Update channel changed"))
        }
        downloadedFileFor(update)?.let { return@withLock Result.success(it) }
        val destination = destinationFor(update)
        if (context.filesDir.usableSpace < (update.assetSizeBytes ?: 0L) + 8L * 1024 * 1024) {
            return@withLock Result.failure(java.io.IOException("Insufficient storage for APK"))
        }
        suspend fun attempt() = apkDownloader.download(update.assetUrl, destination, onProgress, update.digest)
            .mapCatching { file ->
                try {
                    if ((update.assetSizeBytes != null && file.length() != update.assetSizeBytes) ||
                        !verifyDigest(file, update.digest)) throw java.io.IOException("APK integrity check failed")
                    ApkInstaller.validate(context, file)
                    file
                } catch (e: Exception) {
                    file.delete()
                    throw e
                }
            }
        val first = attempt()
        val result = if (first.exceptionOrNull() is java.io.IOException) {
            kotlinx.coroutines.delay(1500)
            attempt()
        } else first
        if (channel != updatePreferences.updateChannel.first()) {
            destination.delete()
            return@withLock Result.failure(IllegalStateException("Update channel changed"))
        }
        result
            .onSuccess { file ->
                updatesDir.listFiles()?.filter { it != file }?.forEach { it.delete() }
                com.nuvio.tv.ui.screens.settings.snapshotBeforeUpdate(context)
                updatePreferences.setDownloadedUpdate(update.tag, file.absolutePath)
            }
    }

    // Historical builds never enter the automatic installer queue.
    internal suspend fun exportOlder(update: AppUpdate, destination: android.net.Uri?) {
        require(VersionUtils.isRemoteNewer(BuildConfig.VERSION_NAME, update.tag))
        val channel = updatePreferences.updateChannel.first()
        require(ReleaseSelector.permitsTag(channel, update.tag))
        val folder = File(context.cacheDir, "archive-" + java.util.UUID.randomUUID())
        val file = File(folder, "archive.apk")
        val resolver = context.contentResolver
        try {
            apkDownloader.download(update.assetUrl, file, { _, _ -> }, update.digest).getOrThrow()
            require(verifyDigest(file, update.digest))
            ApkInstaller.validate(context, file, archiveTag = update.tag)
            check(channel == updatePreferences.updateChannel.first())
            if (destination != null) {
                checkNotNull(resolver.openOutputStream(destination)).use { file.inputStream().use { src -> src.copyTo(it) } }
            } else if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, update.tag + "-" + update.assetName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
                try {
                    checkNotNull(resolver.openOutputStream(uri)).use { output ->
                        file.inputStream().use { it.copyTo(output) }
                    }
                    values.clear()
                    values.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
                    check(resolver.update(uri, values, null, null) == 1)
                } catch (failure: Exception) {
                    resolver.delete(uri, null, null)
                    throw failure
                }
            } else error("Choose an APK destination")
        } finally {
            folder.deleteRecursively()
        }
    }

    /** Drops the downloaded APK once it is installed, outdated, or no longer wanted. */
    suspend fun clear() = downloadMutex.withLock {
        updatesDir.deleteRecursively()
        updatePreferences.setDownloadedUpdate(null, null)
    }

    suspend fun clearIfInstalled() {
        val (tag, _) = updatePreferences.downloadedUpdate.first() ?: return
        if (!VersionUtils.isRemoteNewer(tag, BuildConfig.VERSION_NAME)) clear()
    }
}

internal fun verifyDigest(file: File, digest: String?): Boolean {
    if (digest == null) return true // Older GitHub assets still require a matching signing certificate.
    val hash = java.security.MessageDigest.getInstance("SHA-256")
    java.security.DigestInputStream(file.inputStream(), hash).use { input ->
        val buffer = ByteArray(65536)
        while (input.read(buffer) != -1) { /* digest stream */ }
    }
    return digest.equals("sha256:" + hash.digest().joinToString("") { "%02x".format(it) }, true)
}

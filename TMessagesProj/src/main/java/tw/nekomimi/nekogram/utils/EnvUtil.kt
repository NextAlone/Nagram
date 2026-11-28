package tw.nekomimi.nekogram.utils

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLog
import tw.nekomimi.nekogram.NekoConfig
import java.io.File
import java.io.FileOutputStream
import java.util.*

object EnvUtil {

    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    val rootDirectories: List<File> by lazy {

        try {
            val mStorageManager = ApplicationLoader.applicationContext.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            (mStorageManager.javaClass.getMethod("getVolumePaths").invoke(mStorageManager) as Array<String>).map { File(it) }
        } catch (_:  Throwable) {
            AndroidUtilities.getRootDirs()
        }

    }

    @JvmStatic
    val availableDirectories
        get() = LinkedList<File>().apply {

            add(File(ApplicationLoader.getDataDirFixed(), "files/media"))
            add(File(ApplicationLoader.getDataDirFixed(), "cache/media"))

            rootDirectories.forEach {

                add(File(it, "Android/data/" + ApplicationLoader.applicationContext.packageName + "/files"))
                add(File(it, "Android/data/" + ApplicationLoader.applicationContext.packageName + "/cache"))

            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                add(Environment.getExternalStoragePublicDirectory("Nagram"))
            }

        }.map { it.path }.toTypedArray()

    // This is the only media path of NekoX, don't use other!
    @JvmStatic
    fun getTelegramPath(): File {

        if (NekoConfig.cachePath.String() == "") {
            // https://github.com/NekoX-Dev/NekoX/issues/284
            NekoConfig.cachePath.setConfigString(availableDirectories[2])
        }
        val configuredPath = NekoConfig.cachePath.String()
        var telegramPath = File(configuredPath)
        if (configuredPath == writablePath) {
            return telegramPath
        }
        if ((telegramPath.isDirectory || telegramPath.mkdirs()) && isWritable(telegramPath)) {
            writablePath = configuredPath
            return telegramPath
        } else {
            FileLog.e("storage path $configuredPath is not writable, resetting to ${availableDirectories[2]}")
            NekoConfig.cachePath.setConfigString(availableDirectories[2])
        }

        // fallback

        telegramPath = ApplicationLoader.applicationContext.getExternalFilesDir(null) ?: File(availableDirectories[1])

        if (telegramPath.isDirectory || telegramPath.mkdirs()) {

            return telegramPath

        }

        telegramPath = File(availableDirectories[1])

        if (!telegramPath.isDirectory) telegramPath.mkdirs()

        return telegramPath

    }

    // the configured path that passed isWritable(), so the probe runs once per path
    @Volatile
    private var writablePath: String? = null

    // A path kept from an old version (e.g. /sdcard/Android/data/...) may exist but reject writes
    // with EACCES, which breaks every file Nagram writes into caches/, including shared files.
    private fun isWritable(dir: File): Boolean {
        val probe = File(File(dir, "caches"), ".nagram_write_probe")
        return try {
            probe.parentFile?.mkdirs()
            FileOutputStream(probe).use { it.write(0) }
            probe.delete()
            true
        } catch (e: Exception) {
            FileLog.e(e)
            false
        }
    }

    @JvmStatic
    fun getShareCachePath(): File {
        // fix SDK < A11
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return getTelegramPath()
        }
        return File(availableDirectories[3])
    }
}

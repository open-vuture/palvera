package com.openvuture.palvera

import android.app.Application
import android.util.Log
import com.openvuture.palvera.data.BackupFileSwap
import java.io.IOException

/** Holds PalveraContainer: the island service outlives the launcher activity. */
class PalveraApplication : Application() {

    val container: PalveraContainer by lazy { PalveraContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Finish or undo an interrupted wallpaper/font import before anything reads them.
        try {
            BackupFileSwap(filesDir).recover()
        } catch (e: IOException) {
            Log.w("PalveraApplication", "cannot recover an interrupted settings import in ${filesDir.path}", e)
        }
    }
}

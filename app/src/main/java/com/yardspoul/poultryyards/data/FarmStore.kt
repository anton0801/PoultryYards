package com.yardspoul.poultryyards.data

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileOutputStream

/** Keeps the farm in one JSON file in app storage, written atomically on every change. */
class FarmStore(context: Context) {
    sealed interface Loaded {
        data object Empty : Loaded
        data class Farm(val data: FarmData) : Loaded
        data object Broken : Loaded
    }

    private val file = AtomicFile(File(context.filesDir, "poultry-yard-v1.json"))

    fun load(): Loaded = try {
        if (!file.baseFile.exists()) {
            Loaded.Empty
        } else {
            FarmJson.decode(String(file.readFully(), Charsets.UTF_8))?.let { Loaded.Farm(it) } ?: Loaded.Broken
        }
    } catch (_: Exception) {
        Loaded.Broken
    }

    fun save(data: FarmData): Boolean {
        var out: FileOutputStream? = null
        return try {
            out = file.startWrite()
            out.write(FarmJson.encode(data).toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
            true
        } catch (_: Exception) {
            out?.let { file.failWrite(it) }
            false
        }
    }
}

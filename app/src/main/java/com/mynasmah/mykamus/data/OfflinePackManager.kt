package com.mynasmah.mykamus.data

import android.content.Context
import android.util.Log
import com.mynasmah.mykamus.data.offline.OfflineChanges
import com.mynasmah.mykamus.data.online.Change
import com.mynasmah.mykamus.data.online.DictionaryApi
import com.mynasmah.mykamus.data.recovery.FailureKind
import com.mynasmah.mykamus.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the offline dictionary is busy with. */
enum class OfflineTask { DOWNLOADING, CHECKING, UPDATING, REMOVING }

data class OfflineState(
        val info: OfflinePackInfo,
        val task: OfflineTask? = null,
        /** Of the download, 0 to 100; null when the server does not say how large it is. */
        val percent: Int? = null,
        /** The website has corrections this device does not have yet; null until it has been asked. */
        val updateAvailable: Boolean? = null,
        val failure: FailureKind? = null
)

/**
 * Downloads, updates and removes the offline dictionary. A single instance with its own scope, so leaving the screen
 * does not stop a download.
 */
@Singleton
class OfflinePackManager @Inject constructor(
        @ApplicationContext private val context: Context,
        private val helper: DatabaseHelper,
        private val api: DictionaryApi,
        @IoDispatcher io: CoroutineDispatcher
) {

    private val scope = CoroutineScope(SupervisorJob() + io)

    private val _state = MutableStateFlow(OfflineState(OfflinePack.read(context)))
    val state: StateFlow<OfflineState> = _state.asStateFlow()

    /** Downloads the dictionary, installs it and brings it up to date. */
    fun download() = run(OfflineTask.DOWNLOADING) {

        val pack = OfflinePack.file(context)
        val part = File(pack.path + ".part")
        pack.parentFile?.mkdirs()

        try {
            FileOutputStream(part).use { sink ->
                api.download(OfflinePack.DOWNLOAD_PATH, sink) { done, total ->
                    if (total > 0) _state.update { it.copy(percent = (done * 100 / total).toInt().coerceIn(0, 100)) }
                }
            }
            if (!part.renameTo(pack)) throw IOException("The download could not be kept")
            try {
                // Verifies the size and SHA-256 before anything is put in place.
                helper.ensureDatabase()
            } catch (e: Exception) {
                pack.delete()
                throw e
            }
        } finally {
            part.delete()
        }

        helper.deleteEarlierVersions()
        _state.update { it.copy(task = OfflineTask.UPDATING, percent = null, info = OfflinePack.read(context)) }

        // The dictionary is already usable: when the corrections cannot be fetched now, "Update" gets them later.
        _state.update { it.copy(updateAvailable = true) }
        applyUpdate()
    }

    /** Asks the website whether there is something newer than what is on the device. */
    fun check() = run(OfflineTask.CHECKING) {
        if (!helper.databaseExists()) return@run
        val newer = api.changes(helper.version()).changes.isNotEmpty()
        _state.update { it.copy(updateAvailable = newer) }
    }

    fun update() = run(OfflineTask.UPDATING) { applyUpdate() }

    fun remove() = run(OfflineTask.REMOVING) {
        helper.remove()
        _state.update { it.copy(updateAvailable = null) }
    }

    private fun applyUpdate() {

        var version = helper.version()
        val changes = ArrayList<Change>()

        // Everything first, so that the dictionary is written once and never left half updated.
        do {
            val page = api.changes(version)
            if (page.hasMore && page.version <= version) throw IOException("The list of changes does not move forward")
            changes += page.changes
            version = page.version
        } while (page.hasMore)

        if (changes.isNotEmpty()) helper.update { OfflineChanges.apply(it, changes, version) }

        _state.update { it.copy(updateAvailable = false) }
    }

    /** One task at a time; a second request while busy is ignored. */
    private fun run(task: OfflineTask, block: () -> Unit) {

        synchronized(this) {
            if (_state.value.task != null) return
            _state.update { it.copy(task = task, percent = null, failure = null) }
        }

        scope.launch {
            var failure: FailureKind? = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("OfflinePack", "The offline dictionary task $task failed", e)
                failure = if (e is IOException && FailureKind.of(e) == FailureKind.UNKNOWN) FailureKind.NO_CONNECTION else FailureKind.of(e)
            }
            _state.update { it.copy(task = null, percent = null, failure = failure, info = OfflinePack.read(context)) }
        }
    }
}

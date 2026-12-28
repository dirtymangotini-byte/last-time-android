package com.mangotini.lasttime

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.lasttime.domain.BackupCodec
import com.mangotini.lasttime.domain.BackupData
import com.mangotini.lasttime.domain.BackupException
import com.mangotini.lasttime.domain.ItemSchedule
import com.mangotini.lasttime.domain.LogEntry
import com.mangotini.lasttime.domain.Schedule
import com.mangotini.lasttime.domain.TrackedItem
import com.mangotini.lasttime.updates.UpdateCheck
import com.mangotini.lasttime.updates.UpdateInfo
import com.mangotini.lasttime.updates.UpdateManager
import com.mangotini.lasttime.updates.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

data class HomeUiState(
    val entries: List<ItemSchedule> = emptyList(),
    val loading: Boolean = true
)

data class UndoReset(val itemId: Long, val logId: Long, val itemName: String)

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val info: UpdateInfo? = null,
    val downloadedPath: String? = null,
    val message: String? = null,
    val installAllowed: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LastTimeApp
    private val repository = app.repository
    private val updatePrefs = app.updatePrefs
    private val updates = UpdateManager(app)

    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = _now.asStateFlow()

    val items: StateFlow<List<TrackedItem>> = repository.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val logs: StateFlow<List<LogEntry>> = repository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val home: StateFlow<HomeUiState> =
        combine(items, logs, _now) { currentItems, currentLogs, nowMillis ->
            HomeUiState(
                entries = Schedule.evaluateAll(currentItems, currentLogs, nowMillis),
                loading = false
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _undoEvents = MutableSharedFlow<UndoReset>(extraBufferCapacity = 4)
    val undoEvents = _undoEvents.asSharedFlow()

    private val _pendingImport = MutableStateFlow<BackupData?>(null)
    val pendingImport: StateFlow<BackupData?> = _pendingImport.asStateFlow()

    private val _update = MutableStateFlow(UpdateUiState())
    val update: StateFlow<UpdateUiState> = _update.asStateFlow()

    init {
        // One quiet check at app start, at most once a day, never blocking the UI.
        viewModelScope.launch { autoCheckForUpdate() }
    }

    /** Called when the app comes back to the screen, so date labels refresh at midnight. */
    fun refreshNow() {
        _now.value = System.currentTimeMillis()
    }

    // ---------------------------------------------------------------- Items

    fun saveItem(
        itemId: Long?,
        name: String,
        iconKey: String?,
        colorKey: String?,
        intervalDays: Int?,
        note: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val result = runCatching {
                if (itemId == null || itemId <= 0L) {
                    repository.addItem(name, iconKey, colorKey, intervalDays, note, nowMillis)
                } else {
                    repository.updateItem(itemId, name, iconKey, colorKey, intervalDays, note)
                }
            }
            result.onSuccess {
                _now.value = nowMillis
                onSaved()
            }.onFailure {
                _messages.emit("Could not save this item. Check the name and repeat days.")
            }
        }
    }

    fun deleteItem(itemId: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { repository.deleteItem(itemId) }
                .onSuccess {
                    _now.value = System.currentTimeMillis()
                    onDeleted()
                }
                .onFailure { _messages.emit("Could not delete this item. Try again.") }
        }
    }

    fun resetItem(itemId: Long) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            val name = items.value.firstOrNull { it.id == itemId }?.name ?: "Item"
            val logId = runCatching { repository.resetItem(itemId, nowMillis) }.getOrNull()
            if (logId != null) {
                _now.value = nowMillis
                _undoEvents.emit(UndoReset(itemId, logId, name))
            } else {
                _messages.emit("Could not reset this item. Try again.")
            }
        }
    }

    fun undoReset(itemId: Long, logId: Long) {
        viewModelScope.launch {
            runCatching { repository.undoReset(itemId, logId) }
                .onSuccess { _now.value = System.currentTimeMillis() }
                .onFailure { _messages.emit("Could not undo that reset.") }
        }
    }

    // ---------------------------------------------------------------- Backup

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val (allItems, allLogs) = repository.snapshot()
                val nowMillis = System.currentTimeMillis()
                val json = BackupCodec.encode(allItems, allLogs, nowMillis)
                withContext(Dispatchers.IO) {
                    val output = app.contentResolver.openOutputStream(uri, "wt")
                        ?: throw BackupException("Could not open that file for writing.")
                    output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }
            result.onSuccess {
                _messages.emit("Backup saved.")
            }.onFailure {
                _messages.emit("Could not save the backup. Nothing was changed.")
            }
        }
    }

    fun prepareImport(uri: Uri) {
        _pendingImport.value = null
        viewModelScope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { readBackupText(uri) }
                BackupCodec.decode(text)
            }
            result.onSuccess { _pendingImport.value = it }
                .onFailure { _messages.emit(it.message ?: "That file is not a valid LastTime backup.") }
        }
    }

    private fun readBackupText(uri: Uri): String {
        val input = app.contentResolver.openInputStream(uri)
            ?: throw BackupException("Could not open that backup file.")
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > BackupCodec.MAX_BYTES) {
                    throw BackupException("That backup file is too large for LastTime.")
                }
                output.write(buffer, 0, read)
            }
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }

    fun confirmImport() {
        val data = _pendingImport.value ?: return
        viewModelScope.launch {
            runCatching { repository.replaceAll(data) }
                .onSuccess {
                    _pendingImport.value = null
                    _now.value = System.currentTimeMillis()
                    val dates = if (data.history.size == 1) "1 date" else "${data.history.size} dates"
                    _messages.emit("Backup restored: ${data.items.size} items and $dates.")
                }
                .onFailure {
                    _messages.emit("Could not restore the backup. Your current data was not changed.")
                }
        }
    }

    fun dismissImport() {
        _pendingImport.value = null
    }

    // ---------------------------------------------------------------- In-app update

    private suspend fun autoCheckForUpdate() {
        val today = LocalDate.now().toEpochDay()
        if (updatePrefs.lastCheckDay.first() == today) return
        updatePrefs.setLastCheckDay(today)
        when (val result = updates.fetchLatest()) {
            is UpdateResult.Ok -> {
                val info = result.value
                val newer = UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                if (newer && info.key != updatePrefs.dismissedUpdate.first()) {
                    _update.value = UpdateUiState(info = info, installAllowed = updates.canInstall())
                }
            }
            is UpdateResult.Error -> Unit // Quiet on the automatic check; manual checks show errors.
        }
    }

    /** Manual Check for updates. Shows "You are up to date", an error, or the new version. */
    fun checkForUpdates() {
        if (_update.value.checking || _update.value.downloading) return
        viewModelScope.launch {
            _update.value = UpdateUiState(checking = true, installAllowed = updates.canInstall())
            updatePrefs.setLastCheckDay(LocalDate.now().toEpochDay())
            when (val result = updates.fetchLatest()) {
                is UpdateResult.Ok -> {
                    val info = result.value
                    if (UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                        updatePrefs.clearDismissedUpdate()
                        _update.value = UpdateUiState(info = info, installAllowed = updates.canInstall())
                    } else {
                        _update.value = UpdateUiState(
                            checking = false,
                            message = "You are up to date.",
                            installAllowed = updates.canInstall()
                        )
                    }
                }
                is UpdateResult.Error -> {
                    _update.value = UpdateUiState(
                        checking = false,
                        message = result.message,
                        installAllowed = updates.canInstall()
                    )
                }
            }
        }
    }

    /** Hides the offered update until a newer release appears. */
    fun dismissUpdate() {
        val info = _update.value.info
        viewModelScope.launch {
            if (info != null) updatePrefs.setDismissedUpdate(info.key)
            _update.value = UpdateUiState(installAllowed = updates.canInstall())
        }
    }

    /** Downloads the APK to the cache and checks that it opens. Installing needs a second tap. */
    fun downloadUpdate() {
        val info = _update.value.info ?: return
        if (_update.value.downloading) return
        viewModelScope.launch {
            _update.value = _update.value.copy(
                downloading = true,
                message = "Downloading the update…",
                installAllowed = updates.canInstall()
            )
            when (val result = updates.downloadApk(info.apkUrl)) {
                is UpdateResult.Ok -> {
                    _update.value = _update.value.copy(
                        downloading = false,
                        downloadedPath = result.value.absolutePath,
                        message = "Update downloaded. Tap Install update to open the Android installer.",
                        installAllowed = updates.canInstall()
                    )
                }
                is UpdateResult.Error -> {
                    _update.value = _update.value.copy(
                        downloading = false,
                        message = result.message,
                        installAllowed = updates.canInstall()
                    )
                }
            }
        }
    }

    /** Refreshes whether Android allows LastTime to open its update installer. */
    fun refreshInstallPermission() {
        _update.value = _update.value.copy(installAllowed = updates.canInstall())
    }

    /** Opens the Android installer for the downloaded APK. Only called from an Install update tap. */
    fun installDownloadedUpdate() {
        val path = _update.value.downloadedPath ?: return
        if (_update.value.downloading) return
        if (!updates.canInstall()) {
            _update.value = _update.value.copy(
                message = "Allow LastTime to install apps, then tap Install update again.",
                installAllowed = false
            )
            return
        }
        when (val result = updates.install(File(path))) {
            is UpdateResult.Ok -> {
                _update.value = _update.value.copy(
                    message = "Follow the Android installer to finish the update.",
                    installAllowed = updates.canInstall()
                )
            }
            is UpdateResult.Error -> {
                _update.value = _update.value.copy(
                    message = result.message,
                    installAllowed = updates.canInstall()
                )
            }
        }
    }

    /** Opens the Android settings page where installs from LastTime are allowed. */
    fun openInstallSettings() {
        try {
            app.startActivity(updates.installSettingsIntent())
        } catch (t: Throwable) {
            viewModelScope.launch {
                _messages.emit("Could not open install settings. Open Settings, Apps, LastTime.")
            }
        }
    }
}

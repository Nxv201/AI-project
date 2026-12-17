package com.nxv.fundmate.feature.backup

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.backup.BackupFileStore
import com.nxv.fundmate.core.backup.InvalidBackupException
import com.nxv.fundmate.core.data.BackupRepository
import com.nxv.fundmate.core.data.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BackupMessage { EXPORTED, EXPORT_FAILED, IMPORTED, IMPORT_FAILED }

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val repository: BackupRepository,
    private val files: BackupFileStore,
    private val timeProvider: TimeProvider
) : ViewModel() {
    private val _message = MutableStateFlow<BackupMessage?>(null)

    /** The result of the last export or import, until [onMessageShown]. */
    val message: StateFlow<BackupMessage?> = _message.asStateFlow()

    /** Suggested file name, e.g. `fundmate-2026-12-17.json`. */
    fun fileName(): String = "fundmate-${timeProvider.today()}.json"

    fun export(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                files.write(uri, repository.export())
                BackupMessage.EXPORTED
            } catch (e: IOException) {
                Log.w(TAG, "Export failed", e)
                BackupMessage.EXPORT_FAILED
            }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            _message.value = try {
                repository.import(files.read(uri))
                BackupMessage.IMPORTED
            } catch (e: InvalidBackupException) {
                Log.w(TAG, "Import rejected", e)
                BackupMessage.IMPORT_FAILED
            } catch (e: IOException) {
                Log.w(TAG, "Import failed", e)
                BackupMessage.IMPORT_FAILED
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    private companion object {
        const val TAG = "Backup"
    }
}

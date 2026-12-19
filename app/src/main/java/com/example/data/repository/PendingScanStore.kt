package com.example.data.repository

import com.example.core.ImageCompressor
import com.example.domain.model.MealAnalysis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveScanPayload(
    val analysis: MealAnalysis,
    val tempPhotoFile: File?,
    val isSaved: Boolean = false
)

/**
 * Holds the currently inspected meal scan between ScanScreen and ResultScreen.
 * Automatically deletes the temporary processed photo unless the user chooses to save the meal.
 */
@Singleton
class PendingScanStore @Inject constructor() {

    private val _activeScan = MutableStateFlow<ActiveScanPayload?>(null)
    val activeScan: StateFlow<ActiveScanPayload?> = _activeScan.asStateFlow()

    fun setScan(analysis: MealAnalysis, tempPhotoFile: File?) {
        val previous = _activeScan.value
        if (previous != null && previous.tempPhotoFile != tempPhotoFile) {
            ImageCompressor.deleteTempFile(previous.tempPhotoFile)
        }
        _activeScan.value = ActiveScanPayload(
            analysis = analysis,
            tempPhotoFile = tempPhotoFile,
            isSaved = false
        )
    }

    fun updateAnalysis(updated: MealAnalysis) {
        val current = _activeScan.value ?: return
        _activeScan.value = current.copy(analysis = updated)
    }

    fun markSaved() {
        val current = _activeScan.value ?: return
        ImageCompressor.deleteTempFile(current.tempPhotoFile)
        _activeScan.value = current.copy(tempPhotoFile = null, isSaved = true)
    }

    fun discardTempPhotoIfUnsaved() {
        val current = _activeScan.value ?: return
        if (!current.isSaved) {
            ImageCompressor.deleteTempFile(current.tempPhotoFile)
            _activeScan.value = current.copy(tempPhotoFile = null)
        }
    }

    fun clear() {
        val current = _activeScan.value
        ImageCompressor.deleteTempFile(current?.tempPhotoFile)
        _activeScan.value = null
    }
}

package com.example.debug

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ImageCompressor
import com.example.data.ai.FoodAnalyzer
import com.example.data.ai.FoodScanResult
import com.example.domain.model.DietType
import com.example.domain.model.RoastIntensity
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class HarnessFolderEntry(
    val filename: String,
    val uri: Uri
)

data class AccuracyHarnessUiState(
    val folderLabel: String? = null,
    val csvLabel: String? = null,
    val folderImages: List<HarnessFolderEntry> = emptyList(),
    val groundTruthRows: List<GroundTruthRow> = emptyList(),
    val matchedCount: Int = 0,
    val isRunning: Boolean = false,
    val processedCount: Int = 0,
    val totalToProcess: Int = 0,
    val summary: AccuracyReportSummary? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class AccuracyHarnessViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val foodAnalyzer: FoodAnalyzer
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccuracyHarnessUiState())
    val uiState: StateFlow<AccuracyHarnessUiState> = _uiState.asStateFlow()

    private var runJob: Job? = null

    fun onFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (images, autoCsvUri, autoCsvName) = withContext(Dispatchers.IO) {
                    readTreeDocuments(treeUri)
                }
                val currentRows = _uiState.value.groundTruthRows
                val loadedAutoRows = if (autoCsvUri != null && currentRows.isEmpty()) {
                    withContext(Dispatchers.IO) { readCsvRows(autoCsvUri) }
                } else {
                    currentRows
                }
                val csvLabel = if (autoCsvUri != null && _uiState.value.csvLabel == null) {
                    autoCsvName
                } else {
                    _uiState.value.csvLabel
                }
                val matched = matchPairs(images, loadedAutoRows).size
                _uiState.update {
                    it.copy(
                        folderLabel = "${images.size} photos loaded",
                        folderImages = images,
                        groundTruthRows = loadedAutoRows,
                        csvLabel = csvLabel,
                        matchedCount = matched,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Unable to read selected folder.")
                }
            }
        }
    }

    fun onCsvSelected(csvUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val rows = withContext(Dispatchers.IO) { readCsvRows(csvUri) }
                val matched = matchPairs(_uiState.value.folderImages, rows).size
                _uiState.update {
                    it.copy(
                        csvLabel = "${rows.size} ground-truth rows",
                        groundTruthRows = rows,
                        matchedCount = matched,
                        errorMessage = if (rows.isEmpty()) "CSV had no valid rows (expected filename,calories)." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Unable to parse ground-truth CSV.")
                }
            }
        }
    }

    fun runBenchmark() {
        val current = _uiState.value
        if (current.isRunning) return
        val pairs = matchPairs(current.folderImages, current.groundTruthRows)
        if (pairs.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "No matching image filenames found between folder and CSV.")
            }
            return
        }

        runJob?.cancel()
        runJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunning = true,
                    processedCount = 0,
                    totalToProcess = pairs.size,
                    summary = null,
                    errorMessage = null
                )
            }

            val collected = mutableListOf<AccuracyItemResult>()
            try {
                for ((index, pair) in pairs.withIndex()) {
                    val (entry, truth) = pair
                    var tempFile: File? = null
                    val itemResult = try {
                        val compressed = ImageCompressor.compressUri(context, entry.uri)
                        tempFile = compressed.tempFile
                        when (
                            val scanResult = foodAnalyzer.analyzeMeal(
                                bitmap = compressed.bitmap,
                                roastIntensity = RoastIntensity.MILD,
                                dietType = DietType.NON_VEG,
                                softenRoast = false
                            )
                        ) {
                            is FoodScanResult.Success -> AccuracyEvaluator.scoreSingleItem(
                                truth = truth,
                                analysis = scanResult.analysis
                            )
                            is FoodScanResult.Failure -> AccuracyEvaluator.scoreSingleItem(
                                truth = truth,
                                analysis = null,
                                failureStatus = scanResult.type.name
                            )
                        }
                    } catch (_: Exception) {
                        AccuracyEvaluator.scoreSingleItem(
                            truth = truth,
                            analysis = null,
                            failureStatus = "EXCEPTION"
                        )
                    } finally {
                        ImageCompressor.deleteTempFile(tempFile)
                    }

                    collected += itemResult
                    _uiState.update {
                        it.copy(
                            processedCount = index + 1,
                            summary = AccuracyEvaluator.summarize(collected)
                        )
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        summary = AccuracyEvaluator.summarize(collected)
                    )
                }
            }
        }
    }

    fun stopBenchmark() {
        runJob?.cancel()
        _uiState.update { it.copy(isRunning = false) }
    }

    fun exportCsvReport() {
        val summary = _uiState.value.summary ?: return
        viewModelScope.launch {
            runCatching {
                val outFile = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    File(dir, "zevrik_accuracy_report.csv").apply {
                        writeText(AccuracyEvaluator.toCsvReport(summary))
                    }
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Zevrik Accuracy Benchmark CSV")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, "Export Accuracy CSV").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
    }

    private fun readTreeDocuments(treeUri: Uri): Triple<List<HarnessFolderEntry>, Uri?, String?> {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val images = mutableListOf<HarnessFolderEntry>()
        var csvUri: Uri? = null
        var csvName: String? = null

        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: ""
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val lower = name.lowercase()
                when {
                    mime.startsWith("image/") ||
                        lower.endsWith(".jpg") ||
                        lower.endsWith(".jpeg") ||
                        lower.endsWith(".png") ||
                        lower.endsWith(".webp") -> {
                        images += HarnessFolderEntry(filename = name, uri = docUri)
                    }
                    lower.endsWith(".csv") && csvUri == null -> {
                        csvUri = docUri
                        csvName = name
                    }
                }
            }
        }
        return Triple(images.sortedBy { it.filename }, csvUri, csvName)
    }

    private fun readCsvRows(csvUri: Uri): List<GroundTruthRow> {
        val text = context.contentResolver.openInputStream(csvUri)?.bufferedReader()?.use {
            it.readText()
        }.orEmpty()
        return AccuracyEvaluator.parseGroundTruthCsv(text)
    }

    private fun matchPairs(
        images: List<HarnessFolderEntry>,
        rows: List<GroundTruthRow>
    ): List<Pair<HarnessFolderEntry, GroundTruthRow>> {
        if (images.isEmpty() || rows.isEmpty()) return emptyList()
        val byExact = images.associateBy { it.filename.lowercase() }
        val byStem = images.associateBy { it.filename.substringBeforeLast(".").lowercase() }

        return rows.mapNotNull { row ->
            val key = row.filename.trim().lowercase()
            val match = byExact[key] ?: byStem[key.substringBeforeLast(".")]
            match?.let { it to row }
        }
    }
}

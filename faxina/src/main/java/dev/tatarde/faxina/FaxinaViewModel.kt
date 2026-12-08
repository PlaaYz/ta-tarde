package dev.tatarde.faxina

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.tatarde.faxina.domain.Categorizer
import dev.tatarde.faxina.domain.Category
import dev.tatarde.faxina.domain.CategoryResult
import dev.tatarde.faxina.domain.Deleter
import dev.tatarde.faxina.domain.DeleteResult
import dev.tatarde.faxina.domain.DupGroup
import dev.tatarde.faxina.domain.Duplicates
import dev.tatarde.faxina.domain.FileInfo
import dev.tatarde.faxina.domain.Root
import dev.tatarde.faxina.domain.ScanRoot
import dev.tatarde.faxina.domain.Scanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class Storage(val total: Long, val free: Long) {
    val used: Long get() = total - free
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Running(val step: String, val count: Int) : ScanState
    data class Done(val results: List<CategoryResult>, val dups: List<DupGroup>, val fileCount: Int) : ScanState
}

class FaxinaViewModel(app: Application) : AndroidViewModel(app) {
    private val ext = Environment.getExternalStorageDirectory()

    val roots: List<ScanRoot> = listOf(
        ScanRoot(File(ext, "Download"), Root.DOWNLOAD),
        ScanRoot(File(ext, "Android/media/com.whatsapp/WhatsApp/Media"), Root.WHATSAPP),
        ScanRoot(File(ext, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"), Root.WHATSAPP),
        ScanRoot(File(ext, "WhatsApp/Media"), Root.WHATSAPP),
    )
    private val rootDirs = roots.map { it.dir }

    private val _scan = MutableStateFlow<ScanState>(ScanState.Idle)
    val scan: StateFlow<ScanState> = _scan

    private val _storage = MutableStateFlow(readStorage())
    val storage: StateFlow<Storage> = _storage

    /** Paths he has marked for deletion, across all categories. */
    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected

    private val _lastResult = MutableStateFlow<DeleteResult?>(null)
    val lastResult: StateFlow<DeleteResult?> = _lastResult

    private fun readStorage(): Storage {
        val s = StatFs(Environment.getDataDirectory().path)
        return Storage(s.totalBytes, s.availableBytes)
    }

    fun startScan() {
        if (_scan.value is ScanState.Running) return
        viewModelScope.launch {
            _scan.value = ScanState.Running("Procurando arquivos", 0)
            val done = withContext(Dispatchers.IO) {
                val files = Scanner.scan(roots) { n -> _scan.value = ScanState.Running("Procurando arquivos", n) }
                _scan.value = ScanState.Running("Comparando arquivos repetidos", 0)
                val dups = Duplicates.find(files) { n -> _scan.value = ScanState.Running("Comparando arquivos repetidos", n) }
                ScanState.Done(Categorizer.categorize(files, dups, System.currentTimeMillis()), dups, files.size)
            }
            _scan.value = done
            _selected.value = done.results.filter { it.category.preselected }
                .flatMap { it.files }.map { it.path }.toSet()
            _storage.value = readStorage()
        }
    }

    fun toggle(path: String) {
        _selected.value = _selected.value.let { if (path in it) it - path else it + path }
    }

    fun setAll(files: List<FileInfo>, on: Boolean) {
        val paths = files.map { it.path }
        _selected.value = if (on) _selected.value + paths else _selected.value - paths.toSet()
    }

    fun selectedFiles(): List<FileInfo> {
        val done = _scan.value as? ScanState.Done ?: return emptyList()
        val sel = _selected.value
        return done.results.flatMap { it.files }.distinctBy { it.path }.filter { it.path in sel }
    }

    fun deleteSelected(onDone: () -> Unit) {
        val paths = selectedFiles().map { it.path }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { Deleter.delete(paths, rootDirs) }
            if (r.deleted.isNotEmpty()) {
                MediaScannerConnection.scanFile(getApplication(), r.deleted.toTypedArray(), null, null)
            }
            _lastResult.value = r
            _storage.value = readStorage()
            // drop deleted files from the results without rescanning
            val gone = r.deleted.toSet()
            (_scan.value as? ScanState.Done)?.let { d ->
                _scan.value = d.copy(
                    results = d.results.map { c -> c.copy(files = c.files.filter { it.path !in gone }) }
                        .filter { it.files.isNotEmpty() },
                    dups = d.dups.map { g -> g.copy(extras = g.extras.filter { it.path !in gone }) }
                        .filter { it.extras.isNotEmpty() && it.keep.path !in gone },
                )
            }
            _selected.value = _selected.value - gone
            onDone()
        }
    }

    fun result(c: Category): CategoryResult? = (_scan.value as? ScanState.Done)?.results?.firstOrNull { it.category == c }
}

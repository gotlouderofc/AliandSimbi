package com.example.ui.viewmodel

import android.content.Context
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ParagraphType
import com.example.data.Script
import com.example.data.ScriptParagraph
import com.example.data.ScriptRepository
import com.example.util.PdfExporter
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class ScriptViewModel(private val repository: ScriptRepository) : ViewModel() {

    // View State
    val allScripts: StateFlow<List<Script>> = repository.allScripts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedScript = MutableStateFlow<Script?>(null)
    val selectedScript: StateFlow<Script?> = _selectedScript.asStateFlow()

    private val _paragraphs = MutableStateFlow<List<ScriptParagraph>>(emptyList())
    val paragraphs: StateFlow<List<ScriptParagraph>> = _paragraphs.asStateFlow()

    private val _hasUnsavedChanges = MutableStateFlow(false)
    val hasUnsavedChanges: StateFlow<Boolean> = _hasUnsavedChanges.asStateFlow()

    private val _autoSaveMessage = MutableStateFlow<String?>(null)
    val autoSaveMessage: StateFlow<String?> = _autoSaveMessage.asStateFlow()

    private val _focusedParagraphId = MutableStateFlow<String?>(null)
    val focusedParagraphId: StateFlow<String?> = _focusedParagraphId.asStateFlow()

    // Undo / Redo Stacks & State Flags
    private val undoStack = mutableListOf<List<ScriptParagraph>>()
    private val redoStack = mutableListOf<List<ScriptParagraph>>()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private fun updateUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    init {
        // Auto-save routine: checks every 10 seconds and saves if changes exist
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(10000)
                if (_hasUnsavedChanges.value) {
                    _selectedScript.value?.let { activeScript ->
                        saveScriptContent(activeScript, isManual = false)
                    }
                }
            }
        }
    }

    fun selectScript(scriptId: Int) {
        viewModelScope.launch {
            repository.getScriptById(scriptId).take(1).collect { script ->
                if (script != null) {
                    _selectedScript.value = script
                    _paragraphs.value = if (script.paragraphs.isEmpty()) {
                        listOf(ScriptParagraph(UUID.randomUUID().toString(), ParagraphType.SCENE, "INT. SCENE - DAY"))
                    } else {
                        script.paragraphs
                    }
                    _hasUnsavedChanges.value = false
                    _autoSaveMessage.value = null
                    _focusedParagraphId.value = _paragraphs.value.firstOrNull()?.id
                    undoStack.clear()
                    redoStack.clear()
                    updateUndoRedoFlags()
                }
            }
        }
    }

    fun deselectScript() {
        _selectedScript.value = null
        _paragraphs.value = emptyList()
        _hasUnsavedChanges.value = false
        _autoSaveMessage.value = null
        _focusedParagraphId.value = null
        undoStack.clear()
        redoStack.clear()
        updateUndoRedoFlags()
    }

    fun createScript(title: String, writerName: String, address: String, contact: String, onCreated: (Int) -> Unit) {
        viewModelScope.launch {
            val initialParagraphs = listOf(
                ScriptParagraph(UUID.randomUUID().toString(), ParagraphType.SCENE, "INT. TITLE SCENE - DAY"),
                ScriptParagraph(UUID.randomUUID().toString(), ParagraphType.ACTION, "Start typing paragraph action detail here...")
            )
            val newScript = Script(
                title = title,
                writerName = writerName,
                address = address,
                emailOrPhone = contact,
                paragraphs = initialParagraphs,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val id = repository.insertScript(newScript)
            onCreated(id.toInt())
        }
    }

    fun deleteScript(scriptId: Int) {
        viewModelScope.launch {
            repository.deleteScriptById(scriptId)
        }
    }

    // Content Editor modifiers
    fun updateParagraphText(id: String, text: String) {
        val list = _paragraphs.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            val oldParagraph = list[index]
            if (oldParagraph.text != text) {
                list[index] = oldParagraph.copy(text = text)
                _paragraphs.value = list
                _hasUnsavedChanges.value = true
            }
        }
    }

    fun changeParagraphType(id: String, newType: ParagraphType) {
        pushUndoCheckpoint()
        val list = _paragraphs.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            val oldParagraph = list[index]
            list[index] = oldParagraph.copy(type = newType)
            _paragraphs.value = list
            _hasUnsavedChanges.value = true
        }
    }

    fun appendEllipsisToParagraph(id: String) {
        pushUndoCheckpoint()
        val list = _paragraphs.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            val oldParagraph = list[index]
            val spacedText = if (oldParagraph.text.isEmpty() || oldParagraph.text.endsWith(" ")) {
                oldParagraph.text + "..."
            } else {
                oldParagraph.text + "..."
            }
            list[index] = oldParagraph.copy(text = spacedText)
            _paragraphs.value = list
            _hasUnsavedChanges.value = true
        }
    }

    fun insertParagraphBelow(afterId: String) {
        pushUndoCheckpoint()
        val list = _paragraphs.value.toMutableList()
        val index = list.indexOfFirst { it.id == afterId }
        if (index != -1) {
            val currentType = list[index].type
            // Predict formatting type of the next paragraph.
            val nextType = when (currentType) {
                ParagraphType.CHARACTER -> ParagraphType.DIALOGUE
                ParagraphType.DIALOGUE -> ParagraphType.CHARACTER
                ParagraphType.SCENE -> ParagraphType.ACTION
                else -> currentType // Repeat current type
            }
            val newId = UUID.randomUUID().toString()
            val newParagraph = ScriptParagraph(id = newId, type = nextType, text = "")
            list.add(index + 1, newParagraph)
            _paragraphs.value = list
            _hasUnsavedChanges.value = true
            _focusedParagraphId.value = newId
        }
    }

    fun deleteParagraph(id: String) {
        pushUndoCheckpoint()
        val list = _paragraphs.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            list.removeAt(index)
            if (list.isEmpty()) {
                val newId = UUID.randomUUID().toString()
                list.add(ScriptParagraph(newId, ParagraphType.ACTION, ""))
                _focusedParagraphId.value = newId
            } else {
                val targetIndex = if (index > 0) index - 1 else 0
                _focusedParagraphId.value = list[targetIndex].id
            }
            _paragraphs.value = list
            _hasUnsavedChanges.value = true
        }
    }

    // Undo / Redo mechanics
    fun undo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(_paragraphs.value.toList())
            val restored = undoStack.removeAt(undoStack.lastIndex)
            _paragraphs.value = restored
            _hasUnsavedChanges.value = true
            _focusedParagraphId.value = restored.firstOrNull()?.id
            updateUndoRedoFlags()
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(_paragraphs.value.toList())
            val restored = redoStack.removeAt(redoStack.lastIndex)
            _paragraphs.value = restored
            _hasUnsavedChanges.value = true
            _focusedParagraphId.value = restored.firstOrNull()?.id
            updateUndoRedoFlags()
        }
    }

    private fun pushUndoCheckpoint() {
        if (undoStack.size >= 50) {
            undoStack.removeAt(0)
        }
        undoStack.add(_paragraphs.value.toList())
        redoStack.clear()
        updateUndoRedoFlags()
    }

    // Save commands
    fun saveCurrentScriptManual() {
        _selectedScript.value?.let { activeScript ->
            saveScriptContent(activeScript, isManual = true)
        }
    }

    private fun saveScriptContent(activeScript: Script, isManual: Boolean) {
        viewModelScope.launch {
            val updated = activeScript.copy(
                paragraphs = _paragraphs.value,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateScript(updated)
            _selectedScript.value = updated
            _hasUnsavedChanges.value = false

            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            _autoSaveMessage.value = if (isManual) {
                "Script saved successfully at $time"
            } else {
                "Autosaved to local storage at $time"
            }
        }
    }

    // Export PDF
    fun exportToPdf(context: Context, onCompleted: (Boolean, String) -> Unit) {
        _selectedScript.value?.let { activeScript ->
            viewModelScope.launch {
                val updated = activeScript.copy(
                    paragraphs = _paragraphs.value,
                    updatedAt = System.currentTimeMillis()
                )
                repository.updateScript(updated)
                _selectedScript.value = updated
                _hasUnsavedChanges.value = false

                val safeTitle = activeScript.title.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val exportDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) 
                    ?: context.filesDir
                val file = File(exportDir, "${safeTitle}_script.pdf")

                val success = PdfExporter.exportToPdf(context, updated, file)
                if (success) {
                    onCompleted(true, file.absolutePath)
                } else {
                    onCompleted(false, "")
                }
            }
        } ?: onCompleted(false, "")
    }
}

class ScriptViewModelFactory(private val repository: ScriptRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ScriptViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ScriptViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

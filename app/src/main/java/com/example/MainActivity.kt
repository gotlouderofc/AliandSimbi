package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.data.ScriptDatabase
import com.example.data.ScriptRepository
import com.example.ui.screens.ScriptEditorScreen
import com.example.ui.screens.ScriptListScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ScriptViewModel
import com.example.ui.viewmodel.ScriptViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize local SQLite Room Database
        val database = ScriptDatabase.getDatabase(applicationContext)
        val repository = ScriptRepository(database.scriptDao())

        // Initialise ViewModel using Factory
        val viewModel: ScriptViewModel by viewModels {
            ScriptViewModelFactory(repository)
        }

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val selectedScript by viewModel.selectedScript.collectAsState()
                    val scripts by viewModel.allScripts.collectAsState()
                    val paragraphs by viewModel.paragraphs.collectAsState()
                    val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsState()
                    val autoSaveMessage by viewModel.autoSaveMessage.collectAsState()
                    val focusedParagraphId by viewModel.focusedParagraphId.collectAsState()
                    val hasUndo by viewModel.canUndo.collectAsState()
                    val hasRedo by viewModel.canRedo.collectAsState()

                    if (selectedScript != null) {
                        ScriptEditorScreen(
                            script = selectedScript!!,
                            paragraphs = paragraphs,
                            hasUnsavedChanges = hasUnsavedChanges,
                            autoSaveMessage = autoSaveMessage,
                            focusedParagraphId = focusedParagraphId,
                            onBack = { viewModel.deselectScript() },
                            onSave = { viewModel.saveCurrentScriptManual() },
                            onExportPdf = { context ->
                                viewModel.exportToPdf(context) { success, path ->
                                    if (success) {
                                        Toast.makeText(context, "Exported Screenplay to: $path", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Error compiling Screenplay PDF", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onUpdateParagraphText = { id, text -> viewModel.updateParagraphText(id, text) },
                            onInsertParagraphBelow = { id -> viewModel.insertParagraphBelow(id) },
                            onDeleteParagraph = { id -> viewModel.deleteParagraph(id) },
                            onChangeParagraphType = { id, type -> viewModel.changeParagraphType(id, type) },
                            onAppendEllipsis = { id -> viewModel.appendEllipsisToParagraph(id) },
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            hasUndo = hasUndo,
                            hasRedo = hasRedo
                        )
                    } else {
                        ScriptListScreen(
                            scripts = scripts,
                            onCreateScript = { title, author, address, contact ->
                                viewModel.createScript(title, author, address, contact) { id ->
                                    viewModel.selectScript(id)
                                }
                            },
                            onSelectScript = { script ->
                                viewModel.selectScript(script.id)
                            },
                            onDeleteScript = { id ->
                                viewModel.deleteScript(id)
                            }
                        )
                    }
                }
            }
        }
    }
}

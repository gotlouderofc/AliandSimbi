package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ParagraphType
import com.example.data.Script
import com.example.data.ScriptParagraph
import com.example.ui.theme.DeepInk
import com.example.ui.theme.PrimaryCap
import com.example.ui.theme.SoftGrayText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptEditorScreen(
    script: Script,
    paragraphs: List<ScriptParagraph>,
    hasUnsavedChanges: Boolean,
    autoSaveMessage: String?,
    focusedParagraphId: String?,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onExportPdf: (Context) -> Unit,
    onUpdateParagraphText: (String, String) -> Unit,
    onInsertParagraphBelow: (String) -> Unit,
    onDeleteParagraph: (String) -> Unit,
    onChangeParagraphType: (String, ParagraphType) -> Unit,
    onAppendEllipsis: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    hasUndo: Boolean,
    hasRedo: Boolean
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    var zoomValue by remember { mutableStateOf(1.0f) } // Screen zoom factor: 0.7x to 1.5x
    var activeParagraphId by remember { mutableStateOf<String?>(focusedParagraphId) }

    // Focus requesters map for automatic cursor coordination
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }

    // Intercept hardware Android back button to save first
    BackHandler {
        onSave()
        onBack()
    }

    // React to triggered view-model focuses
    LaunchedEffect(focusedParagraphId) {
        focusedParagraphId?.let { id ->
            activeParagraphId = id
            focusRequesters[id]?.requestFocus()
            
            // Scroll to newly focused item
            val index = paragraphs.indexOfFirst { it.id == id }
            if (index != -1) {
                listState.animateScrollToItem(index)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = script.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onBackground
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "A4 Page Simulator (Offline)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = SoftGrayText
                            )
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onSave()
                            onBack()
                        },
                        modifier = Modifier.testTag("editor_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = PrimaryCap
                        )
                    }
                },
                actions = {
                    // Undo Button
                    IconButton(
                        onClick = onUndo,
                        enabled = hasUndo,
                        modifier = Modifier.testTag("editor_undo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Undo,
                            contentDescription = "Undo",
                            tint = if (hasUndo) PrimaryCap else Color.LightGray.copy(alpha = 0.4f)
                        )
                    }

                    // Redo Button
                    IconButton(
                        onClick = onRedo,
                        enabled = hasRedo,
                        modifier = Modifier.testTag("editor_redo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Redo,
                            contentDescription = "Redo",
                            tint = if (hasRedo) PrimaryCap else Color.LightGray.copy(alpha = 0.4f)
                        )
                    }

                    // Divider
                    Spacer(modifier = Modifier.width(4.dp))

                    // Manual Save
                    IconButton(
                        onClick = onSave,
                        modifier = Modifier.testTag("editor_manual_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save",
                            tint = if (hasUnsavedChanges) Color.Red else PrimaryCap
                        )
                    }

                    // Export PDF
                    IconButton(
                        onClick = {
                            onExportPdf(context)
                        },
                        modifier = Modifier.testTag("editor_export_pdf_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Export PDF",
                            tint = PrimaryCap
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepInk
                )
            )
        },
        bottomBar = {
            // Typing Formatter & Tools Bar placed anchored at the bottom
            Column {
                // Focus element feedback
                activeParagraphId?.let { activeId ->
                    val activeParagraph = paragraphs.find { it.id == activeId }
                    if (activeParagraph != null) {
                        FormattingBar(
                            activeType = activeParagraph.type,
                            onTypeSelect = { type ->
                                onChangeParagraphType(activeId, type)
                            },
                            onAppendEllipsis = {
                                onAppendEllipsis(activeId)
                            },
                            onDelete = {
                                onDeleteParagraph(activeId)
                            }
                        )
                    }
                }

                // Small responsive zoom slider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomOut,
                        contentDescription = "Zoom Out",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Slider(
                        value = zoomValue,
                        onValueChange = { zoomValue = it },
                        valueRange = 0.7f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .height(24.dp)
                            .testTag("zoom_slider")
                    )
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "Zoom In",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${(zoomValue * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Simulated Screenplay Page
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                // Title Cover Page preview banner
                item {
                    CoverPagePreviewBadge(script = script, zoom = zoomValue)
                }

                // Render dynamic paragraphs list
                itemsIndexed(paragraphs, key = { _, item -> item.id }) { index, paragraph ->
                    val focusRequester = focusRequesters.getOrPut(paragraph.id) { FocusRequester() }
                    val isActive = paragraph.id == activeParagraphId

                    ParagraphEditorField(
                        paragraph = paragraph,
                        index = index,
                        isActive = isActive,
                        zoom = zoomValue,
                        focusRequester = focusRequester,
                        onTextChange = { txt ->
                            onUpdateParagraphText(paragraph.id, txt)
                        },
                        onFocused = {
                            activeParagraphId = paragraph.id
                        },
                        onEnter = {
                            onInsertParagraphBelow(paragraph.id)
                        },
                        onBackspaceOnEmpty = {
                            onDeleteParagraph(paragraph.id)
                        }
                    )
                }
            }

            // High-fidelity Auto-Save Floating message banner
            AnimatedVisibility(
                visible = !autoSaveMessage.isNullOrEmpty(),
                enter = slideInVertically(initialOffsetY = { -100 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -100 }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .testTag("autosave_pill")
            ) {
                autoSaveMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudQueue,
                                contentDescription = "Offline Database Sync",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CoverPagePreviewBadge(script: Script, zoom: Float) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "📄 INCLUDED COVER PAGE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = PrimaryCap,
                    letterSpacing = 1.sp
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "\"${script.title.uppercase()}\" by ${script.writerName}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Normal,
                    color = Color.White
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ParagraphEditorField(
    paragraph: ScriptParagraph,
    index: Int,
    isActive: Boolean,
    zoom: Float,
    focusRequester: FocusRequester,
    onTextChange: (String) -> Unit,
    onFocused: () -> Unit,
    onEnter: () -> Unit,
    onBackspaceOnEmpty: () -> Unit
) {
    // Determine professional screenplay margins & sizes proportional to current zoom.
    // Base standard page width approx. 500dp. Text wraps dynamically if screen is narrower.
    val baseTextSize = 13.sp * zoom
    val formattedText = when (paragraph.type) {
        ParagraphType.SCENE, ParagraphType.SHOT, ParagraphType.CHARACTER, ParagraphType.TRANSITION -> {
            paragraph.text.uppercase()
        }
        else -> paragraph.text
    }

    // Alignment and Padding specs based on standard Industry Screenplay margins
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val terracotta = Color(0xFFC05656)

    // Alignment and Padding specs based on standard Industry Screenplay margins
    val (metrics, styles) = when (paragraph.type) {
        ParagraphType.SCENE, ParagraphType.SHOT -> {
            Triple(12.dp * zoom, 12.dp * zoom, TextAlign.Left) to Triple(primaryColor, true, false)
        }
        ParagraphType.ACTION -> {
            Triple(12.dp * zoom, 12.dp * zoom, TextAlign.Left) to Triple(onSurface, false, false)
        }
        ParagraphType.CHARACTER -> {
            Triple(90.dp * zoom, 40.dp * zoom, TextAlign.Center) to Triple(onSurface, true, false)
        }
        ParagraphType.DIALOGUE -> {
            Triple(60.dp * zoom, 60.dp * zoom, TextAlign.Left) to Triple(onSurface, false, false)
        }
        ParagraphType.PARENTHETICAL -> {
            Triple(76.dp * zoom, 70.dp * zoom, TextAlign.Left) to Triple(onSurfaceVariant, false, true)
        }
        ParagraphType.TRANSITION -> {
            Triple(150.dp * zoom, 12.dp * zoom, TextAlign.Right) to Triple(terracotta, true, false)
        }
    }
    val (leftIndent, rightIndent, blockAlignment) = metrics
    val (fontColor, isBold, isItalic) = styles

    // Padding between lines (Industry: Double space before scene/action, normal leading Dialogue blocks)
    val verticalSpace = when (paragraph.type) {
        ParagraphType.SCENE, ParagraphType.SHOT, ParagraphType.ACTION, ParagraphType.CHARACTER, ParagraphType.TRANSITION -> 14.dp * zoom
        ParagraphType.PARENTHETICAL, ParagraphType.DIALOGUE -> 3.dp * zoom
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = verticalSpace)
            .onFocusChanged { state ->
                if (state.isFocused) {
                    onFocused()
                }
            }
    ) {
        // Label helper above active paragraph to assist user formatting
        AnimatedVisibility(
            visible = isActive,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier.padding(start = leftIndent)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                contentColor = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                Text(
                    text = paragraph.type.name,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isActive) {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Simulated Paper Gutter or visual Line descriptor
            Text(
                text = "${index + 1}",
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .width(28.dp)
                    .padding(start = 4.dp),
                textAlign = TextAlign.Center
            )

            // Dynamic text editing area
            BasicTextField(
                value = formattedText,
                onValueChange = { newVal ->
                    if (newVal.contains("\n")) {
                        // Action Trigger: Carriage return (Enter)
                        onEnter()
                    } else if (newVal.isEmpty() && paragraph.text.isEmpty()) {
                        // Action Trigger: Backspace on empty line
                    } else {
                        onTextChange(newVal)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = leftIndent, end = rightIndent)
                    .focusRequester(focusRequester)
                    .testTag("text_input_$index"),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = baseTextSize,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    color = fontColor,
                    textAlign = blockAlignment
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = when (paragraph.type) {
                        ParagraphType.SCENE, ParagraphType.SHOT, ParagraphType.CHARACTER, ParagraphType.TRANSITION -> KeyboardCapitalization.Characters
                        else -> KeyboardCapitalization.Sentences
                    },
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onEnter() }
                ),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (paragraph.text.isEmpty()) {
                            // Professional placeholders depending on the type
                            val placeholderText = when (paragraph.type) {
                                ParagraphType.SCENE -> "INT. BLACK FOREST - DAY"
                                ParagraphType.SHOT -> "CLOSE ON ALI AND SIMBI"
                                ParagraphType.CHARACTER -> "CHARACTER NAME"
                                ParagraphType.DIALOGUE -> "Type spoken dialogue..."
                                ParagraphType.PARENTHETICAL -> "(whispering/shouting)"
                                ParagraphType.TRANSITION -> "FADE OUT."
                                ParagraphType.ACTION -> "Start typing scene description and actions here..."
                            }
                            Text(
                                text = placeholderText,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = baseTextSize,
                                    fontWeight = FontWeight.Normal,
                                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                                    color = Color.Gray.copy(alpha = 0.5f),
                                    textAlign = blockAlignment
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        innerTextField()
                    }
                }
            )

            // Small immediate action button to allow item deletion
            if (isActive) {
                IconButton(
                    onClick = onBackspaceOnEmpty,
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("delete_paragraph_$index")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Delete paragraph",
                        tint = Color.Red.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FormattingBar(
    activeType: ParagraphType,
    onTypeSelect: (ParagraphType) -> Unit,
    onAppendEllipsis: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("formatting_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = "FORMAT STYLE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = PrimaryCap,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Scrollable pill tags representing character styling
                Box(modifier = Modifier.weight(1f)) {
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            StylePill(
                                label = "SCENE",
                                active = activeType == ParagraphType.SCENE,
                                onClick = { onTypeSelect(ParagraphType.SCENE) }
                            )
                        }
                        item {
                            StylePill(
                                label = "ACTION",
                                active = activeType == ParagraphType.ACTION,
                                onClick = { onTypeSelect(ParagraphType.ACTION) }
                            )
                        }
                        item {
                            StylePill(
                                label = "CHAR Name",
                                active = activeType == ParagraphType.CHARACTER,
                                onClick = { onTypeSelect(ParagraphType.CHARACTER) }
                            )
                        }
                        item {
                            StylePill(
                                label = "DIALOGUE",
                                active = activeType == ParagraphType.DIALOGUE,
                                onClick = { onTypeSelect(ParagraphType.DIALOGUE) }
                            )
                        }
                        item {
                            StylePill(
                                label = "PAREN",
                                active = activeType == ParagraphType.PARENTHETICAL,
                                onClick = { onTypeSelect(ParagraphType.PARENTHETICAL) }
                            )
                        }
                        item {
                            StylePill(
                                label = "SHOT",
                                active = activeType == ParagraphType.SHOT,
                                onClick = { onTypeSelect(ParagraphType.SHOT) }
                            )
                        }
                        item {
                            StylePill(
                                label = "TRANS",
                                active = activeType == ParagraphType.TRANSITION,
                                onClick = { onTypeSelect(ParagraphType.TRANSITION) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Fast ellipsis append button "... "
                IconButton(
                    onClick = onAppendEllipsis,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("btn_ellipsis")
                ) {
                    Text(
                        text = "…",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 18.sp
                    )
                }

                // Delete entire line format
                IconButton(
                    onClick = onDelete,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Red.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("btn_delete_line")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = "Delete Line",
                        tint = Color.Red,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StylePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        contentColor = if (active) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("style_pill_$label")
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

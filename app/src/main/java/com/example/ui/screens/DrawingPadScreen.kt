package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AnalysisMode
import com.example.data.KeyboardLayout
import com.example.data.SuggestionSource
import com.example.data.UnicodeSuggestion
import com.example.data.formatCodePoints
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.DrawAnalysisState

private data class DrawnStroke(
    val points: List<Offset>,
    val widthPx: Float
)

@Composable
fun DrawingPadScreen(
    keyboards: List<KeyboardLayout>,
    selectedKeyboardId: String,
    selectedRowIndex: Int,
    analysisMode: AnalysisMode,
    analysisState: DrawAnalysisState,
    onSelectTarget: (keyboardId: String, rowIndex: Int) -> Unit,
    onAnalysisModeChange: (AnalysisMode) -> Unit,
    onAnalyzeBitmap: (Bitmap) -> Unit,
    onClearAnalysis: () -> Unit,
    onAddSymbol: (symbol: String, keyboardId: String, rowIndex: Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<DrawnStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var strokeWidth by remember { mutableFloatStateOf(20f) }
    var canvasSize by remember { mutableStateOf(IntSize(512, 512)) }
    var externalSymbol by remember { mutableStateOf("") }

    val targetLayout = remember(keyboards, selectedKeyboardId) {
        keyboards.firstOrNull { it.id == selectedKeyboardId } ?: keyboards.firstOrNull()
    }
    val rowCount = targetLayout?.editableRows?.size ?: 1
    val safeRowIndex = selectedRowIndex.coerceIn(0, (rowCount - 1).coerceAtLeast(0))

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.draw_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.draw_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Target Keyboard & Row selector
            if (targetLayout != null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "إضافة الرمز المختار إلى:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            keyboards.forEach { kb ->
                                FilterChip(
                                    selected = kb.id == targetLayout.id,
                                    onClick = { onSelectTarget(kb.id, 0) },
                                    label = { Text(kb.name, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (idx in 0 until rowCount) {
                                FilterChip(
                                    selected = idx == safeRowIndex,
                                    onClick = { onSelectTarget(targetLayout.id, idx) },
                                    label = { Text("الصف ${idx + 1}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Analysis Mode Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = analysisMode == AnalysisMode.HYBRID,
                    onClick = { onAnalysisModeChange(AnalysisMode.HYBRID) },
                    label = { Text(stringResource(R.string.mode_hybrid), maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("draw_mode_hybrid_chip")
                )
                FilterChip(
                    selected = analysisMode == AnalysisMode.LOCAL_ONLY,
                    onClick = { onAnalysisModeChange(AnalysisMode.LOCAL_ONLY) },
                    label = { Text(stringResource(R.string.mode_local), maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Rounded.OfflineBolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("draw_mode_local_chip")
                )
            }

            // High-Contrast Drawing Canvas Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.18f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(strokeWidth) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        activePoints = listOf(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activePoints = activePoints + change.position
                                    },
                                    onDragEnd = {
                                        if (activePoints.isNotEmpty()) {
                                            strokes.add(DrawnStroke(activePoints, strokeWidth))
                                            activePoints = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        activePoints = emptyList()
                                    }
                                )
                            }
                            .testTag("character_drawing_canvas"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Subtle guide crosshair lines
                            val guideColor = Color(0xFFE2E8F0)
                            drawLine(
                                color = guideColor,
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2f
                            )
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2f
                            )

                            val renderStroke: (List<Offset>, Float) -> Unit = { pts, width ->
                                if (pts.size == 1) {
                                    drawCircle(
                                        color = Color(0xFF0F172A),
                                        radius = width / 2f,
                                        center = pts.first()
                                    )
                                } else if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) {
                                            val prev = pts[i - 1]
                                            val curr = pts[i]
                                            val midX = (prev.x + curr.x) / 2f
                                            val midY = (prev.y + curr.y) / 2f
                                            quadraticTo(prev.x, prev.y, midX, midY)
                                        }
                                        lineTo(pts.last().x, pts.last().y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF0F172A),
                                        style = Stroke(
                                            width = width,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }

                            strokes.forEach { s -> renderStroke(s.points, s.widthPx) }
                            if (activePoints.isNotEmpty()) {
                                renderStroke(activePoints, strokeWidth)
                            }
                        }

                        if (strokes.isEmpty() && activePoints.isEmpty()) {
                            Text(
                                text = stringResource(R.string.draw_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    // Brush thickness + Undo/Clear/Analyze controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(12f to "رفيع", 20f to "متوسط", 30f to "سميك").forEach { (w, label) ->
                                FilterChip(
                                    selected = strokeWidth == w,
                                    onClick = { strokeWidth = w },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    if (strokes.isNotEmpty()) {
                                        strokes.removeAt(strokes.lastIndex)
                                    }
                                },
                                modifier = Modifier.testTag("draw_undo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = stringResource(R.string.action_undo)
                                )
                            }
                            IconButton(
                                onClick = {
                                    strokes.clear()
                                    activePoints = emptyList()
                                    onClearAnalysis()
                                },
                                modifier = Modifier.testTag("draw_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (strokes.isEmpty()) {
                                onShowMessage(context.getString(R.string.draw_empty_error))
                                return@Button
                            }
                            val bmp = renderStrokesToBitmap(
                                strokes = strokes.toList(),
                                srcWidth = canvasSize.width.coerceAtLeast(100),
                                srcHeight = canvasSize.height.coerceAtLeast(100),
                                outSize = 384
                            )
                            onAnalyzeBitmap(bmp)
                        },
                        enabled = analysisState !is DrawAnalysisState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("analyze_drawing_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (analysisState is DrawAnalysisState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جارٍ تحليل الشكل...")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_analyze), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Results Section (Top 5 Unicode Suggestions)
            AnimatedVisibility(visible = analysisState is DrawAnalysisState.Success || analysisState is DrawAnalysisState.Error) {
                when (analysisState) {
                    is DrawAnalysisState.Success -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.results_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                SourceBadge(source = analysisState.source)
                            }

                            if (!analysisState.fallbackNotice.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = analysisState.fallbackNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }

                            analysisState.suggestions.forEachIndexed { idx, suggestion ->
                                SuggestionCard(
                                    suggestion = suggestion,
                                    rank = idx + 1,
                                    onAdd = {
                                        if (targetLayout != null) {
                                            onAddSymbol(suggestion.char, targetLayout.id, safeRowIndex)
                                        }
                                    },
                                    onCopy = {
                                        copyToClipboard(context, suggestion.char)
                                        onShowMessage(context.getString(R.string.copied_to_clipboard))
                                    }
                                )
                            }
                        }
                    }

                    is DrawAnalysisState.Error -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Text(
                                text = analysisState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    else -> Unit
                }
            }

            // Direct External Symbol Paste Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.paste_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = externalSymbol,
                            onValueChange = { externalSymbol = it },
                            placeholder = { Text(stringResource(R.string.paste_hint)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = FontFamily.Default,
                                fontSize = 20.sp
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("external_symbol_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    externalSymbol = pasted.trim()
                                } else {
                                    onShowMessage(context.getString(R.string.clipboard_empty))
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("paste_clipboard_button")
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_paste_clipboard))
                        }
                    }

                    AnimatedVisibility(visible = externalSymbol.trim().isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = externalSymbol.trim(),
                                    fontFamily = FontFamily.Default,
                                    fontSize = 26.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatCodePoints(externalSymbol.trim()),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = {
                                    if (targetLayout != null) {
                                        onAddSymbol(externalSymbol.trim(), targetLayout.id, safeRowIndex)
                                        externalSymbol = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_external_symbol_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_add_to_keyboard))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SourceBadge(source: SuggestionSource) {
    val isAi = source == SuggestionSource.AI_VISION
    val bg = if (isAi) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (isAi) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (isAi) Icons.Rounded.AutoAwesome else Icons.Rounded.OfflineBolt,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (isAi) stringResource(R.string.source_ai) else stringResource(R.string.source_local),
            style = MaterialTheme.typography.labelMedium,
            color = fg
        )
    }
}

@Composable
private fun SuggestionCard(
    suggestion: UnicodeSuggestion,
    rank: Int,
    onAdd: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("suggestion_card_$rank"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = suggestion.char,
                    fontFamily = FontFamily.Default,
                    fontSize = 28.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = suggestion.nameAr,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "${suggestion.confidence}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Text(
                    text = suggestion.codePoint,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = suggestion.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_suggestion_button_$rank")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("إضافة", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun renderStrokesToBitmap(
    strokes: List<DrawnStroke>,
    srcWidth: Int,
    srcHeight: Int,
    outSize: Int
): Bitmap {
    val bitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(AndroidColor.WHITE)

    val scale = (outSize * 0.9f) / maxOf(srcWidth, srcHeight).toFloat()
    val offsetX = (outSize - srcWidth * scale) / 2f
    val offsetY = (outSize - srcHeight * scale) / 2f

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.BLACK
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    strokes.forEach { stroke ->
        val pts = stroke.points
        if (pts.isEmpty()) return@forEach
        paint.strokeWidth = (stroke.widthPx * scale).coerceAtLeast(10f)
        if (pts.size == 1) {
            paint.style = AndroidPaint.Style.FILL
            canvas.drawCircle(
                pts.first().x * scale + offsetX,
                pts.first().y * scale + offsetY,
                paint.strokeWidth / 2f,
                paint
            )
            paint.style = AndroidPaint.Style.STROKE
        } else {
            val path = AndroidPath().apply {
                moveTo(pts.first().x * scale + offsetX, pts.first().y * scale + offsetY)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = (prev.x + curr.x) / 2f
                    val midY = (prev.y + curr.y) / 2f
                    quadTo(
                        prev.x * scale + offsetX,
                        prev.y * scale + offsetY,
                        midX * scale + offsetX,
                        midY * scale + offsetY
                    )
                }
                lineTo(pts.last().x * scale + offsetX, pts.last().y * scale + offsetY)
            }
            canvas.drawPath(path, paint)
        }
    }
    return bitmap
}

package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.KeyboardLayout
import com.example.data.formatCodePoints
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun LanguagesScreen(
    keyboards: List<KeyboardLayout>,
    activeKeyboardId: String,
    onAddKeyboard: (name: String, shortLabel: String, rows: List<List<String>>) -> Unit,
    onUpdateKeyboard: (id: String, name: String, shortLabel: String, rows: List<List<String>>) -> Unit,
    onDeleteKeyboard: (KeyboardLayout) -> Unit,
    onDuplicateKeyboard: (KeyboardLayout) -> Unit,
    onResetAtifiyah: () -> Unit,
    onSetActiveKeyboard: (String) -> Unit,
    onOpenDrawPadFor: (keyboardId: String, rowIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingLayout by remember { mutableStateOf<KeyboardLayout?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<KeyboardLayout?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.languages_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.languages_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(keyboards, key = { it.id }) { layout ->
                    KeyboardLayoutCard(
                        layout = layout,
                        isActive = layout.id == activeKeyboardId,
                        onSetActive = { onSetActiveKeyboard(layout.id) },
                        onEdit = { editingLayout = layout },
                        onDuplicate = { onDuplicateKeyboard(layout) },
                        onDelete = { pendingDelete = layout },
                        onResetAtifiyah = onResetAtifiyah,
                        onOpenDrawPad = { onOpenDrawPadFor(layout.id, 0) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showCreateDialog = true },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = {
                Text(
                    text = stringResource(R.string.action_add_language),
                    style = MaterialTheme.typography.labelLarge
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp)
                .testTag("add_language_fab")
        )
    }

    if (showCreateDialog) {
        KeyboardEditorDialog(
            initialLayout = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, shortLabel, rows ->
                onAddKeyboard(name, shortLabel, rows)
                showCreateDialog = false
            },
            onOpenDrawPad = null
        )
    }

    editingLayout?.let { layout ->
        KeyboardEditorDialog(
            initialLayout = layout,
            onDismiss = { editingLayout = null },
            onSave = { name, shortLabel, rows ->
                onUpdateKeyboard(layout.id, name, shortLabel, rows)
                editingLayout = null
            },
            onOpenDrawPad = { rowIdx ->
                editingLayout = null
                onOpenDrawPadFor(layout.id, rowIdx)
            }
        )
    }

    pendingDelete?.let { layout ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف «${layout.name}»؟") },
            text = { Text("سيتم حذف هذا الكيبورد وجميع أزراره نهائياً من قاعدة البيانات المحلية.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteKeyboard(layout)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_keyboard_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyboardLayoutCard(
    layout: KeyboardLayout,
    isActive: Boolean,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onResetAtifiyah: () -> Unit,
    onOpenDrawPad: () -> Unit
) {
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language_card_${layout.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = layout.shortLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = layout.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (layout.isBuiltIn) {
                                BadgeTag(
                                    text = stringResource(R.string.badge_default),
                                    isAccent = false
                                )
                            }
                            if (isActive) {
                                BadgeTag(
                                    text = stringResource(R.string.badge_active),
                                    isAccent = true
                                )
                            }
                        }
                        Text(
                            text = "${layout.editableRows.size} صفوف · ${layout.characterKeyCount} زر",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Compact preview strip of keys in exact LTR order
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    layout.editableRows.take(3).forEach { row ->
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            row.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = key,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isActive) {
                    FilledTonalButton(
                        onClick = onSetActive,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("activate_kb_${layout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_set_active), style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("edit_kb_${layout.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_edit), style = MaterialTheme.typography.labelMedium)
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onOpenDrawPad,
                    modifier = Modifier.testTag("draw_for_kb_${layout.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Draw,
                        contentDescription = stringResource(R.string.nav_draw),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("duplicate_kb_${layout.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.action_duplicate),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (layout.isBuiltIn) {
                    IconButton(
                        onClick = onResetAtifiyah,
                        modifier = Modifier.testTag("reset_atifiyah_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = stringResource(R.string.action_reset_atifiyah),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_kb_${layout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeTag(text: String, isAccent: Boolean) {
    val bg = if (isAccent) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (isAccent) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun KeyboardEditorDialog(
    initialLayout: KeyboardLayout?,
    onDismiss: () -> Unit,
    onSave: (name: String, shortLabel: String, rows: List<List<String>>) -> Unit,
    onOpenDrawPad: ((rowIndex: Int) -> Unit)?
) {
    var name by remember { mutableStateOf(initialLayout?.name ?: "") }
    var shortLabel by remember { mutableStateOf(initialLayout?.shortLabel ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }

    val editableRows = remember {
        mutableStateListOf<List<String>>().apply {
            if (initialLayout != null && initialLayout.editableRows.isNotEmpty()) {
                addAll(initialLayout.editableRows)
            } else {
                add(listOf("ا", "ب", "ت", "ث", "ج"))
                add(listOf("ح", "خ", "د", "ذ", "ر"))
                add(listOf("ز", "س", "ش", "ص", "ض"))
            }
        }
    }

    var activeRowIndex by remember { mutableStateOf(0) }
    var newKeyText by remember { mutableStateOf("") }
    var editingKeyLocation by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingKeyValue by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (initialLayout == null) {
                                stringResource(R.string.dialog_new_language)
                            } else {
                                stringResource(R.string.dialog_edit_language)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                nameError = null
                            },
                            label = { Text(stringResource(R.string.label_language_name)) },
                            isError = nameError != null,
                            supportingText = nameError?.let { { Text(it) } },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.7f)
                                .testTag("editor_language_name_input")
                        )
                        OutlinedTextField(
                            value = shortLabel,
                            onValueChange = { shortLabel = it.take(4) },
                            label = { Text(stringResource(R.string.label_short_code)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_short_code_input")
                        )
                    }

                    // Add key bar for currently selected row
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "إضافة زر جديد إلى الصف ${activeRowIndex + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newKeyText,
                                    onValueChange = { newKeyText = it },
                                    placeholder = { Text("اكتب أو الصق رمزاً (مثلاً: Θ أو ⴲ)") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = FontFamily.Default,
                                        fontSize = 18.sp
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_new_key_input")
                                )
                                Button(
                                    onClick = {
                                        val clean = newKeyText.trim()
                                        if (clean.isNotEmpty() && editableRows.isNotEmpty()) {
                                            val safeIdx = activeRowIndex.coerceIn(0, editableRows.lastIndex)
                                            editableRows[safeIdx] = editableRows[safeIdx] + clean
                                            newKeyText = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("editor_add_key_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة")
                                }
                            }
                            if (onOpenDrawPad != null) {
                                TextButton(
                                    onClick = { onOpenDrawPad(activeRowIndex) },
                                    modifier = Modifier.testTag("editor_open_drawpad_button")
                                ) {
                                    Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("أو ارسم الرمز في لوح الرسم لإضافته هنا")
                                }
                            }
                        }
                    }

                    // Rows editor
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "الصفوف والأزرار (انقر على زر لتعديله أو حذفه)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                editableRows.add(listOf("·"))
                                activeRowIndex = editableRows.lastIndex
                            },
                            modifier = Modifier.testTag("editor_add_row_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_add_row))
                        }
                    }

                    editableRows.forEachIndexed { rowIdx, row ->
                        val isSelectedRow = rowIdx == activeRowIndex
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelectedRow) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .border(
                                    width = if (isSelectedRow) 1.5.dp else 1.dp,
                                    color = if (isSelectedRow) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { activeRowIndex = rowIdx }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "الصف ${rowIdx + 1} (${row.size} أزرار)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelectedRow) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    if (rowIdx > 0) {
                                        IconButton(
                                            onClick = {
                                                val moved = editableRows.removeAt(rowIdx)
                                                editableRows.add(rowIdx - 1, moved)
                                                activeRowIndex = rowIdx - 1
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.ArrowUpward,
                                                contentDescription = "رفع الصف",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (rowIdx < editableRows.lastIndex) {
                                        IconButton(
                                            onClick = {
                                                val moved = editableRows.removeAt(rowIdx)
                                                editableRows.add(rowIdx + 1, moved)
                                                activeRowIndex = rowIdx + 1
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.ArrowDownward,
                                                contentDescription = "خفض الصف",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (editableRows.size > 1) {
                                        IconButton(
                                            onClick = {
                                                editableRows.removeAt(rowIdx)
                                                activeRowIndex = activeRowIndex.coerceIn(0, editableRows.lastIndex)
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "حذف الصف",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    row.forEachIndexed { keyIdx, key ->
                                        Surface(
                                            onClick = {
                                                activeRowIndex = rowIdx
                                                editingKeyLocation = rowIdx to keyIdx
                                                editingKeyValue = key
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outline,
                                                    RoundedCornerShape(10.dp)
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .widthIn(min = 48.dp)
                                                    .padding(horizontal = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = key,
                                                    fontFamily = FontFamily.Default,
                                                    fontSize = 18.sp,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "صف التحكم السفلي (LANG_SWITCH · SHIFT · SPACE · BACKSPACE · ENTER) يُضاف تلقائياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            if (name.trim().isEmpty()) {
                                nameError = "يرجى كتابة اسم اللغة"
                                return@Button
                            }
                            onSave(name.trim(), shortLabel.trim(), editableRows.toList())
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("editor_save_keyboard_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }

    // Inline key edit/delete dialog
    editingKeyLocation?.let { (rIdx, kIdx) ->
        AlertDialog(
            onDismissRequest = { editingKeyLocation = null },
            title = { Text("تعديل الزر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingKeyValue,
                        onValueChange = { editingKeyValue = it },
                        label = { Text("الرمز أو الحرف") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Default,
                            fontSize = 22.sp
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editingKeyValue.isNotEmpty()) {
                        Text(
                            text = "Unicode: ${formatCodePoints(editingKeyValue)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedRow = editableRows.getOrNull(rIdx)?.toMutableList()
                        if (updatedRow != null && kIdx in updatedRow.indices) {
                            val clean = editingKeyValue.trim()
                            if (clean.isNotEmpty()) {
                                updatedRow[kIdx] = clean
                                editableRows[rIdx] = updatedRow
                            }
                        }
                        editingKeyLocation = null
                    }
                ) {
                    Text("تحديث")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val updatedRow = editableRows.getOrNull(rIdx)?.toMutableList()
                        if (updatedRow != null && kIdx in updatedRow.indices) {
                            updatedRow.removeAt(kIdx)
                            if (updatedRow.isNotEmpty()) {
                                editableRows[rIdx] = updatedRow
                            } else if (editableRows.size > 1) {
                                editableRows.removeAt(rIdx)
                                activeRowIndex = activeRowIndex.coerceIn(0, editableRows.lastIndex)
                            }
                        }
                        editingKeyLocation = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

package com.pacely.app.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pacely.app.core.util.Formatters
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

private val FieldShape = RoundedCornerShape(Radius.md)

@Composable
private fun FieldLabel(label: String, optional: Boolean) {
    Row(Modifier.padding(start = 4.dp, bottom = 8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        if (optional) Text("  Optional", style = MaterialTheme.typography.bodySmall, color = Pacely.colors.textTertiary)
    }
}

@Composable
private fun FieldFooter(error: String?, supporting: String?) {
    AnimatedVisibility(error != null || supporting != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Row(Modifier.padding(start = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (error != null) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(
                error ?: supporting.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Text field with label above, solid 92 % fill (never glass — readability), animated error/support
 * line, IME chaining via [keyboardOptions]/[keyboardActions], optional character counter.
 */
@Composable
fun PacelyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    optional: Boolean = false,
    error: String? = null,
    supporting: String? = null,
    maxLength: Int? = null,
    suffix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    autofill: ContentType? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        FieldLabel(label, optional)
        OutlinedTextField(
            value = value,
            onValueChange = { v -> onValueChange(if (maxLength != null) v.take(maxLength) else v) },
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (autofill != null) contentType = autofill
                    if (error != null) error(error)
                },
            placeholder = placeholder?.let { { Text(it, color = Pacely.colors.textTertiary) } },
            suffix = suffix?.let { { Text(it, color = cs.onSurfaceVariant) } },
            isError = error != null,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = FieldShape,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cs.surface.copy(alpha = 0.92f),
                unfocusedContainerColor = cs.surface.copy(alpha = 0.92f),
                errorContainerColor = cs.surface.copy(alpha = 0.92f),
                focusedBorderColor = cs.primary,
                unfocusedBorderColor = cs.outlineVariant,
                errorBorderColor = cs.error,
                cursorColor = cs.primary,
            ),
        )
        val counter = if (maxLength != null && value.length >= (maxLength * 0.8).toInt()) "${value.length}/$maxLength" else null
        FieldFooter(error, supporting ?: counter)
    }
}

/** Read-only field that opens a picker. Looks like a text field, behaves like a button. */
@Composable
fun PickerField(
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select",
    optional: Boolean = false,
    error: String? = null,
    supporting: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth()) {
        FieldLabel(label, optional)
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pressScale(interaction, pressed = 0.98f)
                .clip(FieldShape)
                .background(cs.surface.copy(alpha = 0.92f))
                .border(if (error != null) 1.5.dp else 1.dp, if (error != null) cs.error else cs.outlineVariant, FieldShape)
                .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = label
                    stateDescription = value ?: "Not set"
                    if (error != null) error(error)
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                value ?: placeholder,
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                color = if (value == null) Pacely.colors.textTertiary else cs.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ExpandMore, null, tint = cs.onSurfaceVariant)
        }
        FieldFooter(error, supporting)
    }
}

/**
 * Snapping wheel picker. Items are centred; the middle row is the selection.
 * Emits a haptic tick for every row passed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 48.dp,
    visibleCount: Int = 5,
) {
    val haptics = LocalHapticFeedback.current
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    val fling = rememberSnapFlingBehavior(state)
    val padCount = visibleCount / 2
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }
    val centerIndex by remember { derivedStateOf { (state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0).coerceIn(0, items.lastIndex) } }

    LaunchedEffect(state) {
        snapshotFlow { centerIndex }.distinctUntilChanged().collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            onSelected(it)
        }
    }

    Box(modifier.height(itemHeight * visibleCount), contentAlignment = Alignment.Center) {
        // Selection band
        Box(
            Modifier.fillMaxWidth().height(itemHeight).clip(RoundedCornerShape(Radius.sm))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight * padCount),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(items) { i, label ->
                val distance = abs(i - centerIndex)
                Box(
                    Modifier.fillMaxWidth().height(itemHeight).graphicsLayer {
                        alpha = when (distance) { 0 -> 1f; 1 -> 0.55f; else -> 0.25f }
                        val s = if (distance == 0) 1f else 0.9f
                        scaleX = s; scaleY = s
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = if (distance == 0) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        color = if (distance == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Glass bottom sheet with a title, content and pinned Done/Cancel actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "Done",
    confirmEnabled: Boolean = true,
    /** Return false to keep the sheet open (e.g. inline validation errors). */
    validate: () -> Boolean = { true },
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(after: () -> Unit) = scope.launch { sheet.hide() }.invokeOnCompletion { after() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = Radius.xl, topEnd = Radius.xl),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = MaterialTheme.colorScheme.scrim,
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(40.dp, 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)))
        },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { close(onDismiss) }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.height(12.dp))
            content()
            Spacer(Modifier.height(20.dp))
            PrimaryButton(confirmLabel, onClick = { if (validate()) close(onConfirm) }, enabled = confirmEnabled)
        }
    }
}

/** Preset chips + ±500 stepper for the daily step goal. */
@Composable
fun StepGoalSelector(goal: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val presets = listOf(5_000, 7_500, 10_000, 12_500)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(Radius.lg), elevation = 0.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton(Icons.Rounded.Remove, "Decrease goal", enabled = goal > 1_000) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onChange((goal - 500).coerceAtLeast(1_000))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Formatters.steps(goal), style = MaterialTheme.typography.displaySmall)
                Text("steps per day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StepperButton(Icons.Rounded.Add, "Increase goal", enabled = goal < 50_000) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onChange((goal + 500).coerceAtMost(50_000))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { p ->
                GlassChip(
                    if (p % 1000 == 0) "${p / 1000}k" else String.format(java.util.Locale.US, "%.1fk", p / 1000f),
                    selected = goal == p,
                    onClick = { onChange(p) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StepperButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(52.dp).pressScale(interaction, enabled, 0.9f).clip(CircleShape)
            .background(if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interaction, ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.primary else Pacely.colors.textTertiary) }
}

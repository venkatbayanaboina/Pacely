package com.pacely.app.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PacelyTextField
import com.pacely.app.core.designsystem.PickerSheet
import com.pacely.app.core.designsystem.WheelPicker
import com.pacely.app.core.util.Units
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import java.time.Year
import java.util.Locale
import kotlin.math.roundToInt

/** Validation rules shared by onboarding and Profile. Storage is metric. */
object ProfileRules {
    const val NAME_MAX = 30
    const val HEIGHT_MIN_CM = 120; const val HEIGHT_MAX_CM = 230
    const val WEIGHT_MIN_KG = 30f; const val WEIGHT_MAX_KG = 250f
    const val WEIGHT_MIN_LB = 66; const val WEIGHT_MAX_LB = 550
    const val WALK_MIN = 0.30f; const val WALK_MAX = 1.50f
    const val RUN_MIN = 0.50f; const val RUN_MAX = 2.50f
    fun yearRange(): IntRange { val now = Year.now().value; return (now - 100)..(now - 13) }
    fun age(year: Int) = Year.now().value - year
}

@Composable
fun NameSheet(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    PickerSheet("Your name", onDismiss, onConfirm = { onSave(name.trim()) }) {
        PacelyTextField(
            name, { name = it }, "Name",
            modifier = Modifier.focusRequester(focus),
            placeholder = "e.g. Alex",
            maxLength = ProfileRules.NAME_MAX,
            autofill = ContentType.PersonFirstName,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(name.trim()); onDismiss() }),
        )
    }
}

@Composable
fun BirthYearSheet(initial: Int?, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val years = remember { ProfileRules.yearRange().reversed().toList() }
    val start = (initial ?: (Year.now().value - 30)).coerceIn(ProfileRules.yearRange())
    var idx by remember { mutableIntStateOf(years.indexOf(start)) }
    PickerSheet("Birth year", onDismiss, onConfirm = { onSave(years[idx]) }) {
        Text(
            "Age ${ProfileRules.age(years[idx])}",
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(8.dp))
        WheelPicker(years.map { it.toString() }, idx, { idx = it }, Modifier.fillMaxWidth())
    }
}

@Composable
fun HeightSheet(initialCm: Float, units: UnitSystem, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    if (units == UnitSystem.IMPERIAL) {
        val (f0, i0) = Units.cmToFtIn(initialCm)
        val feet = (4..7).toList(); val inches = (0..11).toList()
        var fi by remember { mutableIntStateOf(feet.indexOf(f0.coerceIn(4, 7))) }
        var ii by remember { mutableIntStateOf(i0.coerceIn(0, 11)) }
        PickerSheet("Height", onDismiss, onConfirm = {
            onSave(Units.ftInToCm(feet[fi], inches[ii]).coerceIn(ProfileRules.HEIGHT_MIN_CM.toFloat(), ProfileRules.HEIGHT_MAX_CM.toFloat()))
        }) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WheelPicker(feet.map { "$it ft" }, fi, { fi = it }, Modifier.weight(1f))
                WheelPicker(inches.map { "$it in" }, ii, { ii = it }, Modifier.weight(1f))
            }
        }
    } else {
        val values = (ProfileRules.HEIGHT_MIN_CM..ProfileRules.HEIGHT_MAX_CM).toList()
        var idx by remember { mutableIntStateOf(values.indexOf(initialCm.roundToInt().coerceIn(ProfileRules.HEIGHT_MIN_CM, ProfileRules.HEIGHT_MAX_CM))) }
        PickerSheet("Height", onDismiss, onConfirm = { onSave(values[idx].toFloat()) }) {
            WheelPicker(values.map { "$it cm" }, idx, { idx = it }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun WeightSheet(initialKg: Float, units: UnitSystem, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    if (units == UnitSystem.IMPERIAL) {
        val values = (ProfileRules.WEIGHT_MIN_LB..ProfileRules.WEIGHT_MAX_LB).toList()
        var idx by remember { mutableIntStateOf(values.indexOf(Units.kgToLb(initialKg).roundToInt().coerceIn(ProfileRules.WEIGHT_MIN_LB, ProfileRules.WEIGHT_MAX_LB))) }
        PickerSheet("Weight", onDismiss, onConfirm = { onSave(Units.lbToKg(values[idx].toFloat())) }) {
            WheelPicker(values.map { "$it lb" }, idx, { idx = it }, Modifier.fillMaxWidth())
        }
    } else {
        // 30.0 … 250.0 kg in 0.5 steps
        val values = remember { (0..((ProfileRules.WEIGHT_MAX_KG - ProfileRules.WEIGHT_MIN_KG) * 2).toInt()).map { ProfileRules.WEIGHT_MIN_KG + it * 0.5f } }
        val start = ((initialKg.coerceIn(ProfileRules.WEIGHT_MIN_KG, ProfileRules.WEIGHT_MAX_KG) - ProfileRules.WEIGHT_MIN_KG) * 2).roundToInt()
        var idx by remember { mutableIntStateOf(start) }
        PickerSheet("Weight", onDismiss, onConfirm = { onSave(values[idx]) }) {
            WheelPicker(values.map { String.format(Locale.getDefault(), "%.1f kg", it) }, idx, { idx = it }, Modifier.fillMaxWidth())
        }
    }
}

/**
 * Stride editor: "Automatic" (from height) or custom walk/run values. Accepts "0.72" and "0,72";
 * validates on blur and on save with inline errors instead of silently clamping.
 */
@Composable
fun StrideSheet(profile: UserProfile, onDismiss: () -> Unit, onSave: (walkM: Float?, runM: Float?) -> Unit) {
    val imperial = profile.units == UnitSystem.IMPERIAL
    val toDisplay = { m: Float -> if (imperial) m / Units.M_PER_FT else m }
    val fromDisplay = { v: Float -> if (imperial) v * Units.M_PER_FT else v }
    val unit = if (imperial) "ft" else "m"
    fun fmt(m: Float) = String.format(Locale.getDefault(), "%.2f", toDisplay(m))

    var custom by remember { mutableStateOf(profile.strideCustom) }
    var walk by remember { mutableStateOf(fmt(profile.strideWalkM)) }
    var run by remember { mutableStateOf(fmt(profile.strideRunM)) }
    var showErrors by remember { mutableStateOf(false) }

    fun check(text: String, min: Float, max: Float): String? {
        val v = Units.parseDecimal(text)?.let(fromDisplay) ?: return "Enter a number"
        return if (v < min || v > max) "Between ${fmt(min)} and ${fmt(max)} $unit" else null
    }
    val walkErr = if (custom && showErrors) check(walk, ProfileRules.WALK_MIN, ProfileRules.WALK_MAX) else null
    val runErr = if (custom && showErrors) check(run, ProfileRules.RUN_MIN, ProfileRules.RUN_MAX) else null
    val runFocus = remember { FocusRequester() }

    fun valid(): Boolean {
        if (!custom) return true
        showErrors = true
        return check(walk, ProfileRules.WALK_MIN, ProfileRules.WALK_MAX) == null && check(run, ProfileRules.RUN_MIN, ProfileRules.RUN_MAX) == null
    }
    fun save() {
        if (!custom) onSave(null, null)
        else onSave(fromDisplay(Units.parseDecimal(walk)!!), fromDisplay(Units.parseDecimal(run)!!))
    }

    PickerSheet("Stride length", onDismiss, onConfirm = ::save, confirmLabel = "Save", validate = ::valid) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Automatic", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Estimated from your height (${Units.heightLabel(profile.heightCm, profile.units)})",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = !custom, onCheckedChange = { custom = !it; showErrors = false },
                colors = SwitchDefaults.colors(checkedTrackColor = PacelyColors.Ember, checkedThumbColor = Color.White),
            )
        }
        if (custom) {
            Spacer(Modifier.height(16.dp))
            PacelyTextField(
                walk, { walk = Units.filterDecimal(it) }, "Walking stride",
                suffix = unit, error = walkErr,
                supporting = "Tip: walk 10 steps, measure the distance, divide by 10.",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { runFocus.requestFocus() }),
            )
            Spacer(Modifier.height(12.dp))
            PacelyTextField(
                run, { run = Units.filterDecimal(it) }, "Running stride",
                modifier = Modifier.focusRequester(runFocus),
                suffix = unit, error = runErr,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { showErrors = true }),
            )
        }
    }
}

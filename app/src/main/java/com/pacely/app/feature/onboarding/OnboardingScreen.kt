package com.pacely.app.feature.onboarding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.pacely.app.core.designsystem.GlassCard
import com.pacely.app.core.designsystem.GradientBackground
import com.pacely.app.core.designsystem.IconTile
import com.pacely.app.core.designsystem.Motion
import com.pacely.app.core.designsystem.Pacely
import com.pacely.app.core.designsystem.PacelyColors
import com.pacely.app.core.designsystem.PacelyTextField
import com.pacely.app.core.designsystem.PageDots
import com.pacely.app.core.designsystem.PickerField
import com.pacely.app.core.designsystem.PrimaryButton
import com.pacely.app.core.designsystem.SegmentedToggle
import com.pacely.app.core.designsystem.Spacing
import com.pacely.app.core.designsystem.StepGoalSelector
import com.pacely.app.core.designsystem.StepProgress
import com.pacely.app.core.designsystem.glass
import com.pacely.app.core.permissions.AppPermissions
import com.pacely.app.core.ui.BirthYearSheet
import com.pacely.app.core.ui.HeightSheet
import com.pacely.app.core.ui.ProfileRules
import com.pacely.app.core.ui.WeightSheet
import com.pacely.app.core.util.Units
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.domain.model.Sex
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Form state lives in the ViewModel so rotation / theme switches never lose input. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository,
) : ViewModel() {
    var step by mutableIntStateOf(INTRO); private set
    var units by mutableStateOf(Units.defaultFor())
    var name by mutableStateOf("")
    var birthYear by mutableStateOf<Int?>(null)
    var sex by mutableStateOf(Sex.UNSPECIFIED)
    var heightCm by mutableStateOf<Float?>(null)
    var weightKg by mutableStateOf<Float?>(null)
    var goal by mutableIntStateOf(8_000)
    var saving by mutableStateOf(false); private set
    var showBodyErrors by mutableStateOf(false)

    fun next() { if (step < LAST) step++ }
    fun back(): Boolean = if (step > INTRO) { step--; true } else false
    fun bodyValid() = heightCm != null && weightKg != null

    /** Saves everything, then flips the onboarding flag. MainActivity navigates on that flag,
     *  so navigation only ever happens after the write completed. */
    fun finish() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            prefs.saveProfile(name.trim(), birthYear, sex, heightCm ?: 170f, weightKg ?: 70f, units, goal)
            prefs.setOnboardingDone()
        }
    }

    companion object {
        const val INTRO = 0; const val PERMISSIONS = 1; const val ABOUT = 2; const val BODY = 3; const val GOAL = 4
        const val LAST = GOAL
    }
}

private data class IntroPage(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    IntroPage(Icons.AutoMirrored.Rounded.DirectionsWalk, "Every step, counted", "Pacely uses your phone's motion sensors for accurate step counts — all day, with almost no battery."),
    IntroPage(Icons.Rounded.Map, "See where you went", "Live GPS maps, pace and splits for every run and walk, with smart filtering for precise distance."),
    IntroPage(Icons.Rounded.Lock, "Private by design", "Your data stays on your phone. No account, no ads, no tracking."),
)

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel()) {
    BackHandler(enabled = vm.step > OnboardingViewModel.INTRO) { vm.back() }
    GradientBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            if (vm.step > OnboardingViewModel.INTRO) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    StepProgress(steps = 4, current = vm.step - 1, modifier = Modifier.weight(1f).padding(end = 12.dp))
                    Text("${vm.step} of 4", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
                }
            }
            AnimatedContent(
                targetState = vm.step,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(Motion.EMPHASIZED, easing = Motion.Standard)) { it / 4 * dir } + fadeIn(tween(Motion.STANDARD))) togetherWith
                        (slideOutHorizontally(tween(Motion.EMPHASIZED, easing = Motion.Standard)) { -it / 4 * dir } + fadeOut(tween(Motion.FAST)))
                },
                modifier = Modifier.weight(1f),
                label = "onboarding",
            ) { step ->
                when (step) {
                    OnboardingViewModel.INTRO -> IntroPager(onDone = vm::next)
                    OnboardingViewModel.PERMISSIONS -> PermissionsStep(onContinue = vm::next)
                    OnboardingViewModel.ABOUT -> AboutStep(vm)
                    OnboardingViewModel.BODY -> BodyStep(vm)
                    else -> GoalStep(vm)
                }
            }
        }
    }
}

/** Shared layout: scrollable content + CTA pinned at the bottom (rides above the keyboard). */
@Composable
private fun StepScaffold(
    title: String,
    subtitle: String,
    cta: String,
    onCta: () -> Unit,
    loading: Boolean = false,
    secondary: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.gutter)) {
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            content()
            Spacer(Modifier.height(24.dp))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.gutter).padding(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton(cta, onCta, loading = loading)
            secondary?.invoke()
        }
    }
}

@Composable
private fun IntroPager(onDone: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex
    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.gutter)) {
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (!last) TextButton(onClick = onDone) { Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            val p = pages[i]
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(232.dp).glass(CircleShape, elevation = 24.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(148.dp).clip(CircleShape).background(PacelyColors.CtaGradient), contentAlignment = Alignment.Center) {
                        Icon(p.icon, null, tint = Color.White, modifier = Modifier.size(72.dp))
                    }
                }
                Spacer(Modifier.height(48.dp))
                Text(p.title, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Text(
                    p.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
        PageDots(pages.size, pager.currentPage, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 24.dp))
        PrimaryButton(
            if (last) "Get started" else "Next",
            onClick = { if (!last) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else onDone() },
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun PermissionsStep(onContinue: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val activityGranted = remember(refresh) { AppPermissions.hasActivity(context) }
    val locationGranted = remember(refresh) { AppPermissions.hasLocation(context) }
    val notifGranted = remember(refresh) { AppPermissions.hasNotifications(context) }
    var asked by remember { mutableStateOf(setOf<String>()) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    LifecycleResumeEffect(Unit) { refresh++; onPauseOrDispose { } }

    fun request(key: String, perms: Array<String>, granted: Boolean) {
        if (granted) return
        if (key in asked) {
            // Asked before and still denied → likely "don't ask again"; open app settings.
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        } else {
            asked = asked + key
            launcher.launch(perms)
        }
    }
    val allCore = activityGranted && locationGranted

    StepScaffold(
        title = "Allow access",
        subtitle = "Pacely needs these to measure your activity accurately. You can change them any time in Settings.",
        cta = if (allCore) "Continue" else "Allow access",
        onCta = {
            val act = AppPermissions.activity
            when {
                !activityGranted && act != null -> request("activity", arrayOf(act), false)
                !locationGranted -> request("location", AppPermissions.location, false)
                else -> onContinue()
            }
        },
        secondary = if (!allCore) {
            { TextButton(onClick = onContinue) { Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        } else null,
    ) {
        PermissionCard(Icons.AutoMirrored.Rounded.DirectionsRun, "Physical activity", "Counts your steps with the motion sensor.", activityGranted, PacelyColors.Tile.Orange, required = true) {
            AppPermissions.activity?.let { request("activity", arrayOf(it), activityGranted) }
        }
        PermissionCard(Icons.Rounded.LocationOn, "Precise location", "Maps your route. Only used while you record.", locationGranted, PacelyColors.Tile.Blue, required = true) {
            request("location", AppPermissions.location, locationGranted)
        }
        PermissionCard(Icons.Rounded.Notifications, "Notifications", "Shows your live workout on the lock screen.", notifGranted, PacelyColors.Tile.Indigo, required = false) {
            AppPermissions.notifications?.let { request("notif", arrayOf(it), notifGranted) }
        }
    }
}

@Composable
private fun PermissionCard(icon: ImageVector, title: String, body: String, granted: Boolean, tint: Color, required: Boolean, onAllow: () -> Unit) {
    GlassCard(Modifier.padding(bottom = 12.dp), onClick = if (granted) null else onAllow, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (!required) Text("  Optional", style = MaterialTheme.typography.bodySmall, color = Pacely.colors.textTertiary)
                }
                Spacer(Modifier.height(2.dp))
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, "Allowed", tint = Pacely.colors.success, modifier = Modifier.size(28.dp))
            } else {
                Box(Modifier.clip(RoundedCornerShape(50)).background(Pacely.colors.accentSoft).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("Allow", style = MaterialTheme.typography.labelLarge, color = Pacely.colors.accent)
                }
            }
        }
    }
}

@Composable
private fun AboutStep(vm: OnboardingViewModel) {
    val focus = LocalFocusManager.current
    var yearSheet by remember { mutableStateOf(false) }
    StepScaffold(
        title = "About you",
        subtitle = "Helps personalise calories and stride. Stored only on this phone.",
        cta = "Continue",
        onCta = { focus.clearFocus(); vm.next() },
    ) {
        FormLabel("Units")
        SegmentedToggle(
            listOf(UnitSystem.METRIC, UnitSystem.IMPERIAL), vm.units, { vm.units = it },
            label = { if (it == UnitSystem.METRIC) "Metric · km" else "Imperial · mi" },
        )
        Spacer(Modifier.height(20.dp))
        PacelyTextField(
            vm.name, { vm.name = it }, "Name",
            placeholder = "What should we call you?",
            optional = true,
            maxLength = ProfileRules.NAME_MAX,
            autofill = ContentType.PersonFirstName,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        Spacer(Modifier.height(20.dp))
        PickerField(
            "Birth year", vm.birthYear?.let { "$it  ·  age ${ProfileRules.age(it)}" },
            onClick = { focus.clearFocus(); yearSheet = true },
            optional = true, placeholder = "Select year",
        )
        Spacer(Modifier.height(20.dp))
        FormLabel("Sex")
        SegmentedToggle(
            listOf(Sex.FEMALE, Sex.MALE, Sex.UNSPECIFIED), vm.sex, { vm.sex = it },
            label = { when (it) { Sex.FEMALE -> "Female"; Sex.MALE -> "Male"; Sex.UNSPECIFIED -> "Prefer not" } },
        )
        Text(
            "Used only to improve calorie estimates.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
    if (yearSheet) BirthYearSheet(vm.birthYear, onDismiss = { yearSheet = false }) { vm.birthYear = it }
}

@Composable
private fun FormLabel(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))

@Composable
private fun BodyStep(vm: OnboardingViewModel) {
    var heightSheet by remember { mutableStateOf(false) }
    var weightSheet by remember { mutableStateOf(false) }
    StepScaffold(
        title = "Your body",
        subtitle = "Height sets your stride length when GPS drops out. Weight is used for calories.",
        cta = "Continue",
        onCta = { if (vm.bodyValid()) vm.next() else vm.showBodyErrors = true },
    ) {
        PickerField(
            "Height", vm.heightCm?.let { Units.heightLabel(it, vm.units) },
            onClick = { heightSheet = true }, placeholder = "Select height",
            error = if (vm.showBodyErrors && vm.heightCm == null) "Choose your height to continue" else null,
        )
        Spacer(Modifier.height(20.dp))
        PickerField(
            "Weight", vm.weightKg?.let { Units.weightLabel(it, vm.units) },
            onClick = { weightSheet = true }, placeholder = "Select weight",
            error = if (vm.showBodyErrors && vm.weightKg == null) "Choose your weight to continue" else null,
        )
        vm.heightCm?.let { h ->
            Spacer(Modifier.height(24.dp))
            GlassCard(padding = 16.dp) {
                Text("ESTIMATED STRIDE", style = MaterialTheme.typography.labelSmall, color = Pacely.colors.textTertiary)
                Spacer(Modifier.height(8.dp))
                Row {
                    Text("Walk ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline())
                    Text(Units.strideLabel(UserProfile.defaultStrideWalk(h), vm.units), style = MaterialTheme.typography.titleMedium, modifier = Modifier.alignByBaseline())
                    Spacer(Modifier.width(24.dp))
                    Text("Run ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline())
                    Text(Units.strideLabel(UserProfile.defaultStrideRun(h), vm.units), style = MaterialTheme.typography.titleMedium, modifier = Modifier.alignByBaseline())
                }
                Spacer(Modifier.height(4.dp))
                Text("You can fine-tune this later in Profile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (heightSheet) HeightSheet(vm.heightCm ?: 170f, vm.units, onDismiss = { heightSheet = false }) { vm.heightCm = it; vm.showBodyErrors = false }
    if (weightSheet) WeightSheet(vm.weightKg ?: 70f, vm.units, onDismiss = { weightSheet = false }) { vm.weightKg = it; vm.showBodyErrors = false }
}

@Composable
private fun GoalStep(vm: OnboardingViewModel) {
    StepScaffold(
        title = "Daily step goal",
        subtitle = "Pick a target that feels achievable. 7,500–10,000 is a great place to start.",
        cta = "Start using Pacely",
        onCta = vm::finish,
        loading = vm.saving,
    ) {
        StepGoalSelector(vm.goal, { vm.goal = it })
    }
}

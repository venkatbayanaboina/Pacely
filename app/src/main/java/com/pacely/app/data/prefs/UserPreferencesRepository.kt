package com.pacely.app.data.prefs

import com.pacely.app.domain.model.ThemeMode
import com.pacely.app.domain.model.GlassPrefs
import com.pacely.app.domain.model.GlassStyle
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.pacely.app.domain.calc.StepBaseline
import com.pacely.app.domain.model.Sex
import com.pacely.app.domain.model.UnitSystem
import com.pacely.app.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object K {
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val NAME = stringPreferencesKey("name")
        val BIRTH_YEAR = intPreferencesKey("birth_year")
        val SEX = stringPreferencesKey("sex")
        val HEIGHT = floatPreferencesKey("height_cm")
        val WEIGHT = floatPreferencesKey("weight_kg")
        val UNITS = stringPreferencesKey("units")
        val GOAL = intPreferencesKey("daily_step_goal")
        val STRIDE_WALK = floatPreferencesKey("stride_walk_m")
        val STRIDE_RUN = floatPreferencesKey("stride_run_m")
        val SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_PAUSE = booleanPreferencesKey("auto_pause")
        val BATTERY_PROMPT = booleanPreferencesKey("battery_prompt_dismissed")
        val THEME = stringPreferencesKey("theme_mode")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val GLASS_ALPHA = floatPreferencesKey("glass_transparency")
        val GLASS_BLUR = booleanPreferencesKey("glass_blur")
        val GLASS_GLOW = floatPreferencesKey("glass_glow")
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val STEP_DATE = stringPreferencesKey("step_baseline_date")
        val STEP_BASE = longPreferencesKey("step_baseline")
        val STEP_LAST = longPreferencesKey("last_counter_value")
        val STEP_TODAY = intPreferencesKey("steps_today")
        val STEP_HISTORY_SINCE = stringPreferencesKey("step_history_since")
    }

    val profile: Flow<UserProfile> = dataStore.data.map { p ->
        val height = p[K.HEIGHT] ?: 170f
        UserProfile(
            name = p[K.NAME] ?: "",
            birthYear = p[K.BIRTH_YEAR],
            sex = p[K.SEX]?.let { runCatching { Sex.valueOf(it) }.getOrNull() } ?: Sex.UNSPECIFIED,
            heightCm = height,
            weightKg = p[K.WEIGHT] ?: 70f,
            units = p[K.UNITS]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() } ?: UnitSystem.METRIC,
            dailyStepGoal = p[K.GOAL] ?: 8000,
            strideWalkM = p[K.STRIDE_WALK] ?: UserProfile.defaultStrideWalk(height),
            strideRunM = p[K.STRIDE_RUN] ?: UserProfile.defaultStrideRun(height),
            strideCustom = p[K.STRIDE_WALK] != null,
            keepScreenOn = p[K.SCREEN_ON] ?: false,
            autoPause = p[K.AUTO_PAUSE] ?: true,
            batteryPromptDismissed = p[K.BATTERY_PROMPT] ?: false,
            themeMode = p[K.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            glass = GlassPrefs(
                style = p[K.GLASS_STYLE]?.let { runCatching { GlassStyle.valueOf(it) }.getOrNull() } ?: GlassStyle.FROSTED,
                transparency = p[K.GLASS_ALPHA] ?: 0.6f,
                blur = p[K.GLASS_BLUR] ?: true,
                glow = p[K.GLASS_GLOW] ?: 0.6f,
                reduceTransparency = p[K.REDUCE_TRANSPARENCY] ?: false,
                reduceMotion = p[K.REDUCE_MOTION] ?: false,
            ),
            onboardingDone = p[K.ONBOARDING] ?: false,
        )
    }

    suspend fun current(): UserProfile = profile.first()

    /** Saves the full profile. Strides stay "auto" (derived from height) unless customised. */
    suspend fun saveProfile(
        name: String,
        birthYear: Int?,
        sex: Sex,
        heightCm: Float,
        weightKg: Float,
        units: UnitSystem,
        goal: Int,
    ) {
        dataStore.edit { p ->
            p[K.NAME] = name
            if (birthYear != null) p[K.BIRTH_YEAR] = birthYear else p.remove(K.BIRTH_YEAR)
            p[K.SEX] = sex.name
            p[K.HEIGHT] = heightCm
            p[K.WEIGHT] = weightKg
            p[K.UNITS] = units.name
            p[K.GOAL] = goal
        }
    }

    suspend fun setName(name: String) = dataStore.edit { it[K.NAME] = name }
    suspend fun setBirthYear(year: Int?) = dataStore.edit { if (year != null) it[K.BIRTH_YEAR] = year else it.remove(K.BIRTH_YEAR) }
    suspend fun setSex(sex: Sex) = dataStore.edit { it[K.SEX] = sex.name }
    suspend fun setHeight(cm: Float) = dataStore.edit { it[K.HEIGHT] = cm }
    suspend fun setWeight(kg: Float) = dataStore.edit { it[K.WEIGHT] = kg }

    suspend fun setOnboardingDone() = dataStore.edit { it[K.ONBOARDING] = true }
    suspend fun setUnits(units: UnitSystem) = dataStore.edit { it[K.UNITS] = units.name }
    suspend fun setGoal(goal: Int) = dataStore.edit { it[K.GOAL] = goal }
    suspend fun setKeepScreenOn(on: Boolean) = dataStore.edit { it[K.SCREEN_ON] = on }
    suspend fun setAutoPause(on: Boolean) = dataStore.edit { it[K.AUTO_PAUSE] = on }
    suspend fun setGlass(g: GlassPrefs) = dataStore.edit {
        it[K.GLASS_STYLE] = g.style.name
        it[K.GLASS_ALPHA] = g.transparency.coerceIn(0f, 1f)
        it[K.GLASS_BLUR] = g.blur
        it[K.GLASS_GLOW] = g.glow.coerceIn(0f, 1f)
        it[K.REDUCE_TRANSPARENCY] = g.reduceTransparency
        it[K.REDUCE_MOTION] = g.reduceMotion
    }
    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[K.THEME] = mode.name }
    suspend fun dismissBatteryPrompt() = dataStore.edit { it[K.BATTERY_PROMPT] = true }
    /** Pass nulls to return to automatic (height-based) strides. */
    suspend fun setStrides(walk: Float?, run: Float?) = dataStore.edit {
        if (walk != null && run != null) { it[K.STRIDE_WALK] = walk; it[K.STRIDE_RUN] = run }
        else { it.remove(K.STRIDE_WALK); it.remove(K.STRIDE_RUN) }
    }

    suspend fun stepState(): StepBaseline.State? {
        val p = dataStore.data.first()
        val date = p[K.STEP_DATE] ?: return null
        return StepBaseline.State(date, p[K.STEP_BASE] ?: 0, p[K.STEP_LAST] ?: 0, p[K.STEP_TODAY] ?: 0)
    }

    /** Day the Recording API subscription started (its first, partial day), or null. */
    suspend fun stepHistorySince(): String? = dataStore.data.first()[K.STEP_HISTORY_SINCE]

    suspend fun setStepHistorySince(date: String) = dataStore.edit { it[K.STEP_HISTORY_SINCE] = date }

    suspend fun saveStepState(s: StepBaseline.State) = dataStore.edit {
        it[K.STEP_DATE] = s.date
        it[K.STEP_BASE] = s.baseline
        it[K.STEP_LAST] = s.lastCounter
        it[K.STEP_TODAY] = s.stepsToday
    }
}

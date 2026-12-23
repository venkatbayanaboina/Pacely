package com.pacely.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-wide bits shared by every screen: the light/dark switch and "Workout deleted · Undo". */
@HiltViewModel
class AppChromeViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository,
    private val workouts: WorkoutRepository,
) : ViewModel() {
    val deleted: SharedFlow<Long> = workouts.deleted

    fun setDark(dark: Boolean) = viewModelScope.launch {
        prefs.setThemeMode(if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    fun undoDelete(id: Long) = viewModelScope.launch { workouts.undoDelete(id) }
}

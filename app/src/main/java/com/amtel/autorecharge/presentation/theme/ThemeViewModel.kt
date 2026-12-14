package com.amtel.autorecharge.presentation.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amtel.autorecharge.data.local.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Applies the persisted light/dark/system preference at the activity level. */
@HiltViewModel
class ThemeViewModel @Inject constructor(
    settings: SettingsDataStore
) : ViewModel() {
    val themeMode: StateFlow<SettingsDataStore.ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsDataStore.ThemeMode.SYSTEM)
}

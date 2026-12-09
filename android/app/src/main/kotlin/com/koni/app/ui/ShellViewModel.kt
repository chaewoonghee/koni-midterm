package com.koni.app.ui

import androidx.lifecycle.ViewModel
import com.koni.core.ApplicationInfo
import com.koni.core.GetApplicationInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ShellUiState(val applicationInfo: ApplicationInfo)

class ShellViewModel(getApplicationInfo: GetApplicationInfo) : ViewModel() {
    private val mutableState = MutableStateFlow(ShellUiState(getApplicationInfo()))
    val state: StateFlow<ShellUiState> = mutableState.asStateFlow()
}

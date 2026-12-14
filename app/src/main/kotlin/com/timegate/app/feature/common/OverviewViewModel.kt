package com.timegate.app.feature.common

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

const val PACKAGE_ARG = "packageName"

/** Shared by the three screens that only read usage. The state is null until first loaded. */
@HiltViewModel
class OverviewViewModel @Inject constructor(private val loader: UsageLoader, handle: SavedStateHandle) :
    ViewModel() {
    /** Set on the app detail route. */
    val packageName: String? = handle[PACKAGE_ARG]

    private val mutableState = MutableStateFlow<Overview?>(null)
    val state: StateFlow<Overview?> = mutableState.asStateFlow()

    fun refresh() {
        viewModelScope.launch { mutableState.value = loader.load() }
    }
}

package com.timegate.app.feature.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Tg

/** Asks for a new PIN twice; [onDone] gets it when both match. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinSheet(title: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Full height only: half open would hide the bottom row of keys.
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            // Scrolls so the keys stay reachable in landscape.
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            val hint = when {
                mismatch -> R.string.pin_mismatch
                first == null -> R.string.pin_new
                else -> R.string.pin_confirm
            }
            Text(
                stringResource(hint),
                color = if (mismatch) Tg.colors.closed else Tg.colors.muted,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            PinPad(
                value = pin,
                error = mismatch,
                onChange = {
                    pin = it
                    mismatch = false
                }
            ) {
                val entered = first
                when {
                    entered == null -> first = pin
                    entered == pin -> onDone(pin)
                    else -> {
                        first = null
                        mismatch = true
                    }
                }
                pin = ""
            }
        }
    }
}

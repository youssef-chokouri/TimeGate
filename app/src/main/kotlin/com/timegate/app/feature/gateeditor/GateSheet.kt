package com.timegate.app.feature.gateeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.feature.common.WindowEditor
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType

/** Edit one gate's times and days, or delete it. Changes go to the rule at once, like before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GateSheet(gate: Gate, change: ((AppRule) -> AppRule) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tg.colors.card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val title = if (gate.type == GateType.OPEN) R.string.intro_open_title else R.string.intro_closed_title
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            WindowEditor(Window(gate.startMin, gate.endMin, gate.days)) { window ->
                val edited = gate.copy(startMin = window.startMin, endMin = window.endMin, days = window.days)
                change { rule -> rule.copy(gates = rule.gates.map { if (it.id == gate.id) edited else it }) }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_done))
            }
            TextButton(
                onClick = {
                    onDismiss()
                    change { rule -> rule.copy(gates = rule.gates - gate) }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = Tg.colors.closed),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) { Text(stringResource(R.string.action_delete_gate)) }
        }
    }
}

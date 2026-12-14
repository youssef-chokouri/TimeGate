package com.timegate.app.feature.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.dashboard.statusText
import java.time.Duration

@Composable
fun AppsScreen(viewModel: OverviewViewModel, onApp: (String) -> Unit, onGroup: () -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val data = overview ?: return CircularProgressIndicator()
    val today = data.days.last()
    val apps = (data.labels.keys + data.rules.keys)
        .filter { data.label(it).contains(query, ignoreCase = true) }
        .sortedWith(
            compareByDescending<String> { today.app(it)?.usage?.total ?: Duration.ZERO }
                .thenBy { data.label(it).lowercase() }
        )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.search_apps)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = onGroup) { Text(stringResource(R.string.group_title)) }
        LazyColumn {
            items(apps, key = { it }) { packageName ->
                Row(
                    Modifier.fillMaxWidth().clickable { onApp(packageName) }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(packageName)
                    Column {
                        Text(data.label(packageName), style = MaterialTheme.typography.titleMedium)
                        val minutes = today.app(packageName)?.usage?.total?.toMinutes() ?: 0
                        Text(durationText(minutes))
                        Text(statusText(data, packageName), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

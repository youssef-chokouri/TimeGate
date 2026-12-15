package com.timegate.app.feature.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Tg

/** Shortest PIN; the check key shows from this length on. */
const val PIN_MIN = 4
private const val PIN_MAX = 8
private val DIGIT_ROWS = listOf("123", "456", "789")
private val KEY = 72.dp

/**
 * Dots for the digits typed so far (at least [PIN_MIN] shown) over a 3×4 number pad. The bottom-left key is
 * the check key once [value] has [PIN_MIN] digits; it calls [onSubmit]. [error] colors the dots red.
 */
@Composable
fun PinPad(value: String, error: Boolean, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    fun type(digit: Char) {
        if (value.length < PIN_MAX) onChange(value + digit)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Dots(value.length, error)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DIGIT_ROWS.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    row.forEach { digit -> DigitKey(digit) { type(digit) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                if (value.length >= PIN_MIN) {
                    IconKey(R.drawable.ic_check, stringResource(R.string.action_ok), primary = true, onClick = onSubmit)
                } else {
                    Box(Modifier.size(KEY))
                }
                DigitKey('0') { type('0') }
                IconKey(R.drawable.ic_backspace, stringResource(R.string.action_delete_digit)) {
                    onChange(value.dropLast(1))
                }
            }
        }
    }
}

@Composable
private fun Dots(count: Int, error: Boolean) {
    val filled = if (error) Tg.colors.closed else MaterialTheme.colorScheme.primary
    val description = pluralStringResource(R.plurals.pin_digits_entered, count, count)
    Row(Modifier.height(14.dp).semantics { contentDescription = description }, Arrangement.spacedBy(14.dp)) {
        repeat(maxOf(PIN_MIN, count)) { index ->
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (index < count) filled else Tg.colors.track)
            )
        }
    }
}

@Composable
private fun DigitKey(digit: Char, onClick: () -> Unit) {
    Box(
        Modifier.size(
            KEY
        ).clip(CircleShape).background(Tg.colors.card).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("$digit", style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun IconKey(icon: Int, description: String, primary: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(KEY)
            .clip(CircleShape)
            .background(if (primary) scheme.primary else scheme.background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), description, tint = if (primary) scheme.onPrimary else scheme.onBackground)
    }
}

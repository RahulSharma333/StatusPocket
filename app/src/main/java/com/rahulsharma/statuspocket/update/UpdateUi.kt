package com.rahulsharma.statuspocket.update

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.rahulsharma.statuspocket.R

/** Shown when this version is no longer supported. Cannot be dismissed. */
@Composable
fun ForceUpdateDialog(onUpdate: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null) },
        title = { Text(stringResource(R.string.update_required_title)) },
        text = { Text(stringResource(R.string.update_required_message)) },
        confirmButton = {
            Button(onClick = onUpdate) { Text(stringResource(R.string.action_update)) }
        }
    )
}

/** Bar shown when a background update has downloaded. */
@Composable
fun UpdateReadyBar(onRestart: () -> Unit, onLater: () -> Unit, modifier: Modifier = Modifier) {
    Snackbar(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 92.dp),
        action = {
            TextButton(onClick = onRestart) { Text(stringResource(R.string.action_restart)) }
        },
        dismissAction = {
            TextButton(onClick = onLater) { Text(stringResource(R.string.action_later)) }
        }
    ) {
        Text(stringResource(R.string.update_downloaded))
    }
}

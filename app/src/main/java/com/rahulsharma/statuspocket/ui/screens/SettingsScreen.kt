package com.rahulsharma.statuspocket.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rahulsharma.statuspocket.BuildConfig
import com.rahulsharma.statuspocket.R
import com.rahulsharma.statuspocket.ads.AdsManager
import com.rahulsharma.statuspocket.ads.findActivity
import com.rahulsharma.statuspocket.data.AppSettings
import com.rahulsharma.statuspocket.data.ThemeMode

@Composable
fun SettingsScreen(onChangeFolder: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings.get(context) }
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    val privacyOptionsRequired by AdsManager.privacyOptionsRequired.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 16.dp)
        )

        SectionLabel(stringResource(R.string.settings_section_statuses))
        SettingsCard {
            SettingsRow(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.settings_change_folder),
                subtitle = stringResource(R.string.settings_change_folder_subtitle),
                onClick = {
                    onChangeFolder()
                    Toast.makeText(context, R.string.msg_folder_forgotten, Toast.LENGTH_SHORT).show()
                }
            )
        }

        SectionLabel(stringResource(R.string.settings_section_appearance))
        SettingsCard {
            SettingsRow(
                icon = Icons.Outlined.DarkMode,
                title = stringResource(R.string.settings_theme),
                subtitle = stringResource(themeMode.labelRes()),
                onClick = { showThemeDialog = true }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = stringResource(R.string.settings_dynamic_color),
                    subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                    onClick = { settings.setDynamicColor(!dynamicColor) },
                    trailing = {
                        Switch(checked = dynamicColor, onCheckedChange = settings::setDynamicColor)
                    }
                )
            }
        }

        SectionLabel(stringResource(R.string.settings_section_about))
        SettingsCard {
            if (privacyOptionsRequired) {
                // Required by Google for users who were asked for ad consent (EEA, UK, Switzerland).
                SettingsRow(
                    icon = Icons.Outlined.ManageAccounts,
                    title = stringResource(R.string.settings_privacy_choices),
                    subtitle = stringResource(R.string.settings_privacy_choices_subtitle),
                    onClick = { context.findActivity()?.let { AdsManager.showPrivacyOptions(it) } }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            SettingsRow(
                icon = Icons.Outlined.PrivacyTip,
                title = stringResource(R.string.settings_privacy_policy),
                subtitle = stringResource(R.string.settings_privacy_policy_subtitle),
                onClick = { showPrivacyPolicy = true }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsRow(
                icon = Icons.Outlined.Shield,
                title = stringResource(R.string.settings_disclaimer_title),
                subtitle = stringResource(R.string.disclaimer_not_affiliated)
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.settings_version),
                subtitle = stringResource(R.string.settings_version_value, BuildConfig.VERSION_NAME)
            )
            if (BuildConfig.DEBUG) {
                // Debug builds only: checks that Crashlytics receives crashes.
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Outlined.BugReport,
                    title = stringResource(R.string.settings_test_crash),
                    subtitle = stringResource(R.string.settings_test_crash_subtitle),
                    onClick = { throw RuntimeException("Test crash from Status Pocket (debug)") }
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showThemeDialog) {
        ThemeDialog(
            current = themeMode,
            onSelect = {
                settings.setThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showPrivacyPolicy) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicy = false },
            title = { Text(stringResource(R.string.settings_privacy_policy)) },
            text = {
                Text(
                    text = stringResource(R.string.privacy_policy_text),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicy = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun ThemeDialog(current: ThemeMode, onSelect: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = mode == current,
                                onClick = { onSelect(mode) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == current, onClick = null)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        content = content
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

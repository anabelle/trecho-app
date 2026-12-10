package org.trecho.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.trecho.app.R
import org.trecho.app.domain.InstalledAppInfo
import org.trecho.app.domain.TrechoState
import org.trecho.app.ui.components.AppIconBadge
import org.trecho.app.ui.components.ArrowBackIcon
import org.trecho.app.ui.components.CalmConfirmDialog
import org.trecho.app.ui.components.SearchStrokeIcon

@Composable
fun AppsScreen(
    state: TrechoState,
    installedApps: List<InstalledAppInfo>,
    onToggleApp: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showOtherApps by remember { mutableStateOf(false) }
    var pendingUnblock by remember { mutableStateOf<InstalledAppInfo?>(null) }

    pendingUnblock?.let { app ->
        CalmConfirmDialog(
            title = stringResource(R.string.confirm_unblock_title, app.label),
            body = pluralStringResource(R.plurals.confirm_unblock_body, state.remainingWalkMinutes, state.remainingWalkMinutes),
            confirmText = stringResource(R.string.confirm_unblock_yes),
            dismissText = stringResource(R.string.confirm_unblock_no),
            onConfirm = {
                onToggleApp(app.packageName, false)
                pendingUnblock = null
            },
            onDismiss = { pendingUnblock = null }
        )
    }

    val isSearching = query.isNotBlank()
    val searchResults = remember(installedApps, state.blockedPackages, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else installedApps
            .filter { it.label.lowercase().contains(q) }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.packageName in state.blockedPackages }
                    .thenBy { it.priorityBucket }
                    .thenBy { it.label.lowercase() }
            )
    }

    val selectedApps = remember(installedApps, state.blockedPackages) {
        installedApps
            .filter { it.packageName in state.blockedPackages }
            .sortedBy { it.label.lowercase() }
    }
    val suggestedApps = remember(installedApps, state.blockedPackages) {
        installedApps
            .filter { it.packageName !in state.blockedPackages && it.isSuggested }
            .sortedBy { it.label.lowercase() }
    }
    val otherApps = remember(installedApps, state.blockedPackages) {
        installedApps
            .filter { it.packageName !in state.blockedPackages && !it.isSuggested }
            .sortedWith(compareBy<InstalledAppInfo> { it.priorityBucket }.thenBy { it.label.lowercase() })
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onBack) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArrowBackIcon(size = 18.dp, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.back))
                    }
                }
                Text(
                    text = stringResource(R.string.apps_title),
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.apps_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.apps_search_hint)) },
                    leadingIcon = {
                        SearchStrokeIcon(
                            size = 18.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
            }

            if (isSearching) {
                items(searchResults, key = { it.packageName }) { app ->
                    AppToggleRow(
                        app = app,
                        isBlocked = app.packageName in state.blockedPackages,
                        onToggle = { checked ->
                            if (!checked && !state.isFreeToday) {
                                pendingUnblock = app
                            } else {
                                onToggleApp(app.packageName, checked)
                            }
                        }
                    )
                }
            } else {
                if (selectedApps.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.apps_section_selected)) }
                    items(selectedApps, key = { "sel_${it.packageName}" }) { app ->
                        AppToggleRow(
                            app = app,
                            isBlocked = true,
                            onToggle = { checked ->
                                if (!checked && !state.isFreeToday) {
                                    pendingUnblock = app
                                } else {
                                    onToggleApp(app.packageName, checked)
                                }
                            }
                        )
                    }
                }

                if (suggestedApps.isNotEmpty()) {
                    item { SectionHeader(stringResource(R.string.apps_section_suggested)) }
                    items(suggestedApps, key = { "sug_${it.packageName}" }) { app ->
                        AppToggleRow(
                            app = app,
                            isBlocked = false,
                            onToggle = { checked -> onToggleApp(app.packageName, checked) }
                        )
                    }
                }

                if (otherApps.isNotEmpty()) {
                    val effectiveShowOther = showOtherApps || (selectedApps.isEmpty() && suggestedApps.isEmpty())
                    if (selectedApps.isNotEmpty() || suggestedApps.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { showOtherApps = !showOtherApps },
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    if (showOtherApps) stringResource(R.string.apps_hide_other)
                                    else pluralStringResource(R.plurals.apps_show_all, otherApps.size, otherApps.size)
                                )
                            }
                        }
                    }
                    if (effectiveShowOther) {
                        item { SectionHeader(stringResource(R.string.apps_section_other)) }
                        items(otherApps, key = { "oth_${it.packageName}" }) { app ->
                            AppToggleRow(
                                app = app,
                                isBlocked = false,
                                onToggle = { checked -> onToggleApp(app.packageName, checked) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.apps_protected_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp)
    )
}

@Composable
private fun AppToggleRow(
    app: InstalledAppInfo,
    isBlocked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIconBadge(
                packageName = app.packageName,
                label = app.label,
                size = 38.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = app.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(
                        if (isBlocked) R.string.apps_status_locked else R.string.apps_status_open
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (app.isChatApp && isBlocked) {
                    Text(
                        text = stringResource(R.string.apps_chat_caution),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            Switch(
                checked = isBlocked,
                onCheckedChange = onToggle
            )
        }
    }
}

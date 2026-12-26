package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.DurationFilter
import com.example.data.model.DurationPreset
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import com.example.ui.components.SoftFilterChip

@Composable
fun SettingsScreen(
    settings: AppSettings,
    folderCount: Int,
    hasAllFilesAccess: Boolean,
    onRequestAllFilesAccess: () -> Unit,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDurationFilterChange: (DurationFilter) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onDefaultLoopChange: (Boolean) -> Unit,
    onDefaultMutedChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    currentVersionName: String,
    isCheckingUpdate: Boolean,
    onCheckUpdateClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onClearInteractions: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showClearConfirm by remember { mutableStateOf(false) }

    val initialMin = settings.durationFilter.minSeconds
    val initialMax = settings.durationFilter.maxSeconds ?: 60
    var minMinText by remember(initialMin) { mutableStateOf((initialMin / 60).toString()) }
    var minSecText by remember(initialMin) { mutableStateOf((initialMin % 60).toString()) }
    var maxMinText by remember(settings.durationFilter.maxSeconds) {
        mutableStateOf(settings.durationFilter.maxSeconds?.div(60)?.toString() ?: "")
    }
    var maxSecText by remember(settings.durationFilter.maxSeconds) {
        mutableStateOf(settings.durationFilter.maxSeconds?.rem(60)?.toString() ?: "")
    }
    var customValidationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section: Tema (Gelap / Cerah / Sistem)
                SettingsCard(title = "Tema Tampilan") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeOptionCard(
                            label = "Gelap",
                            icon = Icons.Filled.DarkMode,
                            selected = settings.themeMode == ThemeMode.DARK,
                            testTag = "theme_dark_button",
                            onClick = { onThemeModeChange(ThemeMode.DARK) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeOptionCard(
                            label = "Cerah",
                            icon = Icons.Filled.LightMode,
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            testTag = "theme_light_button",
                            onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemeOptionCard(
                            label = "Sistem",
                            icon = Icons.Filled.SettingsBrightness,
                            selected = settings.themeMode == ThemeMode.SYSTEM,
                            testTag = "theme_system_button",
                            onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Section: Filter Durasi Video Custom
                SettingsCard(title = "Filter Durasi Video") {
                    Text(
                        text = "Saring video yang ditampilkan di feed Home berdasarkan durasi (misalnya kurang dari 1 menit atau rentang custom).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DurationPreset.entries.forEach { preset ->
                            val selected = if (preset == DurationPreset.ALL) {
                                !settings.durationFilter.enabled || settings.durationFilter.preset == DurationPreset.ALL
                            } else {
                                settings.durationFilter.enabled && settings.durationFilter.preset == preset
                            }
                            SoftFilterChip(
                                label = preset.label,
                                selected = selected,
                                testTag = "duration_preset_${preset.name.lowercase()}",
                                onClick = {
                                    customValidationError = null
                                    when (preset) {
                                        DurationPreset.ALL -> onDurationFilterChange(
                                            DurationFilter(enabled = false, preset = DurationPreset.ALL)
                                        )
                                        DurationPreset.UNDER_ONE_MIN -> onDurationFilterChange(
                                            DurationFilter(enabled = true, preset = preset, minSeconds = 0, maxSeconds = 60)
                                        )
                                        DurationPreset.ONE_TO_THREE_MIN -> onDurationFilterChange(
                                            DurationFilter(enabled = true, preset = preset, minSeconds = 60, maxSeconds = 180)
                                        )
                                        DurationPreset.OVER_THREE_MIN -> onDurationFilterChange(
                                            DurationFilter(enabled = true, preset = preset, minSeconds = 180, maxSeconds = null)
                                        )
                                        DurationPreset.CUSTOM -> onDurationFilterChange(
                                            settings.durationFilter.copy(
                                                enabled = true,
                                                preset = DurationPreset.CUSTOM,
                                                minSeconds = initialMin,
                                                maxSeconds = initialMax
                                            )
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (settings.durationFilter.preset == DurationPreset.CUSTOM && settings.durationFilter.enabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Rentang Durasi Custom (Menit & Detik)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = minMinText,
                                onValueChange = { minMinText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Min Mnt") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_min_minutes")
                            )
                            OutlinedTextField(
                                value = minSecText,
                                onValueChange = { minSecText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Min Dtk") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_min_seconds")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = maxMinText,
                                onValueChange = { maxMinText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Maks Mnt") },
                                placeholder = { Text("∞") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_max_minutes")
                            )
                            OutlinedTextField(
                                value = maxSecText,
                                onValueChange = { maxSecText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Maks Dtk") },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_max_seconds")
                            )
                        }
                        customValidationError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = {
                                val minTotal = (minMinText.toIntOrNull() ?: 0) * 60 +
                                    (minSecText.toIntOrNull() ?: 0).coerceIn(0, 59)
                                val hasMax = maxMinText.isNotBlank() || maxSecText.isNotBlank()
                                val maxTotal = if (hasMax) {
                                    (maxMinText.toIntOrNull() ?: 0) * 60 +
                                        (maxSecText.toIntOrNull() ?: 0).coerceIn(0, 59)
                                } else null

                                if (maxTotal != null && maxTotal <= minTotal) {
                                    customValidationError = "Batas maksimum harus lebih besar dari batas minimum."
                                } else {
                                    customValidationError = null
                                    onDurationFilterChange(
                                        DurationFilter(
                                            enabled = true,
                                            preset = DurationPreset.CUSTOM,
                                            minSeconds = minTotal,
                                            maxSeconds = maxTotal
                                        )
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("apply_custom_duration_button")
                        ) {
                            Text("Terapkan Filter Custom")
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Aktif: ${settings.durationFilter.summaryLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Section: Pemutaran & Urutan
                SettingsCard(title = "Pemutaran & Urutan") {
                    SettingsSwitchRow(
                        title = "Auto-Scroll ke Video Berikutnya",
                        subtitle = "Otomatis bergeser saat video selesai (ketika ulangi nonaktif)",
                        checked = settings.autoScroll,
                        testTag = "switch_auto_scroll",
                        onCheckedChange = onAutoScrollChange
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    SettingsSwitchRow(
                        title = "Ulangi Video Otomatis",
                        subtitle = "Looping bawaan saat memutar setiap video",
                        checked = settings.defaultLoop,
                        testTag = "switch_default_loop",
                        onCheckedChange = onDefaultLoopChange
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    SettingsSwitchRow(
                        title = "Mulai dalam Mode Bisu",
                        subtitle = "Matikan suara secara default saat membuka feed",
                        checked = settings.defaultMuted,
                        testTag = "switch_default_muted",
                        onCheckedChange = onDefaultMutedChange
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    SettingsSwitchRow(
                        title = "Layar Tetap Menyala",
                        subtitle = "Cegah layar mati otomatis saat menonton video di Home",
                        checked = settings.keepScreenOn,
                        testTag = "switch_keep_screen_on",
                        onCheckedChange = onKeepScreenOnChange
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "Urutan Video Bawaan",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SortOrder.entries.forEach { order ->
                            SoftFilterChip(
                                label = order.label,
                                selected = settings.sortOrder == order,
                                testTag = "settings_sort_${order.name.lowercase()}",
                                onClick = { onSortOrderChange(order) }
                            )
                        }
                    }
                }

                // Section: Folder & Data Lokal
                SettingsCard(title = "Folder & Data Lokal") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable(onClick = onRequestAllFilesAccess)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("settings_all_files_access_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Hapus Langsung (All Files Access)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (hasAllFilesAccess) {
                                    "Aktif — hapus video langsung tanpa popup sistem"
                                } else {
                                    "Ketuk untuk mengaktifkan hapus video tanpa popup izin"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (hasAllFilesAccess) "Aktif" else "Atur",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "$folderCount folder SAF tambahan terhubung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Segarkan")
                        }
                        Button(
                            onClick = onAddFolderClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Folder")
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showClearConfirm = true }
                            .padding(vertical = 10.dp)
                            .testTag("clear_interactions_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bersihkan Daftar Suka & Favorit",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "File video asli di perangkat tetap aman",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Section: Pembaruan Aplikasi (GitHub Releases)
                SettingsCard(title = "Pembaruan Aplikasi") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Versi terpasang: v$currentVersionName",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Terhubung ke GitHub Azariastore/MDReel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onCheckUpdateClick,
                        enabled = !isCheckingUpdate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_update_button")
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memeriksa...")
                        } else {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cek Pembaruan")
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Bersihkan Riwayat Lokal?") },
            text = { Text("Semua tanda suka dan favorit akan direset. File video di penyimpanan Anda tidak akan dihapus.") },
            confirmButton = {
                Button(onClick = {
                    showClearConfirm = false
                    onClearInteractions()
                }) {
                    Text("Bersihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun ThemeOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

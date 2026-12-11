package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.local.AppSettingsEntity
import com.example.data.local.ThemeModes
import com.example.data.repository.CloudBackupRecord
import com.example.security.BiometricAuthHelper
import com.example.security.GoogleAuthHelper
import com.example.ui.CloudBackupListState
import com.example.ui.VezoraUiState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.VezoraCard
import com.example.ui.strings.AppStrings
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LavenderPrimaryBg
import com.example.ui.theme.LavenderRoseGold
import com.example.ui.theme.LightPrimaryBg
import com.example.ui.theme.LocalVezoraColors
import com.example.ui.theme.NavyPrimaryBg
import com.example.ui.theme.ObsidianGold
import com.example.ui.theme.ObsidianPrimaryBg
import com.example.ui.theme.PinkAccentPrimary
import com.example.ui.theme.PinkPrimaryBg
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import com.google.firebase.auth.FirebaseUser

@Composable
fun MoreHubScreen(
    state: VezoraUiState,
    strings: AppStrings,
    onOpenReports: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    val unlockedCount = state.achievements.count { it.isUnlocked }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Explore VEZORA", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(strings.tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = vezoraColors.goldPrimary, modifier = Modifier.size(32.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.freeEditionBadge,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = vezoraColors.goldPrimary
                        )
                        Text(
                            text = "All tools, OCR scanner, AI analyst, themes & exports unlocked free forever.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            MoreMenuRow(Icons.Default.BarChart, strings.reportsAnalytics, "Charts, date ranges, CSV & PDF reports", onOpenReports, "more_reports_item")
        }
        item {
            MoreMenuRow(Icons.Default.CalendarMonth, strings.financialCalendar, "Daily spending, bills, renewals & due dates", onOpenCalendar, "more_calendar_item")
        }
        item {
            MoreMenuRow(Icons.Default.DocumentScanner, strings.scanReceipt, "Free CameraX & Photo Picker OCR", onOpenScanner, "more_scanner_item")
        }
        item {
            MoreMenuRow(Icons.Default.AutoAwesome, strings.aiAssistant, "Offline analysis & optional Gemini Cloud AI", onOpenAiAssistant, "more_ai_item")
        }
        item {
            MoreMenuRow(Icons.Default.EmojiEvents, strings.achievements, "$unlockedCount / ${state.achievements.size} milestones unlocked", onOpenAchievements, "more_achievements_item")
        }
        item {
            MoreMenuRow(Icons.Default.Settings, strings.settings, "PIN, Biometrics, Language, Themes & Backups", onOpenSettings, "more_settings_item")
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val vezoraColors = LocalVezoraColors.current
    VezoraCard(modifier = Modifier.fillMaxWidth().testTag(testTag), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = vezoraColors.goldPrimary, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(
    state: VezoraUiState,
    onBack: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Achievements", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.achievements, key = { it.id }) { badge ->
                val ratio = (badge.currentProgress.toFloat() / badge.targetProgress.coerceAtLeast(1)).coerceIn(0f, 1f)
                VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = badge.isUnlocked) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = if (badge.isUnlocked) vezoraColors.goldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(badge.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(badge.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (badge.isUnlocked) "UNLOCKED" else "${badge.currentProgress}/${badge.targetProgress}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (badge.isUnlocked) vezoraColors.income else vezoraColors.goldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (badge.isUnlocked) vezoraColors.income else vezoraColors.goldPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: VezoraUiState,
    cloudUser: FirebaseUser?,
    cloudBackupsState: CloudBackupListState,
    onUpdateProfile: (String, String, Long) -> Unit,
    onSetTheme: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetPin: (String?) -> Unit,
    onUpdateSettings: ((AppSettingsEntity) -> AppSettingsEntity) -> Unit,
    onLockNow: () -> Unit,
    onExportEncryptedBackup: (Uri, String) -> Unit,
    onExportPlainJson: (Uri) -> Unit,
    onImportBackup: (Uri, String?) -> Unit,
    onUploadCloudBackup: (String) -> Unit,
    onRestoreCloudBackup: (CloudBackupRecord, String) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onResetAllData: () -> Unit,
    onPostStatus: (String) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vezoraColors = LocalVezoraColors.current
    val biometricAvailable = remember { BiometricAuthHelper.isBiometricAvailable(context) }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showBackupPassphraseDialog by remember { mutableStateOf<String?>(null) } // "LOCAL_ENC", "CLOUD_UP", "IMPORT", "CLOUD_RESTORE"
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCloudRestore by remember { mutableStateOf<CloudBackupRecord?>(null) }
    var pendingEncPassphrase by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onPostStatus(if (granted) "Notifications enabled." else "Notification permission denied.")
    }

    val encBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && pendingEncPassphrase.isNotBlank()) {
            onExportEncryptedBackup(uri, pendingEncPassphrase)
            pendingEncPassphrase = ""
        }
    }

    val plainBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportPlainJson(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            showBackupPassphraseDialog = "IMPORT"
        }
    }

    if (showProfileDialog) {
        ProfileEditorDialog(
            name = state.userProfile.name,
            email = state.userProfile.email,
            targetCentavos = state.userProfile.monthlyIncomeTargetCentavos,
            onDismiss = { showProfileDialog = false },
            onSave = { n, e, t -> onUpdateProfile(n, e, t); showProfileDialog = false }
        )
    }

    if (showPinDialog) {
        PinSetupDialog(
            hasExistingPin = state.settings.pinHash != null,
            onDismiss = { showPinDialog = false },
            onSetPin = { pin -> onSetPin(pin); showPinDialog = false }
        )
    }

    showBackupPassphraseDialog?.let { mode ->
        PassphraseDialog(
            title = when (mode) {
                "LOCAL_ENC" -> "Encrypt Local Backup"
                "CLOUD_UP" -> "Encrypt & Sync to Cloud"
                "CLOUD_RESTORE" -> "Decrypt Cloud Backup"
                else -> "Restore Backup (Passphrase if Encrypted)"
            },
            allowEmpty = mode == "IMPORT",
            onDismiss = { showBackupPassphraseDialog = null; pendingRestoreUri = null; pendingCloudRestore = null },
            onConfirm = { pass ->
                showBackupPassphraseDialog = null
                when (mode) {
                    "LOCAL_ENC" -> {
                        pendingEncPassphrase = pass
                        encBackupLauncher.launch("vezora_backup_${DateUtils.formatDayKey(System.currentTimeMillis())}.vezora")
                    }
                    "CLOUD_UP" -> onUploadCloudBackup(pass)
                    "IMPORT" -> pendingRestoreUri?.let { onImportBackup(it, pass.ifBlank { null }) }
                    "CLOUD_RESTORE" -> pendingCloudRestore?.let { onRestoreCloudBackup(it, pass) }
                }
                pendingRestoreUri = null
                pendingCloudRestore = null
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All VEZORA Data?", fontWeight = FontWeight.Bold) },
            text = { Text("This deletes all local transactions, budgets, wallets, goals, debts, bills, and resets default categories. Export a backup first if needed.") },
            confirmButton = {
                Button(
                    onClick = { onResetAllData(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = vezoraColors.expense)
                ) { Text("Reset Everything") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.userProfile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Currency: ₱ Philippine Peso (${state.userProfile.currencyCode})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { showProfileDialog = true }) { Text("Edit", maxLines = 1, softWrap = false) }
                    }
                }
            }

            // Theme & Language
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Appearance & Language", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    val themeOptions = remember {
                        listOf(
                            ThemeChipOption(ThemeModes.DARK_NAVY, "Dark Navy", NavyPrimaryBg, GoldPrimary, "theme_chip_dark_navy"),
                            ThemeChipOption(ThemeModes.LIGHT, "Light", LightPrimaryBg, Color(0xFFB58C35), "theme_chip_light"),
                            ThemeChipOption(ThemeModes.ROYAL_OBSIDIAN, "Obsidian", ObsidianPrimaryBg, ObsidianGold, "theme_chip_royal_obsidian"),
                            ThemeChipOption(ThemeModes.PINK_BLOSSOM, "Pink Blossom", PinkPrimaryBg, PinkAccentPrimary, "theme_chip_pink_blossom"),
                            ThemeChipOption(ThemeModes.VELVET_LAVENDER, "Velvet Lavender", LavenderPrimaryBg, LavenderRoseGold, "theme_chip_velvet_lavender")
                        )
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().testTag("theme_selector_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(themeOptions, key = { it.mode }) { option ->
                            val isSelected = state.settings.themeMode == option.mode
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSetTheme(option.mode) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(option.testTag),
                                leadingIcon = {
                                    ThemeSwatchDot(
                                        backgroundColor = option.bgColor,
                                        accentColor = option.accentColor,
                                        borderColor = if (isSelected) vezoraColors.goldPrimary else MaterialTheme.colorScheme.outline
                                    )
                                },
                                label = {
                                    Text(
                                        text = option.label,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = vezoraColors.goldPrimary.copy(alpha = 0.16f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                    selectedBorderColor = vezoraColors.goldPrimary,
                                    selectedBorderWidth = 1.5.dp
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = state.settings.language == "en", onClick = { onSetLanguage("en") }, label = { Text("English") })
                        FilterChip(selected = state.settings.language == "fil", onClick = { onSetLanguage("fil") }, label = { Text("Filipino") })
                    }
                }
            }

            // Security (PIN + Biometrics)
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Security & App Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(if (state.settings.pinHash != null) "Change / Remove PIN" else "Set PIN Lock")
                        }
                        if (state.settings.pinHash != null) {
                            FilledTonalButton(onClick = onLockNow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Lock Now") }
                        }
                    }
                    if (biometricAvailable && state.settings.pinHash != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Biometric Fingerprint Unlock")
                            Switch(
                                checked = state.settings.biometricEnabled,
                                onCheckedChange = { enabled -> onUpdateSettings { it.copy(biometricEnabled = enabled) } }
                            )
                        }
                    }
                    if (state.settings.pinHash != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Immediate", 60 to "1 min", 300 to "5 min").forEach { (sec, label) ->
                                FilterChip(
                                    selected = state.settings.autoLockSeconds == sec,
                                    onClick = { onUpdateSettings { it.copy(autoLockSeconds = sec) } },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // Notifications
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifications & Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            TextButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Enable Permission", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    SettingToggleRow("Budget 50% / 80% / 100% Warnings", state.settings.budgetWarningEnabled) { v ->
                        onUpdateSettings { it.copy(budgetWarningEnabled = v) }
                    }
                    SettingToggleRow("Bill & Subscription Reminders", state.settings.billReminderEnabled) { v ->
                        onUpdateSettings { it.copy(billReminderEnabled = v, subscriptionReminderEnabled = v) }
                    }
                    SettingToggleRow("Daily Expense Log Reminder", state.settings.dailyReminderEnabled) { v ->
                        onUpdateSettings { it.copy(dailyReminderEnabled = v) }
                    }
                }
            }

            // Local Backup & Restore
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Local Encrypted Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    GoldPrimaryButton(
                        text = "Export Encrypted Backup (.vezora)",
                        modifier = Modifier.fillMaxWidth().testTag("export_encrypted_backup_button"),
                        onClick = { showBackupPassphraseDialog = "LOCAL_ENC" }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { plainBackupLauncher.launch("vezora_data_${DateUtils.formatDayKey(System.currentTimeMillis())}.json") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Plain JSON") }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Restore File") }
                    }
                }
            }

            // Optional Cloud Backup & Sync (Free Google Sign-In)
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
                    Text("Cloud Backup & Sync (Optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    if (cloudUser == null) {
                        Text("Optionally sign in with Google to store AES-256-GCM encrypted backups in Firestore. Local encrypted backups always work offline.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        GoldPrimaryButton(
                            text = "Sign in with Google",
                            modifier = Modifier.fillMaxWidth().testTag("cloud_google_signin_button"),
                            onClick = {
                                GoogleAuthHelper.signInWithGoogle(
                                    context = context,
                                    scope = scope,
                                    onSuccess = { onPostStatus("Signed in for Cloud Backup.") },
                                    onError = { msg -> onPostStatus(msg) },
                                    onCancelled = { onPostStatus("Google Sign-In cancelled.") }
                                )
                            }
                        )
                    } else {
                        Text("Signed in: ${cloudUser.email ?: cloudUser.displayName ?: cloudUser.uid}", color = vezoraColors.income)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GoldPrimaryButton(
                                text = "Upload Cloud Backup",
                                modifier = Modifier.weight(1f),
                                onClick = { showBackupPassphraseDialog = "CLOUD_UP" }
                            )
                            OutlinedButton(
                                onClick = { GoogleAuthHelper.signOut(context, scope) { onPostStatus("Signed out.") } },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Sign Out") }
                        }
                        Spacer(Modifier.height(8.dp))
                        when (cloudBackupsState) {
                            is CloudBackupListState.Success -> {
                                cloudBackupsState.records.take(3).forEach { rec ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${rec.recordCount} records (${rec.deviceLabel})", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                DateUtils.formatDateTime(rec.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = {
                                            pendingCloudRestore = rec
                                            showBackupPassphraseDialog = "CLOUD_RESTORE"
                                        }) { Text("Restore") }
                                        IconButton(onClick = { onDeleteCloudBackup(rec.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete cloud backup")
                                        }
                                    }
                                }
                            }
                            is CloudBackupListState.Error -> Text(cloudBackupsState.message, color = vezoraColors.expense)
                            else -> Unit
                        }
                    }
                }
            }

            // Reset & Info
            item {
                VezoraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Data & About VEZORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenPrivacyPolicy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Privacy Policy & Free Access Notice")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Reset All Local Data", color = vezoraColors.expense)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "VEZORA v${BuildConfig.VERSION_NAME} • Ultimate Free Edition (Offline-First)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProfileEditorDialog(
    name: String,
    email: String,
    targetCentavos: Long,
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit
) {
    var nameInput by remember { mutableStateOf(name) }
    var emailInput by remember { mutableStateOf(email) }
    var targetInput by remember { mutableStateOf(if (targetCentavos > 0L) MoneyUtils.formatEditableAmount(targetCentavos) else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Display Name") }, singleLine = true)
                OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Email (optional)") }, singleLine = true)
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = { Text("Monthly Income Target (₱)") },
                    prefix = { Text("₱ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save",
                onClick = {
                    val target = MoneyUtils.parseToCentavos(targetInput) ?: 0L
                    onSave(nameInput.trim().ifEmpty { "VEZORA Member" }, emailInput.trim(), target)
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PinSetupDialog(
    hasExistingPin: Boolean,
    onDismiss: () -> Unit,
    onSetPin: (String?) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN Lock Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it; error = null },
                    label = { Text("4-6 Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Save PIN",
                onClick = {
                    if (pin.length < 4) {
                        error = "Enter at least 4 digits."
                    } else {
                        onSetPin(pin)
                    }
                }
            )
        },
        dismissButton = {
            Row {
                if (hasExistingPin) {
                    TextButton(onClick = { onSetPin(null) }) { Text("Remove PIN") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun PassphraseDialog(
    title: String,
    allowEmpty: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it; error = null },
                    label = { Text(if (allowEmpty) "Passphrase (blank for plain JSON)" else "Encryption Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                error?.let { Text(it, color = LocalVezoraColors.current.expense) }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = "Continue",
                onClick = {
                    if (!allowEmpty && pass.length < 4) {
                        error = "Passphrase must be at least 4 characters."
                    } else {
                        onConfirm(pass)
                    }
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private data class ThemeChipOption(
    val mode: String,
    val label: String,
    val bgColor: Color,
    val accentColor: Color,
    val testTag: String
)

@Composable
private fun ThemeSwatchDot(
    backgroundColor: Color,
    accentColor: Color,
    borderColor: Color
) {
    Box(
        modifier = Modifier.width(20.dp).height(14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(backgroundColor)
                .border(1.dp, borderColor.copy(alpha = 0.7f), CircleShape)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(12.dp)
                .clip(CircleShape)
                .background(accentColor)
                .border(1.dp, borderColor.copy(alpha = 0.85f), CircleShape)
        )
    }
}


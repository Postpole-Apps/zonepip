package com.postpole.zonepip.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.BuildConfig
import com.postpole.zonepip.R
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.data.ThemeMode
import com.postpole.zonepip.ui.pro.ProAccess
import com.postpole.zonepip.util.configValueOrNull
import com.postpole.zonepip.util.launchSafelyOrToast
import com.postpole.zonepip.util.startExternalActivity
import java.util.Currency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPro: () -> Unit,
    onOpenHowToPlay: () -> Unit = {},
    onReplayTutorial: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
    support: SupportViewModel = hiltViewModel(),
) {
    val scope = rememberCoroutineScope()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val autoCross by viewModel.autoCross.collectAsStateWithLifecycle()
    val highlightMistakes by viewModel.highlightMistakes.collectAsStateWithLifecycle()
    val showTimer by viewModel.showTimer.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle()
    val currency by viewModel.defaultCurrency.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resolver = context.contentResolver
    val snackbarHostState = remember { SnackbarHostState() }

    val regionStyle by viewModel.regionStyle.collectAsStateWithLifecycle()
    val boardTheme by viewModel.boardTheme.collectAsStateWithLifecycle()
    var showBoardTheme by rememberSaveable { mutableStateOf(false) }
    var showRegionStyle by rememberSaveable { mutableStateOf(false) }
    var showTheme by rememberSaveable { mutableStateOf(false) }
    var showCurrency by rememberSaveable { mutableStateOf(false) }
    var pendingImport by rememberSaveable { mutableStateOf<String?>(null) }

    // Storage Access Framework: the system picker grants access to the one chosen file, so no
    // storage permission is needed.
    val exportJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { viewModel.exportJson(resolver, it) } }
    val exportCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> uri?.let { viewModel.exportCsv(resolver, it) } }
    val pickImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> pendingImport = uri?.toString() }

    val messages = rememberEventMessages()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { snackbarHostState.showSnackbar(messages(it)) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            SectionHeader(R.string.settings_section_gameplay)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_sound)) },
                trailingContent = { Switch(checked = soundEnabled, onCheckedChange = viewModel::setSoundEnabled) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_haptics)) },
                trailingContent = { Switch(checked = hapticsEnabled, onCheckedChange = viewModel::setHapticsEnabled) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_auto_cross)) },
                trailingContent = { Switch(checked = autoCross, onCheckedChange = viewModel::setAutoCross) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_highlight_mistakes)) },
                trailingContent = { Switch(checked = highlightMistakes, onCheckedChange = viewModel::setHighlightMistakes) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_show_timer)) },
                trailingContent = { Switch(checked = showTimer, onCheckedChange = viewModel::setShowTimer) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.how_to_play_title)) },
                modifier = Modifier.clickable(onClick = onOpenHowToPlay),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_replay_tutorial)) },
                modifier = Modifier.clickable(onClick = onReplayTutorial),
            )
            HorizontalDivider()

            SectionHeader(R.string.settings_section_board)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_region_style)) },
                supportingContent = { Text(stringResource(regionStyle.label())) },
                modifier = Modifier.clickable { showRegionStyle = true },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_board_theme)) },
                supportingContent = { Text(stringResource(ProAccess.effectiveTheme(boardTheme, isPro).label())) },
                modifier = Modifier.clickable { showBoardTheme = true },
            )
            HorizontalDivider()

            SectionHeader(R.string.settings_section_appearance)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_theme)) },
                supportingContent = { Text(stringResource(themeMode.label())) },
                modifier = Modifier.clickable { showTheme = true },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                supportingContent = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        Text(stringResource(R.string.settings_dynamic_color_unsupported))
                    }
                },
                trailingContent = {
                    Switch(
                        checked = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        onCheckedChange = viewModel::setDynamicColor,
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    )
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_currency)) },
                supportingContent = { Text(currency?.let(::currencyLabel) ?: "") },
                modifier = Modifier.clickable { showCurrency = true },
            )
            HorizontalDivider()

            SectionHeader(R.string.settings_section_data)
            ListItem(
                headlineContent = { Text(stringResource(R.string.backup_export_json)) },
                supportingContent = { Text(stringResource(R.string.backup_export_json_hint)) },
                modifier = Modifier.clickable { context.launchSafelyOrToast { exportJson.launch(backupFileName("json")) } },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.backup_import_json)) },
                supportingContent = { Text(stringResource(R.string.backup_import_json_hint)) },
                modifier = Modifier.clickable { context.launchSafelyOrToast { pickImport.launch(arrayOf("application/json", "text/plain", "*/*")) } },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.backup_export_csv)) },
                modifier = Modifier.clickable { context.launchSafelyOrToast { exportCsv.launch(backupFileName("csv")) } },
            )
            HorizontalDivider()

            SectionHeader(R.string.settings_section_pro)
            if (isPro) {
                ListItem(headlineContent = { Text(stringResource(R.string.pro_active)) })
            } else {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.upgrade_to_pro)) },
                    modifier = Modifier.clickable(onClick = onOpenPro),
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.pro_restore)) },
                modifier = Modifier.clickable(onClick = viewModel::restore),
            )
            HorizontalDivider()

            SectionHeader(R.string.settings_section_about)
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_version)) },
                supportingContent = { Text(BuildConfig.VERSION_NAME) },
            )
            ListItem(headlineContent = { Text(stringResource(R.string.privacy_data_line)) })
            val privacyUrl = configValueOrNull(stringResource(R.string.privacy_policy_url))
            if (privacyUrl != null) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_privacy_policy)) },
                    modifier = Modifier.clickable {
                        context.launchSafelyOrToast {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }
            val supportEmail = stringResource(R.string.support_email)
            if (supportEmail.isNotBlank()) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_feedback)) },
                    supportingContent = { Text(supportEmail) },
                    modifier = Modifier.clickable {
                        scope.launch {
                            val intent = buildFeedbackIntent(
                                supportEmail = supportEmail,
                                subject = context.getString(R.string.settings_feedback_subject, context.getString(R.string.app_name)),
                                versionName = BuildConfig.VERSION_NAME,
                                levelId = support.currentLevelId(),
                            )
                            intent?.let(context::openLink)
                        }
                    },
                )
            }
        }
    }

    if (showRegionStyle) {
        ChoiceDialog(
            title = R.string.settings_region_style,
            onDismiss = { showRegionStyle = false },
        ) {
            RegionStyleMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidthClickable {
                        viewModel.setRegionStyle(mode)
                        showRegionStyle = false
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == regionStyle, onClick = null)
                    Text(stringResource(mode.label()), Modifier.padding(start = 12.dp))
                }
            }
        }
    }

    if (showBoardTheme) {
        ChoiceDialog(
            title = R.string.settings_board_theme,
            onDismiss = { showBoardTheme = false },
        ) {
            BoardThemeChoices(
                selected = ProAccess.effectiveTheme(boardTheme, isPro),
                isPro = isPro,
                onSelect = {
                    viewModel.selectBoardTheme(it)
                    showBoardTheme = false
                },
                onLocked = {
                    showBoardTheme = false
                    viewModel.selectBoardTheme(it, onLocked = onOpenPro)
                },
            )
        }
    }

    if (showTheme) {
        ChoiceDialog(
            title = R.string.settings_theme,
            onDismiss = { showTheme = false },
        ) {
            ThemeMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidthClickable {
                        viewModel.setThemeMode(mode)
                        showTheme = false
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == themeMode, onClick = null)
                    Text(stringResource(mode.label()), Modifier.padding(start = 12.dp))
                }
            }
        }
    }

    if (showCurrency) {
        val codes = remember { Currency.getAvailableCurrencies().map { it.currencyCode }.sorted() }
        AlertDialog(
            onDismissRequest = { showCurrency = false },
            title = { Text(stringResource(R.string.settings_currency)) },
            text = {
                LazyColumn {
                    items(codes, key = { it }) { code ->
                        Row(
                            Modifier.fillMaxWidthClickable {
                                viewModel.setDefaultCurrency(code)
                                showCurrency = false
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = code == currency, onClick = null)
                            Text(currencyLabel(code), Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrency = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    pendingImport?.let { uriString ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.backup_import_confirm_title)) },
            text = { Text(stringResource(R.string.backup_import_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importJson(resolver, Uri.parse(uriString))
                        pendingImport = null
                    },
                ) { Text(stringResource(R.string.backup_import_confirm_action)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SectionHeader(titleRes: Int) {
    Text(
        stringResource(titleRes),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ChoiceDialog(title: Int, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Column { content() } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Modifier.fillMaxWidthClickable(onClick: () -> Unit): Modifier =
    fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 12.dp)

private fun RegionStyleMode.label(): Int = when (this) {
    RegionStyleMode.COLOURS -> R.string.region_style_colours
    RegionStyleMode.COLOURS_PATTERNS -> R.string.region_style_colours_patterns
    RegionStyleMode.PATTERNS_ONLY -> R.string.region_style_patterns_only
}

private fun ThemeMode.label(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun currencyLabel(code: String): String =
    runCatching { "$code — ${Currency.getInstance(code).displayName}" }.getOrDefault(code)

private fun backupFileName(extension: String): String {
    val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    return "backup-$date.$extension"
}

private fun Context.openLink(intent: Intent) {
    startExternalActivity(intent)
}

/** Resolves [SettingsEvent]s to localized text. */
@Composable
private fun rememberEventMessages(): (SettingsEvent) -> String {
    val exported = stringResource(R.string.backup_exported_generic)
    val exportFailed = stringResource(R.string.backup_export_failed)
    val imported = stringResource(R.string.backup_imported_generic)
    val importInvalid = stringResource(R.string.backup_import_invalid)
    val importFailed = stringResource(R.string.backup_import_failed)
    val restoreChecked = stringResource(R.string.restore_checked)
    val restoreFailed = stringResource(R.string.restore_failed)
    return { event ->
        when (event) {
            is SettingsEvent.Exported -> exported
            SettingsEvent.ExportFailed -> exportFailed
            is SettingsEvent.Imported -> imported
            SettingsEvent.ImportInvalid -> importInvalid
            SettingsEvent.ImportFailed -> importFailed
            SettingsEvent.RestoreChecked -> restoreChecked
            SettingsEvent.RestoreFailed -> restoreFailed
        }
    }
}

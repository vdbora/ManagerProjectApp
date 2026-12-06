package com.example.managerproject.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.managerproject.data.preferences.ThemeMode
import com.example.managerproject.data.preferences.UserPreferences
import com.example.managerproject.sensors.LightThemeDecider
import com.example.managerproject.sensors.hasAccelerometer
import com.example.managerproject.sensors.hasLightSensor
import com.example.managerproject.sensors.rememberAmbientLux
import com.example.managerproject.ui.AppViewModelProvider
import com.example.managerproject.work.ReminderNotifications
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onShowOnboarding: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Android 13+: notifications need the POST_NOTIFICATIONS runtime permission
    var notificationsAllowed by remember { mutableStateOf(ReminderNotifications.canNotify(context)) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { notificationsAllowed = ReminderNotifications.canNotify(context) }
    // Check again when coming back from the system settings
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = ReminderNotifications.canNotify(context)
        onPauseOrDispose { }
    }
    val askForNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderNotifications.hasPermission(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Permission granted but notifications switched off for the app: open its notification settings
            context.openNotificationSettings()
        }
    }

    SettingsContent(
        preferences = uiState.preferences,
        checkStatus = uiState.checkStatus,
        cleanupStatus = uiState.cleanupStatus,
        notificationsAllowed = notificationsAllowed,
        onBack = onBack,
        onThemeModeChange = viewModel::setThemeMode,
        onShakeToUndoChange = viewModel::setShakeToUndo,
        onShakeSensitivityChange = viewModel::setShakeSensitivity,
        onRemindersChange = { enabled ->
            viewModel.setRemindersEnabled(enabled)
            // Ask for the permission at the moment the user switches reminders on
            if (enabled && !notificationsAllowed) askForNotifications()
        },
        onAllowNotifications = askForNotifications,
        onCheckNow = viewModel::checkRemindersNow,
        onCleanupNow = viewModel::cleanupNow,
        onShowOnboarding = onShowOnboarding,
    )
}

/** Stateless UI: everything comes in as parameters (easy to preview and test). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onShakeToUndoChange: (Boolean) -> Unit,
    onShakeSensitivityChange: (Float) -> Unit,
    onRemindersChange: (Boolean) -> Unit,
    onShowOnboarding: () -> Unit,
    checkStatus: String? = null,
    cleanupStatus: String? = null,
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
    onCheckNow: () -> Unit = {},
    onCleanupNow: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        // Centred and limited to 640dp, so the rows are not stretched in landscape / on tablets
        Box(
            Modifier.padding(innerPadding).fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Sensors can be missing (e.g. some tablets): then the shake option is disabled
            val context = LocalContext.current
            val hasAccelerometer = remember { context.hasAccelerometer() }
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp),
            ) {
                SectionTitle("Appearance")
                ThemeSection(preferences.themeMode, onThemeModeChange)

                SectionTitle("Gestures")
                SettingsCard {
                    SwitchRow(
                        icon = Icons.Filled.Vibration,
                        title = "Shake to undo",
                        subtitle = if (hasAccelerometer) "Shake the phone to restore the last deleted card" else "No accelerometer on this device",
                        checked = preferences.shakeToUndo && hasAccelerometer,
                        onCheckedChange = onShakeToUndoChange,
                        enabled = hasAccelerometer,
                        tag = "shake_switch",
                    )
                    SensitivitySlider(
                        value = preferences.shakeSensitivity,
                        enabled = preferences.shakeToUndo && hasAccelerometer,
                        onValueChange = onShakeSensitivityChange,
                    )
                }

                SectionTitle("Reminders")
                SettingsCard {
                    SwitchRow(
                        icon = Icons.Filled.Notifications,
                        title = "Due date reminders",
                        subtitle = "Daily check at 9:00 for cards due today or tomorrow",
                        checked = preferences.remindersEnabled,
                        onCheckedChange = onRemindersChange,
                        tag = "reminders_switch",
                    )
                    if (preferences.remindersEnabled && !notificationsAllowed) {
                        ListItem(
                            headlineContent = { Text("Notifications are blocked") },
                            supportingContent = { Text("Allow notifications to receive reminders") },
                            leadingContent = {
                                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            trailingContent = { TextButton(onClick = onAllowNotifications) { Text("Allow") } },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        )
                    }
                    ActionRow(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Check now",
                        subtitle = checkStatus ?: "Run the reminder check once, right away",
                        buttonLabel = "Check",
                        enabled = preferences.remindersEnabled,
                        onClick = onCheckNow,
                        tag = "check_now",
                    )
                }

                SectionTitle("Storage")
                SettingsCard {
                    ActionRow(
                        icon = Icons.Filled.CleaningServices,
                        title = "Clean up",
                        subtitle = cleanupStatus ?: "Delete archived cards older than 30 days and unused photos (runs weekly)",
                        buttonLabel = "Clean",
                        enabled = true,
                        onClick = onCleanupNow,
                        tag = "cleanup_now",
                    )
                }

                SectionTitle("About")
                SettingsCard {
                    ListItem(
                        headlineContent = { Text("Show onboarding again") },
                        supportingContent = { Text("The welcome pages from the first launch") },
                        leadingContent = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.selectable(selected = false, onClick = onShowOnboarding, role = Role.Button),
                    )
                    ListItem(
                        headlineContent = { Text("Version") },
                        supportingContent = { Text(appVersion()) },
                        leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    )
                }
            }
        }
    }
}

// ---------- Theme ----------

private data class ThemeOption(val mode: ThemeMode, val title: String, val subtitle: String, val icon: ImageVector)

private val themeOptions = listOf(
    ThemeOption(ThemeMode.SYSTEM, "System default", "Follow the phone setting", Icons.Filled.SettingsBrightness),
    ThemeOption(ThemeMode.LIGHT, "Light", "Always light", Icons.Filled.LightMode),
    ThemeOption(ThemeMode.DARK, "Dark", "Always dark", Icons.Filled.DarkMode),
    ThemeOption(ThemeMode.AUTO, "Auto (light sensor)", "Dark in a dark room, light in daylight", Icons.Filled.BrightnessAuto),
)

/** Radio-button list. selectableGroup() lets TalkBack announce it as one group of choices. */
@Composable
private fun ThemeSection(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val context = LocalContext.current
    val hasLightSensor = remember { context.hasLightSensor() }
    // Live reading while Auto is selected, so the user sees what the sensor measures
    val lux = rememberAmbientLux(enabled = selected == ThemeMode.AUTO && hasLightSensor)

    SettingsCard(Modifier.selectableGroup()) {
        themeOptions.forEach { option ->
            val isAuto = option.mode == ThemeMode.AUTO
            val enabled = !isAuto || hasLightSensor
            val subtitle = when {
                !isAuto -> option.subtitle
                !hasLightSensor -> "No light sensor on this device"
                lux != null -> "Now ${lux.roundToInt()} lx · dark below ${LightThemeDecider.DARK_BELOW_LUX.roundToInt()} lx, " +
                    "light above ${LightThemeDecider.LIGHT_ABOVE_LUX.roundToInt()} lx"
                else -> option.subtitle
            }
            ListItem(
                headlineContent = { Text(option.title) },
                supportingContent = { Text(subtitle) },
                leadingContent = { Icon(option.icon, contentDescription = null) },
                // onClick = null: the whole row handles the click, not only the small radio button
                trailingContent = { RadioButton(selected = option.mode == selected, onClick = null, enabled = enabled) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .selectable(
                        selected = option.mode == selected,
                        onClick = { onSelect(option.mode) },
                        enabled = enabled,
                        role = Role.RadioButton,
                    )
                    .testTag("theme_${option.mode.name.lowercase()}"),
            )
        }
    }
}

// ---------- Building blocks ----------

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column { content() }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        // The whole row toggles the switch (bigger touch target)
        modifier = Modifier
            .toggleable(value = checked, onValueChange = onCheckedChange, enabled = enabled, role = Role.Switch)
            .testTag(tag),
    )
}

/**
 * The slider keeps its own value while it is dragged and saves to DataStore only
 * when the finger is lifted, instead of writing the file on every small move.
 */
@Composable
private fun SensitivitySlider(value: Float, enabled: Boolean, onValueChange: (Float) -> Unit) {
    var current by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(start = 56.dp, end = 16.dp, bottom = 12.dp)) {
        Text(
            "Sensitivity",
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onValueChange(current) },
            enabled = enabled,
            steps = 3, // 5 positions: 0, 0.25, 0.5, 0.75, 1
            modifier = Modifier.testTag("shake_sensitivity"),
        )
        Row(Modifier.fillMaxWidth()) {
            Text("Strong shake", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("Light shake", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "1.0"
    }
}

/** A setting row with a button on the right that starts something (here: a WorkManager job). */
@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
                Text(buttonLabel)
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    )
}

/** Opens this app's notification settings (Android 8+), or the app details page on older versions. */
private fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    }
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

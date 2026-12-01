package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.data.remote.CloudBackupRepository
import com.example.data.remote.authStateFlow
import com.example.monetization.AdMobBannerCard
import com.example.monetization.AdMobConfig
import com.example.notifications.KinoraNotificationHelper
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraStatPill
import androidx.compose.foundation.clickable
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.WarmCoral
import com.example.utils.ContactActionsHelper
import com.example.utils.DateFormatHelper
import com.example.viewmodel.CloudSyncState
import com.example.viewmodel.KinoraDashboardUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    state: KinoraDashboardUiState,
    cloudSyncState: CloudSyncState,
    exportedJson: String?,
    cloudBackupRepository: CloudBackupRepository,
    onBack: () -> Unit = {},
    onUpdateProfile: (name: String, language: String, defaultMinutes: Int, photoUri: String?) -> Unit,
    onUpdateNotifications: (enabled: Boolean, challengeEnabled: Boolean, birthdayAdvanceDays: Int) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateAiPrivacy: (Boolean) -> Unit,
    onExportData: () -> Unit,
    onClearExportedJson: () -> Unit,
    onBackupCloud: () -> Unit,
    onRestoreCloud: () -> Unit,
    onDeleteAllData: (deleteCloudToo: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var nameInput by remember(state.preferences.userName) { mutableStateOf(state.preferences.userName) }
    var languageInput by remember(state.preferences.preferredLanguage) { mutableStateOf(state.preferences.preferredLanguage) }
    var defaultMinutes by remember(state.preferences.defaultReminderTimeMinutes) {
        mutableIntStateOf(state.preferences.defaultReminderTimeMinutes)
    }
    var photoUri by remember(state.preferences.userPhotoUri) { mutableStateOf(state.preferences.userPhotoUri) }

    var hasNotifPerm by remember { mutableStateOf(KinoraNotificationHelper.hasNotificationPermission(context)) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = uri.toString()
            onUpdateProfile(nameInput, languageInput, defaultMinutes, photoUri)
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var alsoDeleteCloudBackup by remember(currentUser) { mutableStateOf(currentUser != null) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf<String?>(null) }

    KinoraAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Profile & Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        KinoraAdaptiveTints.peachContainer(),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KinoraAvatar(
                            name = nameInput.ifBlank { "KINORA" },
                            photoUri = photoUri,
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nameInput.ifBlank { "Your KINORA Space" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Relationship insights, preferences & cloud backup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            state.analytics?.let { a ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = KinoraAdaptiveTints.greenContainer()
                                ) {
                                    Text(
                                        text = "${a.consistencyPercent}% on-schedule consistency",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftGreen,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. Personal Progress & Analytics Card
            state.analytics?.let { analytics ->
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(KinoraAdaptiveTints.greenContainer()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = SoftGreen, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Relationship Analytics", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${analytics.consistencyPercent}% on-schedule consistency",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftGreen
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KinoraStatPill(
                                    label = "People Saved",
                                    value = analytics.totalContacts.toString(),
                                    containerColor = KinoraAdaptiveTints.peachContainer(),
                                    accentColor = WarmCoral,
                                    modifier = Modifier.weight(1f)
                                )
                                KinoraStatPill(
                                    label = "Calls Logged",
                                    value = analytics.totalCallsRecorded.toString(),
                                    containerColor = KinoraAdaptiveTints.greenContainer(),
                                    accentColor = SoftGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                KinoraStatPill(
                                    label = "Msgs Logged",
                                    value = analytics.totalMessagesRecorded.toString(),
                                    containerColor = KinoraAdaptiveTints.lavenderContainer(),
                                    accentColor = SoftLavender,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KinoraStatPill(
                                    label = "This Week",
                                    value = "${analytics.peopleContactedThisWeek}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    accentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                KinoraStatPill(
                                    label = "This Month",
                                    value = "${analytics.peopleContactedThisMonth}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    accentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                KinoraStatPill(
                                    label = "Streak / Birthdays",
                                    value = "${analytics.currentChallengeStreak}d / ${analytics.upcomingBirthdaysCount}",
                                    containerColor = KinoraAdaptiveTints.amberContainer(),
                                    accentColor = SoftAmber,
                                    modifier = Modifier.weight(1.2f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("7-Day Connection Activity", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(8.dp))
                            WeeklyActivityBarChart(bars = analytics.weeklyActivityCounts)
                        }
                    }
                }
            }

            // 2. Optional Cloud Backup & Google Sign-In
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(KinoraAdaptiveTints.peachContainer()),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = WarmCoral, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Optional Cloud Backup", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Account sign-in is optional — your contacts always work locally first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (currentUser == null) {
                            Button(
                                onClick = {
                                    cloudBackupRepository.signInWithGoogle(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = { user ->
                                            onShowMessage("Signed in as ${user.displayName ?: user.email ?: "Google User"}")
                                        },
                                        onAuthError = { err -> onShowMessage(err) },
                                        onAuthCancelled = { onShowMessage("Sign-in cancelled") }
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("google_signin_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign in with Google for Cloud Sync")
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = KinoraAdaptiveTints.greenContainer().copy(alpha = 0.8f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = currentUser?.displayName ?: "Signed in with Google",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = SoftGreen
                                    )
                                    currentUser?.email?.takeIf { it.isNotBlank() }?.let { email ->
                                        Text(email, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (state.preferences.lastCloudBackupAt > 0L) {
                                        Text(
                                            text = "Last backup: ${DateFormatHelper.formatDateTime(state.preferences.lastCloudBackupAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onBackupCloud,
                                    enabled = cloudSyncState !is CloudSyncState.Loading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_backup_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Backup")
                                }
                                OutlinedButton(
                                    onClick = onRestoreCloud,
                                    enabled = cloudSyncState !is CloudSyncState.Loading,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cloud_restore_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore")
                                }
                            }

                            TextButton(
                                onClick = {
                                    cloudBackupRepository.signOut(credentialManager, scope) {
                                        onShowMessage("Signed out of cloud backup")
                                    }
                                }
                            ) {
                                Text("Sign Out")
                            }
                        }

                        when (cloudSyncState) {
                            CloudSyncState.Idle -> Unit
                            CloudSyncState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Syncing with Firestore...", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            is CloudSyncState.Success -> {
                                Text(cloudSyncState.message, style = MaterialTheme.typography.bodySmall, color = SoftGreen)
                            }

                            is CloudSyncState.Error -> {
                                Text(
                                    cloudSyncState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // 3. Profile Preferences
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Your Profile", style = MaterialTheme.typography.titleMedium)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            KinoraAvatar(
                                name = nameInput.ifBlank { "KINORA" },
                                photoUri = photoUri,
                                size = 56.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Change Photo")
                            }
                        }

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { if (it.length <= 80) nameInput = it },
                            label = { Text("Display name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )
                        OutlinedTextField(
                            value = languageInput,
                            onValueChange = { if (it.length <= 40) languageInput = it },
                            label = { Text("Preferred language for AI suggestions") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        )

                        Text(
                            text = "Default reminder time: ${DateFormatHelper.formatTimeOfDay(defaultMinutes)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(9 to 0, 12 to 30, 18 to 0, 19 to 0, 20 to 30).forEach { (h, m) ->
                                val mins = h * 60 + m
                                FilterChip(
                                    selected = defaultMinutes == mins,
                                    onClick = { defaultMinutes = mins },
                                    label = { Text(DateFormatHelper.formatTimeOfDay(mins)) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onUpdateProfile(nameInput, languageInput, defaultMinutes, photoUri)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_profile_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Save Profile Preferences")
                        }
                    }
                }
            }

            // 4. Notification Preferences
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = WarmCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Notifications", style = MaterialTheme.typography.titleMedium)
                        }

                        if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            OutlinedButton(
                                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Allow Notification Permission")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Communication reminders", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = state.preferences.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateNotifications(
                                        enabled,
                                        state.preferences.dailyChallengeNotificationsEnabled,
                                        state.preferences.birthdayAdvanceDays
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Daily Connection Challenge", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = state.preferences.dailyChallengeNotificationsEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateNotifications(
                                        state.preferences.notificationsEnabled,
                                        enabled,
                                        state.preferences.birthdayAdvanceDays
                                    )
                                }
                            )
                        }

                        Text("Birthday advance alert", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Same day", 1 to "1 day before", 3 to "3 days", 7 to "7 days").forEach { (days, lbl) ->
                                FilterChip(
                                    selected = state.preferences.birthdayAdvanceDays == days,
                                    onClick = {
                                        onUpdateNotifications(
                                            state.preferences.notificationsEnabled,
                                            state.preferences.dailyChallengeNotificationsEnabled,
                                            days
                                        )
                                    },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Appearance, Privacy & Export
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = SoftLavender)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Appearance & Privacy", style = MaterialTheme.typography.titleMedium)
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = state.preferences.themeMode == mode,
                                    onClick = { onUpdateTheme(mode) },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KinoraAdaptiveTints.peachContainer(),
                                        selectedLabelColor = WarmCoral
                                    )
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = SoftGreen)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Minimize data sent to Gemini AI", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = "Only sends first name & relationship category unless you type extra notes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.preferences.aiContextMinimized,
                                onCheckedChange = onUpdateAiPrivacy
                            )
                        }

                        OutlinedButton(
                            onClick = onExportData,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("export_json_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export Data as JSON")
                        }
                    }
                }
            }

            // 6. AdMob & Future Premium Provision
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = SoftAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Monetisation & AdMob Status", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = when {
                                AdMobConfig.hasCustomKeysConfigured && com.example.BuildConfig.DEBUG ->
                                    "Google AdMob is integrated with your configured App ID and Ad Unit IDs from Secrets (Banner, Interstitial, and Rewarded). Debug builds route through Google's emulator test-device safe mode."
                                AdMobConfig.hasCustomKeysConfigured ->
                                    "Google AdMob is active with your configured App ID and Ad Unit IDs, helping keep KINORA free. Ad-free Premium subscriptions are planned for a future release."
                                else ->
                                    "Google Mobile Ads SDK is running with Official Google Test IDs. Add ADMOB_APP_ID, ADMOB_BANNER_UNIT_ID, ADMOB_INTERSTITIAL_UNIT_ID, and ADMOB_REWARDED_UNIT_ID in AI Studio Secrets to switch to your own ad units."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 7. About & Data Reset
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = WarmCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("About KINORA", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "KINORA • Stay Close. Never Lose Touch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    infoDialogTitle = "Privacy Policy"
                                    infoDialogBody = "KINORA stores your contacts, reminders, and conversation logs locally on your device. " +
                                        "Optional Cloud Backup uses your Google account in Firebase Firestore under strict per-user access rules. " +
                                        "Phone numbers and private notes are never shared with advertising networks."
                                }
                            ) { Text("Privacy Policy") }
                            TextButton(
                                onClick = {
                                    infoDialogTitle = "Terms of Service"
                                    infoDialogBody = "KINORA assists with reminders and AI-generated conversation drafts. " +
                                        "You always review and confirm messages before sending them via your own Phone, SMS, or WhatsApp apps."
                                }
                            ) { Text("Terms") }
                            TextButton(
                                onClick = {
                                    infoDialogTitle = "Support"
                                    infoDialogBody = "Need help or want to suggest a relationship category? Reach out anytime via support@kinora.app."
                                }
                            ) { Text("Support") }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(4.dp))

                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("delete_all_data_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete All Local Data")
                        }
                    }
                }
            }

            item {
                AdMobBannerCard()
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = onClearExportedJson,
            title = { Text("Exported KINORA Data (JSON)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (exportedJson.length > 2500) {
                        Text(
                            text = "Showing preview (first 2,500 characters). Copy or Share for the complete export.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = exportedJson.take(2500),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ContactActionsHelper.shareMessage(context, exportedJson)
                        onClearExportedJson()
                    }
                ) { Text("Share JSON") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            ContactActionsHelper.copyToClipboard(context, "KINORA Export", exportedJson)
                        }
                    ) { Text("Copy") }
                    TextButton(onClick = onClearExportedJson) { Text("Close") }
                }
            }
        )
    }

    if (infoDialogTitle != null && infoDialogBody != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null; infoDialogBody = null },
            title = { Text(infoDialogTitle!!) },
            text = { Text(infoDialogBody!!) },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null; infoDialogBody = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all KINORA data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This will permanently erase all locally saved contacts, logs, occasions, and preferences from this device."
                    )
                    if (currentUser != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { alsoDeleteCloudBackup = !alsoDeleteCloudBackup }
                        ) {
                            Checkbox(
                                checked = alsoDeleteCloudBackup,
                                onCheckedChange = { alsoDeleteCloudBackup = it }
                            )
                            Text(
                                text = "Also delete my Google Cloud Backup",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData(currentUser != null && alsoDeleteCloudBackup)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WeeklyActivityBarChart(bars: List<Pair<String, Int>>) {
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = WarmCoral

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.45f).coerceAtMost(28.dp.toPx())
            val maxHeight = size.height - 6.dp.toPx()

            bars.forEachIndexed { index, (_, value) ->
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, maxHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                val fillRatio = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barHeight = if (value > 0) (maxHeight * fillRatio).coerceAtLeast(10.dp.toPx()) else 4.dp.toPx()
                drawRoundRect(
                    color = if (value > 0) activeColor else activeColor.copy(alpha = 0.25f),
                    topLeft = Offset(left, maxHeight - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { (dayLabel, count) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (count > 0) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmCoral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import com.example.data.local.CommChannel
import com.example.data.local.CommunicationLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.ReminderFrequency
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.WarmCoral
import com.example.utils.DateFormatHelper

@Composable
fun ContactDetailScreen(
    contact: ContactEntity?,
    logs: List<CommunicationLogEntity>,
    onBack: () -> Unit,
    onEdit: (ContactEntity) -> Unit,
    onDelete: (String) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onToggleNotifications: (ContactEntity, Boolean) -> Unit,
    onCall: (ContactEntity) -> Unit,
    onSms: (ContactEntity) -> Unit,
    onWhatsApp: (ContactEntity) -> Unit,
    onMarkContacted: (ContactEntity) -> Unit,
    onOpenAiIdeas: (ContactEntity) -> Unit,
    onOpenAiMessage: (ContactEntity) -> Unit,
    onMarkFollowUpDone: (String) -> Unit
) {
    BackHandler { onBack() }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (contact == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Contact not found", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    val pendingFollowUps = logs.filter { it.followUpDate > 0L && !it.followUpDone }

    KinoraAmbientBox(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Row {
                        IconButton(onClick = { onToggleFavorite(contact) }) {
                            Icon(
                                imageVector = if (contact.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Toggle favourite",
                                tint = if (contact.isFavorite) WarmCoral else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { onEdit(contact) }, modifier = Modifier.testTag("detail_edit_button")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit contact")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete_button")) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete contact", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Profile Header Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        KinoraAdaptiveTints.peachContainer().copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        KinoraAvatar(name = contact.fullName, photoUri = contact.photoUri, size = 84.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(contact.fullName, style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(shape = RoundedCornerShape(50), color = KinoraAdaptiveTints.peachContainer()) {
                            Text(
                                text = contact.relationshipCategory,
                                style = MaterialTheme.typography.labelMedium,
                                color = WarmCoral,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        if (contact.phoneNumber.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = contact.phoneNumber,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (contact.location.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = contact.location,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Quick Reach-Out Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onCall(contact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WarmCoral)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { onSms(contact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("SMS")
                            }
                            OutlinedButton(
                                onClick = { onWhatsApp(contact) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("WhatsApp")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { onMarkContacted(contact) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KinoraAdaptiveTints.greenContainer(),
                                contentColor = SoftGreen
                            )
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Record Completed Connection")
                        }
                    }
                }
            }

            // AI Assistance Shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenAiIdeas(contact) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("What to Say?")
                    }
                    OutlinedButton(
                        onClick = { onOpenAiMessage(contact) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Write Message")
                    }
                }
            }

            // Schedule & Preferences Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Reminder Schedule", style = MaterialTheme.typography.titleMedium)
                        val freqLabel = ReminderFrequency.entries.firstOrNull { it.name == contact.frequency }?.label ?: "Weekly"
                        val channelLabel = CommChannel.entries.firstOrNull { it.name == contact.preferredChannel }?.label ?: "Phone Call"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "$freqLabel at ${DateFormatHelper.formatTimeOfDay(contact.preferredTimeMinutes)} ($channelLabel)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            "Next reminder: ${DateFormatHelper.formatDateTime(contact.nextReminderAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (contact.birthdayMonth in 1..12 && contact.birthdayDay in 1..31) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Cake, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Birthday: ${DateFormatHelper.formatMonthDay(contact.birthdayMonth, contact.birthdayDay)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Notifications for ${contact.fullName.substringBefore(" ")}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = contact.notificationsEnabled,
                                onCheckedChange = { onToggleNotifications(contact, it) }
                            )
                        }
                    }
                }
            }

            if (contact.personalNotes.isNotBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Personal Notes", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(contact.personalNotes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (pendingFollowUps.isNotEmpty()) {
                item {
                    Text("Pending Follow-Ups", style = MaterialTheme.typography.titleMedium)
                }
                items(pendingFollowUps, key = { "fu_${it.id}" }) { log ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = KinoraAdaptiveTints.peachContainer().copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Due ${DateFormatHelper.formatShortDate(log.followUpDate)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmCoral
                                )
                                Text(
                                    text = log.followUpNote.ifBlank { log.notes },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = { onMarkFollowUpDone(log.id) }) {
                                Text("Done")
                            }
                        }
                    }
                }
            }

            item {
                Text("Communication History", style = MaterialTheme.typography.titleMedium)
            }

            if (logs.isEmpty()) {
                item {
                    KinoraEmptyCard(
                        icon = Icons.Rounded.History,
                        title = "No interactions recorded yet",
                        subtitle = "After calling or messaging ${contact.fullName}, record it here to track your rhythm."
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = CommChannel.entries.firstOrNull { it.name == log.channel }?.label ?: log.channel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmCoral
                                )
                                Text(
                                    text = DateFormatHelper.formatDateTime(log.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (log.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(log.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${contact.fullName}?") },
            text = { Text("This will remove ${contact.fullName}, their reminders, and communication history from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(contact.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

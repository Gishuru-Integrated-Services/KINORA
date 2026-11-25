package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.local.OccasionType
import com.example.data.local.ReminderFrequency
import com.example.data.local.SpecialOccasionEntity
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftAmberTint
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftGreenTint
import com.example.ui.theme.SoftPeach
import com.example.ui.theme.WarmCoral
import com.example.utils.ContactActionsHelper
import com.example.utils.DateFormatHelper
import com.example.viewmodel.SmartFollowUpState

enum class KinoraTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("kinora_home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    PEOPLE("kinora_people", "My People", Icons.Rounded.People, Icons.Outlined.People),
    REMINDERS("kinora_reminders", "Reminders", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    AI("kinora_ai", "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROFILE("kinora_profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun KinoraBottomNavBar(
    currentRoute: String?,
    dueCount: Int,
    onSelectTab: (KinoraTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            KinoraTab.entries.forEach { tab ->
                val selected = currentRoute?.startsWith(tab.route) == true
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tabScale"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    label = "tabPillColor"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tabContentColor"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_${tab.name.lowercase()}")
                        .padding(vertical = 4.dp)
                        .scale(scale),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(pillColor)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        if (tab == KinoraTab.REMINDERS && dueCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(WarmCoral)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun KinoraAvatar(
    name: String,
    photoUri: String?,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val initials = remember(name) {
        val parts = name.trim().split(" ").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "K"
        }
    }
    val paletteColors = remember(name) {
        val hash = kotlin.math.abs(name.hashCode())
        when (hash % 4) {
            0 -> Color(0xFFFCE7DF) to Color(0xFFD0603C)
            1 -> Color(0xFFE7F5EE) to Color(0xFF2E7D5B)
            2 -> Color(0xFFF4ECF7) to Color(0xFF6A4C93)
            else -> Color(0xFFFFF4E4) to Color(0xFFB36215)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(paletteColors.first, paletteColors.first.copy(alpha = 0.75f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUri.isNullOrBlank()) {
            AsyncImage(
                model = Uri.parse(photoUri),
                contentDescription = "$name photo",
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = paletteColors.second
            )
        }
    }
}

@Composable
fun ContactActionCard(
    contact: ContactEntity,
    onOpenProfile: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkContacted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dueLabel = DateFormatHelper.relativeDueLabel(contact.nextReminderAt)
    val isOverdueOrToday = dueLabel == "Overdue" || dueLabel == "Today"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .testTag("contact_card_${contact.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                KinoraAvatar(name = contact.fullName, photoUri = contact.photoUri, size = 50.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isOverdueOrToday) SoftPeach else SoftGreenTint
                        ) {
                            Text(
                                text = dueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdueOrToday) WarmCoral else SoftGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${contact.relationshipCategory} • ${CommChannel.entries.firstOrNull { it.name == contact.preferredChannel }?.label ?: "Phone Call"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Last: ${DateFormatHelper.formatShortDate(contact.lastContactedAt)} • Next: ${DateFormatHelper.formatShortDate(contact.nextReminderAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("favorite_btn_${contact.id}")
                ) {
                    Icon(
                        imageVector = if (contact.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (contact.isFavorite) "Remove from important people" else "Mark as important",
                        tint = if (contact.isFavorite) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("call_btn_${contact.id}"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Call ${contact.fullName}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onMessage,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("message_btn_${contact.id}"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = "Message ${contact.fullName}",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Message", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onMarkContacted,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("mark_done_btn_${contact.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SoftGreenTint,
                        contentColor = SoftGreen
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Record completed contact",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogCommunicationDialog(
    contact: ContactEntity,
    initialChannel: String = contact.preferredChannel,
    onDismiss: () -> Unit,
    onConfirm: (channel: String, notes: String, requestSmartFollowUp: Boolean) -> Unit
) {
    var selectedChannel by remember { mutableStateOf(initialChannel) }
    var notes by remember { mutableStateOf("") }
    var askSmartFollowUp by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Record Connection",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Confirm your completed interaction with ${contact.fullName}. KINORA never assumes a call or message finished without your confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text("Method", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CommChannel.entries.forEach { channel ->
                        FilterChip(
                            selected = selectedChannel == channel.name,
                            onClick = { selectedChannel = channel.name },
                            label = { Text(channel.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftPeach,
                                selectedLabelColor = WarmCoral
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Conversation notes (optional)") },
                    placeholder = { Text("e.g., She is writing her final exam next week") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("log_notes_input"),
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp)
                )
                if (notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { askSmartFollowUp = !askSmartFollowUp }
                    ) {
                        Checkbox(
                            checked = askSmartFollowUp,
                            onCheckedChange = { askSmartFollowUp = it }
                        )
                        Text(
                            text = "Let Gemini suggest a caring follow-up reminder from this note",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(selectedChannel, notes, askSmartFollowUp && notes.isNotBlank())
                        },
                        modifier = Modifier.testTag("confirm_log_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save Interaction")
                    }
                }
            }
        }
    }
}

@Composable
fun SmartFollowUpDialog(
    state: SmartFollowUpState,
    onDismiss: () -> Unit,
    onSchedule: (ContactEntity, Int, String) -> Unit
) {
    if (state is SmartFollowUpState.Idle) return

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Smart Follow-up",
                        tint = WarmCoral
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Smart Follow-Up", style = MaterialTheme.typography.headlineSmall)
                }
                Spacer(modifier = Modifier.height(12.dp))
                when (state) {
                    is SmartFollowUpState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 16.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Thinking of a caring follow-up...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is SmartFollowUpState.Error -> {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onDismiss) { Text("Close") }
                        }
                    }

                    is SmartFollowUpState.Ready -> {
                        Text(
                            text = state.suggestion.promptQuestion,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SoftPeach.copy(alpha = 0.6f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Suggested follow-up in ${state.suggestion.suggestedDaysFromNow} day(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmCoral
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${state.suggestion.suggestedMessage}\"",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) { Text("Not now") }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSchedule(
                                        state.contact,
                                        state.suggestion.suggestedDaysFromNow,
                                        state.suggestion.suggestedMessage
                                    )
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Set Reminder")
                            }
                        }
                    }

                    SmartFollowUpState.Idle -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditContactDialog(
    initialContact: ContactEntity? = null,
    availableCategories: List<String>,
    defaultReminderMinutes: Int,
    onDismiss: () -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onSave: (ContactEntity) -> Unit
) {
    var fullName by remember { mutableStateOf(initialContact?.fullName.orEmpty()) }
    var phoneNumber by remember { mutableStateOf(initialContact?.phoneNumber.orEmpty()) }
    var category by remember {
        mutableStateOf(
            initialContact?.relationshipCategory
                ?: availableCategories.firstOrNull()
                ?: DefaultRelationshipCategories.builtIn.first()
        )
    }
    var photoUri by remember { mutableStateOf(initialContact?.photoUri) }
    var location by remember { mutableStateOf(initialContact?.location.orEmpty()) }
    var preferredLanguage by remember { mutableStateOf(initialContact?.preferredLanguage ?: "English") }
    var personalNotes by remember { mutableStateOf(initialContact?.personalNotes.orEmpty()) }
    var preferredChannel by remember { mutableStateOf(initialContact?.preferredChannel ?: CommChannel.PHONE_CALL.name) }
    var frequency by remember { mutableStateOf(initialContact?.frequency ?: ReminderFrequency.ONCE_A_WEEK.name) }
    var customIntervalDays by remember { mutableStateOf((initialContact?.customIntervalDays ?: 5).toString()) }
    var preferredHour by remember { mutableIntStateOf((initialContact?.preferredTimeMinutes ?: defaultReminderMinutes) / 60) }
    var preferredMinute by remember { mutableIntStateOf((initialContact?.preferredTimeMinutes ?: defaultReminderMinutes) % 60) }
    var selectedDays by remember {
        mutableStateOf(
            initialContact?.preferredDaysOfWeek.orEmpty()
                .split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        )
    }
    var birthdayMonth by remember { mutableStateOf(if ((initialContact?.birthdayMonth ?: 0) > 0) initialContact!!.birthdayMonth.toString() else "") }
    var birthdayDay by remember { mutableStateOf(if ((initialContact?.birthdayDay ?: 0) > 0) initialContact!!.birthdayDay.toString() else "") }
    var birthdayYear by remember { mutableStateOf(if ((initialContact?.birthdayYear ?: 0) > 0) initialContact!!.birthdayYear.toString() else "") }
    var isFavorite by remember { mutableStateOf(initialContact?.isFavorite ?: false) }
    var notificationsEnabled by remember { mutableStateOf(initialContact?.notificationsEnabled ?: true) }
    var callReminder by remember { mutableStateOf(initialContact?.callReminderEnabled ?: true) }
    var messageReminder by remember { mutableStateOf(initialContact?.messageReminderEnabled ?: true) }

    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var showNewCategoryField by remember { mutableStateOf(false) }
    var newCategoryText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialContact == null) "Add Someone Important" else "Edit Contact",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Avatar + Photo Picker (zero storage permission)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KinoraAvatar(name = fullName.ifBlank { "K" }, photoUri = photoUri, size = 60.dp)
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
                        Text("Choose Photo")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; validationError = null },
                    label = { Text("Full name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input"),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it; validationError = null },
                    label = { Text("Phone number") },
                    placeholder = { Text("+1 555 234 5678") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_phone_input"),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Relationship Category Dropdown + Custom Category
                ExposedDropdownMenuBox(
                    expanded = categoryDropdownExpanded,
                    onExpandedChange = { categoryDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Relationship category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        shape = RoundedCornerShape(16.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false }
                    ) {
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { showNewCategoryField = !showNewCategoryField }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Create custom category")
                }

                if (showNewCategoryField) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryText,
                            onValueChange = { newCategoryText = it },
                            label = { Text("Custom category name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (newCategoryText.isNotBlank()) {
                                    val trimmed = newCategoryText.trim()
                                    onAddCustomCategory(trimmed)
                                    category = trimmed
                                    newCategoryText = ""
                                    showNewCategoryField = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Add")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text("Preferred channel", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CommChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = preferredChannel == ch.name,
                            onClick = { preferredChannel = ch.name },
                            label = { Text(ch.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Reminder frequency", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReminderFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq.name,
                            onClick = { frequency = freq.name },
                            label = { Text(freq.label) }
                        )
                    }
                }

                if (frequency == ReminderFrequency.CUSTOM.name) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customIntervalDays,
                        onValueChange = { customIntervalDays = it.filter(Char::isDigit) },
                        label = { Text("Remind every X days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Preferred time: ${DateFormatHelper.formatTimeOfDay(preferredHour * 60 + preferredMinute)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(9 to 0, 12 to 30, 18 to 0, 19 to 0, 20 to 30).forEach { (h, m) ->
                        val mins = h * 60 + m
                        FilterChip(
                            selected = preferredHour == h && preferredMinute == m,
                            onClick = { preferredHour = h; preferredMinute = m },
                            label = { Text(DateFormatHelper.formatTimeOfDay(mins)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Preferred days (optional)", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                val dayNames = listOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayNames.forEach { (iso, label) ->
                        FilterChip(
                            selected = selectedDays.contains(iso),
                            onClick = {
                                selectedDays = if (selectedDays.contains(iso)) selectedDays - iso else selectedDays + iso
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Birthday (optional)", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = birthdayMonth,
                        onValueChange = { birthdayMonth = it.filter(Char::isDigit).take(2) },
                        label = { Text("MM") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = birthdayDay,
                        onValueChange = { birthdayDay = it.filter(Char::isDigit).take(2) },
                        label = { Text("DD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = birthdayYear,
                        onValueChange = { birthdayYear = it.filter(Char::isDigit).take(4) },
                        label = { Text("YYYY") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Location (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = preferredLanguage,
                        onValueChange = { preferredLanguage = it },
                        label = { Text("Language") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = personalNotes,
                    onValueChange = { personalNotes = it },
                    label = { Text("Personal notes & memories") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Important person (favourite)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isFavorite, onCheckedChange = { isFavorite = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable notifications", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Call reminders", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = callReminder, onCheckedChange = { callReminder = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Message reminders", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = messageReminder, onCheckedChange = { messageReminder = it })
                }

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (fullName.isBlank()) {
                            validationError = "Please enter the contact's full name."
                            return@Button
                        }
                        if (!ContactActionsHelper.isValidPhoneNumber(phoneNumber)) {
                            validationError = "Please enter a valid phone number (6–15 digits) or leave blank."
                            return@Button
                        }
                        val bMonth = birthdayMonth.toIntOrNull()?.takeIf { it in 1..12 } ?: 0
                        val bDay = birthdayDay.toIntOrNull()?.takeIf { it in 1..31 } ?: 0
                        val bYear = birthdayYear.toIntOrNull()?.takeIf { it in 1900..2100 } ?: 0
                        val entity = (initialContact ?: ContactEntity(
                            fullName = fullName.trim(),
                            phoneNumber = phoneNumber.trim(),
                            relationshipCategory = category
                        )).copy(
                            fullName = fullName.trim(),
                            phoneNumber = phoneNumber.trim(),
                            relationshipCategory = category,
                            photoUri = photoUri,
                            location = location.trim(),
                            preferredLanguage = preferredLanguage.ifBlank { "English" }.trim(),
                            personalNotes = personalNotes.trim(),
                            preferredChannel = preferredChannel,
                            frequency = frequency,
                            customIntervalDays = (customIntervalDays.toIntOrNull() ?: 5).coerceIn(1, 365),
                            preferredTimeMinutes = preferredHour * 60 + preferredMinute,
                            preferredDaysOfWeek = selectedDays.sorted().joinToString(","),
                            birthdayMonth = bMonth,
                            birthdayDay = bDay,
                            birthdayYear = bYear,
                            isFavorite = isFavorite,
                            notificationsEnabled = notificationsEnabled,
                            callReminderEnabled = callReminder,
                            messageReminderEnabled = messageReminder,
                            nextReminderAt = 0L // Recompute cleanly
                        )
                        onSave(entity)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("save_contact_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (initialContact == null) "Save Contact" else "Update Contact")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOccasionDialog(
    contacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onSave: (SpecialOccasionEntity) -> Unit
) {
    var contactName by remember { mutableStateOf("") }
    var selectedContactId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var occasionType by remember { mutableStateOf(OccasionType.BIRTHDAY.name) }
    var month by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var advanceDays by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Add Special Occasion", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(10.dp))

                if (contacts.isNotEmpty()) {
                    Text("Link a contact (optional)", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        contacts.take(6).forEach { c ->
                            FilterChip(
                                selected = selectedContactId == c.id,
                                onClick = {
                                    selectedContactId = c.id
                                    contactName = c.fullName
                                    if (title.isBlank()) {
                                        val occLabel = OccasionType.entries.first { it.name == occasionType }.label
                                        title = "${c.fullName.substringBefore(" ")}'s $occLabel"
                                    }
                                },
                                label = { Text(c.fullName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it; error = null },
                    label = { Text("Person's name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Occasion title *") },
                    placeholder = { Text("e.g., Mum's Birthday") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OccasionType.entries.forEach { t ->
                        FilterChip(
                            selected = occasionType == t.name,
                            onClick = { occasionType = t.name },
                            label = { Text(t.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = month,
                        onValueChange = { month = it.filter(Char::isDigit).take(2) },
                        label = { Text("MM *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = day,
                        onValueChange = { day = it.filter(Char::isDigit).take(2) },
                        label = { Text("DD *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { year = it.filter(Char::isDigit).take(4) },
                        label = { Text("YYYY") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = advanceDays,
                    onValueChange = { advanceDays = it.filter(Char::isDigit).take(2) },
                    label = { Text("Advance reminder (days before)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val m = month.toIntOrNull()
                            val d = day.toIntOrNull()
                            if (contactName.isBlank() || title.isBlank() || m !in 1..12 || d !in 1..31) {
                                error = "Enter name, title, valid month (1-12), and day (1-31)."
                                return@Button
                            }
                            onSave(
                                SpecialOccasionEntity(
                                    contactId = selectedContactId,
                                    contactName = contactName.trim(),
                                    title = title.trim(),
                                    occasionType = occasionType,
                                    month = m!!,
                                    day = d!!,
                                    year = year.toIntOrNull() ?: 0,
                                    advanceReminderDays = (advanceDays.toIntOrNull() ?: 1).coerceIn(0, 30),
                                    notes = notes.trim()
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save Occasion")
                    }
                }
            }
        }
    }
}

@Composable
fun KinoraEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SoftPeach),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = WarmCoral, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun KinoraStatPill(
    label: String,
    value: String,
    containerColor: Color = SoftPeach,
    accentColor: Color = WarmCoral,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ReminderBadgeRow(
    icon: ImageVector = Icons.Rounded.Schedule,
    text: String,
    tint: Color = SoftAmber,
    bg: Color = SoftAmberTint
) {
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ContactEntity
import com.example.data.local.SpecialOccasionEntity
import com.example.ui.components.ContactActionCard
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.components.KinoraStatPill
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftAmberTint
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftGreenTint
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.SoftPeach
import com.example.ui.theme.SoftRose
import com.example.ui.theme.SoftRoseTint
import com.example.ui.theme.WarmCoral
import com.example.utils.DateFormatHelper
import com.example.viewmodel.AiTextState
import com.example.viewmodel.KinoraDashboardUiState

@Composable
fun HomeScreen(
    state: KinoraDashboardUiState,
    dailySuggestionState: AiTextState,
    onRefreshDailySuggestion: () -> Unit,
    onAddContact: () -> Unit,
    onCallSomeone: () -> Unit,
    onGenerateMessage: (ContactEntity?) -> Unit,
    onViewReminders: () -> Unit,
    onOpenContact: (String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onMessageContact: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onMarkContacted: (ContactEntity) -> Unit,
    onCompleteChallenge: () -> Unit,
    onWriteOccasionWish: (SpecialOccasionEntity) -> Unit
) {
    val greeting = DateFormatHelper.greetingForCurrentHour()
    val namePart = state.preferences.userName.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""
    val peopleToConnect = if (state.goals.dueContacts.isNotEmpty()) {
        state.goals.dueContacts
    } else {
        state.contacts.take(5)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Welcome Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "kinora.",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmCoral,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$greeting$namePart!",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${DateFormatHelper.formatFullDate()} • Small check-ins keep big bonds alive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onViewReminders)
                            .testTag("home_bell_button")
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "View Reminders",
                                tint = WarmCoral,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 2. Today's Connection Goals
            item {
                Column {
                    Text(
                        text = "Today's Connection Goals",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KinoraStatPill(
                            label = "People to call",
                            value = state.goals.callsDueToday.toString(),
                            containerColor = SoftPeach,
                            accentColor = WarmCoral,
                            modifier = Modifier.weight(1f)
                        )
                        KinoraStatPill(
                            label = "Messages due",
                            value = state.goals.messagesDueToday.toString(),
                            containerColor = SoftGreenTint,
                            accentColor = SoftGreen,
                            modifier = Modifier.weight(1f)
                        )
                        KinoraStatPill(
                            label = "Birthdays soon",
                            value = state.goals.birthdaysTodayOrSoon.toString(),
                            containerColor = SoftLavenderTint,
                            accentColor = SoftLavender,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Quick Actions 2x2 Pastel Grid (Grace-inspired layout)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeQuickActionTile(
                            title = "Add a Contact",
                            subtitle = "Save someone who matters",
                            icon = Icons.Rounded.PersonAdd,
                            iconBg = SoftRoseTint,
                            iconTint = SoftRose,
                            onClick = onAddContact,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_contact")
                        )
                        HomeQuickActionTile(
                            title = "Call Someone",
                            subtitle = "Reach out with voice",
                            icon = Icons.Rounded.Call,
                            iconBg = SoftAmberTint,
                            iconTint = SoftAmber,
                            onClick = onCallSomeone,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_call_someone")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeQuickActionTile(
                            title = "Generate Message",
                            subtitle = "Craft warm words with AI",
                            icon = Icons.Rounded.EditNote,
                            iconBg = SoftPeach,
                            iconTint = WarmCoral,
                            onClick = { onGenerateMessage(peopleToConnect.firstOrNull()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_generate_message")
                        )
                        HomeQuickActionTile(
                            title = "View Reminders",
                            subtitle = "Stay on top of check-ins",
                            icon = Icons.Rounded.NotificationsActive,
                            iconBg = SoftGreenTint,
                            iconTint = SoftGreen,
                            onClick = onViewReminders,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_view_reminders")
                        )
                    }
                }
            }

            // 4. Smart Daily Suggestion (Gemini AI)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Gemini AI suggestion",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Smart Daily Suggestion",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WarmCoral
                                )
                            }
                            IconButton(
                                onClick = onRefreshDailySuggestion,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("refresh_daily_suggestion_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh suggestion",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        when (dailySuggestionState) {
                            AiTextState.Idle, AiTextState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = WarmCoral
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Preparing today's thoughtful suggestion...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            is AiTextState.Success -> {
                                Text(
                                    text = dailySuggestionState.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            is AiTextState.Error -> {
                                Column {
                                    Text(
                                        text = dailySuggestionState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    TextButton(
                                        onClick = onRefreshDailySuggestion,
                                        modifier = Modifier.testTag("retry_daily_suggestion_btn")
                                    ) {
                                        Text("Retry Suggestion")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Today's Connection Challenge
            state.dailyChallenge?.let { challenge ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Spa,
                                        contentDescription = null,
                                        tint = SoftGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Today's Connection Challenge",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SoftAmberTint
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalFireDepartment,
                                            contentDescription = "Streak",
                                            tint = SoftAmber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${state.challengeStreak}d streak",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoftAmber
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = challenge.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = challenge.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (challenge.isCompleted) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = SoftGreenTint
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = SoftGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Completed today — wonderful job!",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SoftGreen
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onCompleteChallenge,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("complete_challenge_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftGreen)
                                ) {
                                    Text("Mark Challenge Completed", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // 6. Upcoming Occasions Strip
            if (state.goals.upcomingOccasions.isNotEmpty()) {
                item {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Upcoming Occasions", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onViewReminders) {
                                Text("See all")
                            }
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.goals.upcomingOccasions.take(8), key = { it.first.id }) { (occ, days) ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = SoftLavenderTint,
                                    modifier = Modifier.width(210.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Cake,
                                                contentDescription = null,
                                                tint = SoftLavender,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when (days) {
                                                    0 -> "Today!"
                                                    1 -> "Tomorrow"
                                                    else -> "In $days days"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SoftLavender,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = occ.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = DateFormatHelper.formatMonthDay(occ.month, occ.day),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        TextButton(
                                            onClick = { onWriteOccasionWish(occ) },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text("Write wish with AI →")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. People to Connect With
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.goals.dueContacts.isNotEmpty()) "People to Connect With" else "Your Circle",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (state.contacts.isNotEmpty()) {
                        Text(
                            text = "${peopleToConnect.size} shown",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (peopleToConnect.isEmpty()) {
                item {
                    KinoraEmptyCard(
                        icon = Icons.Rounded.PersonAdd,
                        title = "Start your KINORA circle",
                        subtitle = "Add a parent, partner, sibling, or close friend to set gentle reminders and never lose touch.",
                        actionLabel = "Add Your First Contact",
                        onAction = onAddContact
                    )
                }
            } else {
                items(peopleToConnect.take(8), key = { it.id }) { contact ->
                    ContactActionCard(
                        contact = contact,
                        onOpenProfile = { onOpenContact(contact.id) },
                        onCall = { onCallContact(contact) },
                        onMessage = { onMessageContact(contact) },
                        onToggleFavorite = { onToggleFavorite(contact) },
                        onMarkContacted = { onMarkContacted(contact) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HomeQuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

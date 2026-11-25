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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.OccasionType
import com.example.data.local.SpecialOccasionEntity
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobBannerCard
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftGreenTint
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SoftLavenderTint
import com.example.ui.theme.SoftPeach
import com.example.ui.theme.WarmCoral
import com.example.utils.DateFormatHelper
import com.example.viewmodel.KinoraDashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class ReminderTabFilter(val label: String) {
    TODAY("Today"),
    SCHEDULED("Scheduled"),
    OVERDUE("Overdue"),
    OCCASIONS("Birthdays & Occasions")
}

@Composable
fun RemindersScreen(
    state: KinoraDashboardUiState,
    onSnooze: (ContactEntity, Int) -> Unit,
    onReschedule: (ContactEntity, Long) -> Unit,
    onMarkDone: (ContactEntity) -> Unit,
    onCall: (ContactEntity) -> Unit,
    onMessage: (ContactEntity) -> Unit,
    onAddOccasion: () -> Unit,
    onDeleteOccasion: (String) -> Unit,
    onWriteOccasionWish: (SpecialOccasionEntity) -> Unit,
    onOpenContact: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(ReminderTabFilter.TODAY) }
    var selectedDayOffset by remember { mutableIntStateOf(0) }

    // 7-day horizontal calendar strip inspired by the reference calendar mockup
    val weekDays = remember {
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        (0..6).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            Triple(offset, dayFmt.format(cal.time), cal.get(Calendar.DAY_OF_MONTH))
        }
    }

    val filteredContacts = remember(state.contacts, selectedTab, selectedDayOffset) {
        val startOfSelectedDay = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, selectedDayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val endOfSelectedDay = startOfSelectedDay + 24L * 60L * 60L * 1000L
        val now = System.currentTimeMillis()
        val startOfToday = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        when (selectedTab) {
            ReminderTabFilter.TODAY -> state.contacts.filter {
                if (selectedDayOffset == 0) {
                    it.nextReminderAt < endOfSelectedDay
                } else {
                    it.nextReminderAt in startOfSelectedDay until endOfSelectedDay
                }
            }.sortedBy { it.nextReminderAt }

            ReminderTabFilter.SCHEDULED -> state.contacts.sortedBy { it.nextReminderAt }
            ReminderTabFilter.OVERDUE -> state.contacts.filter { it.nextReminderAt < startOfToday }
                .sortedBy { it.nextReminderAt }

            ReminderTabFilter.OCCASIONS -> emptyList()
        }
    }

    val sortedOccasions = remember(state.occasions) {
        val now = System.currentTimeMillis()
        state.occasions.map { it to KinoraRepository.daysUntilOccasion(it.month, it.day, now) }
            .sortedBy { it.second }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Reminders", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            text = "Schedule your meaningful check-ins",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onAddOccasion,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_occasion_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Occasion")
                    }
                }
            }

            // 7-day calendar strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weekDays.forEach { (offset, dayName, dayNum) ->
                        val isSelected = selectedDayOffset == offset
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) WarmCoral else Color.Transparent)
                                .clickable {
                                    selectedDayOffset = offset
                                    selectedTab = ReminderTabFilter.TODAY
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Segmented Filter Pills
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReminderTabFilter.entries) { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftPeach,
                                selectedLabelColor = WarmCoral
                            ),
                            modifier = Modifier.testTag("reminder_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            if (selectedTab == ReminderTabFilter.OCCASIONS) {
                if (sortedOccasions.isEmpty()) {
                    item {
                        KinoraEmptyCard(
                            icon = Icons.Rounded.Cake,
                            title = "No special occasions yet",
                            subtitle = "Save birthdays, anniversaries, graduations, or family events to receive advance reminders.",
                            actionLabel = "Add Special Occasion",
                            onAction = onAddOccasion
                        )
                    }
                } else {
                    items(sortedOccasions, key = { it.first.id }) { (occ, days) ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(SoftLavenderTint),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Cake, contentDescription = null, tint = SoftLavender, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(occ.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${OccasionType.entries.firstOrNull { it.name == occ.occasionType }?.label ?: "Occasion"} • ${DateFormatHelper.formatMonthDay(occ.month, occ.day)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = SoftPeach) {
                                        Text(
                                            text = when (days) {
                                                0 -> "Today"
                                                1 -> "Tomorrow"
                                                else -> "$days days"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmCoral,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (occ.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(occ.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onWriteOccasionWish(occ) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Generate Celebration Wish")
                                    }
                                    IconButton(onClick = { onDeleteOccasion(occ.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete occasion")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (filteredContacts.isEmpty()) {
                item {
                    KinoraEmptyCard(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "All caught up for this view",
                        subtitle = "No reminders scheduled here. You're keeping wonderful momentum with your relationships."
                    )
                }
            } else {
                items(filteredContacts, key = { it.id }) { contact ->
                    ReminderContactItem(
                        contact = contact,
                        onOpen = { onOpenContact(contact.id) },
                        onSnooze2h = { onSnooze(contact, 2) },
                        onSnoozeTomorrow = { onSnooze(contact, 24) },
                        onRescheduleNextWeek = {
                            onReschedule(contact, System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L)
                        },
                        onMarkDone = { onMarkDone(contact) },
                        onCall = { onCall(contact) },
                        onMessage = { onMessage(contact) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                AdMobBannerCard()
            }
        }
    }
}

@Composable
private fun ReminderContactItem(
    contact: ContactEntity,
    onOpen: () -> Unit,
    onSnooze2h: () -> Unit,
    onSnoozeTomorrow: () -> Unit,
    onRescheduleNextWeek: () -> Unit,
    onMarkDone: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit
) {
    val channelLabel = CommChannel.entries.firstOrNull { it.name == contact.preferredChannel }?.label ?: "Phone Call"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KinoraAvatar(name = contact.fullName, photoUri = contact.photoUri, size = 48.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(contact.fullName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$channelLabel • ${DateFormatHelper.formatDateTime(contact.nextReminderAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = SoftPeach) {
                    Text(
                        text = DateFormatHelper.relativeDueLabel(contact.nextReminderAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmCoral,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCall,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                OutlinedButton(
                    onClick = onMessage,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Message")
                }
                Button(
                    onClick = onMarkDone,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoftGreenTint, contentColor = SoftGreen)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextButton(onClick = onSnooze2h) {
                    Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Snooze 2h", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onSnoozeTomorrow) {
                    Text("Tomorrow", style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onRescheduleNextWeek) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+1 Week", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.OccasionType
import com.example.data.local.SpecialOccasionEntity
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobBannerCard
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.components.KinoraProfileActions
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.WarmCoral
import com.example.utils.DateFormatHelper
import com.example.viewmodel.KinoraDashboardUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class ReminderTabFilter(val label: String) {
    TODAY("Today"),
    SCHEDULED("Scheduled"),
    OVERDUE("Overdue"),
    OCCASIONS("Occasions")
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
    onAddContact: () -> Unit,
    onDeleteOccasion: (String) -> Unit,
    onWriteOccasionWish: (SpecialOccasionEntity) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenContact: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(ReminderTabFilter.TODAY) }
    var selectedDayOffset by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    // 7-day horizontal calendar strip (Screenshot 2 right phone)
    val weekDays = remember {
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        (0..6).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            Triple(offset, dayFmt.format(cal.time), cal.get(Calendar.DAY_OF_MONTH))
        }
    }

    val filteredContacts = remember(state.contacts, selectedTab, selectedDayOffset, searchQuery) {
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

        val tabList = when (selectedTab) {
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

        if (searchQuery.isBlank()) {
            tabList
        } else {
            val q = searchQuery.trim().lowercase()
            tabList.filter {
                it.fullName.lowercase().contains(q) ||
                    it.relationshipCategory.lowercase().contains(q)
            }
        }
    }

    val sortedOccasions = remember(state.occasions, searchQuery) {
        val now = System.currentTimeMillis()
        state.occasions
            .filter {
                if (searchQuery.isBlank()) true
                else {
                    val q = searchQuery.trim().lowercase()
                    it.title.lowercase().contains(q) || it.contactName.lowercase().contains(q)
                }
            }
            .map { it to KinoraRepository.daysUntilOccasion(it.month, it.day, now) }
            .sortedBy { it.second }
    }

    val monthLabel = remember {
        SimpleDateFormat("MMMM", Locale.getDefault()).format(Calendar.getInstance().time)
    }
    val userDisplayName = state.preferences.userName.ifBlank { "Friend" }

    KinoraAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Greeting + Month Pill + Add Occasion header (Screenshot 2 middle & right)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        KinoraProfileActions(
                            userName = userDisplayName,
                            userPhotoUri = state.preferences.userPhotoUri,
                            onOpenProfile = onOpenProfile,
                            showSettingsIcon = false
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Hi, ${DateFormatHelper.greetingForCurrentHour()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = userDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { selectedTab = ReminderTabFilter.OCCASIONS },
                            shape = RoundedCornerShape(50),
                            color = KinoraAdaptiveTints.peachContainer(),
                            border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.2f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = monthLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Occasions calendar",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onAddOccasion,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("add_occasion_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Cake,
                                    contentDescription = "Add special occasion",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Editorial Headline ("Schedule your meaningful check-ins")
            item {
                Text(
                    text = "Make your day\nscheduled",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp,
                        lineHeight = 33.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 3. Search Bar + Circular Coral '+' button (Screenshot 2 middle)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 80) searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Looking for a check-in?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reminders_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = KinoraAdaptiveTints.blushSearchContainer(),
                            unfocusedContainerColor = KinoraAdaptiveTints.blushSearchContainer(),
                            focusedBorderColor = WarmCoral,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )

                    Surface(
                        onClick = if (selectedTab == ReminderTabFilter.OCCASIONS) onAddOccasion else onAddContact,
                        shape = CircleShape,
                        color = WarmCoral,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("reminders_quick_add_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (selectedTab == ReminderTabFilter.OCCASIONS) "Add occasion" else "Add contact reminder",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // 4. Capsule Filter Tabs (Today solid coral #F27A54 white text; unselected crisp outlined capsules)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReminderTabFilter.entries) { tab ->
                        val isSelected = selectedTab == tab
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            shape = RoundedCornerShape(50),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = WarmCoral
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = WarmCoral,
                                selectedLabelColor = Color.White,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("reminder_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            // 5. 7-Day Horizontal Calendar Strip (Screenshot 2 right phone)
            if (selectedTab != ReminderTabFilter.OCCASIONS) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            weekDays.forEach { (offset, dayName, dayNum) ->
                                val isSelected = selectedTab == ReminderTabFilter.TODAY && selectedDayOffset == offset
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isSelected) WarmCoral else Color.Transparent)
                                        .clickable {
                                            selectedDayOffset = offset
                                            selectedTab = ReminderTabFilter.TODAY
                                        }
                                        .padding(horizontal = 2.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = dayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = if (isSelected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Content: Occasions OR Timeline Pastel Reminder Rows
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
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = KinoraAdaptiveTints.lavenderContainer()),
                            border = BorderStroke(1.dp, SoftLavender.copy(alpha = 0.22f))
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
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(SoftLavender),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Cake, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(occ.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${OccasionType.entries.firstOrNull { it.name == occ.occasionType }?.label ?: "Occasion"} • ${DateFormatHelper.formatMonthDay(occ.month, occ.day)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
                                        Text(
                                            text = when (days) {
                                                0 -> "Today"
                                                1 -> "Tomorrow"
                                                else -> "$days days"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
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
                                    IconButton(
                                        onClick = { onDeleteOccasion(occ.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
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
                itemsIndexed(filteredContacts, key = { _, c -> c.id }) { index, contact ->
                    TimelinePastelReminderRow(
                        contact = contact,
                        paletteIndex = index,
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
private fun TimelinePastelReminderRow(
    contact: ContactEntity,
    paletteIndex: Int,
    onOpen: () -> Unit,
    onSnooze2h: () -> Unit,
    onSnoozeTomorrow: () -> Unit,
    onRescheduleNextWeek: () -> Unit,
    onMarkDone: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit
) {
    val channelLabel = CommChannel.entries.firstOrNull { it.name == contact.preferredChannel }?.label ?: "Phone Call"
    val timeLabel = remember(contact.nextReminderAt) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(contact.nextReminderAt))
    }

    // Cycle pastel tints cleanly just like Screenshot 2 right phone (Peach, Lavender, Butter Amber, Mint)
    val cardColor: Color
    val badgeColor: Color
    when (paletteIndex % 4) {
        0 -> {
            cardColor = KinoraAdaptiveTints.peachContainer()
            badgeColor = WarmCoral
        }
        1 -> {
            cardColor = KinoraAdaptiveTints.lavenderContainer()
            badgeColor = SoftLavender
        }
        2 -> {
            cardColor = KinoraAdaptiveTints.amberContainer()
            badgeColor = SoftAmber
        }
        else -> {
            cardColor = KinoraAdaptiveTints.greenContainer()
            badgeColor = SoftGreen
        }
    }

    val channelIcon = when (contact.preferredChannel) {
        CommChannel.PHONE_CALL.name -> Icons.Rounded.Call
        CommChannel.SMS.name, CommChannel.WHATSAPP.name -> Icons.AutoMirrored.Rounded.Chat
        else -> Icons.Rounded.NotificationsActive
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        // Left Timeline Timestamp Column
        Column(
            modifier = Modifier
                .width(66.dp)
                .padding(top = 14.dp, end = 6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = DateFormatHelper.relativeDueLabel(contact.nextReminderAt),
                style = MaterialTheme.typography.labelSmall,
                color = WarmCoral,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right Pastel Reminder Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpen),
            shape = RoundedCornerShape(22.dp),
            color = cardColor,
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.22f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(badgeColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = channelIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contact.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$channelLabel · ${DateFormatHelper.formatShortDate(contact.nextReminderAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (contact.personalNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = contact.personalNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onCall,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call", tint = WarmCoral, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Call", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        onClick = onMessage,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text("Message", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                    Surface(
                        onClick = onMarkDone,
                        shape = RoundedCornerShape(12.dp),
                        color = SoftGreen,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark done", tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Done", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onSnooze2h,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("2h", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = onSnoozeTomorrow,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Tomorrow", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = onRescheduleNextWeek,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("+1 wk", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

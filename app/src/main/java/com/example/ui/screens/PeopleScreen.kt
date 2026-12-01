package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobBannerCard
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.components.KinoraProfileActions
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.WarmCoral
import com.example.utils.ContactActionsHelper
import com.example.utils.DateFormatHelper
import com.example.utils.ImportedPhoneContact
import com.example.viewmodel.KinoraDashboardUiState
import com.example.viewmodel.PeopleFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ALPHABET_INDEX = ('A'..'Z').map { it.toString() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeopleScreen(
    state: KinoraDashboardUiState,
    onAddContact: () -> Unit,
    onImportContacts: (List<Pair<String, String>>) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenContact: (String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onMessageContact: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onMarkContacted: (ContactEntity) -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(PeopleFilter.ALL) }
    var showImportConsentDialog by remember { mutableStateOf(false) }
    var isLoadingPhoneContacts by remember { mutableStateOf(false) }
    var phoneContactsList by remember { mutableStateOf<List<ImportedPhoneContact>?>(null) }
    var selectedPhoneKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var importSearchQuery by remember { mutableStateOf("") }

    val loadPhoneContactsAsync: () -> Unit = {
        coroutineScope.launch {
            isLoadingPhoneContacts = true
            val loaded = withContext(Dispatchers.IO) {
                ContactActionsHelper.querySelectedPhoneContacts(context)
            }
            isLoadingPhoneContacts = false
            importSearchQuery = ""
            phoneContactsList = loaded
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loadPhoneContactsAsync()
        }
    }

    val filteredContacts = remember(state.contacts, searchQuery, selectedFilter) {
        val now = System.currentTimeMillis()
        val sevenDaysAgo = now - 7L * 24L * 60L * 60L * 1000L
        state.contacts.filter { contact ->
            val matchesQuery = if (searchQuery.isBlank()) {
                true
            } else {
                val q = searchQuery.trim().lowercase()
                contact.fullName.lowercase().contains(q) ||
                    contact.phoneNumber.lowercase().contains(q) ||
                    contact.relationshipCategory.lowercase().contains(q)
            }
            val matchesFilter = when (selectedFilter) {
                PeopleFilter.ALL -> true
                PeopleFilter.FAMILY -> DefaultRelationshipCategories.familySet.contains(contact.relationshipCategory)
                PeopleFilter.FRIENDS -> DefaultRelationshipCategories.friendsSet.contains(contact.relationshipCategory)
                PeopleFilter.IMPORTANT -> contact.isFavorite
                PeopleFilter.DUE -> contact.nextReminderAt <= now + 24L * 60L * 60L * 1000L
                PeopleFilter.RECENTLY_CONTACTED -> contact.lastContactedAt >= sevenDaysAgo
                PeopleFilter.UPCOMING_BIRTHDAYS ->
                    contact.birthdayMonth in 1..12 &&
                        KinoraRepository.daysUntilOccasion(contact.birthdayMonth, contact.birthdayDay, now) in 0..45
            }
            matchesQuery && matchesFilter
        }
    }

    val importantPeople = remember(state.contacts) {
        state.contacts.filter { it.isFavorite }
    }

    val groupedContacts = remember(filteredContacts) {
        filteredContacts
            .sortedBy { it.fullName.trim().lowercase() }
            .groupBy { contact ->
                val ch = contact.fullName.trim().firstOrNull()?.uppercaseChar()
                if (ch != null && ch.isLetter()) ch.toString() else "#"
            }
    }

    val showImportantStrip =
        importantPeople.isNotEmpty() && selectedFilter == PeopleFilter.ALL && searchQuery.isBlank()

    // Compute LazyColumn item offsets for smooth A–Z quick-jump scrolling
    val letterIndices = remember(groupedContacts, showImportantStrip) {
        val map = mutableMapOf<String, Int>()
        var currentIndex = 3 // Header, Search, Filter Chips
        if (showImportantStrip) currentIndex += 1
        groupedContacts.forEach { (initial, contactsInGroup) ->
            map[initial] = currentIndex
            currentIndex += 1 + contactsInGroup.size
        }
        map
    }

    KinoraAmbientBox(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = if (groupedContacts.isNotEmpty()) 34.dp else 16.dp,
                    top = 14.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Header: "My Connections" + Import + User Avatar & Settings Gear (Screenshot 1)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Connections",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 28.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.contacts.size} meaningful connections",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { showImportConsentDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("import_phone_contacts_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Contacts,
                                    contentDescription = "Import phone contacts",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            KinoraProfileActions(
                                userName = state.preferences.userName,
                                userPhotoUri = state.preferences.userPhotoUri,
                                onOpenProfile = onOpenProfile,
                                showSettingsIcon = true
                            )
                        }
                    }
                }

                // 2. Soft Blush Search Bar ("Search contacts...")
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { if (it.length <= 80) searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search contacts...",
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("people_search_input"),
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = KinoraAdaptiveTints.blushSearchContainer(),
                            unfocusedContainerColor = KinoraAdaptiveTints.blushSearchContainer(),
                            focusedBorderColor = WarmCoral,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }

                // 3. Filter Pills
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PeopleFilter.entries) { filter ->
                            val isSelected = selectedFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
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
                                modifier = Modifier.testTag("people_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                // 4. Important People Strip
                if (showImportantStrip) {
                    item {
                        Column(modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = WarmCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Important People", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(importantPeople, key = { "fav_${it.id}" }) { person ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.24f)),
                                        modifier = Modifier
                                            .width(114.dp)
                                            .clickable { onOpenContact(person.id) }
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            KinoraAdaptiveTints.peachContainer().copy(alpha = 0.8f),
                                                            MaterialTheme.colorScheme.surface
                                                        )
                                                    )
                                                )
                                                .padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            KinoraAvatar(
                                                name = person.fullName,
                                                photoUri = person.photoUri,
                                                size = 48.dp,
                                                shape = RoundedCornerShape(15.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = person.fullName.substringBefore(" "),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = person.relationshipCategory,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Contacts List (Screenshot 1 Row Design)
                if (filteredContacts.isEmpty()) {
                    item {
                        KinoraEmptyCard(
                            icon = Icons.Rounded.People,
                            title = if (state.contacts.isEmpty()) "No contacts added yet" else "No matching contacts",
                            subtitle = if (state.contacts.isEmpty()) {
                                "Add people manually without granting contact permissions, or import selected contacts."
                            } else {
                                "Try clearing your search or switching the filter chip."
                            },
                            actionLabel = if (state.contacts.isEmpty()) "Add Contact" else null,
                            onAction = if (state.contacts.isEmpty()) onAddContact else null
                        )
                    }
                } else {
                    groupedContacts.forEach { (initial, contactsInGroup) ->
                        item(key = "header_$initial") {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                        items(contactsInGroup, key = { it.id }) { contact ->
                            val dueLabel = DateFormatHelper.relativeDueLabel(contact.nextReminderAt)
                            val isHighlighted = dueLabel == "Overdue" || dueLabel == "Today"
                            ConnectionDirectoryRow(
                                contact = contact,
                                dueLabel = dueLabel,
                                isHighlighted = isHighlighted,
                                onOpenProfile = { onOpenContact(contact.id) },
                                onCall = { onCallContact(contact) },
                                onMessage = { onMessageContact(contact) },
                                onToggleFavorite = { onToggleFavorite(contact) },
                                onMarkContacted = { onMarkContacted(contact) }
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    AdMobBannerCard()
                }
            }

            // Right-edge Vertical A–Z Quick-Jump Alphabet Rail (Screenshot 1)
            if (groupedContacts.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 6.dp, top = 128.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ALPHABET_INDEX.forEach { letter ->
                        val hasContacts = letterIndices.containsKey(letter)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = hasContacts) {
                                    letterIndices[letter]?.let { targetIdx ->
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(targetIdx)
                                        }
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (hasContacts) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (hasContacts) {
                                    WarmCoral
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportConsentDialog) {
        AlertDialog(
            onDismissRequest = { showImportConsentDialog = false },
            title = { Text("Import Selected Contacts") },
            text = {
                Text(
                    "KINORA only reads your device contacts if you choose to import them, and never uploads or shares your address book automatically. You can always add contacts manually instead."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportConsentDialog = false
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.READ_CONTACTS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            loadPhoneContactsAsync()
                        } else {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportConsentDialog = false }) {
                    Text("Use Manual Entry")
                }
            }
        )
    }

    if (isLoadingPhoneContacts) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Loading Contacts") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Reading selected contacts from your device...")
                }
            },
            confirmButton = {}
        )
    }

    phoneContactsList?.let { list ->
        val filteredPhoneList = remember(list, importSearchQuery) {
            if (importSearchQuery.isBlank()) list
            else {
                val q = importSearchQuery.trim().lowercase()
                list.filter {
                    it.fullName.lowercase().contains(q) || it.phoneNumber.lowercase().contains(q)
                }
            }
        }
        AlertDialog(
            onDismissRequest = {
                phoneContactsList = null
                selectedPhoneKeys = emptySet()
                importSearchQuery = ""
            },
            title = { Text("Select Contacts to Import") },
            text = {
                if (list.isEmpty()) {
                    Text("No phone contacts found on this device.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = importSearchQuery,
                            onValueChange = { if (it.length <= 80) importSearchQuery = it },
                            placeholder = { Text("Filter device contacts...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        LazyColumn(modifier = Modifier.height(270.dp)) {
                            items(filteredPhoneList) { item ->
                                val key = "${item.fullName}|${item.phoneNumber}"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedPhoneKeys = if (selectedPhoneKeys.contains(key)) {
                                                selectedPhoneKeys - key
                                            } else {
                                                selectedPhoneKeys + key
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selectedPhoneKeys.contains(key),
                                        onCheckedChange = { checked ->
                                            selectedPhoneKeys = if (checked) {
                                                selectedPhoneKeys + key
                                            } else {
                                                selectedPhoneKeys - key
                                            }
                                        }
                                    )
                                    Column {
                                        Text(item.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            item.phoneNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = list.filter {
                            selectedPhoneKeys.contains("${it.fullName}|${it.phoneNumber}")
                        }.map { it.fullName to it.phoneNumber }
                        onImportContacts(chosen)
                        phoneContactsList = null
                        selectedPhoneKeys = emptySet()
                        importSearchQuery = ""
                    },
                    enabled = selectedPhoneKeys.isNotEmpty()
                ) {
                    Text("Import (${selectedPhoneKeys.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    phoneContactsList = null
                    selectedPhoneKeys = emptySet()
                    importSearchQuery = ""
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)

@Composable
private fun ConnectionDirectoryRow(
    contact: ContactEntity,
    dueLabel: String,
    isHighlighted: Boolean,
    onOpenProfile: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkContacted: () -> Unit
) {
    val channelLabel = CommChannel.entries.firstOrNull { it.name == contact.preferredChannel }?.label ?: "Phone Call"
    val rowBg = if (isHighlighted) KinoraAdaptiveTints.blushHighlightContainer() else MaterialTheme.colorScheme.surface

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
            .testTag("contact_card_${contact.id}"),
        shape = RoundedCornerShape(18.dp),
        color = rowBg,
        border = BorderStroke(
            width = 0.75.dp,
            color = if (isHighlighted) WarmCoral.copy(alpha = 0.18f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rounded-square vibrant avatar matching Screenshot 1
            KinoraAvatar(
                name = contact.fullName,
                photoUri = contact.photoUri,
                size = 46.dp,
                showRing = false,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${contact.relationshipCategory} · $channelLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isHighlighted) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = dueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmCoral,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            onClick = onMarkContacted,
                            shape = RoundedCornerShape(50),
                            color = KinoraAdaptiveTints.greenContainer(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mark_done_btn_${contact.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Mark ${contact.fullName} contacted",
                                    tint = SoftGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Done",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Minimalist inline action icons matching Screenshot 1 (Call, Chat, Star)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCall,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("call_btn_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = "Call ${contact.fullName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onMessage,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("message_btn_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = "Message ${contact.fullName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("favorite_btn_${contact.id}")
                ) {
                    Icon(
                        imageVector = if (contact.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (contact.isFavorite) "Remove from important people" else "Mark as important",
                        tint = if (contact.isFavorite) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

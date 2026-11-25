package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobBannerCard
import com.example.ui.components.ContactActionCard
import com.example.ui.components.KinoraAvatar
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.theme.SoftPeach
import com.example.ui.theme.WarmCoral
import com.example.utils.ContactActionsHelper
import com.example.utils.ImportedPhoneContact
import com.example.viewmodel.KinoraDashboardUiState
import com.example.viewmodel.PeopleFilter

@Composable
fun PeopleScreen(
    state: KinoraDashboardUiState,
    onAddContact: () -> Unit,
    onImportContacts: (List<Pair<String, String>>) -> Unit,
    onOpenContact: (String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onMessageContact: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onMarkContacted: (ContactEntity) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(PeopleFilter.ALL) }
    var showImportConsentDialog by remember { mutableStateOf(false) }
    var phoneContactsList by remember { mutableStateOf<List<ImportedPhoneContact>?>(null) }
    var selectedPhoneKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            phoneContactsList = ContactActionsHelper.querySelectedPhoneContacts(context)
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("My People", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            text = "${state.contacts.size} meaningful connections",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showImportConsentDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("import_phone_contacts_button")
                    ) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, phone, or relationship...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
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
                    shape = RoundedCornerShape(18.dp)
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PeopleFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SoftPeach,
                                selectedLabelColor = WarmCoral
                            ),
                            modifier = Modifier.testTag("people_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (importantPeople.isNotEmpty() && selectedFilter == PeopleFilter.ALL && searchQuery.isBlank()) {
                item {
                    Column {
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
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(importantPeople, key = { "fav_${it.id}" }) { person ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = SoftPeach.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .width(120.dp)
                                        .clickable { onOpenContact(person.id) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        KinoraAvatar(
                                            name = person.fullName,
                                            photoUri = person.photoUri,
                                            size = 44.dp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = person.fullName.substringBefore(" "),
                                            style = MaterialTheme.typography.titleSmall,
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
                items(filteredContacts, key = { it.id }) { contact ->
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

            item {
                Spacer(modifier = Modifier.height(4.dp))
                AdMobBannerCard()
            }
        }

        FloatingActionButton(
            onClick = onAddContact,
            containerColor = WarmCoral,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_contact_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add contact")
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
                            phoneContactsList = ContactActionsHelper.querySelectedPhoneContacts(context)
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

    phoneContactsList?.let { list ->
        AlertDialog(
            onDismissRequest = {
                phoneContactsList = null
                selectedPhoneKeys = emptySet()
            },
            title = { Text("Select Contacts to Import") },
            text = {
                if (list.isEmpty()) {
                    Text("No phone contacts found on this device.")
                } else {
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(list) { item ->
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
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

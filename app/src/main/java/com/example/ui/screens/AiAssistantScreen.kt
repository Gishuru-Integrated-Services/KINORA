package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.local.SavedAiItemEntity
import com.example.monetization.AdMobBannerCard
import com.example.monetization.AdMobConfig
import com.example.monetization.AdMobManager
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.components.KinoraProfileActions
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.WarmCoral
import com.example.utils.ContactActionsHelper
import com.example.utils.DateFormatHelper
import com.example.viewmodel.ConversationIdeasState
import com.example.viewmodel.KinoraDashboardUiState
import com.example.viewmodel.MessageGenerationState

private val CONVERSATION_CATEGORIES = listOf(
    "Family conversations",
    "Friendly conversations",
    "Checking up on someone",
    "Emotional support",
    "Encouragement",
    "Appreciation",
    "Reconnecting after a long time",
    "Casual conversations",
    "Celebrations",
    "Professional relationships"
)

private val MESSAGE_CATEGORIES = listOf(
    "Good morning",
    "Good night",
    "How are you",
    "Birthday wishes",
    "Thank-you",
    "Appreciation",
    "Encouragement",
    "Congratulations",
    "Get-well-soon",
    "Prayer and goodwill",
    "Holiday greetings",
    "Apology",
    "Reconnection",
    "Condolence",
    "Just checking on you",
    "Special occasion"
)

private val MESSAGE_TONES = listOf(
    "Warm and affectionate",
    "Friendly and casual",
    "Respectful",
    "Emotional and thoughtful",
    "Funny and playful",
    "Professional",
    "Inspirational"
)

private val MESSAGE_LENGTHS = listOf("Short", "Medium", "Long")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    state: KinoraDashboardUiState,
    ideasState: ConversationIdeasState,
    messageState: MessageGenerationState,
    initialSubTab: Int = 0,
    preselectedContactId: String? = null,
    preselectedCategory: String? = null,
    preselectedExtraNote: String? = null,
    navigationNonce: Int = 0,
    onOpenProfile: () -> Unit = {},
    onGenerateIdeas: (ContactEntity?, String, String, String) -> Unit,
    onGenerateMessage: (ContactEntity?, String, String, String, String, String, String) -> Unit,
    onUpdateMessageText: (String) -> Unit,
    onSaveFavorite: (itemType: String, contact: ContactEntity?, category: String, tone: String?, content: String) -> Unit,
    onDeleteFavorite: (String) -> Unit,
    onRewardCredits: (Int) -> Unit,
    onPromptLogAfterExternalSend: (ContactEntity, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var activeTab by remember { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }
    val allRelationships = remember(state.customCategories) {
        DefaultRelationshipCategories.builtIn + state.customCategories.map { it.name }
    }

    var selectedContact by remember(state.contacts) {
        mutableStateOf(state.contacts.firstOrNull { it.id == preselectedContactId })
    }
    var relationship by remember {
        mutableStateOf(selectedContact?.relationshipCategory ?: allRelationships.first())
    }

    // "What Should I Say?" state
    var ideaCategory by remember { mutableStateOf(CONVERSATION_CATEGORIES.first()) }
    var ideaContext by remember { mutableStateOf("") }

    // "Write a Message" state
    var recipientNameInput by remember { mutableStateOf(selectedContact?.fullName.orEmpty()) }
    var messageCategory by remember { mutableStateOf(preselectedCategory ?: MESSAGE_CATEGORIES.first()) }
    var messageTone by remember { mutableStateOf(MESSAGE_TONES.first()) }
    var messageLength by remember { mutableStateOf("Medium") }
    var messageExtraContext by remember { mutableStateOf(preselectedExtraNote.orEmpty()) }

    LaunchedEffect(navigationNonce) {
        if (navigationNonce > 0) {
            activeTab = initialSubTab.coerceIn(0, 2)
            val matched = state.contacts.firstOrNull { it.id == preselectedContactId }
            selectedContact = matched
            if (matched != null) {
                relationship = matched.relationshipCategory
                recipientNameInput = matched.fullName
            }
            if (!preselectedCategory.isNullOrBlank()) {
                messageCategory = preselectedCategory
            }
            if (!preselectedExtraNote.isNullOrBlank()) {
                messageExtraContext = preselectedExtraNote
            }
        }
    }

    var relDropdownIdeas by remember { mutableStateOf(false) }
    var catDropdownIdeas by remember { mutableStateOf(false) }
    var relDropdownMsg by remember { mutableStateOf(false) }
    var catDropdownMsg by remember { mutableStateOf(false) }
    var toneDropdownMsg by remember { mutableStateOf(false) }

    KinoraAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + AI Boost Credits badge
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Communication Assistant",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Thoughtful words crafted with Gemini AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = KinoraAdaptiveTints.peachContainer(),
                            border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stars,
                                    contentDescription = "AI Boost Credits",
                                    tint = WarmCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${state.preferences.aiBonusCredits} Boosts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmCoral,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        KinoraProfileActions(
                            userName = state.preferences.userName,
                            userPhotoUri = state.preferences.userPhotoUri,
                            onOpenProfile = onOpenProfile,
                            showSettingsIcon = false
                        )
                    }
                }
            }

            // Modern Pill Segmented Sub-navigation
            item {
                val tabs = listOf("What to Say", "Write Message", "Saved (${state.savedAiItems.size})")
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabs.forEachIndexed { index, title ->
                            val selected = activeTab == index
                            Surface(
                                shape = RoundedCornerShape(17.dp),
                                color = if (selected) WarmCoral else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .clickable { activeTab = index }
                                    .testTag("ai_subtab_$index")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Contact Picker Strip (shown for Ideas and Message tabs)
            if (activeTab != 2 && state.contacts.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "Who are you reaching out to?",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedContact == null,
                                    onClick = { selectedContact = null },
                                    label = { Text("Anyone") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KinoraAdaptiveTints.peachContainer(),
                                        selectedLabelColor = WarmCoral
                                    )
                                )
                            }
                            items(state.contacts, key = { it.id }) { contact ->
                                FilterChip(
                                    selected = selectedContact?.id == contact.id,
                                    onClick = {
                                        selectedContact = contact
                                        relationship = contact.relationshipCategory
                                        recipientNameInput = contact.fullName
                                    },
                                    label = { Text(contact.fullName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KinoraAdaptiveTints.peachContainer(),
                                        selectedLabelColor = WarmCoral
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // TAB 0: What Should I Say?
            if (activeTab == 0) {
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(KinoraAdaptiveTints.lavenderContainer()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Forum,
                                        contentDescription = null,
                                        tint = SoftLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Conversation Starters",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            ExposedDropdownMenuBox(
                                expanded = relDropdownIdeas,
                                onExpandedChange = { relDropdownIdeas = it }
                            ) {
                                OutlinedTextField(
                                    value = relationship,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Relationship") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = relDropdownIdeas)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = relDropdownIdeas,
                                    onDismissRequest = { relDropdownIdeas = false }
                                ) {
                                    allRelationships.forEach { rel ->
                                        DropdownMenuItem(
                                            text = { Text(rel) },
                                            onClick = {
                                                relationship = rel
                                                relDropdownIdeas = false
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = catDropdownIdeas,
                                onExpandedChange = { catDropdownIdeas = it }
                            ) {
                                OutlinedTextField(
                                    value = ideaCategory,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Conversation category") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = catDropdownIdeas)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = catDropdownIdeas,
                                    onDismissRequest = { catDropdownIdeas = false }
                                ) {
                                    CONVERSATION_CATEGORIES.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat) },
                                            onClick = {
                                                ideaCategory = cat
                                                catDropdownIdeas = false
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = ideaContext,
                                onValueChange = { if (it.length <= 400) ideaContext = it },
                                label = { Text("What's happening in their life? (optional)") },
                                placeholder = { Text("e.g., Just started a new job or recovering from flu") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                shape = RoundedCornerShape(16.dp)
                            )

                            Button(
                                onClick = {
                                    onGenerateIdeas(selectedContact, relationship, ideaCategory, ideaContext)
                                },
                                enabled = ideasState !is ConversationIdeasState.Loading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("generate_ideas_button"),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(
                                    imageVector = if (ideasState is ConversationIdeasState.Success) {
                                        Icons.Rounded.Refresh
                                    } else {
                                        Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (ideasState is ConversationIdeasState.Success) {
                                        "Regenerate Conversation Ideas"
                                    } else {
                                        "Suggest What to Say"
                                    }
                                )
                            }
                        }
                    }
                }

                when (ideasState) {
                    ConversationIdeasState.Idle -> {
                        item {
                            KinoraEmptyCard(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Never draw a blank",
                                subtitle = "Pick a relationship and mood above to get 4 natural, human-sounding conversation starters."
                            )
                        }
                    }

                    ConversationIdeasState.Loading -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Crafting thoughtful conversation ideas...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    is ConversationIdeasState.Error -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = ideasState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            onGenerateIdeas(selectedContact, relationship, ideaCategory, ideaContext)
                                        }
                                    ) {
                                        Text("Try Again")
                                    }
                                }
                            }
                        }
                    }

                    is ConversationIdeasState.Success -> {
                        items(ideasState.ideas) { idea ->
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = KinoraAdaptiveTints.peachContainer()
                                    ) {
                                        Text(
                                            text = idea.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmCoral,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "\"${idea.starter}\"",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = idea.whyItWorks,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                ContactActionsHelper.copyToClipboard(context, "Conversation Idea", idea.starter)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onSaveFavorite(
                                                    "CONVERSATION_IDEA",
                                                    selectedContact,
                                                    ideaCategory,
                                                    null,
                                                    idea.starter
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Save")
                                        }
                                        Button(
                                            onClick = {
                                                messageExtraContext = "Build on this idea: ${idea.starter}".take(400)
                                                activeTab = 1
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Text("Draft Text")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TAB 1: Write a Message for Me
            if (activeTab == 1) {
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
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(KinoraAdaptiveTints.peachContainer()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = WarmCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Write a Message for Me", style = MaterialTheme.typography.titleMedium)
                            }

                            OutlinedTextField(
                                value = recipientNameInput,
                                onValueChange = { if (it.length <= 80) recipientNameInput = it },
                                label = { Text("Recipient name / nickname") },
                                placeholder = { Text("e.g., Mom, David, Aunt Sarah") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("message_recipient_input"),
                                shape = RoundedCornerShape(16.dp)
                            )

                            ExposedDropdownMenuBox(
                                expanded = relDropdownMsg,
                                onExpandedChange = { relDropdownMsg = it }
                            ) {
                                OutlinedTextField(
                                    value = relationship,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Your relationship with them") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = relDropdownMsg)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = relDropdownMsg,
                                    onDismissRequest = { relDropdownMsg = false }
                                ) {
                                    allRelationships.forEach { rel ->
                                        DropdownMenuItem(
                                            text = { Text(rel) },
                                            onClick = {
                                                relationship = rel
                                                relDropdownMsg = false
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = catDropdownMsg,
                                onExpandedChange = { catDropdownMsg = it }
                            ) {
                                OutlinedTextField(
                                    value = messageCategory,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Message category") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = catDropdownMsg)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = catDropdownMsg,
                                    onDismissRequest = { catDropdownMsg = false }
                                ) {
                                    MESSAGE_CATEGORIES.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat) },
                                            onClick = {
                                                messageCategory = cat
                                                catDropdownMsg = false
                                            }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = toneDropdownMsg,
                                onExpandedChange = { toneDropdownMsg = it }
                            ) {
                                OutlinedTextField(
                                    value = messageTone,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Preferred tone") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = toneDropdownMsg)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = toneDropdownMsg,
                                    onDismissRequest = { toneDropdownMsg = false }
                                ) {
                                    MESSAGE_TONES.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t) },
                                            onClick = {
                                                messageTone = t
                                                toneDropdownMsg = false
                                            }
                                        )
                                    }
                                }
                            }

                            Column {
                                Text("Message length", style = MaterialTheme.typography.labelLarge)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MESSAGE_LENGTHS.forEach { len ->
                                        FilterChip(
                                            selected = messageLength == len,
                                            onClick = { messageLength = len },
                                            label = { Text(len) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = KinoraAdaptiveTints.peachContainer(),
                                                selectedLabelColor = WarmCoral
                                            )
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = messageExtraContext,
                                onValueChange = { if (it.length <= 400) messageExtraContext = it },
                                label = { Text("Personal details or shared memory (optional)") },
                                placeholder = { Text("e.g., Thank them for Sunday dinner or mention their new puppy") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            )

                            Button(
                                onClick = {
                                    onGenerateMessage(
                                        selectedContact,
                                        recipientNameInput,
                                        relationship,
                                        messageCategory,
                                        messageTone,
                                        messageLength,
                                        messageExtraContext
                                    )
                                },
                                enabled = messageState !is MessageGenerationState.Loading &&
                                    messageState !is MessageGenerationState.Streaming,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("generate_message_button"),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (messageState is MessageGenerationState.Success) {
                                        "Regenerate Message"
                                    } else {
                                        "Write Thoughtful Message"
                                    }
                                )
                            }
                        }
                    }
                }

                when (messageState) {
                    MessageGenerationState.Idle -> Unit
                    MessageGenerationState.Loading -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Writing a heartfelt message...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    is MessageGenerationState.Streaming -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.5.dp, WarmCoral)
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = "Writing...",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmCoral
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = messageState.text,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            }
                        }
                    }

                    is MessageGenerationState.Error -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = messageState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = {
                                            onGenerateMessage(
                                                selectedContact,
                                                recipientNameInput,
                                                relationship,
                                                messageCategory,
                                                messageTone,
                                                messageLength,
                                                messageExtraContext
                                            )
                                        }
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }

                    is MessageGenerationState.Success -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.6f))
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = "Your Draft (Edit freely before sending)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WarmCoral
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = messageState.text,
                                        onValueChange = onUpdateMessageText,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("generated_message_editor"),
                                        minLines = 4,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                ContactActionsHelper.copyToClipboard(context, "KINORA Message", messageState.text)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onSaveFavorite(
                                                    "MESSAGE",
                                                    selectedContact,
                                                    messageCategory,
                                                    messageTone,
                                                    messageState.text
                                                )
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Save")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ContactActionsHelper.shareMessage(context, messageState.text)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Share")
                                        }
                                        Button(
                                            onClick = {
                                                val phone = selectedContact?.phoneNumber.orEmpty()
                                                if (ContactActionsHelper.openWhatsApp(context, phone, messageState.text)) {
                                                    selectedContact?.let { onPromptLogAfterExternalSend(it, CommChannel.WHATSAPP.name) }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = KinoraAdaptiveTints.greenContainer(),
                                                contentColor = SoftGreen
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("WhatsApp")
                                        }
                                        Button(
                                            onClick = {
                                                val phone = selectedContact?.phoneNumber.orEmpty()
                                                if (ContactActionsHelper.openSms(context, phone, messageState.text)) {
                                                    selectedContact?.let { onPromptLogAfterExternalSend(it, CommChannel.SMS.name) }
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("SMS")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "KINORA opens your messaging app with your text pre-filled and never sends messages automatically.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: Saved Favourites
            if (activeTab == 2) {
                if (state.savedAiItems.isEmpty()) {
                    item {
                        KinoraEmptyCard(
                            icon = Icons.Rounded.BookmarkAdd,
                            title = "No saved drafts yet",
                            subtitle = "Save favourite conversation ideas or messages so they are ready whenever you need them."
                        )
                    }
                } else {
                    items(state.savedAiItems, key = { it.id }) { item ->
                        SavedAiFavoriteCard(
                            item = item,
                            onCopy = {
                                ContactActionsHelper.copyToClipboard(context, "Saved KINORA Draft", item.content)
                            },
                            onShare = {
                                ContactActionsHelper.shareMessage(context, item.content)
                            },
                            onDelete = { onDeleteFavorite(item.id) }
                        )
                    }
                }
            }

            // Voluntary Rewarded Ad Boost Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = KinoraAdaptiveTints.amberContainer().copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(SoftAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = SoftAmber)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voluntary AI Boost (+5 Credits)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (AdMobConfig.isTestMode) {
                                    "Optional AdMob rewarded test ad — supports KINORA."
                                } else {
                                    "Watch an optional short ad to unlock extra AI message boosts."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                AdMobManager.showRewardedAd(
                                    activity = activity,
                                    onRewardEarned = { onRewardCredits(5) },
                                    onUnavailable = { reason -> onShowMessage(reason) }
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("rewarded_ad_button")
                        ) {
                            Text("Watch")
                        }
                    }
                }
            }

            // Non-intrusive bottom banner ad
            item {
                AdMobBannerCard()
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedAiFavoriteCard(
    item: SavedAiItemEntity,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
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
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = RoundedCornerShape(50), color = KinoraAdaptiveTints.peachContainer()) {
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmCoral,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (!item.tone.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(50), color = KinoraAdaptiveTints.lavenderContainer()) {
                            Text(
                                text = item.tone,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftLavender,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete saved draft")
                }
            }
            if (!item.contactName.isNullOrBlank()) {
                Text(
                    text = "For ${item.contactName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = item.content, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = DateFormatHelper.formatShortDate(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCopy, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                    OutlinedButton(onClick = onShare, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

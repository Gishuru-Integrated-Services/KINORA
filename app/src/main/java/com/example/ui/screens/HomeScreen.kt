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
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MailOutline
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ContactEntity
import com.example.data.local.SpecialOccasionEntity
import com.example.monetization.AdMobBannerCard
import com.example.ui.components.ContactActionCard
import com.example.ui.components.KinoraAmbientBox
import com.example.ui.components.KinoraEmptyCard
import com.example.ui.components.KinoraProfileActions
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.KinoraAdaptiveTints
import com.example.ui.theme.SoftAmber
import com.example.ui.theme.SoftApricot
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SoftRose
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
    onOpenOccasions: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenContact: (String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onMessageContact: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onMarkContacted: (ContactEntity) -> Unit,
    onCompleteChallenge: () -> Unit,
    onWriteOccasionWish: (SpecialOccasionEntity) -> Unit
) {
    val greeting = DateFormatHelper.greetingForCurrentHour()
    val displayName = state.preferences.userName.takeIf { it.isNotBlank() } ?: "Friend"
    val peopleToConnect = if (state.goals.dueContacts.isNotEmpty()) {
        state.goals.dueContacts
    } else {
        state.contacts.take(5)
    }

    KinoraAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Brand Bar ("kinora.") + Top-right Avatar & Bell with coral dot
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        fontFamily = FrauncesFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 27.sp,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                ) {
                                    append("kinora")
                                }
                                withStyle(
                                    SpanStyle(
                                        fontFamily = FrauncesFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 29.sp,
                                        color = WarmCoral
                                    )
                                ) {
                                    append(".")
                                }
                            },
                            modifier = Modifier.testTag("home_brand_wordmark")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KinoraProfileActions(
                                userName = state.preferences.userName,
                                userPhotoUri = state.preferences.userPhotoUri,
                                onOpenProfile = onOpenProfile,
                                showSettingsIcon = false
                            )
                            Box {
                                Surface(
                                    onClick = onViewReminders,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .testTag("home_bell_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = "View Reminders",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                if (state.goals.dueContacts.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 6.dp, end = 6.dp)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(WarmCoral)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Two-line Editorial Fraunces Greeting
                    Text(
                        text = "$greeting,\n$displayName",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 34.sp,
                            lineHeight = 40.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Here's what's happening today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = WarmCoral.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // 2. Signature 2-Column Pastel Bento Grid (inspired by Screenshot 3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PastelFeatureTile(
                            title = "Reach out",
                            subtitle = if (state.goals.callsDueToday + state.goals.messagesDueToday > 0) {
                                "${state.goals.callsDueToday} calls & ${state.goals.messagesDueToday} msgs due"
                            } else {
                                "Stay close to your circle"
                            },
                            icon = Icons.Rounded.Call,
                            cardContainerColor = KinoraAdaptiveTints.roseContainer(),
                            badgeColor = SoftRose,
                            onClick = onCallSomeone,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_call_someone")
                        )
                        PastelFeatureTile(
                            title = "Reminders",
                            subtitle = if (state.goals.dueContacts.isNotEmpty()) {
                                "${state.goals.dueContacts.size} due to stay on top of"
                            } else {
                                "Stay on top of what matters"
                            },
                            icon = Icons.Rounded.NotificationsActive,
                            cardContainerColor = KinoraAdaptiveTints.apricotContainer(),
                            badgeColor = SoftApricot,
                            onClick = onViewReminders,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_view_reminders")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PastelFeatureTile(
                            title = "Craft\nmessage",
                            subtitle = "Send warm words with Gemini",
                            icon = Icons.Rounded.MailOutline,
                            cardContainerColor = KinoraAdaptiveTints.peachContainer(),
                            badgeColor = WarmCoral,
                            onClick = { onGenerateMessage(peopleToConnect.firstOrNull()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_generate_message")
                        )
                        PastelFeatureTile(
                            title = "Daily spark",
                            subtitle = "Refresh today's gentle recap",
                            icon = Icons.Rounded.AutoAwesome,
                            cardContainerColor = KinoraAdaptiveTints.lavenderContainer(),
                            badgeColor = SoftLavender,
                            onClick = onRefreshDailySuggestion,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_daily_spark")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PastelFeatureTile(
                            title = "Occasions",
                            subtitle = if (state.goals.birthdaysTodayOrSoon > 0) {
                                "${state.goals.birthdaysTodayOrSoon} celebrations coming soon"
                            } else {
                                "Track birthdays & milestones"
                            },
                            icon = Icons.Rounded.Cake,
                            cardContainerColor = KinoraAdaptiveTints.greenContainer(),
                            badgeColor = SoftGreen,
                            onClick = onOpenOccasions,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_occasions")
                        )
                        PastelFeatureTile(
                            title = "Add person",
                            subtitle = "Save someone who matters",
                            icon = Icons.Rounded.PersonAdd,
                            cardContainerColor = KinoraAdaptiveTints.amberContainer(),
                            badgeColor = SoftAmber,
                            onClick = onAddContact,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_contact")
                        )
                    }
                }
            }

            // 3. Smart Daily Suggestion (Gemini AI Spotlight)
            item {
                val sparkBg = KinoraAdaptiveTints.peachContainer()
                val sparkSurface = MaterialTheme.colorScheme.surface
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, WarmCoral.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp,
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(sparkBg, sparkSurface)
                                )
                            )
                            .drawBehind {
                                drawCircle(
                                    color = WarmCoral.copy(alpha = 0.08f),
                                    radius = size.width * 0.35f,
                                    center = Offset(size.width * 0.92f, size.height * 0.15f)
                                )
                            }
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = WarmCoral.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Gemini AI suggestion",
                                        tint = WarmCoral,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Smart Daily Suggestion",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = WarmCoral,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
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
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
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

            // 4. Today's Connection Challenge
            state.dailyChallenge?.let { challenge ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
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
                                    color = KinoraAdaptiveTints.amberContainer()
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
                                            color = SoftAmber,
                                            fontWeight = FontWeight.SemiBold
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
                                    shape = RoundedCornerShape(16.dp),
                                    color = KinoraAdaptiveTints.greenContainer()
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
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SoftGreen)
                                ) {
                                    Text("Mark Challenge Completed", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Upcoming Occasions Strip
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
                                    shape = RoundedCornerShape(22.dp),
                                    color = KinoraAdaptiveTints.lavenderContainer(),
                                    border = BorderStroke(1.dp, SoftLavender.copy(alpha = 0.22f)),
                                    modifier = Modifier.width(214.dp)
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

            // 6. People to Connect With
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

            item {
                Spacer(modifier = Modifier.height(6.dp))
                AdMobBannerCard()
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun PastelFeatureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    cardContainerColor: Color,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 152.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = cardContainerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 18.sp,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

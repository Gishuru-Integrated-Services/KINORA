package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.withTransaction
import com.example.data.local.CommChannel
import com.example.data.local.ContactEntity
import com.example.data.local.DefaultRelationshipCategories
import com.example.data.local.KinoraDatabase
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.CloudBackupRepository
import com.example.data.remote.KinoraAiService
import com.example.data.remote.configureAppCheck
import com.example.data.repository.KinoraRepository
import com.example.monetization.AdMobManager
import com.example.notifications.KinoraNotificationHelper
import com.example.ui.components.AddEditContactDialog
import com.example.ui.components.AddOccasionDialog
import com.example.ui.components.KinoraBottomNavBar
import com.example.ui.components.KinoraTab
import com.example.ui.components.LogCommunicationDialog
import com.example.ui.components.SmartFollowUpDialog
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.ContactDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.theme.KinoraTheme
import com.example.utils.ContactActionsHelper
import com.example.viewmodel.KinoraViewModel

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory Firebase App Check initialization before any Firebase/AI/ViewModel calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        AdMobManager.initialize(this)
        KinoraNotificationHelper.ensureChannels(this)
        KinoraNotificationHelper.schedulePeriodicReminderWork(this)

        val appContext = applicationContext
        val database = KinoraDatabase.getInstance(appContext)
        val repository = KinoraRepository(
            contactDao = database.contactDao(),
            logDao = database.communicationLogDao(),
            occasionDao = database.specialOccasionDao(),
            savedAiDao = database.savedAiDao(),
            customCategoryDao = database.customCategoryDao(),
            dailyChallengeDao = database.dailyChallengeDao(),
            runInTransaction = { block -> database.withTransaction { block() } }
        )
        val preferencesRepository = UserPreferencesRepository(appContext)
        val aiService = KinoraAiService()
        val cloudBackupRepository = CloudBackupRepository(appContext)

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KinoraViewModel(
                    repository = repository,
                    preferencesRepository = preferencesRepository,
                    aiService = aiService,
                    cloudBackupRepository = cloudBackupRepository,
                    scheduleContactAlarm = { contact ->
                        KinoraNotificationHelper.scheduleContactAlarm(appContext, contact)
                    },
                    cancelContactAlarm = { contactId ->
                        KinoraNotificationHelper.cancelContactAlarm(appContext, contactId)
                    }
                ) as T
            }
        }

        setContent {
            val viewModel: KinoraViewModel = viewModel(factory = factory)
            val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
            val dailySuggestionState by viewModel.dailySuggestionState.collectAsStateWithLifecycle()
            val conversationIdeasState by viewModel.conversationIdeasState.collectAsStateWithLifecycle()
            val messageGenerationState by viewModel.messageGenerationState.collectAsStateWithLifecycle()
            val smartFollowUpState by viewModel.smartFollowUpState.collectAsStateWithLifecycle()
            val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
            val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
            val exportedJson by viewModel.exportedJson.collectAsStateWithLifecycle()

            val darkTheme = when (dashboardState.preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KinoraTheme(darkTheme = darkTheme) {
                if (!dashboardState.preferences.onboardingCompleted) {
                    OnboardingScreen(
                        onComplete = { userName ->
                            viewModel.completeOnboarding(userName)
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route
                    val snackbarHostState = remember { SnackbarHostState() }

                    var showAddEditContact by remember { mutableStateOf(false) }
                    var editingContact by remember { mutableStateOf<ContactEntity?>(null) }
                    var showAddOccasion by remember { mutableStateOf(false) }
                    var logTargetContact by remember { mutableStateOf<ContactEntity?>(null) }
                    var logInitialChannel by remember { mutableStateOf(CommChannel.PHONE_CALL.name) }

                    // AI Assistant deep-link parameters
                    var aiInitialTab by remember { mutableIntStateOf(0) }
                    var aiPreselectedContactId by remember { mutableStateOf<String?>(null) }
                    var aiPreselectedCategory by remember { mutableStateOf<String?>(null) }
                    var aiPreselectedNote by remember { mutableStateOf<String?>(null) }
                    var aiNavNonce by remember { mutableIntStateOf(0) }

                    LaunchedEffect(snackbarMsg) {
                        val msg = snackbarMsg
                        if (!msg.isNullOrBlank()) {
                            snackbarHostState.showSnackbar(msg)
                            viewModel.clearSnackbar()
                        }
                    }

                    val openAiAssistant: (Int, ContactEntity?, String?, String?) -> Unit =
                        { subTab, contact, category, extraNote ->
                            aiInitialTab = subTab
                            aiPreselectedContactId = contact?.id
                            aiPreselectedCategory = category
                            aiPreselectedNote = extraNote
                            aiNavNonce++
                            navController.navigate(KinoraTab.AI.route) {
                                popUpTo(KinoraTab.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }

                    val initiateCall: (ContactEntity) -> Unit = { contact ->
                        if (ContactActionsHelper.openDialer(this@MainActivity, contact.phoneNumber)) {
                            logTargetContact = contact
                            logInitialChannel = CommChannel.PHONE_CALL.name
                        }
                    }

                    val initiateMessage: (ContactEntity) -> Unit = { contact ->
                        val launched = if (contact.preferredChannel == CommChannel.WHATSAPP.name) {
                            ContactActionsHelper.openWhatsApp(this@MainActivity, contact.phoneNumber, "")
                        } else {
                            ContactActionsHelper.openSms(this@MainActivity, contact.phoneNumber, "")
                        }
                        if (launched) {
                            logTargetContact = contact
                            logInitialChannel = contact.preferredChannel
                        }
                    }

                    val openProfile: () -> Unit = {
                        AdMobManager.showInterstitialIfEligible(this@MainActivity)
                        navController.navigate(KinoraTab.PROFILE.route) {
                            popUpTo(KinoraTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    val showBottomBar = currentRoute != null && !currentRoute.startsWith("kinora_contact/")
                    val allCategories = remember(dashboardState.customCategories) {
                        DefaultRelationshipCategories.builtIn + dashboardState.customCategories.map { it.name }
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets.statusBars,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (showBottomBar) {
                                KinoraBottomNavBar(
                                    currentRoute = currentRoute,
                                    dueCount = dashboardState.goals.dueContacts.size,
                                    onSelectTab = { tab ->
                                        if (tab == KinoraTab.REMINDERS || tab == KinoraTab.PROFILE) {
                                            AdMobManager.showInterstitialIfEligible(this@MainActivity)
                                        }
                                        navController.navigate(tab.route) {
                                            popUpTo(KinoraTab.HOME.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onAddClick = {
                                        editingContact = null
                                        showAddEditContact = true
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = KinoraTab.HOME.route
                            ) {
                                composable(KinoraTab.HOME.route) {
                                    HomeScreen(
                                        state = dashboardState,
                                        dailySuggestionState = dailySuggestionState,
                                        onRefreshDailySuggestion = { viewModel.refreshDailySuggestion() },
                                        onAddContact = {
                                            editingContact = null
                                            showAddEditContact = true
                                        },
                                        onCallSomeone = {
                                            val candidate = dashboardState.goals.dueContacts.firstOrNull()
                                                ?: dashboardState.contacts.firstOrNull()
                                            if (candidate != null) {
                                                initiateCall(candidate)
                                            } else {
                                                editingContact = null
                                                showAddEditContact = true
                                            }
                                        },
                                        onGenerateMessage = { contact ->
                                            openAiAssistant(1, contact, null, null)
                                        },
                                        onViewReminders = {
                                            navController.navigate(KinoraTab.REMINDERS.route) {
                                                popUpTo(KinoraTab.HOME.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onOpenOccasions = {
                                            navController.navigate(KinoraTab.REMINDERS.route) {
                                                popUpTo(KinoraTab.HOME.route) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        onOpenProfile = openProfile,
                                        onOpenContact = { id ->
                                            navController.navigate("kinora_contact/$id")
                                        },
                                        onCallContact = initiateCall,
                                        onMessageContact = initiateMessage,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onMarkContacted = { contact ->
                                            logTargetContact = contact
                                            logInitialChannel = contact.preferredChannel
                                        },
                                        onCompleteChallenge = viewModel::completeDailyChallenge,
                                        onWriteOccasionWish = { occasion ->
                                            val linked = dashboardState.contacts.firstOrNull { it.id == occasion.contactId }
                                            openAiAssistant(
                                                1,
                                                linked,
                                                "Birthday wishes",
                                                "Occasion: ${occasion.title}"
                                            )
                                        }
                                    )
                                }

                                composable(KinoraTab.PEOPLE.route) {
                                    PeopleScreen(
                                        state = dashboardState,
                                        onAddContact = {
                                            editingContact = null
                                            showAddEditContact = true
                                        },
                                        onImportContacts = viewModel::importPhoneContacts,
                                        onOpenProfile = openProfile,
                                        onOpenContact = { id ->
                                            navController.navigate("kinora_contact/$id")
                                        },
                                        onCallContact = initiateCall,
                                        onMessageContact = initiateMessage,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onMarkContacted = { contact ->
                                            logTargetContact = contact
                                            logInitialChannel = contact.preferredChannel
                                        }
                                    )
                                }

                                composable(KinoraTab.REMINDERS.route) {
                                    RemindersScreen(
                                        state = dashboardState,
                                        onSnooze = viewModel::snoozeReminder,
                                        onReschedule = viewModel::rescheduleReminder,
                                        onMarkDone = { contact ->
                                            logTargetContact = contact
                                            logInitialChannel = contact.preferredChannel
                                        },
                                        onCall = initiateCall,
                                        onMessage = initiateMessage,
                                        onAddOccasion = { showAddOccasion = true },
                                        onAddContact = {
                                            editingContact = null
                                            showAddEditContact = true
                                        },
                                        onDeleteOccasion = viewModel::deleteOccasion,
                                        onWriteOccasionWish = { occasion ->
                                            val linked = dashboardState.contacts.firstOrNull { it.id == occasion.contactId }
                                            val category = if (occasion.occasionType == "BIRTHDAY") "Birthday wishes" else "Special occasion"
                                            openAiAssistant(1, linked, category, "Occasion: ${occasion.title}")
                                        },
                                        onOpenProfile = openProfile,
                                        onOpenContact = { id ->
                                            navController.navigate("kinora_contact/$id")
                                        }
                                    )
                                }

                                composable(KinoraTab.AI.route) {
                                    AiAssistantScreen(
                                        state = dashboardState,
                                        ideasState = conversationIdeasState,
                                        messageState = messageGenerationState,
                                        initialSubTab = aiInitialTab,
                                        preselectedContactId = aiPreselectedContactId,
                                        preselectedCategory = aiPreselectedCategory,
                                        preselectedExtraNote = aiPreselectedNote,
                                        navigationNonce = aiNavNonce,
                                        onOpenProfile = openProfile,
                                        onGenerateIdeas = viewModel::generateConversationStarters,
                                        onGenerateMessage = viewModel::generateMessage,
                                        onUpdateMessageText = viewModel::updateGeneratedMessageText,
                                        onSaveFavorite = viewModel::saveFavoriteAiItem,
                                        onDeleteFavorite = viewModel::deleteFavoriteAiItem,
                                        onRewardCredits = viewModel::rewardAiBonusCredits,
                                        onPromptLogAfterExternalSend = { contact, channel ->
                                            logTargetContact = contact
                                            logInitialChannel = channel
                                        },
                                        onShowMessage = viewModel::showMessage
                                    )
                                }

                                composable(KinoraTab.PROFILE.route) {
                                    ProfileScreen(
                                        state = dashboardState,
                                        cloudSyncState = cloudSyncState,
                                        exportedJson = exportedJson,
                                        cloudBackupRepository = cloudBackupRepository,
                                        onBack = { navController.popBackStack() },
                                        onUpdateProfile = viewModel::updateProfile,
                                        onUpdateNotifications = viewModel::updateNotificationSettings,
                                        onUpdateTheme = viewModel::updateThemeMode,
                                        onUpdateAiPrivacy = viewModel::updateAiPrivacy,
                                        onExportData = viewModel::exportData,
                                        onClearExportedJson = viewModel::clearExportedJson,
                                        onBackupCloud = viewModel::backupToCloudNow,
                                        onRestoreCloud = viewModel::restoreFromCloudNow,
                                        onDeleteAllData = viewModel::deleteAllUserData,
                                        onShowMessage = viewModel::showMessage
                                    )
                                }

                                composable(
                                    route = "kinora_contact/{contactId}",
                                    arguments = listOf(navArgument("contactId") { type = NavType.StringType })
                                ) { entry ->
                                    val contactId = entry.arguments?.getString("contactId").orEmpty()
                                    val contact by viewModel.observeContact(contactId)
                                        .collectAsStateWithLifecycle(initialValue = null)
                                    val logs by viewModel.observeLogsForContact(contactId)
                                        .collectAsStateWithLifecycle(initialValue = emptyList())

                                    ContactDetailScreen(
                                        contact = contact,
                                        logs = logs,
                                        onBack = { navController.popBackStack() },
                                        onEdit = { toEdit ->
                                            editingContact = toEdit
                                            showAddEditContact = true
                                        },
                                        onDelete = { id ->
                                            viewModel.deleteContact(id)
                                            navController.popBackStack()
                                        },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onToggleNotifications = viewModel::toggleContactNotifications,
                                        onCall = initiateCall,
                                        onSms = { c ->
                                            if (ContactActionsHelper.openSms(this@MainActivity, c.phoneNumber, "")) {
                                                logTargetContact = c
                                                logInitialChannel = CommChannel.SMS.name
                                            }
                                        },
                                        onWhatsApp = { c ->
                                            if (ContactActionsHelper.openWhatsApp(this@MainActivity, c.phoneNumber, "")) {
                                                logTargetContact = c
                                                logInitialChannel = CommChannel.WHATSAPP.name
                                            }
                                        },
                                        onMarkContacted = { c ->
                                            logTargetContact = c
                                            logInitialChannel = c.preferredChannel
                                        },
                                        onOpenAiIdeas = { c ->
                                            openAiAssistant(0, c, null, null)
                                        },
                                        onOpenAiMessage = { c ->
                                            openAiAssistant(1, c, null, null)
                                        },
                                        onMarkFollowUpDone = viewModel::markFollowUpDone
                                    )
                                }
                            }
                        }
                    }

                    // Global Modals
                    if (showAddEditContact) {
                        AddEditContactDialog(
                            initialContact = editingContact,
                            availableCategories = allCategories,
                            defaultReminderMinutes = dashboardState.preferences.defaultReminderTimeMinutes,
                            onDismiss = {
                                showAddEditContact = false
                                editingContact = null
                            },
                            onAddCustomCategory = viewModel::addCustomCategory,
                            onSave = { contact ->
                                viewModel.saveContact(contact)
                                showAddEditContact = false
                                editingContact = null
                            }
                        )
                    }

                    if (showAddOccasion) {
                        AddOccasionDialog(
                            contacts = dashboardState.contacts,
                            onDismiss = { showAddOccasion = false },
                            onSave = { occasion ->
                                viewModel.saveOccasion(occasion)
                                showAddOccasion = false
                            }
                        )
                    }

                    logTargetContact?.let { target ->
                        LogCommunicationDialog(
                            contact = target,
                            initialChannel = logInitialChannel,
                            onDismiss = { logTargetContact = null },
                            onConfirm = { channel, notes, askSmartFollowUp ->
                                viewModel.recordCommunication(
                                    contact = target,
                                    channel = channel,
                                    notes = notes,
                                    requestSmartFollowUp = askSmartFollowUp
                                )
                                logTargetContact = null
                            }
                        )
                    }

                    SmartFollowUpDialog(
                        state = smartFollowUpState,
                        onDismiss = viewModel::dismissSmartFollowUp,
                        onSchedule = { contact, days, followUpNote ->
                            viewModel.acceptSmartFollowUp(contact, days, followUpNote)
                        }
                    )
                }
            }
        }
    }
}

package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.local.CommunicationLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.SavedAiItemEntity
import com.example.data.local.SpecialOccasionEntity
import com.example.data.local.UserPreferences
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Keep
@IgnoreExtraProperties
data class SyncedContact(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val relationshipCategory: String = "",
    val location: String = "",
    val preferredChannel: String = "PHONE_CALL",
    val preferredTimeMinutes: Long = 1140L,
    val frequency: String = "ONCE_A_WEEK",
    val customIntervalDays: Long = 7L,
    val preferredDaysOfWeek: String = "",
    val personalNotes: String = "",
    val preferredLanguage: String = "English",
    val favorite: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val callReminderEnabled: Boolean = true,
    val messageReminderEnabled: Boolean = true,
    val birthdayMonth: Long = 0L,
    val birthdayDay: Long = 0L,
    val birthdayYear: Long = 0L,
    val lastContactedEpochMs: Long = 0L,
    val nextReminderEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedLog(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val contactId: String = "",
    val contactName: String = "",
    val timestampEpochMs: Long = 0L,
    val channel: String = "PHONE_CALL",
    val notes: String = "",
    val followUpEpochMs: Long = 0L,
    val followUpNote: String = "",
    val followUpDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedOccasion(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val contactId: String = "",
    val contactName: String = "",
    val title: String = "",
    val occasionType: String = "BIRTHDAY",
    val month: Long = 1L,
    val day: Long = 1L,
    val year: Long = 0L,
    val advanceReminderDays: Long = 1L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedAiItem(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = "MESSAGE",
    val contactId: String = "",
    val contactName: String = "",
    val category: String = "",
    val tone: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudBackupSnapshot(
    val contacts: List<ContactEntity>,
    val logs: List<CommunicationLogEntity>,
    val occasions: List<SpecialOccasionEntity>,
    val savedAiItems: List<SavedAiItemEntity>
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google before using cloud backup.")
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val existing = auth.currentUser
        if (existing != null) {
            onAuthSuccess(existing)
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) onAuthSuccess(user) else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun signInWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val activity = context as? Activity
                    ?: throw IllegalStateException("Sign-in requires an Activity context.")
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val user = result.user
                    if (user != null) {
                        onAuthSuccess(user)
                    } else {
                        onAuthError("Sign-in succeeded but user profile was unavailable.")
                    }
                } else {
                    onAuthError("Unexpected credential type returned.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    onComplete()
                }
            }
        }
    }

    suspend fun backupAllToCloud(
        preferences: UserPreferences,
        contacts: List<ContactEntity>,
        logs: List<CommunicationLogEntity>,
        occasions: List<SpecialOccasionEntity>,
        savedAiItems: List<SavedAiItemEntity>
    ): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)
            currentPath = userDocRef.path

            val existingUserSnap = userDocRef.get().await()
            if (existingUserSnap.exists()) {
                userDocRef.update(
                    mapOf(
                        "displayName" to preferences.userName.take(80),
                        "preferredLanguage" to preferences.preferredLanguage.ifBlank { "English" }.take(40),
                        "defaultReminderTimeMinutes" to preferences.defaultReminderTimeMinutes.coerceIn(0, 1439),
                        "themeMode" to preferences.themeMode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDocRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to preferences.userName.take(80),
                        "preferredLanguage" to preferences.preferredLanguage.ifBlank { "English" }.take(40),
                        "defaultReminderTimeMinutes" to preferences.defaultReminderTimeMinutes.coerceIn(0, 1439),
                        "themeMode" to preferences.themeMode.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            contacts.forEach { contact ->
                val docId = sanitizeFirestoreId(contact.id)
                val docRef = userDocRef.collection("contacts").document(docId)
                currentPath = docRef.path
                val existing = docRef.get().await()
                val basePayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "fullName" to contact.fullName.take(80),
                    "phoneNumber" to contact.phoneNumber.take(32),
                    "relationshipCategory" to contact.relationshipCategory.ifBlank { "Other Important People" }.take(50),
                    "location" to contact.location.takeIf { it.isNotBlank() }?.take(80),
                    "preferredChannel" to contact.preferredChannel.take(30),
                    "preferredTimeMinutes" to contact.preferredTimeMinutes.coerceIn(0, 1439),
                    "frequency" to contact.frequency.take(30),
                    "customIntervalDays" to contact.customIntervalDays.coerceIn(1, 365),
                    "preferredDaysOfWeek" to contact.preferredDaysOfWeek.take(30),
                    "personalNotes" to contact.personalNotes.takeIf { it.isNotBlank() }?.take(1000),
                    "preferredLanguage" to contact.preferredLanguage.takeIf { it.isNotBlank() }?.take(40),
                    "favorite" to contact.isFavorite,
                    "notificationsEnabled" to contact.notificationsEnabled,
                    "callReminderEnabled" to contact.callReminderEnabled,
                    "messageReminderEnabled" to contact.messageReminderEnabled,
                    "birthdayMonth" to contact.birthdayMonth.coerceIn(0, 12),
                    "birthdayDay" to contact.birthdayDay.coerceIn(0, 31),
                    "birthdayYear" to contact.birthdayYear.coerceIn(0, 2100),
                    "lastContactedEpochMs" to contact.lastContactedAt.coerceAtLeast(0L),
                    "nextReminderEpochMs" to contact.nextReminderAt.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing.exists()) {
                    basePayload.remove("userId")
                    @Suppress("UNCHECKED_CAST")
                    docRef.update(basePayload.filterValues { it != null } as Map<String, Any>).await()
                } else {
                    basePayload["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    docRef.set(basePayload.filterValues { it != null } as Map<String, Any>).await()
                }
            }

            logs.forEach { log ->
                val docId = sanitizeFirestoreId(log.id)
                val docRef = userDocRef.collection("logs").document(docId)
                currentPath = docRef.path
                val existing = docRef.get().await()
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "contactId" to sanitizeFirestoreId(log.contactId),
                    "contactName" to log.contactName.take(80),
                    "timestampEpochMs" to log.timestamp.coerceAtLeast(0L),
                    "channel" to log.channel.take(30),
                    "notes" to log.notes.takeIf { it.isNotBlank() }?.take(1000),
                    "followUpEpochMs" to log.followUpDate.coerceAtLeast(0L),
                    "followUpNote" to log.followUpNote.takeIf { it.isNotBlank() }?.take(500),
                    "followUpDone" to log.followUpDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing.exists()) {
                    payload.remove("userId")
                    payload.remove("contactId")
                    @Suppress("UNCHECKED_CAST")
                    docRef.update(payload.filterValues { it != null } as Map<String, Any>).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    docRef.set(payload.filterValues { it != null } as Map<String, Any>).await()
                }
            }

            occasions.forEach { occ ->
                val docId = sanitizeFirestoreId(occ.id)
                val docRef = userDocRef.collection("occasions").document(docId)
                currentPath = docRef.path
                val existing = docRef.get().await()
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "contactId" to occ.contactId?.let { sanitizeFirestoreId(it) },
                    "contactName" to occ.contactName.take(80),
                    "title" to occ.title.take(120),
                    "occasionType" to occ.occasionType.take(40),
                    "month" to occ.month.coerceIn(1, 12),
                    "day" to occ.day.coerceIn(1, 31),
                    "year" to occ.year.coerceIn(0, 2100),
                    "advanceReminderDays" to occ.advanceReminderDays.coerceIn(0, 30),
                    "notes" to occ.notes.takeIf { it.isNotBlank() }?.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing.exists()) {
                    payload.remove("userId")
                    @Suppress("UNCHECKED_CAST")
                    docRef.update(payload.filterValues { it != null } as Map<String, Any>).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    docRef.set(payload.filterValues { it != null } as Map<String, Any>).await()
                }
            }

            savedAiItems.forEach { item ->
                val docId = sanitizeFirestoreId(item.id)
                val docRef = userDocRef.collection("saved_ai").document(docId)
                currentPath = docRef.path
                val existing = docRef.get().await()
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "itemType" to item.itemType.take(40),
                    "contactId" to item.contactId?.let { sanitizeFirestoreId(it) },
                    "contactName" to item.contactName?.takeIf { it.isNotBlank() }?.take(80),
                    "category" to item.category.take(60),
                    "tone" to item.tone?.takeIf { it.isNotBlank() }?.take(60),
                    "content" to item.content.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existing.exists()) {
                    payload.remove("userId")
                    payload.remove("itemType")
                    @Suppress("UNCHECKED_CAST")
                    docRef.update(payload.filterValues { it != null } as Map<String, Any>).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    @Suppress("UNCHECKED_CAST")
                    docRef.set(payload.filterValues { it != null } as Map<String, Any>).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloud(): Result<CloudBackupSnapshot> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)

            currentPath = "${userDocRef.path}/contacts"
            val contactsSnap = userDocRef.collection("contacts").get().await()
            val contacts = contactsSnap.toObjects(
                SyncedContact::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { sc ->
                ContactEntity(
                    id = sc.id,
                    fullName = sc.fullName,
                    phoneNumber = sc.phoneNumber,
                    relationshipCategory = sc.relationshipCategory,
                    location = sc.location,
                    preferredChannel = sc.preferredChannel,
                    preferredTimeMinutes = sc.preferredTimeMinutes.toInt(),
                    frequency = sc.frequency,
                    customIntervalDays = sc.customIntervalDays.toInt(),
                    preferredDaysOfWeek = sc.preferredDaysOfWeek,
                    personalNotes = sc.personalNotes,
                    preferredLanguage = sc.preferredLanguage,
                    isFavorite = sc.favorite,
                    notificationsEnabled = sc.notificationsEnabled,
                    callReminderEnabled = sc.callReminderEnabled,
                    messageReminderEnabled = sc.messageReminderEnabled,
                    birthdayMonth = sc.birthdayMonth.toInt(),
                    birthdayDay = sc.birthdayDay.toInt(),
                    birthdayYear = sc.birthdayYear.toInt(),
                    lastContactedAt = sc.lastContactedEpochMs,
                    nextReminderAt = sc.nextReminderEpochMs,
                    createdAt = sc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAt = sc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            currentPath = "${userDocRef.path}/logs"
            val logsSnap = userDocRef.collection("logs").get().await()
            val logs = logsSnap.toObjects(
                SyncedLog::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { sl ->
                CommunicationLogEntity(
                    id = sl.id,
                    contactId = sl.contactId,
                    contactName = sl.contactName,
                    timestamp = sl.timestampEpochMs,
                    channel = sl.channel,
                    notes = sl.notes,
                    followUpDate = sl.followUpEpochMs,
                    followUpNote = sl.followUpNote,
                    followUpDone = sl.followUpDone,
                    createdAt = sl.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            currentPath = "${userDocRef.path}/occasions"
            val occasionsSnap = userDocRef.collection("occasions").get().await()
            val occasions = occasionsSnap.toObjects(
                SyncedOccasion::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { so ->
                SpecialOccasionEntity(
                    id = so.id,
                    contactId = so.contactId.takeIf { it.isNotBlank() },
                    contactName = so.contactName,
                    title = so.title,
                    occasionType = so.occasionType,
                    month = so.month.toInt(),
                    day = so.day.toInt(),
                    year = so.year.toInt(),
                    advanceReminderDays = so.advanceReminderDays.toInt(),
                    notes = so.notes,
                    createdAt = so.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            currentPath = "${userDocRef.path}/saved_ai"
            val aiSnap = userDocRef.collection("saved_ai").get().await()
            val aiItems = aiSnap.toObjects(
                SyncedAiItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { sa ->
                SavedAiItemEntity(
                    id = sa.id,
                    itemType = sa.itemType,
                    contactId = sa.contactId.takeIf { it.isNotBlank() },
                    contactName = sa.contactName.takeIf { it.isNotBlank() },
                    category = sa.category,
                    tone = sa.tone.takeIf { it.isNotBlank() },
                    content = sa.content,
                    createdAt = sa.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }

            Result.success(CloudBackupSnapshot(contacts, logs, occasions, aiItems))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(): Result<Unit> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)
            for (sub in listOf("contacts", "logs", "occasions", "saved_ai")) {
                currentPath = "${userDocRef.path}/$sub"
                val snap = userDocRef.collection(sub).get().await()
                snap.documents.forEach { it.reference.delete().await() }
            }
            currentPath = userDocRef.path
            userDocRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }

    private fun sanitizeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }.take(120)
    }
}

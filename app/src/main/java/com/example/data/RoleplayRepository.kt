package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AgeVerificationUtils
import com.example.model.AiCharacterEntry
import com.example.model.ChatMessage
import com.example.model.ContentMode
import com.example.model.PersonalSettings
import com.example.model.RoleplaySession
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RoleplayRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "userId cannot be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users")
                .document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveBirthDateAndMode(
        birthYear: Int,
        birthMonth: Int,
        birthDay: Int,
        requestedMode: ContentMode
    ): Result<ContentMode> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(AgeVerificationUtils.isValidBirthDate(birthYear, birthMonth, birthDay)) {
                "Tanggal lahir tidak valid."
            }
            val isAdult = AgeVerificationUtils.isAdult(birthYear, birthMonth, birthDay)
            val effectiveMode = if (requestedMode == ContentMode.NSFW && isAdult) {
                ContentMode.NSFW
            } else {
                ContentMode.NON_NSFW
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "birthYear" to birthYear.toLong(),
                        "birthMonth" to birthMonth.toLong(),
                        "birthDay" to birthDay.toLong(),
                        "contentMode" to effectiveMode.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "birthYear" to birthYear.toLong(),
                        "birthMonth" to birthMonth.toLong(),
                        "birthDay" to birthDay.toLong(),
                        "contentMode" to effectiveMode.key,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(effectiveMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateContentMode(
        requestedMode: ContentMode,
        existingProfile: UserProfile?
    ): Result<ContentMode> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(existingProfile != null && existingProfile.hasBirthDate) {
                "Silakan masukkan tanggal lahir terlebih dahulu untuk verifikasi umur."
            }
            if (requestedMode == ContentMode.NSFW && !existingProfile.isVerifiedAdult) {
                return Result.failure(
                    IllegalStateException("Usia Anda di bawah 18 tahun. Mode terkunci di Mode Non-NSFW.")
                )
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "contentMode" to requestedMode.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(requestedMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePersonalSettings(userId: String): Flow<PersonalSettings> = flow {
        require(userId.isNotBlank()) { "userId cannot be blank" }
        val path = "users/$userId/preferences/personal_ai"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("preferences")
                .document("personal_ai")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PersonalSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: PersonalSettings(userId = userId)
                    } else {
                        PersonalSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePersonalSettings(
        settings: PersonalSettings,
        isVerifiedAdult: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/personal_ai"
        return try {
            val uid = requireUserId()
            val safeTemp = settings.temperature.coerceIn(0.2, 1.5)
            val safeLimit = settings.historyTurnLimit.coerceIn(0L, 200L)
            val safeNsfwIntelligence = if (isVerifiedAdult) settings.nsfwIntelligence.trim() else ""

            val docRef = db.collection("users")
                .document(uid)
                .collection("preferences")
                .document("personal_ai")
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "personalIntelligenceEnabled" to settings.personalIntelligenceEnabled,
                        "personalMemory" to settings.personalMemory.trim(),
                        "nonNsfwIntelligence" to settings.nonNsfwIntelligence.trim(),
                        "nsfwIntelligence" to safeNsfwIntelligence,
                        "dialogueGuidelines" to settings.dialogueGuidelines.trim(),
                        "dialoguePov" to settings.resolvedPov.key,
                        "responseLength" to settings.resolvedLength.key,
                        "dialogueTone" to settings.resolvedTone.key,
                        "temperature" to safeTemp,
                        "historyTurnLimit" to safeLimit,
                        "showQuickDialogueHints" to settings.showQuickDialogueHints,
                        "autoScrollStreaming" to settings.autoScrollStreaming,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "personalIntelligenceEnabled" to settings.personalIntelligenceEnabled,
                        "personalMemory" to settings.personalMemory.trim(),
                        "nonNsfwIntelligence" to settings.nonNsfwIntelligence.trim(),
                        "nsfwIntelligence" to safeNsfwIntelligence,
                        "dialogueGuidelines" to settings.dialogueGuidelines.trim(),
                        "dialoguePov" to settings.resolvedPov.key,
                        "responseLength" to settings.resolvedLength.key,
                        "dialogueTone" to settings.resolvedTone.key,
                        "temperature" to safeTemp,
                        "historyTurnLimit" to safeLimit,
                        "showQuickDialogueHints" to settings.showQuickDialogueHints,
                        "autoScrollStreaming" to settings.autoScrollStreaming,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeSessions(userId: String): Flow<List<RoleplaySession>> = flow {
        require(userId.isNotBlank()) { "userId cannot be blank" }
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("sessions")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoleplaySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> = flow {
        require(userId.isNotBlank() && sessionId.isNotBlank()) { "userId and sessionId cannot be blank" }
        val path = "users/$userId/sessions/$sessionId/messages"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("sessions")
                .document(sessionId)
                .collection("messages")
                .orderBy("sequenceNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(
        aiName: String,
        personality: String,
        scenario: String,
        userName: String,
        genre: String,
        countryName: String = "Indonesia",
        countryFlag: String = "🇮🇩",
        currency: String = "IDR (Rp)",
        multiCharacterMode: Boolean = false,
        extraAiCharacters: List<AiCharacterEntry> = emptyList(),
        sideCharactersEnabled: Boolean = true,
        npcBots: List<AiCharacterEntry> = emptyList()
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val cleanAiName = aiName.trim()
            val cleanPersonality = personality.trim()
            val cleanScenario = scenario.trim()
            val cleanUserName = userName.trim()
            val cleanGenre = genre.trim().ifEmpty { "Fantasi" }
            val cleanCountry = countryName.trim().ifEmpty { "Indonesia" }.take(100)
            val cleanFlag = countryFlag.trim().ifEmpty { "🇮🇩" }.take(32)
            val cleanCurrency = currency.trim().ifEmpty { "IDR (Rp)" }.take(80)
            val cleanExtras = if (multiCharacterMode) {
                extraAiCharacters
                    .mapNotNull { entry ->
                        val name = entry.name.trim()
                        if (name.isEmpty()) null else AiCharacterEntry(name = name, role = entry.role.trim())
                    }
                    .take(9)
            } else {
                emptyList()
            }
            val cleanNpcBots = npcBots
                .mapNotNull { entry ->
                    val name = entry.name.trim()
                    if (name.isEmpty()) null else AiCharacterEntry(name = name, role = entry.role.trim())
                }
                .take(12)

            require(cleanAiName.isNotEmpty()) { "Nama karakter AI wajib diisi." }
            require(cleanPersonality.isNotEmpty()) { "Sifat & latar belakang wajib diisi." }
            require(cleanScenario.isNotEmpty()) { "Skenario awal wajib diisi." }
            require(cleanUserName.isNotEmpty()) { "Nama pengguna wajib diisi." }
            if (multiCharacterMode) {
                require(cleanExtras.isNotEmpty()) {
                    "Mode Multi Karakter memerlukan minimal 2 karakter AI (1 utama + minimal 1 tambahan)."
                }
            }

            val docRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "aiName" to cleanAiName,
                "personality" to cleanPersonality,
                "scenario" to cleanScenario,
                "userName" to cleanUserName,
                "genre" to cleanGenre,
                "countryName" to cleanCountry,
                "countryFlag" to cleanFlag,
                "currency" to cleanCurrency,
                "multiCharacterMode" to multiCharacterMode,
                "extraAiCharacters" to cleanExtras.map { mapOf("name" to it.name, "role" to it.role) },
                "sideCharactersEnabled" to sideCharactersEnabled,
                "npcBots" to cleanNpcBots.map { mapOf("name" to it.name, "role" to it.role) },
                "sessionMemory" to "",
                "lastMessagePreview" to cleanScenario.take(280),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSessionPersona(
        sessionId: String,
        aiName: String,
        personality: String,
        scenario: String,
        userName: String,
        genre: String,
        countryName: String = "Indonesia",
        countryFlag: String = "🇮🇩",
        currency: String = "IDR (Rp)",
        multiCharacterMode: Boolean = false,
        extraAiCharacters: List<AiCharacterEntry> = emptyList(),
        sideCharactersEnabled: Boolean = true,
        npcBots: List<AiCharacterEntry> = emptyList()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID tidak boleh kosong." }

            val cleanAiName = aiName.trim()
            val cleanPersonality = personality.trim()
            val cleanScenario = scenario.trim()
            val cleanUserName = userName.trim()
            val cleanGenre = genre.trim().ifEmpty { "Fantasi" }
            val cleanCountry = countryName.trim().ifEmpty { "Indonesia" }.take(100)
            val cleanFlag = countryFlag.trim().ifEmpty { "🇮🇩" }.take(32)
            val cleanCurrency = currency.trim().ifEmpty { "IDR (Rp)" }.take(80)
            val cleanExtras = if (multiCharacterMode) {
                extraAiCharacters
                    .mapNotNull { entry ->
                        val name = entry.name.trim()
                        if (name.isEmpty()) null else AiCharacterEntry(name = name, role = entry.role.trim())
                    }
                    .take(9)
            } else {
                emptyList()
            }
            val cleanNpcBots = npcBots
                .mapNotNull { entry ->
                    val name = entry.name.trim()
                    if (name.isEmpty()) null else AiCharacterEntry(name = name, role = entry.role.trim())
                }
                .take(12)

            require(cleanAiName.isNotEmpty()) { "Nama karakter AI wajib diisi." }
            require(cleanPersonality.isNotEmpty()) { "Sifat & latar belakang wajib diisi." }
            require(cleanScenario.isNotEmpty()) { "Skenario awal wajib diisi." }
            require(cleanUserName.isNotEmpty()) { "Nama pengguna wajib diisi." }
            if (multiCharacterMode) {
                require(cleanExtras.isNotEmpty()) {
                    "Mode Multi Karakter memerlukan minimal 2 karakter AI (1 utama + minimal 1 tambahan)."
                }
            }

            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "aiName" to cleanAiName,
                    "personality" to cleanPersonality,
                    "scenario" to cleanScenario,
                    "userName" to cleanUserName,
                    "genre" to cleanGenre,
                    "countryName" to cleanCountry,
                    "countryFlag" to cleanFlag,
                    "currency" to cleanCurrency,
                    "multiCharacterMode" to multiCharacterMode,
                    "extraAiCharacters" to cleanExtras.map { mapOf("name" to it.name, "role" to it.role) },
                    "sideCharactersEnabled" to sideCharactersEnabled,
                    "npcBots" to cleanNpcBots.map { mapOf("name" to it.name, "role" to it.role) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNpcBots(
        sessionId: String,
        npcBots: List<AiCharacterEntry>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID tidak boleh kosong." }
            val cleanNpcBots = npcBots
                .mapNotNull { entry ->
                    val name = entry.name.trim()
                    if (name.isEmpty()) null else AiCharacterEntry(name = name, role = entry.role.trim())
                }
                .take(12)

            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "npcBots" to cleanNpcBots.map { mapOf("name" to it.name, "role" to it.role) },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSessionMemory(
        sessionId: String,
        sessionMemory: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID tidak boleh kosong." }
            val cleanMemory = sessionMemory.trim().take(8000)

            val docRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "sessionMemory" to cleanMemory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        sessionId: String,
        role: String,
        text: String,
        sequenceNumber: Long
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID tidak boleh kosong." }
            require(role == "user" || role == "model") { "Role harus 'user' atau 'model'." }
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Teks pesan tidak boleh kosong." }
            require(sequenceNumber in 0L..1_000_000L) { "Sequence number di luar batas." }

            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document()
            docPath = msgRef.path

            val msgPayload = mapOf(
                "userId" to uid,
                "sessionId" to sessionId,
                "role" to role,
                "text" to cleanText,
                "sequenceNumber" to sequenceNumber,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(msgPayload).await()

            sessionRef.update(
                mapOf(
                    "lastMessagePreview" to cleanText.replace("\n", " ").take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMessageText(
        sessionId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank() && messageId.isNotBlank())
            val cleanText = newText.trim()
            require(cleanText.isNotEmpty())

            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document(messageId)
            docPath = msgRef.path

            msgRef.update(
                mapOf(
                    "text" to cleanText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            sessionRef.update(
                mapOf(
                    "lastMessagePreview" to cleanText.replace("\n", " ").take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = sessionRef.path

            val messagesSnapshot = sessionRef.collection("messages").get().await()
            val docs = messagesSnapshot.documents
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            sessionRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun editUserMessageAndTrimFollowing(
        sessionId: String,
        messageId: String,
        newText: String,
        sequenceNumber: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank() && messageId.isNotBlank())
            val cleanText = newText.trim()
            require(cleanText.isNotEmpty()) { "Pesan tidak boleh kosong." }

            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document(messageId)
            docPath = msgRef.path

            val followingSnapshot = sessionRef.collection("messages")
                .whereGreaterThan("sequenceNumber", sequenceNumber)
                .get()
                .await()

            msgRef.update(
                mapOf(
                    "text" to cleanText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val followingDocs = followingSnapshot.documents
            for (chunk in followingDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            sessionRef.update(
                mapOf(
                    "lastMessagePreview" to cleanText.replace("\n", " ").take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun trimMessagesFromSequence(
        sessionId: String,
        fromSequenceExclusive: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = "${sessionRef.path}/messages"

            val toDelete = sessionRef.collection("messages")
                .whereGreaterThan("sequenceNumber", fromSequenceExclusive)
                .get()
                .await()

            for (chunk in toDelete.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearSessionMessages(
        sessionId: String,
        fallbackPreview: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            docPath = "${sessionRef.path}/messages"

            val messagesSnapshot = sessionRef.collection("messages").get().await()
            for (chunk in messagesSnapshot.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            sessionRef.update(
                mapOf(
                    "lastMessagePreview" to fallbackPreview.replace("\n", " ").take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(
        sessionId: String,
        messageId: String,
        fallbackPreview: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank() && messageId.isNotBlank()) {
                "Session ID dan Message ID tidak boleh kosong."
            }

            val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
            val msgRef = sessionRef.collection("messages").document(messageId)
            docPath = msgRef.path

            msgRef.delete().await()

            val latestRemaining = sessionRef.collection("messages")
                .orderBy("sequenceNumber", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
                ?.getString("text")
                ?.takeIf { it.isNotBlank() }
                ?: fallbackPreview

            sessionRef.update(
                mapOf(
                    "lastMessagePreview" to latestRemaining.replace("\n", " ").take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

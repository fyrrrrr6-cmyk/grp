package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiRoleplayEngine
import com.example.data.RoleplayRepository
import com.example.model.AgeVerificationUtils
import com.example.model.AiCharacterEntry
import com.example.model.AiModelOption
import com.example.model.ChatMessage
import com.example.model.ContentMode
import com.example.model.NpcMessageCodec
import com.example.model.OpeningDialogueMode
import com.example.model.PersonalSettings
import com.example.model.RoleplaySession
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface StreamingUiState {
    data object Idle : StreamingUiState
    data object Thinking : StreamingUiState
    data class Streaming(val partialText: String) : StreamingUiState
    data class Error(val message: String) : StreamingUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoleplayViewModel(
    private val repository: RoleplayRepository,
    private val aiEngine: GeminiRoleplayEngine,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "RoleplayVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private sealed interface StopSaveTarget {
        val sessionId: String
        val isNpcTurn: Boolean
        val npcName: String
        val npcRole: String

        data class NewMessage(
            override val sessionId: String,
            val sequenceNumber: Long,
            override val isNpcTurn: Boolean = false,
            override val npcName: String = "",
            override val npcRole: String = ""
        ) : StopSaveTarget

        data class UpdateExisting(
            override val sessionId: String,
            val messageId: String,
            override val isNpcTurn: Boolean = false,
            override val npcName: String = "",
            override val npcRole: String = "",
            val prefixTextToPreserve: String = ""
        ) : StopSaveTarget
    }

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _selectedModel = MutableStateFlow(AiModelOption.HYDROGEN)
    val selectedModel: StateFlow<AiModelOption> = _selectedModel.asStateFlow()

    private val _streamingState = MutableStateFlow<StreamingUiState>(StreamingUiState.Idle)
    val streamingState: StateFlow<StreamingUiState> = _streamingState.asStateFlow()

    private val _activeStreamingNpcLabel = MutableStateFlow<String?>(null)
    val activeStreamingNpcLabel: StateFlow<String?> = _activeStreamingNpcLabel.asStateFlow()

    private val _regeneratingMessageId = MutableStateFlow<String?>(null)
    val regeneratingMessageId: StateFlow<String?> = _regeneratingMessageId.asStateFlow()

    private val _userNotice = MutableStateFlow<String?>(null)
    val userNotice: StateFlow<String?> = _userNotice.asStateFlow()

    private val _isSummarizingMemory = MutableStateFlow(false)
    val isSummarizingMemory: StateFlow<Boolean> = _isSummarizingMemory.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var pendingStopSaveTarget: StopSaveTarget? = null

    private val isGenerating: Boolean
        get() = _streamingState.value is StreamingUiState.Thinking ||
            _streamingState.value is StreamingUiState.Streaming

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat profil verifikasi umur."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val currentContentMode: ContentMode
        get() = (userProfileState.value as? UiState.Success)?.data?.resolvedContentMode
            ?: ContentMode.NON_NSFW

    val personalSettingsState: StateFlow<PersonalSettings> =
        repository.observePersonalSettings(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing personal settings", error)
                emit(PersonalSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = PersonalSettings(userId = currentUserId)
            )

    private val currentPersonalSettings: PersonalSettings
        get() = personalSettingsState.value

    val sessionsState: StateFlow<UiState<List<RoleplaySession>>> =
        repository.observeSessions(currentUserId)
            .map<List<RoleplaySession>, UiState<List<RoleplaySession>>> { sessions ->
                if (_activeSessionId.value != null && sessions.none { it.id == _activeSessionId.value }) {
                    _activeSessionId.value = null
                }
                UiState.Success(sessions)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing sessions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar skenario."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeSessionId
            .flatMapLatest { sessionId ->
                if (sessionId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(currentUserId, sessionId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing messages", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat percakapan."))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun selectSession(sessionId: String) {
        if (_activeSessionId.value != sessionId) {
            activeGenerationJob?.cancel()
            activeGenerationJob = null
            pendingStopSaveTarget = null
            _regeneratingMessageId.value = null
            _activeStreamingNpcLabel.value = null
            _activeSessionId.value = sessionId
            _streamingState.value = StreamingUiState.Idle
        }
    }

    fun returnToHome() {
        stopGeneration()
        _regeneratingMessageId.value = null
        _activeStreamingNpcLabel.value = null
        _activeSessionId.value = null
        _streamingState.value = StreamingUiState.Idle
    }

    fun selectModel(option: AiModelOption) {
        _selectedModel.value = option
    }

    fun dismissNotice() {
        _userNotice.value = null
    }

    fun dismissStreamingError() {
        if (_streamingState.value is StreamingUiState.Error) {
            _regeneratingMessageId.value = null
            _activeStreamingNpcLabel.value = null
            _streamingState.value = StreamingUiState.Idle
        }
    }

    fun stopGeneration() {
        val currentStreaming = _streamingState.value
        val saveTarget = pendingStopSaveTarget
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        _activeStreamingNpcLabel.value = null
        _streamingState.value = StreamingUiState.Idle

        if (currentStreaming is StreamingUiState.Streaming &&
            currentStreaming.partialText.isNotBlank() &&
            saveTarget != null
        ) {
            val rawPartial = currentStreaming.partialText.trim()
            val finalPartial = if (saveTarget.isNpcTurn) {
                NpcMessageCodec.normalizeModelOutput(
                    rawOutput = rawPartial,
                    fallbackName = saveTarget.npcName,
                    fallbackRole = saveTarget.npcRole
                )
            } else if (saveTarget is StopSaveTarget.UpdateExisting && saveTarget.prefixTextToPreserve.isNotBlank()) {
                if (rawPartial.startsWith(saveTarget.prefixTextToPreserve)) {
                    rawPartial
                } else {
                    "${saveTarget.prefixTextToPreserve}\n\n$rawPartial"
                }
            } else {
                rawPartial
            }
            if (finalPartial.isNotBlank()) {
                viewModelScope.launch {
                    when (saveTarget) {
                        is StopSaveTarget.NewMessage -> {
                            repository.addMessage(
                                sessionId = saveTarget.sessionId,
                                role = "model",
                                text = finalPartial,
                                sequenceNumber = saveTarget.sequenceNumber
                            )
                        }
                        is StopSaveTarget.UpdateExisting -> {
                            repository.updateMessageText(
                                sessionId = saveTarget.sessionId,
                                messageId = saveTarget.messageId,
                                newText = finalPartial
                            )
                        }
                    }
                }
            }
        }
    }

    fun saveBirthDateAndContentMode(
        birthYear: Int,
        birthMonth: Int,
        birthDay: Int,
        requestedMode: ContentMode
    ) {
        viewModelScope.launch {
            if (!AgeVerificationUtils.isValidBirthDate(birthYear, birthMonth, birthDay)) {
                _userNotice.value = "Tanggal lahir tidak valid."
                return@launch
            }
            val age = AgeVerificationUtils.calculateAgeYears(birthYear, birthMonth, birthDay)
            val result = repository.saveBirthDateAndMode(
                birthYear = birthYear,
                birthMonth = birthMonth,
                birthDay = birthDay,
                requestedMode = requestedMode
            )
            result.onSuccess { effectiveMode ->
                _userNotice.value = if (age < 18) {
                    "Usia terdeteksi $age tahun (<18). Mode dikunci ke Non-NSFW."
                } else if (effectiveMode == ContentMode.NSFW) {
                    "Verifikasi 18+ berhasil ($age tahun). Mode NSFW (18+) diaktifkan."
                } else {
                    "Tanggal lahir disimpan ($age tahun). Mode Non-NSFW aktif."
                }
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal menyimpan verifikasi umur."
            }
        }
    }

    fun switchContentMode(requestedMode: ContentMode) {
        val currentProfile = (userProfileState.value as? UiState.Success)?.data
        if (currentProfile == null || !currentProfile.hasBirthDate) {
            _userNotice.value = "Masukkan tanggal lahir terlebih dahulu untuk verifikasi umur."
            return
        }
        if (requestedMode == ContentMode.NSFW && !currentProfile.isVerifiedAdult) {
            _userNotice.value = "Usia Anda di bawah 18 tahun. Hanya Mode Non-NSFW yang tersedia."
            return
        }
        viewModelScope.launch {
            val result = repository.updateContentMode(requestedMode, currentProfile)
            result.onSuccess { mode ->
                _userNotice.value = "Beralih ke ${mode.label}."
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal mengubah mode konten."
            }
        }
    }

    fun savePersonalSettings(settings: PersonalSettings) {
        val isAdult = (userProfileState.value as? UiState.Success)?.data?.isVerifiedAdult == true
        viewModelScope.launch {
            val result = repository.savePersonalSettings(
                settings = settings,
                isVerifiedAdult = isAdult
            )
            result.onSuccess {
                _userNotice.value = "Pengaturan kecerdasan personal & petunjuk dialog disimpan."
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal menyimpan pengaturan."
            }
        }
    }

    fun createSession(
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
        npcBots: List<AiCharacterEntry> = emptyList(),
        openingMode: OpeningDialogueMode = OpeningDialogueMode.AUTO_AI,
        customOpeningDialogue: String = ""
    ) {
        activeGenerationJob?.cancel()
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        _activeStreamingNpcLabel.value = null
        activeGenerationJob = viewModelScope.launch {
            val result = repository.createSession(
                aiName = aiName,
                personality = personality,
                scenario = scenario,
                userName = userName,
                genre = genre,
                countryName = countryName,
                countryFlag = countryFlag,
                currency = currency,
                multiCharacterMode = multiCharacterMode,
                extraAiCharacters = extraAiCharacters,
                sideCharactersEnabled = true,
                npcBots = npcBots
            )
            result.onSuccess { newSessionId ->
                _activeSessionId.value = newSessionId
                when (openingMode) {
                    OpeningDialogueMode.AUTO_AI -> {
                        val tempSession = RoleplaySession(
                            id = newSessionId,
                            userId = currentUserId,
                            aiName = aiName.trim(),
                            personality = personality.trim(),
                            scenario = scenario.trim(),
                            userName = userName.trim(),
                            genre = genre.trim().ifEmpty { "Fantasi" },
                            countryName = countryName.trim().ifEmpty { "Indonesia" },
                            countryFlag = countryFlag.trim().ifEmpty { "🇮🇩" },
                            currency = currency.trim().ifEmpty { "IDR (Rp)" },
                            multiCharacterMode = multiCharacterMode,
                            extraAiCharacters = extraAiCharacters,
                            sideCharactersEnabled = true,
                            npcBots = npcBots
                        )
                        generateOpeningMessage(tempSession)
                    }
                    OpeningDialogueMode.CUSTOM -> {
                        val opening = customOpeningDialogue.trim()
                        if (opening.isNotEmpty()) {
                            repository.addMessage(
                                sessionId = newSessionId,
                                role = "model",
                                text = opening,
                                sequenceNumber = 1L
                            ).onFailure { err ->
                                _userNotice.value = err.localizedMessage ?: "Gagal menyimpan dialog awal."
                            }
                        }
                    }
                    OpeningDialogueMode.NONE -> Unit
                }
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal membuat skenario baru."
            }
        }
    }

    fun updateSessionPersona(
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
    ) {
        viewModelScope.launch {
            val result = repository.updateSessionPersona(
                sessionId = sessionId,
                aiName = aiName,
                personality = personality,
                scenario = scenario,
                userName = userName,
                genre = genre,
                countryName = countryName,
                countryFlag = countryFlag,
                currency = currency,
                multiCharacterMode = multiCharacterMode,
                extraAiCharacters = extraAiCharacters,
                sideCharactersEnabled = true,
                npcBots = npcBots
            )
            result.onSuccess {
                _userNotice.value = "Persona & skenario diperbarui."
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal memperbarui persona."
            }
        }
    }

    fun deleteSession(sessionId: String) {
        if (_activeSessionId.value == sessionId) {
            activeGenerationJob?.cancel()
            activeGenerationJob = null
            pendingStopSaveTarget = null
            _regeneratingMessageId.value = null
            _activeStreamingNpcLabel.value = null
            _streamingState.value = StreamingUiState.Idle
        }
        viewModelScope.launch {
            val result = repository.deleteSession(sessionId)
            result.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal menghapus skenario."
            }
        }
    }

    private suspend fun generateOpeningMessage(session: RoleplaySession) {
        pendingStopSaveTarget = StopSaveTarget.NewMessage(session.id, 1L)
        _streamingState.value = StreamingUiState.Thinking
        try {
            val openingText = aiEngine.streamOpeningScene(
                session = session,
                selectedModel = _selectedModel.value,
                contentMode = currentContentMode,
                personalSettings = currentPersonalSettings,
                onStreamChunk = { partial ->
                    if (partial.isNotBlank()) {
                        _streamingState.value = StreamingUiState.Streaming(partial)
                    }
                }
            )
            if (openingText.isNotBlank()) {
                val saveRes = repository.addMessage(
                    sessionId = session.id,
                    role = "model",
                    text = openingText,
                    sequenceNumber = 1L
                )
                saveRes.onFailure { err ->
                    _userNotice.value = err.localizedMessage ?: "Gagal menyimpan pesan pembuka."
                }
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Idle
            } else {
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Opening scene timed out", e)
            pendingStopSaveTarget = null
            _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Opening scene failed", e)
            pendingStopSaveTarget = null
            _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
        }
    }

    fun sendMessage(rawText: String, activeSession: RoleplaySession) {
        val text = rawText.trim()
        if (text.isEmpty() || isGenerating) {
            return
        }

        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        val nextUserSeq = (currentMessages.maxOfOrNull { it.sequenceNumber } ?: 0L) + 1L
        val nextModelSeq = nextUserSeq + 1L

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        activeGenerationJob = viewModelScope.launch {
            val saveUserResult = repository.addMessage(
                sessionId = activeSession.id,
                role = "user",
                text = text,
                sequenceNumber = nextUserSeq
            )
            if (saveUserResult.isFailure) {
                _userNotice.value = saveUserResult.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim pesan."
                return@launch
            }

            pendingStopSaveTarget = StopSaveTarget.NewMessage(activeSession.id, nextModelSeq)
            _streamingState.value = StreamingUiState.Thinking
            try {
                val replyText = aiEngine.streamRoleplayReply(
                    session = activeSession,
                    historyMessages = currentMessages,
                    userInput = text,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode,
                    personalSettings = currentPersonalSettings,
                    onStreamChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _streamingState.value = StreamingUiState.Streaming(partial)
                        }
                    }
                )
                if (replyText.isNotBlank()) {
                    val saveModelResult = repository.addMessage(
                        sessionId = activeSession.id,
                        role = "model",
                        text = replyText,
                        sequenceNumber = nextModelSeq
                    )
                    saveModelResult.onFailure { err ->
                        _userNotice.value = err.localizedMessage ?: "Gagal menyimpan balasan AI."
                    }
                    pendingStopSaveTarget = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Roleplay reply timed out", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Roleplay reply failed", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }

    fun editUserMessageAndRegenerate(
        activeSession: RoleplaySession,
        userMessage: ChatMessage,
        newText: String
    ) {
        val cleanText = newText.trim()
        if (cleanText.isEmpty() || isGenerating) return
        if (userMessage.role != "user") return

        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        val historyBeforeEditedUser = currentMessages.filter {
            it.sequenceNumber < userMessage.sequenceNumber
        }
        val nextModelSeq = userMessage.sequenceNumber + 1L

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        activeGenerationJob = viewModelScope.launch {
            val editResult = repository.editUserMessageAndTrimFollowing(
                sessionId = activeSession.id,
                messageId = userMessage.id,
                newText = cleanText,
                sequenceNumber = userMessage.sequenceNumber
            )
            if (editResult.isFailure) {
                _userNotice.value = editResult.exceptionOrNull()?.localizedMessage
                    ?: "Gagal menyimpan perubahan pesan."
                return@launch
            }

            pendingStopSaveTarget = StopSaveTarget.NewMessage(activeSession.id, nextModelSeq)
            _streamingState.value = StreamingUiState.Thinking
            try {
                val replyText = aiEngine.streamRoleplayReply(
                    session = activeSession,
                    historyMessages = historyBeforeEditedUser,
                    userInput = cleanText,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode,
                    personalSettings = currentPersonalSettings,
                    onStreamChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _streamingState.value = StreamingUiState.Streaming(partial)
                        }
                    }
                )
                if (replyText.isNotBlank()) {
                    repository.addMessage(
                        sessionId = activeSession.id,
                        role = "model",
                        text = replyText,
                        sequenceNumber = nextModelSeq
                    ).onFailure { err ->
                        _userNotice.value = err.localizedMessage ?: "Gagal menyimpan balasan baru."
                    }
                    pendingStopSaveTarget = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Edited message reply timed out", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Edited message reply failed", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }

    fun deleteMessage(
        activeSession: RoleplaySession,
        targetMessage: ChatMessage
    ) {
        if (isGenerating) return
        viewModelScope.launch {
            val result = repository.deleteMessage(
                sessionId = activeSession.id,
                messageId = targetMessage.id,
                fallbackPreview = activeSession.scenario
            )
            result.onSuccess {
                _userNotice.value = "Dialog dihapus."
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal menghapus dialog."
            }
        }
    }

    private fun regenerateFromUserMessage(
        activeSession: RoleplaySession,
        userMessage: ChatMessage
    ) {
        if (isGenerating || userMessage.role != "user") return
        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: return
        val historyBeforeUser = currentMessages.filter {
            it.sequenceNumber < userMessage.sequenceNumber
        }
        val nextModelSeq = userMessage.sequenceNumber + 1L
        val hasFollowingMessages = currentMessages.any {
            it.sequenceNumber > userMessage.sequenceNumber
        }

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        activeGenerationJob = viewModelScope.launch {
            if (hasFollowingMessages) {
                val trimRes = repository.trimMessagesFromSequence(
                    sessionId = activeSession.id,
                    fromSequenceExclusive = userMessage.sequenceNumber
                )
                if (trimRes.isFailure) {
                    _userNotice.value = trimRes.exceptionOrNull()?.localizedMessage
                        ?: "Gagal memangkas pesan setelah dialog ini."
                    return@launch
                }
            }

            pendingStopSaveTarget = StopSaveTarget.NewMessage(activeSession.id, nextModelSeq)
            _streamingState.value = StreamingUiState.Thinking
            try {
                val replyText = aiEngine.streamRoleplayReply(
                    session = activeSession,
                    historyMessages = historyBeforeUser,
                    userInput = userMessage.text,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode,
                    personalSettings = currentPersonalSettings,
                    onStreamChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _streamingState.value = StreamingUiState.Streaming(partial)
                        }
                    }
                )
                if (replyText.isNotBlank()) {
                    repository.addMessage(
                        sessionId = activeSession.id,
                        role = "model",
                        text = replyText,
                        sequenceNumber = nextModelSeq
                    ).onFailure { err ->
                        _userNotice.value = err.localizedMessage ?: "Gagal menyimpan balasan baru."
                    }
                    pendingStopSaveTarget = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Regenerate from user message timed out", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate from user message failed", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }

    fun regenerateMessage(
        activeSession: RoleplaySession,
        targetMessage: ChatMessage
    ) {
        if (isGenerating) return
        if (targetMessage.role == "user") {
            regenerateFromUserMessage(activeSession, targetMessage)
            return
        }
        if (targetMessage.role != "model") return
        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: return
        val priorMessages = currentMessages.filter {
            it.sequenceNumber < targetMessage.sequenceNumber
        }
        val precedingUserMsg = priorMessages.lastOrNull { it.role == "user" }
        val hasFollowingMessages = currentMessages.any {
            it.sequenceNumber > targetMessage.sequenceNumber
        }
        val parsedNpc = NpcMessageCodec.parse(targetMessage.text).npc

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = targetMessage.id
        _activeStreamingNpcLabel.value = parsedNpc?.name?.ifBlank { "Bot NPC" }
        _streamingState.value = StreamingUiState.Thinking
        activeGenerationJob = viewModelScope.launch {
            if (hasFollowingMessages) {
                val trimRes = repository.trimMessagesFromSequence(
                    sessionId = activeSession.id,
                    fromSequenceExclusive = targetMessage.sequenceNumber
                )
                if (trimRes.isFailure) {
                    _regeneratingMessageId.value = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                    _userNotice.value = trimRes.exceptionOrNull()?.localizedMessage
                        ?: "Gagal memangkas pesan setelah giliran ini."
                    return@launch
                }
            }

            pendingStopSaveTarget = StopSaveTarget.UpdateExisting(
                sessionId = activeSession.id,
                messageId = targetMessage.id,
                isNpcTurn = parsedNpc != null,
                npcName = parsedNpc?.name.orEmpty(),
                npcRole = parsedNpc?.role.orEmpty()
            )
            try {
                val replyText = if (parsedNpc != null) {
                    aiEngine.streamNpcBotTurn(
                        session = activeSession,
                        historyMessages = priorMessages,
                        selectedModel = _selectedModel.value,
                        contentMode = currentContentMode,
                        personalSettings = currentPersonalSettings,
                        targetNpcName = parsedNpc.name,
                        targetNpcRole = parsedNpc.role,
                        onStreamChunk = { partial ->
                            if (partial.isNotBlank()) {
                                _streamingState.value = StreamingUiState.Streaming(partial)
                            }
                        }
                    )
                } else if (precedingUserMsg != null) {
                    val historyBeforeUser = priorMessages.filter {
                        it.sequenceNumber < precedingUserMsg.sequenceNumber
                    }
                    aiEngine.streamRoleplayReply(
                        session = activeSession,
                        historyMessages = historyBeforeUser,
                        userInput = precedingUserMsg.text,
                        selectedModel = _selectedModel.value,
                        contentMode = currentContentMode,
                        personalSettings = currentPersonalSettings,
                        onStreamChunk = { partial ->
                            if (partial.isNotBlank()) {
                                _streamingState.value = StreamingUiState.Streaming(partial)
                            }
                        }
                    )
                } else {
                    aiEngine.streamOpeningScene(
                        session = activeSession,
                        selectedModel = _selectedModel.value,
                        contentMode = currentContentMode,
                        personalSettings = currentPersonalSettings,
                        onStreamChunk = { partial ->
                            if (partial.isNotBlank()) {
                                _streamingState.value = StreamingUiState.Streaming(partial)
                            }
                        }
                    )
                }

                if (replyText.isNotBlank()) {
                    repository.updateMessageText(
                        sessionId = activeSession.id,
                        messageId = targetMessage.id,
                        newText = replyText
                    ).onFailure { err ->
                        _userNotice.value = err.localizedMessage ?: "Gagal memperbarui respons."
                    }
                    pendingStopSaveTarget = null
                    _regeneratingMessageId.value = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _regeneratingMessageId.value = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Regenerate message timed out", e)
                pendingStopSaveTarget = null
                _regeneratingMessageId.value = null
                _activeStreamingNpcLabel.value = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                _regeneratingMessageId.value = null
                _activeStreamingNpcLabel.value = null
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate message failed", e)
                pendingStopSaveTarget = null
                _regeneratingMessageId.value = null
                _activeStreamingNpcLabel.value = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }

    fun regenerateLastResponse(activeSession: RoleplaySession) {
        if (isGenerating) return
        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: emptyList()

        if (currentMessages.isEmpty()) {
            activeGenerationJob?.cancel()
            pendingStopSaveTarget = null
            activeGenerationJob = viewModelScope.launch {
                generateOpeningMessage(activeSession)
            }
            return
        }

        val lastMessage = currentMessages.last()
        if (lastMessage.role == "model") {
            regenerateMessage(activeSession, lastMessage)
            return
        }

        val historyBeforeUser = currentMessages.dropLast(1)
        val nextSeq = lastMessage.sequenceNumber + 1L

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = StopSaveTarget.NewMessage(activeSession.id, nextSeq)
        activeGenerationJob = viewModelScope.launch {
            _streamingState.value = StreamingUiState.Thinking
            try {
                val replyText = aiEngine.streamRoleplayReply(
                    session = activeSession,
                    historyMessages = historyBeforeUser,
                    userInput = lastMessage.text,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode,
                    personalSettings = currentPersonalSettings,
                    onStreamChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _streamingState.value = StreamingUiState.Streaming(partial)
                        }
                    }
                )
                if (replyText.isNotBlank()) {
                    repository.addMessage(
                        sessionId = activeSession.id,
                        role = "model",
                        text = replyText,
                        sequenceNumber = nextSeq
                    )
                    pendingStopSaveTarget = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Regenerate timed out", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Regenerate failed", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }

    fun restartConversation(
        activeSession: RoleplaySession,
        autoGenerateOpening: Boolean = true
    ) {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        pendingStopSaveTarget = null
        _regeneratingMessageId.value = null
        _activeStreamingNpcLabel.value = null
        _streamingState.value = StreamingUiState.Idle

        activeGenerationJob = viewModelScope.launch {
            val clearResult = repository.clearSessionMessages(
                sessionId = activeSession.id,
                fallbackPreview = activeSession.scenario
            )
            if (clearResult.isFailure) {
                _userNotice.value = clearResult.exceptionOrNull()?.localizedMessage
                    ?: "Gagal mengulang percakapan."
                return@launch
            }
            if (autoGenerateOpening) {
                generateOpeningMessage(activeSession)
            } else {
                _userNotice.value = "Percakapan dimulai ulang."
            }
        }
    }

    fun saveSessionMemory(sessionId: String, memoryText: String) {
        viewModelScope.launch {
            val result = repository.updateSessionMemory(sessionId, memoryText)
            result.onSuccess {
                _userNotice.value = "Buku memori sesi disimpan."
            }.onFailure { err ->
                _userNotice.value = err.localizedMessage ?: "Gagal menyimpan buku memori sesi."
            }
        }
    }

    fun summarizeSessionMemoryWithAi(
        session: RoleplaySession,
        onResult: (String) -> Unit
    ) {
        if (_isSummarizingMemory.value) return
        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        if (currentMessages.isEmpty()) {
            _userNotice.value = "Belum ada percakapan untuk dirangkum."
            return
        }
        viewModelScope.launch {
            _isSummarizingMemory.value = true
            try {
                val summary = aiEngine.summarizeSessionMemory(
                    session = session,
                    historyMessages = currentMessages,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode
                )
                if (summary.isNotBlank()) {
                    onResult(summary)
                } else {
                    _userNotice.value = "AI tidak menghasilkan ringkasan."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summarize session memory timed out", e)
                _userNotice.value = aiEngine.describeFailure(e, currentContentMode)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summarize session memory failed", e)
                _userNotice.value = aiEngine.describeFailure(e, currentContentMode)
            } finally {
                _isSummarizingMemory.value = false
            }
        }
    }

    fun continueRoleplayTurn(activeSession: RoleplaySession) {
        if (isGenerating) return
        val currentMessages = (messagesState.value as? UiState.Success)?.data ?: emptyList()
        if (currentMessages.isEmpty()) {
            regenerateLastResponse(activeSession)
            return
        }
        val lastMessage = currentMessages.last()
        if (lastMessage.role == "user") {
            regenerateLastResponse(activeSession)
            return
        }

        val nextModelSeq = lastMessage.sequenceNumber + 1L

        activeGenerationJob?.cancel()
        pendingStopSaveTarget = StopSaveTarget.NewMessage(activeSession.id, nextModelSeq)
        activeGenerationJob = viewModelScope.launch {
            _streamingState.value = StreamingUiState.Thinking
            try {
                val replyText = aiEngine.streamContinueRoleplay(
                    session = activeSession,
                    historyMessages = currentMessages,
                    selectedModel = _selectedModel.value,
                    contentMode = currentContentMode,
                    personalSettings = currentPersonalSettings,
                    onStreamChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _streamingState.value = StreamingUiState.Streaming(partial)
                        }
                    }
                )
                if (replyText.isNotBlank()) {
                    repository.addMessage(
                        sessionId = activeSession.id,
                        role = "model",
                        text = replyText,
                        sequenceNumber = nextModelSeq
                    ).onFailure { err ->
                        _userNotice.value = err.localizedMessage ?: "Gagal menyimpan kelanjutan cerita."
                    }
                    pendingStopSaveTarget = null
                    _activeStreamingNpcLabel.value = null
                    _streamingState.value = StreamingUiState.Idle
                } else {
                    pendingStopSaveTarget = null
                    _streamingState.value = StreamingUiState.Error("Model mengembalikan respons kosong.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Continue roleplay timed out", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Continue roleplay failed", e)
                pendingStopSaveTarget = null
                _streamingState.value = StreamingUiState.Error(aiEngine.describeFailure(e, currentContentMode))
            }
        }
    }
}

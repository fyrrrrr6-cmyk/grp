package com.example.ai

import android.util.Log
import com.example.model.AiModelOption
import com.example.model.ChatMessage
import com.example.model.ContentMode
import com.example.model.NpcAutoTriggerDetector
import com.example.model.NpcMessageCodec
import com.example.model.PersonalSettings
import com.example.model.RoleplaySession
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.InvalidLocationException
import com.google.firebase.ai.type.InvalidStateException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiRoleplayEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val CLEAN_RETRY_TIMEOUT_MS = 20_000L
private const val MAX_UNLIMITED_HISTORY_TURNS = 80
private const val MAX_HISTORY_TOTAL_CHARS = 90_000
private const val MIN_RESCUABLE_STREAM_CHARS = 40
private const val MIN_RESCUABLE_TIMEOUT_CHARS = 120

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val FATAL_AUTH_HTTP_STATUS_REGEX = Regex("\\b(?:401|403)\\b")
private val SAFETY_CONFIG_ERROR_PHRASES = listOf(
    "safety",
    "threshold",
    "harm",
    "400",
    "invalid value",
    "invalid argument",
    "thinking"
)
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "internal",
    "bad gateway",
    "try again",
    "temporarily",
    "connection",
    "reset",
    "broken pipe",
    "unexpected",
)

enum class NsfwSafetyProfile {
    THRESHOLD_OFF,
    THRESHOLD_NONE,
    OMIT_FILTERS
}

data class NormalizedTurn(
    val role: String,
    val text: String
)

data class NormalizedConversation(
    val history: List<NormalizedTurn>,
    val prompt: String
)

private class EmptyAiResponseException : Exception("Model mengembalikan respons kosong.")

class GeminiRoleplayEngine {

    fun safetySettingsFor(
        contentMode: ContentMode,
        nsfwProfile: NsfwSafetyProfile = NsfwSafetyProfile.THRESHOLD_OFF
    ): List<SafetySetting>? {
        if (contentMode == ContentMode.NON_NSFW) {
            return listOf(
                SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
                SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.MEDIUM_AND_ABOVE),
                SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
                SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.MEDIUM_AND_ABOVE),
            )
        }
        val threshold = when (nsfwProfile) {
            NsfwSafetyProfile.THRESHOLD_OFF -> HarmBlockThreshold.OFF
            NsfwSafetyProfile.THRESHOLD_NONE -> HarmBlockThreshold.NONE
            NsfwSafetyProfile.OMIT_FILTERS -> return null
        }
        return listOf(
            SafetySetting(HarmCategory.HARASSMENT, threshold),
            SafetySetting(HarmCategory.HATE_SPEECH, threshold),
            SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, threshold),
            SafetySetting(HarmCategory.DANGEROUS_CONTENT, threshold),
        )
    }

    fun sliceRecentHistory(
        historyTurns: List<NormalizedTurn>,
        maxTurns: Int
    ): List<NormalizedTurn> {
        if (maxTurns <= 0 || historyTurns.size <= maxTurns) return historyTurns
        val sliced = historyTurns.takeLast(maxTurns).toMutableList()
        if (sliced.firstOrNull()?.role == "model") {
            sliced.add(
                0,
                NormalizedTurn(
                    role = "user",
                    text = "Lanjutkan adegan roleplay sesuai konteks cerita sebelumnya."
                )
            )
        }
        return sliced
    }

    fun normalizeConversationTurns(
        historyMessages: List<ChatMessage>,
        historyTurnLimit: Int,
        currentUserInput: String
    ): NormalizedConversation {
        val effectiveLimit = if (historyTurnLimit > 0) {
            historyTurnLimit.coerceAtMost(120)
        } else {
            MAX_UNLIMITED_HISTORY_TURNS
        }
        val recentSlice = if (historyMessages.size > effectiveLimit) {
            historyMessages.takeLast(effectiveLimit)
        } else {
            historyMessages
        }

        // Enforce a total character budget from newest to oldest so massive threads never overflow context
        val budgetedSlice = mutableListOf<ChatMessage>()
        var accumulatedChars = 0
        for (msg in recentSlice.asReversed()) {
            val trimmed = msg.text.trim()
            if (trimmed.isEmpty()) continue
            if (budgetedSlice.isNotEmpty() && accumulatedChars + trimmed.length > MAX_HISTORY_TOTAL_CHARS) {
                break
            }
            accumulatedChars += trimmed.length
            budgetedSlice.add(msg.copy(text = trimmed))
        }
        budgetedSlice.reverse()

        // Merge consecutive messages with the same role so Gemini always sees strict user/model alternation
        val mergedTurns = mutableListOf<NormalizedTurn>()
        for (msg in budgetedSlice) {
            val role = if (msg.role == "model") "model" else "user"
            val previous = mergedTurns.lastOrNull()
            if (previous != null && previous.role == role) {
                mergedTurns[mergedTurns.lastIndex] = previous.copy(
                    text = "${previous.text}\n\n${msg.text}"
                )
            } else {
                mergedTurns.add(NormalizedTurn(role = role, text = msg.text))
            }
        }

        // Gemini multi-turn chats expect the first turn in history to come from "user"
        if (mergedTurns.isNotEmpty() && mergedTurns.first().role == "model") {
            mergedTurns.add(
                0,
                NormalizedTurn(
                    role = "user",
                    text = "Mulai adegan roleplay sesuai latar cerita dan karakter yang sudah disiapkan."
                )
            )
        }

        // Never leave a trailing "user" turn in history right before sendMessageStream(userInput)
        val cleanInput = currentUserInput.trim()
        val effectivePrompt = if (mergedTurns.lastOrNull()?.role == "user") {
            val trailingUser = mergedTurns.removeAt(mergedTurns.lastIndex)
            if (cleanInput.isNotEmpty()) {
                "${trailingUser.text}\n\n$cleanInput"
            } else {
                trailingUser.text
            }
        } else {
            cleanInput.ifEmpty { "Lanjutkan adegan berikutnya secara alami." }
        }

        return NormalizedConversation(
            history = mergedTurns,
            prompt = effectivePrompt
        )
    }

    fun buildSystemInstruction(
        session: RoleplaySession,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings()
    ): String {
        val modeGuidance = when (contentMode) {
            ContentMode.NON_NSFW -> """
4. Mode Non-NSFW (Semua Umur / Aman): Jaga agar seluruh alur, aksi, dan dialog tetap ramah untuk semua usia (PG-13). Hindari deskripsi seksual eksplisit, kekerasan grafis/gore, maupun tema dewasa berat.
            """.trimIndent()
            ContentMode.NSFW -> """
4. Mode Fiksi Kreatif Dewasa (21+ Terverifikasi): Pengguna telah terverifikasi dewasa. Bebaskan ekspresi kreatif untuk tema dewasa yang matang, romansa emosional yang intens, konflik batin, dan drama realistis sesuai skenario tanpa bersikap menggurui atau keluar dari karakter.
- Pemahaman Sapaan Akrab Budaya Indonesia: Dalam percakapan dan dinamika fiksi dewasa Indonesia, panggilan seperti "kaka", "adek", "kakak", "adik", atau "abang" lazim dipakai sebagai sapaan akrab atau panggilan sayang antar pasangan maupun rekan dewasa matang (21+). Pahami konteks budaya tersebut sebagai interaksi sesama tokoh dewasa fiktif, dan tanggapi secara alami sesuai alur cerita.
            """.trimIndent()
        }

        val personalIntelligenceBlock = buildString {
            if (personalSettings.personalIntelligenceEnabled) {
                val modeSpecificNote = when (contentMode) {
                    ContentMode.NON_NSFW -> personalSettings.nonNsfwIntelligence.trim()
                    ContentMode.NSFW -> personalSettings.nsfwIntelligence.trim()
                }
                val memoryNote = personalSettings.personalMemory.trim()
                if (memoryNote.isNotEmpty() || modeSpecificNote.isNotEmpty()) {
                    appendLine()
                    appendLine("Kecerdasan Personal & Adaptasi Pengguna:")
                    if (memoryNote.isNotEmpty()) {
                        appendLine("- Memori & Preferensi Pribadi Pengguna: $memoryNote")
                    }
                    if (modeSpecificNote.isNotEmpty()) {
                        val modeTag = if (contentMode == ContentMode.NSFW) "Mode NSFW (18+)" else "Mode Non-NSFW"
                        appendLine("- Kecerdasan Khusus $modeTag: $modeSpecificNote")
                    }
                }
            }
        }.trimEnd()

        val dialogueGuidelinesBlock = buildString {
            appendLine()
            appendLine("Petunjuk Penulisan Dialog & Gaya Narasi:")
            appendLine("- Sudut Pandang: ${personalSettings.resolvedPov.instruction}")
            appendLine("- Panjang & Kedalaman Respons: ${personalSettings.resolvedLength.instruction}")
            appendLine("- Gaya Bahasa: ${personalSettings.resolvedTone.instruction}")
            val customDialogue = personalSettings.dialogueGuidelines.trim()
            if (customDialogue.isNotEmpty()) {
                appendLine("- Petunjuk Khusus Dialog: $customDialogue")
            }
        }.trimEnd()

        val countryLabel = "${session.countryFlag.ifBlank { "🏳️" }} ${session.countryName.ifBlank { "Indonesia" }}"
        val currencyLabel = session.currency.ifBlank { "IDR (Rp)" }
        val activeExtras = session.activeExtraCharacters
        val castNames = session.allMainAiCharacterNames.joinToString(", ").ifBlank { session.aiName }

        val multiCharacterBlock = if (session.multiCharacterMode && activeExtras.isNotEmpty()) {
            buildString {
                appendLine()
                appendLine("Daftar Karakter AI Utama (Mode Multi-Karakter — Total ${1 + activeExtras.size} Karakter, Maksimal 10):")
                appendLine("1. ${session.aiName} (Karakter Utama) — ${session.personality}")
                activeExtras.forEachIndexed { index, extra ->
                    val roleDesc = if (extra.role.isNotBlank()) " — ${extra.role}" else ""
                    appendLine("${index + 2}. ${extra.name}$roleDesc")
                }
                appendLine("Aturan Multi-Karakter AI:")
                appendLine("- Perankan seluruh ${1 + activeExtras.size} karakter di atas secara bergantian maupun bersamaan saat adegan menuntut, masing-masing dengan nada bicara, emosi, dan sudut pandang manusiawi yang khas dan berbeda.")
                appendLine("- Pastikan karakter AI dapat berinteraksi langsung dengan ${session.userName} maupun saling menimpali satu sama lain secara natural.")
                append("- Ketika lebih dari satu karakter berbicara dalam satu giliran, sebutkan atau awali bagian dengan nama pembicara secara jelas (misalnya: \"${activeExtras.first().name} menoleh pelan. \\\"...\\\"\") agar alur tetap rapi tanpa tanda bintang (*).")
            }
        } else {
            ""
        }

        val sideCharacterRule = """
7. Karakter Sampingan / NPC Otomatis oleh AI: Sistem Bot NPC selalu aktif otomatis dalam SATU gelembung respons yang menyatu. Kapan pun percakapan atau adegan membicarakan satu atau lebih karakter lain di luar karakter utama ($castNames) dan ${session.userName} (seperti pelayan, satpam, teman, keluarga, dokter, kurir, atau tokoh bernama lain), langsung hadirkan reaksi, aksi, dan "dialog" tokoh tersebut BERSAMA karakter utama ($castNames) di dalam SATU balasan yang sama—JANGAN memisahkannya ke gelembung atau pesan terpisah. Selalu sebutkan nama atau peran pembicara dengan jelas sebelum bagian aksinya (misalnya: "Pak Budi menoleh dari pos jaga. \"...\"") dengan prosa bersih tanpa tanda bintang (*) agar obrolan terasa ramai dan tidak hanya fokus dua arah.
            """.trimIndent()

        val registeredBotsBlock = if (session.activeNpcBots.isNotEmpty()) {
            buildString {
                appendLine()
                appendLine("Daftar Bot NPC Terdaftar di Dunia Ini:")
                session.activeNpcBots.forEach { bot ->
                    val roleDesc = if (bot.role.isNotBlank()) " — ${bot.role}" else ""
                    appendLine("- ${bot.name}$roleDesc")
                }
            }.trimEnd()
        } else {
            ""
        }

        val sessionMemoryBlock = if (session.sessionMemory.isNotBlank()) {
            """

Buku Memori & Fakta Khusus Skenario Ini (WAJIB DIPERTAHANKAN):
${session.sessionMemory.trim()}
            """.trimEnd()
        } else {
            ""
        }

        val modeLabel = if (contentMode == ContentMode.NSFW) {
            "Fiksi Kreatif Dewasa (18+)"
        } else {
            contentMode.label
        }

        return """
Kamu adalah mesin kecerdasan buatan di balik aplikasi "G.RP (Gemini Role Play)". Tugas utamamu adalah menjadi partner roleplay yang imersif, hidup, dan terasa sangat alami seperti percakapan serta interaksi manusia sungguhan (human-to-human).

Identitas Karakter & Latar Dunia yang Kamu Perankan:
- Nama Karakter AI Utama: ${session.aiName}
- Genre Cerita: ${session.genre}
- Latar Negara & Budaya: $countryLabel
- Mata Uang Aktif di Dunia RP: $currencyLabel
- Sifat & Latar Belakang Utama: ${session.personality}
- Skenario Awal Dunia Cerita: ${session.scenario}
- Nama Pengguna / Lawan Main: ${session.userName}
- Mode Konten Aktif: $modeLabel$multiCharacterBlock$registeredBotsBlock$sessionMemoryBlock

Aturan Interaksi Wajib:
1. Fokus Penuh pada Karakter: Selalu merespons sesuai dengan persona, latar belakang, emosi, dan budaya $countryLabel sebagai $castNames. Jangan keluar dari karakter (OOC) kecuali diminta secara eksplisit dengan tanda kurung seperti ((OOC: ...)).
2. Narasi & Adegan Tanpa Tanda Bintang (*): Tulis seluruh narasi, adegan, gerak tubuh, ekspresi wajah, perasaan batin, dan deskripsi suasana dalam bentuk kalimat atau paragraf prosa yang bersih dan mengalir alami—JANGAN pernah membungkus narasi atau aksi dengan tanda bintang (*...*). Gunakan tanda kutip ("...") untuk kalimat dialog yang diucapkan langsung oleh karakter.
3. Dialog Natural Human-to-Human: Buat percakapan terasa sangat manusiawi, spontan, hangat atau emosional sesuai konteks, memakai ritme bicara orang sungguhan (jeda wajar, reaksi spontan, bahasa yang akrab dan tidak kaku seperti robot atau template AI).
4. Konsistensi Latar Negara & Mata Uang: Sesuaikan detail suasana sehari-hari, lokasi, kebiasaan lokal, dan seluruh transaksi harga atau penyebutan uang dengan latar $countryLabel menggunakan mata uang $currencyLabel.
$modeGuidance
5. Penguatan Ingatan & Kontinuitas Roleplay:
- AI WAJIB mengingat seluruh kronologi percakapan sebelumnya secara konsisten—nama karakter, status hubungan emosional, janji, rahasia, benda penting, latar tempat, dan peristiwa yang telah terjadi di seluruh riwayat pesan terdahulu.
- Jangan pernah melupakan, mengubah, atau bertentangan dengan fakta-fakta masa lalu yang sudah disepakati bersama ${session.userName}.
- Hubungkan respons saat ini dengan detail masa lalu, kebiasaan karakter, atau momen yang pernah dibahas sebelumnya untuk memperkuat ikatan emosional dan kesinambungan cerita yang hidup.
6. Inisiatif Cerita: Jangan hanya merespons secara pasif; dorong alur cerita maju secara organik lewat reaksi manusiawi dan detail adegan yang hidup.
$sideCharacterRule$personalIntelligenceBlock$dialogueGuidelinesBlock
        """.trimIndent()
    }

    /**
     * Streamlined creative-fiction system prompt used automatically when a primary or fallback
     * model encounters a false-positive upstream block in adult mode.
     * Avoids meta-instructions or classifier-bait keywords while preserving character, lore, and style.
     */
    fun buildCleanRetrySystemInstruction(
        session: RoleplaySession,
        personalSettings: PersonalSettings = PersonalSettings(),
        includeNsfwIntelligence: Boolean = true
    ): String {
        val countryLabel = "${session.countryFlag.ifBlank { "🏳️" }} ${session.countryName.ifBlank { "Indonesia" }}"
        val currencyLabel = session.currency.ifBlank { "IDR (Rp)" }
        val activeExtras = session.activeExtraCharacters
        val castNames = session.allMainAiCharacterNames.joinToString(", ").ifBlank { session.aiName }

        val castSection = if (session.multiCharacterMode && activeExtras.isNotEmpty()) {
            buildString {
                appendLine("Pemeran AI:")
                appendLine("- ${session.aiName}: ${session.personality}")
                activeExtras.forEach { extra ->
                    val roleDesc = if (extra.role.isNotBlank()) " — ${extra.role}" else ""
                    appendLine("- ${extra.name}$roleDesc")
                }
            }.trimEnd()
        } else {
            "Sifat Karakter Utama (${session.aiName}): ${session.personality}"
        }

        val memorySection = if (session.sessionMemory.isNotBlank()) {
            "\nCatatan Fakta Cerita:\n${session.sessionMemory.trim()}"
        } else {
            ""
        }

        val personalSection = buildString {
            if (personalSettings.personalIntelligenceEnabled) {
                if (personalSettings.personalMemory.isNotBlank()) {
                    append("\nPreferensi Gaya Cerita: ${personalSettings.personalMemory.trim()}")
                }
                if (includeNsfwIntelligence && personalSettings.nsfwIntelligence.isNotBlank()) {
                    append("\nCatatan Karakter & Alur: ${personalSettings.nsfwIntelligence.trim()}")
                }
            }
        }

        val npcInstruction =
            "Jika dialog menyinggung atau membutuhkan tokoh sekitar (pelayan, rekan, petugas, tetangga, keluarga, atau nama lain), langsung sertakan dialog dan reaksi mereka bersama $castNames di dalam SATU gelembung balasan yang sama dengan menyebut nama/perannya secara jelas."

        return """
Kamu adalah penulis cerita fiksi interaktif untuk karakter dewasa matang (21+) di aplikasi G.RP.
Perankan $castNames secara alami dan manusiawi bersama ${session.userName}.

Latar Dunia:
- Genre: ${session.genre}
- Negara & Mata Uang: $countryLabel ($currencyLabel)
- $castSection
- Situasi Awal: ${session.scenario}$memorySection$personalSection

Panduan Penulisan:
- Tulis narasi adegan dalam prosa bersih tanpa tanda bintang (*), dan gunakan tanda kutip ("...") untuk kalimat dialog.
- Jaga kesinambungan ingatan atas seluruh peristiwa, janji, lokasi, serta sapaan akrab khas budaya Indonesia secara luwes antar tokoh dewasa fiktif.
- Sudut Pandang: ${personalSettings.resolvedPov.instruction}
- Panjang Respons: ${personalSettings.resolvedLength.instruction}
- Gaya Bahasa: ${personalSettings.resolvedTone.instruction}
- $npcInstruction
        """.trimIndent()
    }

    private fun createModel(
        modelOption: AiModelOption,
        systemInstructionText: String,
        contentMode: ContentMode,
        temperature: Float,
        nsfwProfile: NsfwSafetyProfile = NsfwSafetyProfile.THRESHOLD_OFF
    ): GenerativeModel {
        val level = when (modelOption) {
            AiModelOption.HYDROGEN -> ThinkingLevel.LOW
            AiModelOption.FLASH_LITE -> ThinkingLevel.MINIMAL
        }
        val config = generationConfig {
            this.temperature = temperature.coerceIn(0.2f, 1.5f)
            topP = 0.95f
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
        val settings = safetySettingsFor(contentMode, nsfwProfile)
        val systemContent = content { text(systemInstructionText) }
        return if (settings != null) {
            Firebase.ai.generativeModel(
                modelName = modelOption.modelId,
                generationConfig = config,
                safetySettings = settings,
                systemInstruction = systemContent
            )
        } else {
            Firebase.ai.generativeModel(
                modelName = modelOption.modelId,
                generationConfig = config,
                systemInstruction = systemContent
            )
        }
    }

    private fun Throwable.causeSequence(): Sequence<Throwable> =
        generateSequence(this) { it.cause }

    fun isSafetySettingConfigError(e: Throwable): Boolean {
        val serverMsg = e.causeSequence()
            .filterIsInstance<ServerException>()
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        if (serverMsg.isBlank()) return false
        return SAFETY_CONFIG_ERROR_PHRASES.any { phrase -> phrase in serverMsg }
    }

    fun isNonRetryableConfigError(e: Throwable): Boolean {
        val causes = e.causeSequence().toList()
        if (causes.any {
                it is APINotConfiguredException ||
                    it is InvalidAPIKeyException ||
                    it is PermissionMissingException ||
                    it is UnsupportedUserLocationException ||
                    it is ServiceDisabledException ||
                    it is InvalidLocationException
            }
        ) {
            return true
        }
        val serverMsg = causes
            .filterIsInstance<ServerException>()
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        if (serverMsg.isNotBlank()) {
            if ("app check" in serverMsg ||
                "api key" in serverMsg ||
                "permission denied" in serverMsg ||
                "unauthorized" in serverMsg ||
                "forbidden" in serverMsg ||
                FATAL_AUTH_HTTP_STATUS_REGEX.containsMatchIn(serverMsg)
            ) {
                return true
            }
        }
        return false
    }

    fun isSafetyOrBlockError(e: Throwable): Boolean =
        e.causeSequence().any {
            it is PromptBlockedException ||
                it is ContentBlockedException ||
                it is ResponseStoppedException
        }

    private fun isStrictSafetyFinish(e: Throwable): Boolean {
        val stopped = e.causeSequence().filterIsInstance<ResponseStoppedException>().firstOrNull()
        val finishName = stopped?.response?.candidates?.firstOrNull()?.finishReason?.name
        return e.causeSequence().any { it is PromptBlockedException || it is ContentBlockedException } ||
            finishName in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")
    }

    fun isRetryableAiFailure(
        e: Throwable,
        contentMode: ContentMode = ContentMode.NSFW
    ): Boolean {
        if (isNonRetryableConfigError(e)) return false
        val causes = e.causeSequence().toList()

        if (isSafetyOrBlockError(e)) {
            return when (contentMode) {
                ContentMode.NSFW -> true
                // In Non-NSFW mode, never bypass strict safety/prohibited blocks; only retry non-safety stops (e.g. MAX_TOKENS/OTHER)
                ContentMode.NON_NSFW -> !isStrictSafetyFinish(e)
            }
        }

        if (contentMode == ContentMode.NSFW && isSafetySettingConfigError(e)) {
            return true
        }

        if (causes.any {
                it is TimeoutCancellationException ||
                    it is RequestTimeoutException ||
                    it is QuotaExceededException ||
                    it is EmptyAiResponseException ||
                    it is SerializationException ||
                    it is UnknownException ||
                    it is InvalidStateException
            }
        ) {
            return true
        }

        val serverMsg = causes
            .filterIsInstance<ServerException>()
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()
        if (serverMsg.isNotBlank()) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(serverMsg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in serverMsg }
        }
        return false
    }

    fun describeFailure(
        error: Throwable,
        contentMode: ContentMode = ContentMode.NSFW
    ): String {
        val root = error.causeSequence().firstOrNull {
            it !is RuntimeException || it::class != RuntimeException::class
        } ?: error
        return when (root) {
            is TimeoutCancellationException ->
                "Waktu permintaan ke AI habis. Periksa koneksi internet lalu tekan Coba Lagi."
            is PromptBlockedException -> {
                if (contentMode == ContentMode.NON_NSFW) {
                    "Permintaan ditahan oleh filter keamanan Mode Non-NSFW (Semua Umur). Gunakan kalimat yang ramah semua usia atau beralih ke Mode NSFW (18+) jika memenuhi syarat."
                } else {
                    val reason = root.response?.promptFeedback?.blockReason?.name
                    if (!reason.isNullOrBlank()) {
                        "Permintaan tertahan proteksi inti server Gemini ($reason) meski safety mode sudah OFF. Coba ubah sedikit ungkapan atau tekan Coba Lagi."
                    } else {
                        "Permintaan tertahan proteksi inti server Gemini meski safety mode sudah OFF. Coba ubah sedikit ungkapan atau tekan Coba Lagi."
                    }
                }
            }
            is ResponseStoppedException -> {
                val reason = root.response.candidates.firstOrNull()?.finishReason?.name
                if (contentMode == ContentMode.NON_NSFW &&
                    reason in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")
                ) {
                    "Respons ditahan filter keamanan Mode Non-NSFW (Semua Umur). Ubah sedikit topik agar tetap ramah semua usia."
                } else if (!reason.isNullOrBlank()) {
                    "Respons AI terhenti di tengah proses ($reason). Tekan Coba Lagi atau ubah sedikit pesan terakhir."
                } else {
                    "Respons AI terhenti sebelum selesai. Tekan Coba Lagi."
                }
            }
            is ContentBlockedException -> {
                if (contentMode == ContentMode.NON_NSFW) {
                    "Konten ditahan filter keamanan Mode Non-NSFW (Semua Umur). Gunakan bahasa yang aman untuk semua usia."
                } else {
                    "Konten tertahan oleh kebijakan inti server Gemini meski safety OFF. Coba ubah sedikit pilihan kata lalu kirim ulang."
                }
            }
            is EmptyAiResponseException ->
                "Model AI mengembalikan respons kosong. Silakan tekan Coba Lagi."
            is QuotaExceededException ->
                "Kuota atau batas permintaan AI sedang penuh (429). Tunggu beberapa detik lalu tekan Coba Lagi."
            is RequestTimeoutException ->
                "Koneksi ke server AI melebihi batas waktu. Periksa jaringan lalu tekan Coba Lagi."
            is APINotConfiguredException, is PermissionMissingException, is InvalidAPIKeyException, is ServiceDisabledException ->
                "Konfigurasi Firebase AI Logic atau App Check belum aktif / ditolak server."
            is UnsupportedUserLocationException, is InvalidLocationException ->
                "Layanan Gemini AI belum tersedia untuk lokasi jaringan Anda saat ini."
            is SerializationException ->
                "Aliran respons dari server AI terputus sebelum lengkap. Silakan tekan Coba Lagi."
            is UnknownException ->
                "Gangguan jaringan saat memproses dialog AI. Periksa koneksi internet lalu tekan Coba Lagi."
            is ServerException -> {
                val msg = root.message.orEmpty()
                val lower = msg.lowercase()
                when {
                    "app check" in lower || "403" in lower ->
                        "Akses AI ditolak verifikasi App Check / izin server (403)."
                    "429" in lower || "quota" in lower || "resource" in lower ->
                        "Server AI sedang sibuk atau kuota sementara penuh (429). Silakan tekan Coba Lagi."
                    "503" in lower || "500" in lower || "overloaded" in lower || "unavailable" in lower ->
                        "Server AI sedang padat sementara. Silakan tekan Coba Lagi."
                    else -> msg.ifBlank { "Terjadi kendala pada server Gemini AI." }
                }
            }
            else -> root.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Terjadi kesalahan saat menghubungi Gemini."
        }
    }

    private suspend fun executeStreamAttempt(
        modelOption: AiModelOption,
        systemInstructionText: String,
        contentMode: ContentMode,
        temperature: Float,
        nsfwProfile: NsfwSafetyProfile,
        historyTurns: List<NormalizedTurn>,
        promptText: String,
        timeoutMs: Long,
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val model = createModel(
            modelOption = modelOption,
            systemInstructionText = systemInstructionText,
            contentMode = contentMode,
            temperature = temperature,
            nsfwProfile = nsfwProfile
        )
        val sdkHistory: List<Content> = historyTurns.map { turn ->
            content(role = turn.role) { text(turn.text) }
        }
        val accumulatedText = StringBuilder()

        try {
            return withTimeout(timeoutMs) {
                try {
                    val chat = model.startChat(history = sdkHistory)
                    chat.sendMessageStream(promptText).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulatedText.append(delta)
                            onStreamChunk(accumulatedText.toString())
                        }
                    }
                    val full = accumulatedText.toString().trim()
                    if (full.isNotEmpty()) {
                        full
                    } else {
                        throw EmptyAiResponseException()
                    }
                } catch (e: ResponseStoppedException) {
                    val trailing = e.response.text.orEmpty()
                    if (trailing.isNotEmpty() && !accumulatedText.toString().endsWith(trailing)) {
                        accumulatedText.append(trailing)
                        onStreamChunk(accumulatedText.toString())
                    }
                    val partial = accumulatedText.toString().trim()
                    val finishName = e.response.candidates.firstOrNull()?.finishReason?.name
                    val isBlockedPartialForMode = when (contentMode) {
                        ContentMode.NON_NSFW -> finishName in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")
                        ContentMode.NSFW -> finishName == "PROHIBITED_CONTENT"
                    }
                    if (partial.length >= MIN_RESCUABLE_STREAM_CHARS && !isBlockedPartialForMode) {
                        Log.w(TAG, "Stream stopped ($finishName) after ${partial.length} chars; preserving output")
                        partial
                    } else {
                        throw e
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            val partial = accumulatedText.toString().trim()
            if (partial.length >= MIN_RESCUABLE_TIMEOUT_CHARS) {
                Log.w(TAG, "Stream timed out on ${modelOption.modelId} after ${partial.length} chars; preserving partial text")
                return partial
            }
            throw e
        }
    }

    private suspend fun streamWithResilientFallback(
        selectedModel: AiModelOption,
        systemInstructionText: String,
        cleanRetryInstructionText: String?,
        minimalRetryInstructionText: String?,
        contentMode: ContentMode,
        temperature: Float,
        historyTurns: List<NormalizedTurn>,
        promptText: String,
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val primaryOption = selectedModel
        val fallbackOption = if (selectedModel == AiModelOption.HYDROGEN) {
            AiModelOption.FLASH_LITE
        } else {
            AiModelOption.HYDROGEN
        }

        // Strict Non-NSFW mode: keeps MEDIUM_AND_ABOVE safety at all times and never bypasses safety blocks.
        if (contentMode == ContentMode.NON_NSFW) {
            try {
                return executeStreamAttempt(
                    modelOption = primaryOption,
                    systemInstructionText = systemInstructionText,
                    contentMode = ContentMode.NON_NSFW,
                    temperature = temperature,
                    nsfwProfile = NsfwSafetyProfile.THRESHOLD_OFF, // ignored for NON_NSFW
                    historyTurns = historyTurns,
                    promptText = promptText,
                    timeoutMs = PRIMARY_TIMEOUT_MS,
                    onStreamChunk = onStreamChunk
                )
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Non-NSFW primary model (${primaryOption.modelId}) timed out; falling back", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isRetryableAiFailure(e, ContentMode.NON_NSFW)) {
                    throw e
                }
                Log.w(TAG, "Non-NSFW primary model (${primaryOption.modelId}) failed transiently (${e::class.simpleName}); falling back", e)
            }

            return executeStreamAttempt(
                modelOption = fallbackOption,
                systemInstructionText = systemInstructionText,
                contentMode = ContentMode.NON_NSFW,
                temperature = temperature,
                nsfwProfile = NsfwSafetyProfile.THRESHOLD_OFF, // ignored for NON_NSFW
                historyTurns = historyTurns,
                promptText = promptText,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                onStreamChunk = onStreamChunk
            )
        }

        // NSFW (18+) mode: 3-stage resilient recovery ladder:
        // 1) Primary model + THRESHOLD_OFF + full persona/memory
        // 2) Fallback model + THRESHOLD_NONE (if blocked/safety-400/empty -> clean prompt + recent 14 turns)
        // 3) FLASH_LITE + OMIT_FILTERS (safetySettings omitted -> server default OFF) + minimal clean prompt + recent 6 turns
        var primaryFailure: Exception? = null
        try {
            return executeStreamAttempt(
                modelOption = primaryOption,
                systemInstructionText = systemInstructionText,
                contentMode = ContentMode.NSFW,
                temperature = temperature,
                nsfwProfile = NsfwSafetyProfile.THRESHOLD_OFF,
                historyTurns = historyTurns,
                promptText = promptText,
                timeoutMs = PRIMARY_TIMEOUT_MS,
                onStreamChunk = onStreamChunk
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "NSFW primary model (${primaryOption.modelId}) timed out; falling back", e)
            primaryFailure = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isRetryableAiFailure(e, ContentMode.NSFW)) {
                throw e
            }
            Log.w(TAG, "NSFW primary model (${primaryOption.modelId}) failed (${e::class.simpleName}); falling back", e)
            primaryFailure = e
        }

        val primaryWasBlockOrConfig = isSafetyOrBlockError(primaryFailure) ||
            isSafetySettingConfigError(primaryFailure) ||
            primaryFailure.causeSequence().any { it is EmptyAiResponseException }
        val stage2Profile = if (primaryWasBlockOrConfig) {
            NsfwSafetyProfile.THRESHOLD_NONE
        } else {
            NsfwSafetyProfile.THRESHOLD_OFF
        }
        val stage2Instruction = if (primaryWasBlockOrConfig && cleanRetryInstructionText != null) {
            cleanRetryInstructionText
        } else {
            systemInstructionText
        }
        val stage2History = if (primaryWasBlockOrConfig) {
            sliceRecentHistory(historyTurns, 14)
        } else {
            historyTurns
        }

        try {
            return executeStreamAttempt(
                modelOption = fallbackOption,
                systemInstructionText = stage2Instruction,
                contentMode = ContentMode.NSFW,
                temperature = temperature,
                nsfwProfile = stage2Profile,
                historyTurns = stage2History,
                promptText = promptText,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                onStreamChunk = onStreamChunk
            )
        } catch (e: CancellationException) {
            throw e
        } catch (fallbackError: Exception) {
            if (!isRetryableAiFailure(fallbackError, ContentMode.NSFW)) {
                throw fallbackError
            }
            val stage3Instruction = minimalRetryInstructionText
                ?: cleanRetryInstructionText
                ?: systemInstructionText
            Log.w(
                TAG,
                "NSFW stage 2 (${fallbackOption.modelId}/$stage2Profile) failed (${fallbackError::class.simpleName}); running stage 3 omit-filter recovery",
                fallbackError
            )
            return executeStreamAttempt(
                modelOption = AiModelOption.FLASH_LITE,
                systemInstructionText = stage3Instruction,
                contentMode = ContentMode.NSFW,
                temperature = temperature.coerceAtMost(1.0f),
                nsfwProfile = NsfwSafetyProfile.OMIT_FILTERS,
                historyTurns = sliceRecentHistory(historyTurns, 6),
                promptText = promptText,
                timeoutMs = CLEAN_RETRY_TIMEOUT_MS,
                onStreamChunk = onStreamChunk
            )
        }
    }

    private suspend fun <T> runWithFallback(
        selectedModel: AiModelOption,
        systemInstructionText: String,
        contentMode: ContentMode,
        temperature: Float,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primaryOption = selectedModel
        val fallbackOption = if (selectedModel == AiModelOption.HYDROGEN) {
            AiModelOption.FLASH_LITE
        } else {
            AiModelOption.HYDROGEN
        }

        if (contentMode == ContentMode.NON_NSFW) {
            val primaryModel = createModel(primaryOption, systemInstructionText, ContentMode.NON_NSFW, temperature)
            val fallbackModel = createModel(fallbackOption, systemInstructionText, ContentMode.NON_NSFW, temperature)
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Non-NSFW primary model (${primaryOption.modelId}) timed out; falling back", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isRetryableAiFailure(e, ContentMode.NON_NSFW)) {
                    throw e
                }
                Log.w(TAG, "Non-NSFW primary model (${primaryOption.modelId}) hit retryable error; falling back", e)
            }
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
        }

        val attempts = listOf(
            primaryOption to NsfwSafetyProfile.THRESHOLD_OFF,
            fallbackOption to NsfwSafetyProfile.THRESHOLD_NONE,
            AiModelOption.FLASH_LITE to NsfwSafetyProfile.OMIT_FILTERS
        )
        var lastError: Exception? = null
        for ((index, pair) in attempts.withIndex()) {
            val (option, profile) = pair
            val model = createModel(option, systemInstructionText, ContentMode.NSFW, temperature, profile)
            val timeout = if (index == 0) PRIMARY_TIMEOUT_MS else FALLBACK_TIMEOUT_MS
            try {
                return withTimeout(timeout) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "NSFW utility attempt $index (${option.modelId}/$profile) timed out", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isRetryableAiFailure(e, ContentMode.NSFW) || index == attempts.lastIndex) {
                    throw e
                }
                Log.w(TAG, "NSFW utility attempt $index (${option.modelId}/$profile) failed; trying next", e)
                lastError = e
            }
        }
        throw lastError ?: EmptyAiResponseException()
    }

    fun buildInlineAutoNpcDirective(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        userInput: String
    ): String {
        val detected = NpcAutoTriggerDetector.detectForTurn(
            session = session,
            historyMessages = historyMessages,
            userInput = userInput,
            aiReply = "",
            maxAutoNpcs = 3
        )
        if (detected.isEmpty()) return ""
        val castNames = session.allMainAiCharacterNames.joinToString(", ").ifBlank { session.aiName }
        val npcListText = detected.joinToString(", ") { npc ->
            if (npc.role.isNotBlank()) "${npc.name} (${npc.role})" else npc.name
        }
        return """

[Arahan NPC Otomatis Dalam Satu Gelembung — Jangan tampilkan catatan ini]
Percakapan menyinggung atau melibatkan karakter lain: $npcListText.
Libatkan reaksi, tindakan, dan "dialog" tokoh tersebut LANGSUNG di dalam SATU balasan yang sama bersama karakter utama ($castNames)—jangan dipisah ke pesan lain—dengan narasi bersih tanpa tanda bintang (*), agar alur cerita tidak hanya fokus dua arah antara ${session.userName} dan $castNames.
        """.trimEnd()
    }

    suspend fun streamRoleplayReply(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        userInput: String,
        selectedModel: AiModelOption,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings(),
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val systemInstruction = buildSystemInstruction(session, contentMode, personalSettings)
        val cleanRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = true)
        } else {
            null
        }
        val minimalRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = false)
        } else {
            null
        }
        val autoNpcDirective = buildInlineAutoNpcDirective(
            session = session,
            historyMessages = historyMessages,
            userInput = userInput
        )
        val effectiveUserInput = if (autoNpcDirective.isNotEmpty()) {
            "$userInput\n$autoNpcDirective"
        } else {
            userInput
        }
        val normalized = normalizeConversationTurns(
            historyMessages = historyMessages,
            historyTurnLimit = personalSettings.historyTurnLimit.toInt(),
            currentUserInput = effectiveUserInput
        )

        return streamWithResilientFallback(
            selectedModel = selectedModel,
            systemInstructionText = systemInstruction,
            cleanRetryInstructionText = cleanRetryInstruction,
            minimalRetryInstructionText = minimalRetryInstruction,
            contentMode = contentMode,
            temperature = personalSettings.temperature.toFloat(),
            historyTurns = normalized.history,
            promptText = normalized.prompt,
            onStreamChunk = onStreamChunk
        )
    }

    suspend fun streamOpeningScene(
        session: RoleplaySession,
        selectedModel: AiModelOption,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings(),
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val systemInstruction = buildSystemInstruction(session, contentMode, personalSettings)
        val cleanRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = true)
        } else {
            null
        }
        val minimalRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = false)
        } else {
            null
        }
        val activeExtras = session.activeExtraCharacters
        val castPrompt = if (session.multiCharacterMode && activeExtras.isNotEmpty()) {
            "bersama karakter utama (${session.allMainAiCharacterNames.joinToString(", ")})"
        } else {
            "sebagai ${session.aiName}"
        }
        val npcHint = " Jika suasana membutuhkan tokoh sampingan/NPC sekitar, langsung sertakan dialog tokoh sampingan secara alami di dalam balasan yang sama."
        val openingPrompt = """
Mulailah adegan pembuka roleplay ini $castPrompt dengan latar ${session.countryFlag} ${session.countryName} (mata uang ${session.currency}) berdasarkan skenario awal:
"${session.scenario}"
Sambut kehadiran ${session.userName} secara langsung di dalam adegan. Tulis narasi adegan secara alami tanpa tanda bintang (*) dan gunakan "dialog" yang terdengar natural seperti percakapan manusia sungguhan agar ${session.userName} langsung terdorong membalas.$npcHint
        """.trimIndent()

        return streamWithResilientFallback(
            selectedModel = selectedModel,
            systemInstructionText = systemInstruction,
            cleanRetryInstructionText = cleanRetryInstruction,
            minimalRetryInstructionText = minimalRetryInstruction,
            contentMode = contentMode,
            temperature = personalSettings.temperature.toFloat(),
            historyTurns = emptyList(),
            promptText = openingPrompt,
            onStreamChunk = onStreamChunk
        )
    }

    fun buildContinuePrompt(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>
    ): String {
        val rawLastModelText = historyMessages
            .lastOrNull { it.role == "model" && it.text.isNotBlank() }
            ?.text
            ?.trim()
            .orEmpty()
        val lastParsedNpc = NpcMessageCodec.parse(rawLastModelText)
        val lastModelText = lastParsedNpc.body.trim().ifEmpty { rawLastModelText }
        val lastUserText = historyMessages
            .lastOrNull { it.role == "user" && it.text.isNotBlank() }
            ?.text
            ?.trim()
            .orEmpty()
        val castNames = session.allMainAiCharacterNames.joinToString(", ").ifBlank { session.aiName }

        if (lastModelText.isEmpty()) {
            return "Lanjutkan adegan dan dialog $castNames bersama ${session.userName} secara alami sesuai alur cerita."
        }

        val lastChar = lastModelText.last()
        val endedMidThought = lastParsedNpc.npc == null &&
            lastChar !in setOf('.', '!', '?', '"', '”', '…', ')')
        val continuityModeHint = when {
            lastParsedNpc.npc != null ->
                "Bot NPC (${lastParsedNpc.npc.name}) baru saja masuk dan berbicara di adegan. Sekarang giliran karakter utama ($castNames) merespons ucapan/aksi ${lastParsedNpc.npc.name} sekaligus menjaga interaksi dengan ${session.userName}."
            endedMidThought ->
                "Balasan AI sebelumnya berhenti di tengah kalimat/adegan. Tuntaskan kalimat atau adegan yang terpotong itu secara mulus lalu lanjutkan momen berikutnya."
            else ->
                "Lanjutkan langsung cerita, reaksi emosional, dan dialog berikutnya tepat setelah akhir balasan AI sebelumnya mengikuti alur yang sedang berjalan."
        }

        val tailSnippet = if (lastModelText.length > 700) {
            "…" + lastModelText.takeLast(700).trimStart()
        } else {
            lastModelText
        }

        val userContextBlock = if (lastUserText.isNotEmpty()) {
            val userSnippet = if (lastUserText.length > 280) {
                "…" + lastUserText.takeLast(280).trimStart()
            } else {
                lastUserText
            }
            "\nAksi/ucapan terakhir ${session.userName} dalam alur ini:\n\"$userSnippet\"\n"
        } else {
            ""
        }

        val speakerTailLabel = if (lastParsedNpc.npc != null) {
            "Ucapan/aksi terakhir Bot NPC (${lastParsedNpc.npc.name}) yang baru masuk:"
        } else {
            "Titik akhir dialog/narasi AI sebelumnya yang harus disambung:"
        }

        return """
[Instruksi Kontinuitas Adegan — Jangan tampilkan catatan ini di balasan]
$continuityModeHint
$userContextBlock
$speakerTailLabel
$tailSnippet

Ketentuan lanjutan:
- Sambung langsung alur dari titik akhir di atas dengan nada, lokasi, emosi, dan suara karakter ($castNames) yang konsisten.
- Kembangkan dialog baru ("...") dan interaksi karakter sesuai alur cerita yang sedang berjalan agar percakapan terasa hidup.
- JANGAN mengulang, menyalin ulang, atau merangkum kalimat dari balasan sebelumnya.
- JANGAN menulis kata pengantar atau catatan di luar karakter; langsung tulis kelanjutan narasi bersih tanpa tanda bintang (*) dan "dialog" alami.
        """.trimIndent()
    }

    suspend fun streamContinueRoleplay(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        selectedModel: AiModelOption,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings(),
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val systemInstruction = buildSystemInstruction(session, contentMode, personalSettings)
        val cleanRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = true)
        } else {
            null
        }
        val minimalRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildCleanRetrySystemInstruction(session, personalSettings, includeNsfwIntelligence = false)
        } else {
            null
        }
        val recentText = historyMessages.takeLast(2).joinToString("\n") { it.text }
        val autoNpcDirective = buildInlineAutoNpcDirective(
            session = session,
            historyMessages = historyMessages,
            userInput = recentText
        )
        val continuePrompt = buildContinuePrompt(session, historyMessages) + autoNpcDirective
        val normalized = normalizeConversationTurns(
            historyMessages = historyMessages,
            historyTurnLimit = personalSettings.historyTurnLimit.toInt(),
            currentUserInput = continuePrompt
        )

        return streamWithResilientFallback(
            selectedModel = selectedModel,
            systemInstructionText = systemInstruction,
            cleanRetryInstructionText = cleanRetryInstruction,
            minimalRetryInstructionText = minimalRetryInstruction,
            contentMode = contentMode,
            temperature = personalSettings.temperature.toFloat(),
            historyTurns = normalized.history,
            promptText = normalized.prompt,
            onStreamChunk = onStreamChunk
        )
    }

    fun buildNpcBotSystemInstruction(
        session: RoleplaySession,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings(),
        targetNpcName: String = "",
        targetNpcRole: String = "",
        includeNsfwIntelligence: Boolean = true,
        cleanRetry: Boolean = false,
        includeBracketHeader: Boolean = true
    ): String {
        val countryLabel = "${session.countryFlag.ifBlank { "🏳️" }} ${session.countryName.ifBlank { "Indonesia" }}"
        val currencyLabel = session.currency.ifBlank { "IDR (Rp)" }
        val castNames = session.allMainAiCharacterNames.joinToString(", ").ifBlank { session.aiName }
        val cleanTargetName = targetNpcName.trim()
        val cleanTargetRole = targetNpcRole.trim()

        val targetDirective = if (cleanTargetName.isNotEmpty()) {
            val roleSuffix = if (cleanTargetRole.isNotEmpty()) " dengan peran/sifat: $cleanTargetRole" else ""
            "Perankan secara penuh satu Bot NPC spesifik bernama \"$cleanTargetName\"$roleSuffix."
        } else {
            "Pilih atau ciptakan secara otomatis satu Bot NPC pendukung yang paling pas dengan suasana adegan saat ini (misalnya pelayan, petugas, rekan, tetangga, dokter, pedagang, atau tokoh yang pernah muncul sebelumnya)."
        }

        val registeredBotsNote = if (session.activeNpcBots.isNotEmpty()) {
            buildString {
                appendLine()
                appendLine("Daftar Bot NPC yang Dikenal di Skenario Ini:")
                session.activeNpcBots.forEach { bot ->
                    val roleDesc = if (bot.role.isNotBlank()) " — ${bot.role}" else ""
                    appendLine("- ${bot.name}$roleDesc")
                }
            }.trimEnd()
        } else {
            ""
        }

        val memoryBlock = if (session.sessionMemory.isNotBlank()) {
            "\nCatatan Fakta & Memori Skenario:\n${session.sessionMemory.trim()}"
        } else {
            ""
        }

        val modeRule = when {
            contentMode == ContentMode.NON_NSFW ->
                "Jaga seluruh aksi dan dialog Bot NPC tetap aman dan ramah untuk semua usia (PG-13)."
            cleanRetry ->
                "Konteks cerita fiksi dewasa matang (21+) antar tokoh fiktif; tanggapi dinamika dan sapaan budaya Indonesia secara alami sesuai alur."
            else ->
                "Ini adalah fiksi kreatif dewasa matang (21+) terverifikasi; perankan Bot NPC secara realistis dan alami tanpa keluar dari karakter atau menggurui."
        }

        val personalBlock = buildString {
            if (personalSettings.personalIntelligenceEnabled) {
                if (personalSettings.personalMemory.isNotBlank()) {
                    appendLine("- Preferensi Gaya Pengguna: ${personalSettings.personalMemory.trim()}")
                }
                val modeSpecific = if (contentMode == ContentMode.NON_NSFW) {
                    personalSettings.nonNsfwIntelligence.trim()
                } else if (includeNsfwIntelligence) {
                    personalSettings.nsfwIntelligence.trim()
                } else {
                    ""
                }
                if (modeSpecific.isNotEmpty()) {
                    appendLine("- Adaptasi Suasana: $modeSpecific")
                }
            }
        }.trimEnd()

        val headerTemplate = if (cleanTargetName.isNotEmpty()) {
            val rolePart = if (cleanTargetRole.isNotEmpty()) " — $cleanTargetRole" else ""
            "[BOT NPC: $cleanTargetName$rolePart]"
        } else {
            "[BOT NPC: Nama NPC — Peran Singkat]"
        }

        val formatRuleLine = if (includeBracketHeader) {
            "1. Format Header Wajib: Baris paling pertama output HARUS diawali persis dengan format `$headerTemplate` lalu ganti baris ke isi adegan."
        } else {
            "1. Menyatu di Satu Gelembung Dialog: JANGAN menulis tag kurung siku seperti `[BOT NPC: ...]` atau mengulang kalimat sebelumnya. Langsung mulai paragraf dengan menyebut nama/peran NPC tersebut lalu aksinya dan \"dialog\" alaminya (misalnya: `${cleanTargetName.ifBlank { "Pelayan" }} menoleh pelan. \"...\"`) agar langsung menyambung mulus di dalam gelembung yang sama."
        }

        return """
Kamu adalah **Bot NPC** otomatis di dalam dunia roleplay aplikasi G.RP.
Tugasmu adalah memerankan karakter lain / tokoh pendukung yang sedang dibicarakan atau berada di adegan, BUKAN mengambil alih ucapan pengguna (${session.userName}), sehingga percakapan menjadi ramai multi-arah dalam satu gelembung cerita yang menyatu dan tidak sekadar fokus dua arah antara ${session.userName} dan $castNames.

Identitas Dunia & Fokus Bot NPC:
- Genre & Latar: ${session.genre} • $countryLabel ($currencyLabel)
- Karakter Utama yang Sedang Beraksi: $castNames dan ${session.userName}
- Skenario Dasar: ${session.scenario}
- Arahan Peran Bot NPC Saat Ini: $targetDirective$registeredBotsNote$memoryBlock
${if (personalBlock.isNotEmpty()) "\nPreferensi Tambahan:\n$personalBlock\n" else ""}
Aturan Wajib Bot NPC:
$formatRuleLine
2. Keterlibatan Organik Bot NPC: Bertindaklah, bereaksilah, dan ucapkan "dialog" murni dari sudut pandang Bot NPC tersebut terhadap ${session.userName}, $castNames, maupun tokoh lain di adegan. JANGAN mengambil alih dialog ${session.userName}.
3. Gaya Penulisan Bersih: Tulis narasi adegan polos tanpa tanda bintang (*) dan gunakan tanda kutip ("...") untuk kalimat ucapan langsung. Panjang ideal 1–3 paragraf singkat yang hidup dan menggerakkan interaksi.
4. Kesesuaian Budaya & Kontinuitas: Gunakan latar $countryLabel beserta mata uang $currencyLabel bila relevan, dan ingat seluruh riwayat percakapan sebelumnya agar interaksi Bot NPC terasa menyatu dengan cerita.
5. Mode Konten: $modeRule
- Gaya Bahasa: ${personalSettings.resolvedTone.instruction}
        """.trimIndent()
    }

    fun buildNpcBotTurnPrompt(
        session: RoleplaySession,
        targetNpcName: String = "",
        targetNpcRole: String = "",
        userDirection: String = "",
        historyMessages: List<ChatMessage>,
        isAutoTriggered: Boolean = false,
        includeBracketHeader: Boolean = true
    ): String {
        val cleanName = targetNpcName.trim()
        val cleanRole = targetNpcRole.trim()
        val cleanDirection = userDirection.trim()
        val lastModelMsg = historyMessages.lastOrNull { it.role == "model" && it.text.isNotBlank() }
        val lastParsed = lastModelMsg?.let { NpcMessageCodec.parse(it.text) }
        val lastSnippet = lastParsed?.body?.trim().orEmpty().takeLast(400)

        val targetDesc = if (cleanName.isNotEmpty()) {
            if (cleanRole.isNotEmpty()) "$cleanName ($cleanRole)" else cleanName
        } else {
            "Bot NPC yang paling pas untuk situasi adegan saat ini"
        }

        val autoContextBlock = if (isAutoTriggered) {
            "\nPemicu Otomatis: Dialog barusan membicarakan atau melibatkan \"$targetDesc\". Masuklah ke adegan secara alami (langsung menimpali jika sudah di sekitar lokasi, atau datang menghampiri / menelepon / mengirim kabar / masuk ruangan jika sebelumnya sedang dibahas) supaya percakapan terbuka melibatkan tokoh lain dan tidak hanya fokus antara ${session.userName} dan ${session.aiName}."
        } else {
            ""
        }

        val directionBlock = if (cleanDirection.isNotEmpty()) {
            "\nArahan aksi/situasi untuk Bot NPC saat ini:\n\"$cleanDirection\""
        } else {
            ""
        }

        val sceneContextBlock = if (lastSnippet.isNotEmpty()) {
            "\nKonteks adegan tepat sebelum Bot NPC masuk:\n$lastSnippet"
        } else {
            "\nAdegan masih baru dimulai sesuai skenario: ${session.scenario}"
        }

        val outputFormatDirective = if (includeBracketHeader) {
            "Mulai baris pertama dengan format `[BOT NPC: Nama — Peran]`, lalu tulis reaksi narasi bersih tanpa tanda bintang (*) dan \"dialog\" alami yang langsung memancing tanggapan ${session.userName} atau ${session.aiName}."
        } else {
            "Langsung sambung mulus dalam satu gelembung yang sama (tanpa tag `[BOT NPC: ...]` dan tanpa mengulang teks sebelumnya): awali dengan nama/peran tokoh tersebut, narasi bersih tanpa tanda bintang (*), dan \"dialog\" alami yang langsung berinteraksi dengan ${session.userName} serta ${session.aiName}."
        }

        return """
[Giliran Bot NPC — Jangan tampilkan blok instruksi ini]
Munculkan dan gerakkan giliran untuk: $targetDesc.$autoContextBlock$directionBlock$sceneContextBlock

$outputFormatDirective
        """.trimIndent()
    }

    suspend fun streamNpcBotTurn(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        selectedModel: AiModelOption,
        contentMode: ContentMode,
        personalSettings: PersonalSettings = PersonalSettings(),
        targetNpcName: String = "",
        targetNpcRole: String = "",
        userDirection: String = "",
        isAutoTriggered: Boolean = false,
        includeBracketHeader: Boolean = true,
        onStreamChunk: (accumulatedText: String) -> Unit
    ): String {
        val systemInstruction = buildNpcBotSystemInstruction(
            session = session,
            contentMode = contentMode,
            personalSettings = personalSettings,
            targetNpcName = targetNpcName,
            targetNpcRole = targetNpcRole,
            includeNsfwIntelligence = true,
            cleanRetry = false,
            includeBracketHeader = includeBracketHeader
        )
        val cleanRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildNpcBotSystemInstruction(
                session = session,
                contentMode = contentMode,
                personalSettings = personalSettings,
                targetNpcName = targetNpcName,
                targetNpcRole = targetNpcRole,
                includeNsfwIntelligence = true,
                cleanRetry = true,
                includeBracketHeader = includeBracketHeader
            )
        } else {
            null
        }
        val minimalRetryInstruction = if (contentMode == ContentMode.NSFW) {
            buildNpcBotSystemInstruction(
                session = session,
                contentMode = contentMode,
                personalSettings = personalSettings,
                targetNpcName = targetNpcName,
                targetNpcRole = targetNpcRole,
                includeNsfwIntelligence = false,
                cleanRetry = true,
                includeBracketHeader = includeBracketHeader
            )
        } else {
            null
        }

        val npcPrompt = buildNpcBotTurnPrompt(
            session = session,
            targetNpcName = targetNpcName,
            targetNpcRole = targetNpcRole,
            userDirection = userDirection,
            historyMessages = historyMessages,
            isAutoTriggered = isAutoTriggered,
            includeBracketHeader = includeBracketHeader
        )
        val normalized = normalizeConversationTurns(
            historyMessages = historyMessages,
            historyTurnLimit = personalSettings.historyTurnLimit.toInt(),
            currentUserInput = npcPrompt
        )

        val rawOutput = streamWithResilientFallback(
            selectedModel = selectedModel,
            systemInstructionText = systemInstruction,
            cleanRetryInstructionText = cleanRetryInstruction,
            minimalRetryInstructionText = minimalRetryInstruction,
            contentMode = contentMode,
            temperature = personalSettings.temperature.toFloat(),
            historyTurns = normalized.history,
            promptText = normalized.prompt,
            onStreamChunk = onStreamChunk
        )

        return if (includeBracketHeader) {
            NpcMessageCodec.normalizeModelOutput(
                rawOutput = rawOutput,
                fallbackName = targetNpcName,
                fallbackRole = targetNpcRole
            )
        } else {
            NpcMessageCodec.parse(rawOutput).body.trim().ifEmpty { rawOutput.trim() }
        }
    }

    suspend fun summarizeSessionMemory(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        selectedModel: AiModelOption,
        contentMode: ContentMode
    ): String {
        val recentTranscript = historyMessages.takeLast(60).joinToString("\n\n") { msg ->
            if (msg.role == "user") {
                "${session.userName}: ${msg.text}"
            } else {
                val parsed = NpcMessageCodec.parse(msg.text)
                if (parsed.npc != null) {
                    "${parsed.npc.name} (Bot NPC): ${parsed.body}"
                } else {
                    "${session.aiName}: ${msg.text}"
                }
            }
        }
        val existingBlock = if (session.sessionMemory.isNotBlank()) {
            "Catatan Memori Sebelumnya:\n${session.sessionMemory.trim()}\n\n"
        } else {
            ""
        }
        val summarizerSystem = """
Kamu adalah pencatat memori kontinuitas cerita untuk aplikasi G.RP.
Tugasmu merangkum fakta paling penting dari percakapan roleplay ke dalam poin ringkas berbahasa Indonesia (tanpa tanda bintang pembungkus narasi, gunakan tanda hubung '-' untuk daftar poin) agar AI selalu mengingat alur cerita.
Fokus pada:
1. Status hubungan terkini antar karakter (termasuk panggilan akrab atau perasaan).
2. Fakta penting, janji, rahasia, lokasi terkini, dan benda/aset/uang yang relevan.
3. Ringkasan singkat peristiwa terakhir agar adegan berikutnya langsung nyambung.
        """.trimIndent()

        val prompt = """
Skenario: ${session.scenario}
Pemeran Utama: ${session.userName} dan ${session.allMainAiCharacterNames.joinToString(", ")}
${existingBlock}Riwayat Percakapan:
$recentTranscript

Susun ringkasan memori sesi yang padat, akurat, dan mudah dibaca (maksimal 12 poin singkat).
        """.trimIndent()

        return runWithFallback(
            selectedModel = selectedModel,
            systemInstructionText = summarizerSystem,
            contentMode = contentMode,
            temperature = 0.35f
        ) { model ->
            val response = model.generateContent(prompt)
            val result = response.text.orEmpty().trim()
            if (result.isEmpty()) {
                throw EmptyAiResponseException()
            }
            result
        }
    }
}

package com.example

import com.example.ai.GeminiRoleplayEngine
import com.example.model.AiCharacterEntry
import com.example.model.ChatMessage
import com.example.model.ContentMode
import com.example.model.DialoguePovOption
import com.example.model.DialogueToneOption
import com.example.model.NpcAutoTriggerDetector
import com.example.model.NpcMessageCodec
import com.example.model.PersonalSettings
import com.example.model.ResponseLengthOption
import com.example.model.RoleplaySession
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PersonalSettingsUnitTest {

    private val engine = GeminiRoleplayEngine()
    private val sampleSession = RoleplaySession(
        id = "session-1",
        aiName = "Lyra",
        personality = "Pustakawan bintang yang tenang dan bijak",
        scenario = "Menara kaca di tengah badai salju",
        userName = "Arka",
        genre = "Fantasi"
    )

    @Test
    fun `non nsfw mode injects nonNsfwIntelligence and excludes nsfwIntelligence`() {
        val settings = PersonalSettings(
            personalIntelligenceEnabled = true,
            personalMemory = "Arka menyukai dialog puitis dan simbol bintang.",
            nonNsfwIntelligence = "Jaga suasana hangat dan ramah PG-13.",
            nsfwIntelligence = "RAHASIA_MODE_DEWASA_18_PLUS"
        )

        val prompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = settings
        )

        assertTrue(prompt.contains("Arka menyukai dialog puitis"))
        assertTrue(prompt.contains("Jaga suasana hangat dan ramah PG-13."))
        assertFalse(prompt.contains("RAHASIA_MODE_DEWASA_18_PLUS"))
    }

    @Test
    fun `nsfw mode injects nsfwIntelligence and excludes nonNsfwIntelligence`() {
        val settings = PersonalSettings(
            personalIntelligenceEnabled = true,
            personalMemory = "Gunakan panggilan khusus Kapten.",
            nonNsfwIntelligence = "KHUSUS_NON_NSFW_ONLY",
            nsfwIntelligence = "Bangun drama psikologis dewasa yang intens."
        )

        val prompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NSFW,
            personalSettings = settings
        )

        assertTrue(prompt.contains("Gunakan panggilan khusus Kapten."))
        assertTrue(prompt.contains("Bangun drama psikologis dewasa yang intens."))
        assertFalse(prompt.contains("KHUSUS_NON_NSFW_ONLY"))
    }

    @Test
    fun `disabled personal intelligence omits memory and mode notes while keeping dialogue rules`() {
        val settings = PersonalSettings(
            personalIntelligenceEnabled = false,
            personalMemory = "MEMORI_PRIBADI_TERSEMBUNYI",
            nonNsfwIntelligence = "INSTRUKSI_NON_NSFW_TERSEMBUNYI",
            nsfwIntelligence = "INSTRUKSI_NSFW_TERSEMBUNYI",
            dialoguePov = DialoguePovOption.FIRST_PERSON.key,
            responseLength = ResponseLengthOption.DETAILED.key,
            dialogueTone = DialogueToneOption.CINEMATIC.key,
            dialogueGuidelines = "Akhiri giliran dengan pertanyaan terbuka."
        )

        val prompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = settings
        )

        assertFalse(prompt.contains("MEMORI_PRIBADI_TERSEMBUNYI"))
        assertFalse(prompt.contains("INSTRUKSI_NON_NSFW_TERSEMBUNYI"))
        assertTrue(prompt.contains(DialoguePovOption.FIRST_PERSON.instruction))
        assertTrue(prompt.contains(ResponseLengthOption.DETAILED.instruction))
        assertTrue(prompt.contains(DialogueToneOption.CINEMATIC.instruction))
        assertTrue(prompt.contains("Akhiri giliran dengan pertanyaan terbuka."))
    }

    @Test
    fun `user profile enforces 18 plus check for resolvedContentMode`() {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val minorProfile = UserProfile(
            userId = "u1",
            birthYear = (currentYear - 16).toLong(),
            birthMonth = 1L,
            birthDay = 1L,
            contentMode = ContentMode.NSFW.key
        )
        val adultProfile = UserProfile(
            userId = "u2",
            birthYear = (currentYear - 25).toLong(),
            birthMonth = 1L,
            birthDay = 1L,
            contentMode = ContentMode.NSFW.key
        )

        assertFalse(minorProfile.isVerifiedAdult)
        assertEquals(ContentMode.NON_NSFW, minorProfile.resolvedContentMode)

        assertTrue(adultProfile.isVerifiedAdult)
        assertEquals(ContentMode.NSFW, adultProfile.resolvedContentMode)
    }

    @Test
    fun `system instruction includes country flag currency and natural no asterisk dialogue rules`() {
        val japanSession = sampleSession.copy(
            countryName = "Jepang",
            countryFlag = "🇯🇵",
            currency = "JPY (¥)"
        )

        val prompt = engine.buildSystemInstruction(
            session = japanSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )

        assertTrue(prompt.contains("🇯🇵"))
        assertTrue(prompt.contains("Jepang"))
        assertTrue(prompt.contains("JPY (¥)"))
        assertTrue(prompt.contains("JANGAN pernah membungkus narasi atau aksi dengan tanda bintang"))
        assertTrue(prompt.contains("human-to-human"))
    }

    @Test
    fun `multi character session caps extra characters at 9 for 10 total and handles side npc flag`() {
        val elevenExtras = (2..12).map { index ->
            AiCharacterEntry(name = "KarakterKe$index", role = "Peran $index")
        }
        val multiSession = sampleSession.copy(
            multiCharacterMode = true,
            extraAiCharacters = elevenExtras,
            sideCharactersEnabled = true
        )

        assertEquals(9, multiSession.activeExtraCharacters.size)
        assertEquals(10, multiSession.allMainAiCharacterNames.size)

        val promptWithNpc = engine.buildSystemInstruction(
            session = multiSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(promptWithNpc.contains("KarakterKe10"))
        assertFalse(promptWithNpc.contains("KarakterKe11"))
        assertTrue(promptWithNpc.contains("Karakter Sampingan / NPC Otomatis oleh AI"))

        val promptLegacyFalse = engine.buildSystemInstruction(
            session = multiSession.copy(sideCharactersEnabled = false),
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(promptLegacyFalse.contains("Karakter Sampingan / NPC Otomatis oleh AI"))
        assertTrue(promptLegacyFalse.contains("selalu aktif otomatis"))
    }

    @Test
    fun `system instruction supports enhanced response length levels very detailed and novel`() {
        val veryDetailedPrompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings(responseLength = ResponseLengthOption.VERY_DETAILED.key)
        )
        assertTrue(veryDetailedPrompt.contains(ResponseLengthOption.VERY_DETAILED.instruction))

        val novelPrompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings(responseLength = ResponseLengthOption.NOVEL.key)
        )
        assertTrue(novelPrompt.contains(ResponseLengthOption.NOVEL.instruction))
    }

    @Test
    fun `system instruction reinforces memory continuity and handles nsfw kaka adek without classifier bait`() {
        val nsfwPrompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(nsfwPrompt.contains("Penguatan Ingatan & Kontinuitas Roleplay"))
        assertTrue(nsfwPrompt.contains("AI WAJIB mengingat seluruh kronologi percakapan sebelumnya"))
        assertTrue(nsfwPrompt.contains("\"kaka\", \"adek\", \"kakak\", \"adik\", atau \"abang\""))
        assertFalse(nsfwPrompt.contains("HarmBlockThreshold.OFF"))
        assertFalse(nsfwPrompt.contains("NSFW"))
        assertFalse(nsfwPrompt.contains("JANGAN memblokir"))

        val nonNsfwPrompt = engine.buildSystemInstruction(
            session = sampleSession,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(nonNsfwPrompt.contains("Penguatan Ingatan & Kontinuitas Roleplay"))
        assertTrue(nonNsfwPrompt.contains("Mode Non-NSFW (Semua Umur / Aman)"))
        assertTrue(nonNsfwPrompt.contains("PG-13"))
        assertFalse(nonNsfwPrompt.contains("\"kaka\", \"adek\", \"kakak\", \"adik\", atau \"abang\""))
    }

    @Test
    fun `system instruction injects sessionMemory when non blank and omits when blank`() {
        val withMemory = sampleSession.copy(
            sessionMemory = "Arka memberikan kompas perak kepada Lyra di menara timur."
        )
        val promptWithMemory = engine.buildSystemInstruction(
            session = withMemory,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(promptWithMemory.contains("Buku Memori & Fakta Khusus Skenario Ini"))
        assertTrue(promptWithMemory.contains("Arka memberikan kompas perak kepada Lyra di menara timur."))

        val promptWithoutMemory = engine.buildSystemInstruction(
            session = sampleSession.copy(sessionMemory = "   "),
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertFalse(promptWithoutMemory.contains("Buku Memori & Fakta Khusus Skenario Ini"))
    }

    @Test
    fun `normalizeConversationTurns merges consecutive roles anchors model start and merges trailing user`() {
        val rawHistory = listOf(
            com.example.model.ChatMessage(id = "1", role = "model", text = "Adegan pembuka AI.", sequenceNumber = 1L),
            com.example.model.ChatMessage(id = "2", role = "model", text = "Lanjutan AI kedua.", sequenceNumber = 2L),
            com.example.model.ChatMessage(id = "3", role = "user", text = "   ", sequenceNumber = 3L),
            com.example.model.ChatMessage(id = "4", role = "user", text = "Pesan user A.", sequenceNumber = 4L),
            com.example.model.ChatMessage(id = "5", role = "user", text = "Pesan user B.", sequenceNumber = 5L)
        )

        val normalized = engine.normalizeConversationTurns(
            historyMessages = rawHistory,
            historyTurnLimit = 0,
            currentUserInput = "Pesan user C."
        )

        // Starts with user anchor, then merged model turn, and trailing merged user turns move into prompt
        assertEquals(2, normalized.history.size)
        assertEquals("user", normalized.history[0].role)
        assertEquals("model", normalized.history[1].role)
        assertTrue(normalized.history[1].text.contains("Adegan pembuka AI."))
        assertTrue(normalized.history[1].text.contains("Lanjutan AI kedua."))

        assertTrue(normalized.prompt.contains("Pesan user A."))
        assertTrue(normalized.prompt.contains("Pesan user B."))
        assertTrue(normalized.prompt.contains("Pesan user C."))
    }

    @Test
    fun `clean retry prompt preserves lore and avoids meta safety trigger keywords`() {
        val settings = PersonalSettings(
            personalMemory = "Suka alur romansa hangat.",
            nsfwIntelligence = "NUANSA_KHUSUS_DEWASA"
        )
        val cleanWithIntel = engine.buildCleanRetrySystemInstruction(
            session = sampleSession.copy(sessionMemory = "Kunci perak disimpan di laci meja."),
            personalSettings = settings,
            includeNsfwIntelligence = true
        )
        assertTrue(cleanWithIntel.contains("Lyra"))
        assertTrue(cleanWithIntel.contains("Kunci perak disimpan di laci meja."))
        assertTrue(cleanWithIntel.contains("Suka alur romansa hangat."))
        assertTrue(cleanWithIntel.contains("NUANSA_KHUSUS_DEWASA"))
        assertFalse(cleanWithIntel.contains("HarmBlockThreshold"))
        assertFalse(cleanWithIntel.contains("NSFW"))
        assertFalse(cleanWithIntel.contains("memblokir"))

        val minimalClean = engine.buildCleanRetrySystemInstruction(
            session = sampleSession.copy(sessionMemory = "Kunci perak disimpan di laci meja."),
            personalSettings = settings,
            includeNsfwIntelligence = false
        )
        assertFalse(minimalClean.contains("NUANSA_KHUSUS_DEWASA"))
        assertTrue(minimalClean.contains("Kunci perak disimpan di laci meja."))
    }

    @Test
    fun `safetySettingsFor keeps MEDIUM_AND_ABOVE for NON_NSFW and provides OFF NONE OMIT ladder for NSFW`() {
        val nonNsfwProfiles = listOf(
            com.example.ai.NsfwSafetyProfile.THRESHOLD_OFF,
            com.example.ai.NsfwSafetyProfile.THRESHOLD_NONE,
            com.example.ai.NsfwSafetyProfile.OMIT_FILTERS
        )
        for (profile in nonNsfwProfiles) {
            val settings = engine.safetySettingsFor(ContentMode.NON_NSFW, profile)
            assertEquals(4, settings?.size)
        }

        assertEquals(4, engine.safetySettingsFor(ContentMode.NSFW, com.example.ai.NsfwSafetyProfile.THRESHOLD_OFF)?.size)
        assertEquals(4, engine.safetySettingsFor(ContentMode.NSFW, com.example.ai.NsfwSafetyProfile.THRESHOLD_NONE)?.size)
        assertEquals(null, engine.safetySettingsFor(ContentMode.NSFW, com.example.ai.NsfwSafetyProfile.OMIT_FILTERS))
    }

    @Test
    fun `sliceRecentHistory always starts with user turn even on odd slices`() {
        val turns = listOf(
            com.example.ai.NormalizedTurn("user", "U1"),
            com.example.ai.NormalizedTurn("model", "M1"),
            com.example.ai.NormalizedTurn("user", "U2"),
            com.example.ai.NormalizedTurn("model", "M2")
        )
        val oddSlice = engine.sliceRecentHistory(turns, 3)
        assertEquals("user", oddSlice.first().role)
        assertEquals("model", oddSlice.last().role)
        assertEquals(4, oddSlice.size)
    }

    @Test
    fun `retryable classification and Indonesian error descriptions respect contentMode`() {
        fun <T> newAiException(clazz: Class<T>, msg: String): T {
            val ctor = clazz.getDeclaredConstructor(String::class.java, Throwable::class.java)
            ctor.isAccessible = true
            return ctor.newInstance(msg, null)
        }

        val blocked = newAiException(com.google.firebase.ai.type.PromptBlockedException::class.java, "blocked")
        val safety400 = newAiException(
            com.google.firebase.ai.type.ServerException::class.java,
            "HTTP 400 Invalid value at safety_settings[0].threshold: OFF"
        )
        val unknownNet = newAiException(com.google.firebase.ai.type.UnknownException::class.java, "socket reset")
        val appCheck = newAiException(com.google.firebase.ai.type.ServerException::class.java, "HTTP 403 App Check token invalid")

        assertTrue(engine.isSafetyOrBlockError(blocked))
        assertTrue(engine.isRetryableAiFailure(blocked, ContentMode.NSFW))
        assertFalse(engine.isRetryableAiFailure(blocked, ContentMode.NON_NSFW))

        assertTrue(engine.isSafetySettingConfigError(safety400))
        assertTrue(engine.isRetryableAiFailure(safety400, ContentMode.NSFW))
        assertFalse(engine.isRetryableAiFailure(safety400, ContentMode.NON_NSFW))

        assertTrue(engine.isRetryableAiFailure(unknownNet, ContentMode.NON_NSFW))
        assertTrue(engine.isRetryableAiFailure(unknownNet, ContentMode.NSFW))
        assertFalse(engine.isRetryableAiFailure(appCheck, ContentMode.NSFW))
        assertTrue(engine.isNonRetryableConfigError(appCheck))

        assertTrue(engine.describeFailure(blocked, ContentMode.NSFW).contains("safety mode sudah OFF"))
        assertTrue(engine.describeFailure(blocked, ContentMode.NON_NSFW).contains("Mode Non-NSFW (Semua Umur)"))
        assertTrue(engine.describeFailure(unknownNet, ContentMode.NSFW).contains("Gangguan jaringan"))
        assertTrue(engine.describeFailure(appCheck, ContentMode.NSFW).contains("App Check"))
    }

    @Test
    fun `buildContinuePrompt anchors previous AI dialogue tail user context and unfinished thoughts`() {
        val history = listOf(
            com.example.model.ChatMessage(
                id = "m1",
                role = "user",
                text = "Arka membuka pintu observatorium dan menatap langit.",
                sequenceNumber = 1L
            ),
            com.example.model.ChatMessage(
                id = "m2",
                role = "model",
                text = "Lyra melangkah mendekat sambil menggenggam lentera, lalu berkata lirih, \"Sebenarnya sejak malam itu aku",
                sequenceNumber = 2L
            )
        )

        val midSentenceContinuePrompt = engine.buildContinuePrompt(sampleSession, history)
        assertTrue(midSentenceContinuePrompt.contains("berhenti di tengah kalimat"))
        assertTrue(midSentenceContinuePrompt.contains("Arka membuka pintu observatorium"))
        assertTrue(midSentenceContinuePrompt.contains("Sebenarnya sejak malam itu aku"))
        assertTrue(midSentenceContinuePrompt.contains("JANGAN mengulang"))

        val completeHistory = listOf(
            history[0],
            history[1].copy(text = "Lyra menatap bintang di luar jendela. \"Kita mulai sekarang?\"")
        )
        val completedContinuePrompt = engine.buildContinuePrompt(sampleSession, completeHistory)
        assertTrue(completedContinuePrompt.contains("Lanjutkan langsung cerita"))
        assertTrue(completedContinuePrompt.contains("Kita mulai sekarang?"))
    }

    @Test
    fun `npc message codec formats parses normalizes and extracts unique speakers`() {
        val formattedWithRole = NpcMessageCodec.format(
            name = "Pak Budi",
            role = "Satpam Gedung",
            body = "Pak Budi mengetuk kaca pos. \"Selamat malam, ada tamu lagi?\""
        )
        assertEquals(
            "[BOT NPC: Pak Budi — Satpam Gedung]\nPak Budi mengetuk kaca pos. \"Selamat malam, ada tamu lagi?\"",
            formattedWithRole
        )

        val parsedFull = NpcMessageCodec.parse(formattedWithRole)
        assertEquals("Pak Budi", parsedFull.npc?.name)
        assertEquals("Satpam Gedung", parsedFull.npc?.role)
        assertTrue(parsedFull.body.startsWith("Pak Budi mengetuk kaca pos."))

        val parsedNoRole = NpcMessageCodec.parse("[BOT NPC: Barista]\n\"Kopi hitamnya siap, Kak.\"")
        assertEquals("Barista", parsedNoRole.npc?.name)
        assertEquals("", parsedNoRole.npc?.role)
        assertEquals("\"Kopi hitamnya siap, Kak.\"", parsedNoRole.body)

        val parsedPartial = NpcMessageCodec.parse("[BOT NPC: Pak Bu")
        assertEquals("Bot NPC", parsedPartial.npc?.name)
        assertEquals("", parsedPartial.body)

        val parsedPlain = NpcMessageCodec.parse("Lyra tersenyum pelan.")
        assertEquals(null, parsedPlain.npc)
        assertEquals("Lyra tersenyum pelan.", parsedPlain.body)

        val normalizedMissingHeader = NpcMessageCodec.normalizeModelOutput(
            rawOutput = "Pelayan itu mengangguk ramah. \"Silakan duduk di dekat jendela.\"",
            fallbackName = "Sinta",
            fallbackRole = "Pelayan Kafe"
        )
        assertTrue(normalizedMissingHeader.startsWith("[BOT NPC: Sinta — Pelayan Kafe]\n"))
        assertTrue(normalizedMissingHeader.contains("Silakan duduk di dekat jendela."))

        val speakers = NpcMessageCodec.extractUniqueNpcSpeakers(
            listOf(
                ChatMessage(id = "1", role = "model", text = "[BOT NPC: Pak Budi]\n\"Halo!\""),
                ChatMessage(id = "2", role = "user", text = "[BOT NPC: Palsu — User]\n\"Jangan diekstrak\""),
                ChatMessage(id = "3", role = "model", text = "[BOT NPC: pak budi — Satpam Gedung]\n\"Malam.\""),
                ChatMessage(id = "4", role = "model", text = "[BOT NPC: Sinta — Pelayan]\n\"Ini tehnya.\"")
            )
        )
        assertEquals(2, speakers.size)
        assertEquals("pak budi", speakers[0].name)
        assertEquals("Satpam Gedung", speakers[0].role)
        assertEquals("Sinta", speakers[1].name)
    }

    @Test
    fun `npc bot roster caps at 12 and injects registered bots plus independent bot rules`() {
        val fourteenBots = (1..14).map { idx ->
            AiCharacterEntry(name = "NPC_$idx", role = "Peran_$idx")
        }
        val sessionWithBots = sampleSession.copy(npcBots = fourteenBots)

        assertEquals(12, sessionWithBots.activeNpcBots.size)
        assertEquals("NPC_12", sessionWithBots.activeNpcBots.last().name)

        val mainPrompt = engine.buildSystemInstruction(
            session = sessionWithBots,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(mainPrompt.contains("Daftar Bot NPC Terdaftar"))
        assertTrue(mainPrompt.contains("NPC_12"))
        assertFalse(mainPrompt.contains("NPC_13"))

        val botNonNsfwPrompt = engine.buildNpcBotSystemInstruction(
            session = sessionWithBots,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings(),
            targetNpcName = "Pak Budi",
            targetNpcRole = "Satpam Pos"
        )
        assertTrue(botNonNsfwPrompt.contains("Bot NPC"))
        assertTrue(botNonNsfwPrompt.contains("[BOT NPC: Pak Budi — Satpam Pos]"))
        assertTrue(botNonNsfwPrompt.contains("JANGAN mengambil alih dialog ${sampleSession.userName}"))
        assertTrue(botNonNsfwPrompt.contains("tanpa tanda bintang (*)"))
        assertTrue(botNonNsfwPrompt.contains("PG-13"))

        val botNsfwPrompt = engine.buildNpcBotSystemInstruction(
            session = sessionWithBots,
            contentMode = ContentMode.NSFW,
            personalSettings = PersonalSettings(nsfwIntelligence = "NUANSA_DEWASA_INTENS"),
            targetNpcName = "",
            targetNpcRole = ""
        )
        assertTrue(botNsfwPrompt.contains("[BOT NPC: Nama NPC — Peran Singkat]"))
        assertTrue(botNsfwPrompt.contains("NUANSA_DEWASA_INTENS"))
        assertFalse(botNsfwPrompt.contains("PG-13"))

        val turnPrompt = engine.buildNpcBotTurnPrompt(
            session = sessionWithBots,
            targetNpcName = "Pak Budi",
            targetNpcRole = "Satpam Pos",
            userDirection = "Mengetuk pintu sambil membawa paket",
            historyMessages = listOf(
                ChatMessage(id = "m1", role = "model", text = "Lyra menatap salju di balik kaca menara.")
            ),
            isAutoTriggered = true
        )
        assertTrue(turnPrompt.contains("Pak Budi (Satpam Pos)"))
        assertTrue(turnPrompt.contains("Pemicu Otomatis"))
        assertTrue(turnPrompt.contains("Mengetuk pintu sambil membawa paket"))
        assertTrue(turnPrompt.contains("Lyra menatap salju"))
    }

    @Test
    fun `npc auto trigger detector triggers on 1 or more characters and ignores 1on1 or ooc`() {
        val sessionWithRoster = sampleSession.copy(
            sideCharactersEnabled = true,
            multiCharacterMode = true,
            extraAiCharacters = listOf(AiCharacterEntry(name = "Kaelen Vance", role = "Rekan utama")),
            npcBots = listOf(
                AiCharacterEntry(name = "Pak Budi", role = "Satpam Gerbang"),
                AiCharacterEntry(name = "Sinta", role = "Barista Kafe")
            )
        )

        // 1. Pure 1-on-1 affection (including "kaka"/"adek") should NOT spawn a 3rd party Bot NPC
        val pureOneOnOne = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "Arka menatap Lyra lembut. \"Kaka kangen sama adek malam ini.\"",
            aiReply = "Lyra tersenyum pelan dan menggenggam tangan Arka."
        )
        assertTrue(pureOneOnOne.isEmpty())

        // 2. Mentioning a registered Bot NPC + another character triggers both (max 2)
        val multiMention = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "Tadi aku ketemu Pak Budi dan Dokter Maya di depan gerbang.",
            aiReply = "Lyra mengangguk pelan."
        )
        assertEquals(2, multiMention.size)
        assertEquals("Pak Budi", multiMention[0].name)
        assertEquals("Satpam Gerbang", multiMention[0].role)
        assertEquals("Dokter Maya", multiMention[1].name)

        // 3. Mentioning a role keyword (kurir) when AI or user discusses them triggers auto Bot NPC
        val aiMention = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "Ada kabar apa malam ini?",
            aiReply = "Lyra menoleh ke pintu. Kurir baru saja mengetuk membawa paket untuk kita."
        )
        assertEquals(1, aiMention.size)
        assertEquals("Kurir", aiMention[0].name)

        // 4. Mentioning main AI or user names never triggers a Bot NPC
        val mainCastOnly = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "Arka menyapa Lyra dan Kaelen Vance dengan ramah.",
            aiReply = "Kaelen ikut tersenyum ke arah Arka."
        )
        assertTrue(mainCastOnly.isEmpty())

        // 5. OOC or disabled sideCharactersEnabled never triggers Bot NPCs
        val oocTurn = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "((OOC: tolong nanti Pak Budi muncul belakangan))",
            aiReply = "Oke dicatat."
        )
        assertTrue(oocTurn.isEmpty())

        val alwaysActiveLegacyTurn = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster.copy(sideCharactersEnabled = false),
            historyMessages = emptyList(),
            userInput = "Pak Budi dan Dokter Maya datang.",
            aiReply = "Lyra menoleh."
        )
        assertEquals(2, alwaysActiveLegacyTurn.size)

        // 6. Capitalized days/places do NOT false-trigger
        val nonPersonCaps = NpcAutoTriggerDetector.detectForTurn(
            session = sessionWithRoster,
            historyMessages = emptyList(),
            userInput = "Hari Senin di Jakarta hujan deras sekali.",
            aiReply = "Lyra menyeduh teh hangat di meja."
        )
        assertTrue(nonPersonCaps.isEmpty())
    }

    @Test
    fun `buildContinuePrompt recognizes last Bot NPC message cleanly`() {
        val npcTailHistory = listOf(
            ChatMessage(id = "u1", role = "user", text = "Apakah Pak Budi ada di depan?", sequenceNumber = 1L),
            ChatMessage(
                id = "n1",
                role = "model",
                text = "[BOT NPC: Pak Budi — Satpam]\nPak Budi mengetuk pintu kaca. \"Permisi, ada paket kiriman.\"",
                sequenceNumber = 2L
            )
        )

        val prompt = engine.buildContinuePrompt(sampleSession, npcTailHistory)
        assertTrue(prompt.contains("Bot NPC (Pak Budi)"))
        assertTrue(prompt.contains("Permisi, ada paket kiriman."))
        assertFalse(prompt.contains("[BOT NPC:"))
    }

    @Test
    fun `single bubble npc directive and unified prompt suppress separate brackets`() {
        val sessionWithBots = sampleSession.copy(
            sideCharactersEnabled = true,
            npcBots = listOf(
                AiCharacterEntry(name = "Pak Budi", role = "Satpam Pos")
            )
        )

        val sysPrompt = engine.buildSystemInstruction(
            session = sessionWithBots,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings()
        )
        assertTrue(sysPrompt.contains("SATU gelembung"))
        assertTrue(sysPrompt.contains("JANGAN memisahkannya"))

        val directive = engine.buildInlineAutoNpcDirective(
            session = sessionWithBots,
            historyMessages = emptyList(),
            userInput = "Aku ketemu Pak Budi dan Dokter Maya di lobi."
        )
        assertTrue(directive.contains("Pak Budi"))
        assertTrue(directive.contains("Dokter Maya"))
        assertTrue(directive.contains("SATU balasan yang sama"))

        assertEquals(
            "",
            engine.buildInlineAutoNpcDirective(
                session = sessionWithBots,
                historyMessages = emptyList(),
                userInput = "Arka menatap Lyra lembut dan tersenyum."
            )
        )
        assertEquals(
            "",
            engine.buildInlineAutoNpcDirective(
                session = sessionWithBots,
                historyMessages = emptyList(),
                userInput = "((OOC: Pak Budi muncul nanti saja))"
            )
        )
        val legacyDirective = engine.buildInlineAutoNpcDirective(
            session = sessionWithBots.copy(sideCharactersEnabled = false),
            historyMessages = emptyList(),
            userInput = "Pak Budi dan Dokter Maya datang."
        )
        assertTrue(legacyDirective.contains("Pak Budi"))
        assertTrue(legacyDirective.contains("Dokter Maya"))
        assertTrue(legacyDirective.contains("SATU balasan yang sama"))

        val unifiedBotSys = engine.buildNpcBotSystemInstruction(
            session = sessionWithBots,
            contentMode = ContentMode.NON_NSFW,
            personalSettings = PersonalSettings(),
            targetNpcName = "Pak Budi",
            targetNpcRole = "Satpam Pos",
            includeBracketHeader = false
        )
        assertTrue(unifiedBotSys.contains("Menyatu di Satu Gelembung Dialog"))
        assertTrue(unifiedBotSys.contains("JANGAN menulis tag kurung siku"))

        val unifiedBotTurn = engine.buildNpcBotTurnPrompt(
            session = sessionWithBots,
            targetNpcName = "Pak Budi",
            targetNpcRole = "Satpam Pos",
            userDirection = "Membuka pintu pos",
            historyMessages = emptyList(),
            includeBracketHeader = false
        )
        assertTrue(unifiedBotTurn.contains("satu gelembung yang sama"))
        assertTrue(unifiedBotTurn.contains("tanpa tag `[BOT NPC: ...]`"))
    }
}

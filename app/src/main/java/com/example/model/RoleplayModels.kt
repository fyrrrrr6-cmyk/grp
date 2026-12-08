package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

enum class ContentMode(val key: String, val label: String, val shortLabel: String) {
    NON_NSFW(
        key = "NON_NSFW",
        label = "Mode Non-NSFW (Aman / <18+)",
        shortLabel = "Non-NSFW"
    ),
    NSFW(
        key = "NSFW",
        label = "Mode NSFW / Dewasa (18+)",
        shortLabel = "NSFW 18+"
    );

    companion object {
        fun fromKey(raw: String?): ContentMode =
            entries.firstOrNull { it.key == raw } ?: NON_NSFW
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val birthYear: Long = 0L,
    val birthMonth: Long = 0L,
    val birthDay: Long = 0L,
    val contentMode: String = ContentMode.NON_NSFW.key,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasBirthDate: Boolean
        get() = birthYear in 1900L..2100L && birthMonth in 1L..12L && birthDay in 1L..31L

    val ageYears: Int?
        get() = if (hasBirthDate) {
            AgeVerificationUtils.calculateAgeYears(
                year = birthYear.toInt(),
                month = birthMonth.toInt(),
                day = birthDay.toInt()
            )
        } else {
            null
        }

    val isVerifiedAdult: Boolean
        get() = (ageYears ?: 0) >= 18

    val resolvedContentMode: ContentMode
        get() {
            val mode = ContentMode.fromKey(contentMode)
            return if (mode == ContentMode.NSFW && !isVerifiedAdult) {
                ContentMode.NON_NSFW
            } else {
                mode
            }
        }
}

object AgeVerificationUtils {
    private val MONTH_NAMES = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    fun isValidBirthDate(year: Int, month: Int, day: Int): Boolean {
        val today = Calendar.getInstance()
        val currentYear = today.get(Calendar.YEAR)
        if (year < 1900 || year > currentYear) return false
        if (month < 1 || month > 12) return false
        if (day < 1 || day > 31) return false

        return try {
            val cal = Calendar.getInstance().apply {
                isLenient = false
                set(year, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis // triggers strict validation
            !cal.after(today)
        } catch (_: Exception) {
            false
        }
    }

    fun calculateAgeYears(year: Int, month: Int, day: Int): Int {
        if (!isValidBirthDate(year, month, day)) return 0
        val today = Calendar.getInstance()
        var age = today.get(Calendar.YEAR) - year
        val currentMonth = today.get(Calendar.MONTH) + 1
        val currentDay = today.get(Calendar.DAY_OF_MONTH)
        if (currentMonth < month || (currentMonth == month && currentDay < day)) {
            age--
        }
        return age.coerceAtLeast(0)
    }

    fun isAdult(year: Int, month: Int, day: Int): Boolean =
        isValidBirthDate(year, month, day) && calculateAgeYears(year, month, day) >= 18

    fun formatBirthDate(year: Int, month: Int, day: Int): String {
        val monthName = MONTH_NAMES.getOrElse(month - 1) { month.toString() }
        return "$day $monthName $year"
    }
}

@Keep
@IgnoreExtraProperties
data class AiCharacterEntry(
    val name: String = "",
    val role: String = ""
)

@Keep
@IgnoreExtraProperties
data class RoleplaySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val aiName: String = "",
    val personality: String = "",
    val scenario: String = "",
    val userName: String = "",
    val genre: String = "Fantasi",
    val countryName: String = "Indonesia",
    val countryFlag: String = "🇮🇩",
    val currency: String = "IDR (Rp)",
    val multiCharacterMode: Boolean = false,
    val extraAiCharacters: List<AiCharacterEntry> = emptyList(),
    val sideCharactersEnabled: Boolean = true,
    val npcBots: List<AiCharacterEntry> = emptyList(),
    val sessionMemory: String = "",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val activeExtraCharacters: List<AiCharacterEntry>
        get() = if (multiCharacterMode) {
            extraAiCharacters.filter { it.name.isNotBlank() }.take(9)
        } else {
            emptyList()
        }

    @get:Exclude
    val activeNpcBots: List<AiCharacterEntry>
        get() = npcBots.filter { it.name.isNotBlank() }.take(12)

    @get:Exclude
    val allMainAiCharacterNames: List<String>
        get() = buildList {
            if (aiName.isNotBlank()) add(aiName.trim())
            activeExtraCharacters.forEach { add(it.name.trim()) }
        }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val role: String = "user",
    val text: String = "",
    val sequenceNumber: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class NpcSpeakerInfo(
    val name: String,
    val role: String = ""
)

data class ParsedNpcMessage(
    val npc: NpcSpeakerInfo?,
    val body: String
)

object NpcMessageCodec {
    private val HEADER_REGEX = Regex(
        pattern = "^\\s*\\[BOT\\s+NPC\\s*:\\s*([^\\]\\r\\n]+)]\\s*(?:\\r?\\n)?",
        option = RegexOption.IGNORE_CASE
    )
    private val PARTIAL_HEADER_PREFIX_REGEX = Regex(
        pattern = "^\\s*\\[BOT\\s+NPC\\b[^\\]]*$",
        option = RegexOption.IGNORE_CASE
    )

    fun format(name: String, role: String = "", body: String): String {
        val cleanName = sanitizeHeaderPart(name).ifBlank { "NPC Sekitar" }
        val cleanRole = sanitizeHeaderPart(role)
        val header = if (cleanRole.isNotEmpty()) {
            "[BOT NPC: $cleanName — $cleanRole]"
        } else {
            "[BOT NPC: $cleanName]"
        }
        val cleanBody = body.trim()
        return if (cleanBody.isEmpty()) header else "$header\n$cleanBody"
    }

    fun parse(rawText: String): ParsedNpcMessage {
        if (rawText.isBlank()) return ParsedNpcMessage(npc = null, body = rawText)
        val match = HEADER_REGEX.find(rawText)
        if (match != null) {
            val payload = match.groupValues[1].trim()
            val (name, role) = splitNameAndRole(payload)
            val body = rawText.substring(match.range.last + 1).trimStart()
            return ParsedNpcMessage(
                npc = NpcSpeakerInfo(name = name, role = role),
                body = body
            )
        }
        if (PARTIAL_HEADER_PREFIX_REGEX.matches(rawText.trimStart())) {
            return ParsedNpcMessage(
                npc = NpcSpeakerInfo(name = "Bot NPC", role = ""),
                body = ""
            )
        }
        return ParsedNpcMessage(npc = null, body = rawText)
    }

    fun normalizeModelOutput(
        rawOutput: String,
        fallbackName: String = "",
        fallbackRole: String = ""
    ): String {
        val trimmed = rawOutput.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = parse(trimmed)
        return if (parsed.npc != null) {
            val resolvedName = parsed.npc.name.ifBlank { fallbackName.ifBlank { "NPC Sekitar" } }
            val resolvedRole = parsed.npc.role.ifBlank { fallbackRole }
            format(resolvedName, resolvedRole, parsed.body.ifBlank { trimmed })
        } else {
            format(
                name = fallbackName.ifBlank { "NPC Sekitar" },
                role = fallbackRole,
                body = trimmed
            )
        }
    }

    fun extractUniqueNpcSpeakers(messages: List<ChatMessage>): List<NpcSpeakerInfo> {
        val seen = linkedMapOf<String, NpcSpeakerInfo>()
        for (msg in messages) {
            if (msg.role != "model") continue
            val npc = parse(msg.text).npc ?: continue
            val key = npc.name.trim().lowercase()
            if (key.isEmpty()) continue
            val existing = seen[key]
            if (existing == null || (existing.role.isBlank() && npc.role.isNotBlank())) {
                seen[key] = npc
            }
        }
        return seen.values.toList()
    }

    private fun sanitizeHeaderPart(raw: String): String =
        raw.replace("[", "")
            .replace("]", "")
            .replace("\n", " ")
            .replace("\r", " ")
            .trim()

    private fun splitNameAndRole(payload: String): Pair<String, String> {
        val separators = listOf(" — ", " | ", " - ")
        for (sep in separators) {
            val idx = payload.indexOf(sep)
            if (idx > 0) {
                val name = payload.substring(0, idx).trim()
                val role = payload.substring(idx + sep.length).trim()
                if (name.isNotEmpty()) return name to role
            }
        }
        return payload.ifBlank { "Bot NPC" } to ""
    }
}

object NpcBotPresets {
    val quickTemplates = listOf(
        AiCharacterEntry(name = "Pelayan / Barista", role = "Ramah, cekatan melayani, dan peka pada suasana meja"),
        AiCharacterEntry(name = "Petugas / Satpam", role = "Waspada, tegas menjaga aturan lokasi, namun bisa diajak bicara"),
        AiCharacterEntry(name = "Rekan / Teman Sekitar", role = "Akrab, spontan berkomentar, dan mengenal dinamika karakter utama"),
        AiCharacterEntry(name = "Dokter / Paramedis", role = "Tenang, profesional, dan teliti memeriksa kondisi tokoh"),
        AiCharacterEntry(name = "Pedagang / Kasir", role = "Cerdik bernegosiasi, tahu gosip sekitar, dan memakai mata uang lokal"),
        AiCharacterEntry(name = "Pengemudi / Kurir", role = "Cepat tanggap mengantar paket atau perjalanan sambil bercerita")
    )
}

object NpcAutoTriggerDetector {
    private val HONORIFIC_NAME_REGEX = Regex(
        pattern = """\b(pak|bapak|bu|ibu|mas|mbak|bang|abang|kak|kakak|dek|adek|adik|om|tante|dokter|dr\.?|inspektur|kapten|komandan|tuan|nyonya|nona|prof\.?|ustadz?|ustazah|mr\.?|mrs\.?|ms\.?|sir|lady)\s+([a-zA-ZÀ-ÿ][a-zA-ZÀ-ÿ'-]{1,18})\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val SI_NAME_REGEX = Regex(
        pattern = """\bsi\s+([a-zA-ZÀ-ÿ][a-zA-ZÀ-ÿ'-]{1,18})\b""",
        option = RegexOption.IGNORE_CASE
    )
    private val CUE_PROPER_NAME_REGEX = Regex(
        pattern = """\b(?:sama|bersama|bareng|dengan|ketemu|bertemu|temui|menemui|telepon|nelpon|menelepon|hubungin|hubungi|menghubungi|panggil|memanggil|ajak|mengajak|katanya|kata|ujar|ucap|menurut|tanya|tanyakan|bilang|lapor|titip|minta|undang|mengundang|ngobrol sama|bicara dengan|membicarakan|cerita soal|tentang|namanya|bernama)\s+([A-ZÀ-ÿ][a-zA-ZÀ-ÿ'-]{1,18}(?:\s*(?:,|dan|atau|serta|&)\s*[A-ZÀ-ÿ][a-zA-ZÀ-ÿ'-]{1,18})*)""",
        option = RegexOption.IGNORE_CASE
    )
    private val CHAIN_SEPARATOR_REGEX = Regex("""\s*(?:,|&|\bdan\b|\batau\b|\bserta\b)\s*""", RegexOption.IGNORE_CASE)

    private val NON_PERSON_FOLLOW_WORDS = setOf(
        "itu", "ini", "tadi", "tersebut", "yang", "sana", "sini", "situ", "nya",
        "mereka", "kami", "kita", "kamu", "anda", "dia", "kau", "aku", "saya", "gue", "lo",
        "sudah", "udah", "lagi", "baru", "masih", "bisa", "mau", "harus", "tidak", "tak", "gak", "nggak",
        "belum", "akan", "sedang", "adalah", "kalau", "kalo", "jika", "bila", "karena", "saja", "aja",
        "dulu", "sekarang", "nanti", "besok", "kemarin", "tanya", "bilang", "kata", "minta", "suruh",
        "kasih", "beri", "bawa", "lihat", "datang", "pergi", "pulang", "masuk", "keluar", "duduk",
        "berdiri", "kenapa", "siapa", "apa", "mana", "kapan", "bagaimana", "gimana", "baik", "ramah",
        "galak", "tua", "muda", "sakit", "marah", "senang", "sibuk", "juga", "pun", "sama", "dari",
        "ke", "di", "ya", "yah", "nih", "sih", "dong", "deh", "kok", "lah", "kah", "sendiri", "ku",
        "mu", "orang", "sekarang", "lain", "satu", "dua", "semua", "sendirian", "siap", "tahu", "tau"
    )

    private val NON_PERSON_CAPITALIZED_WORDS = NON_PERSON_FOLLOW_WORDS + setOf(
        "senin", "selasa", "rabu", "kamis", "jumat", "sabtu", "minggu",
        "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus",
        "september", "oktober", "november", "desember",
        "indonesia", "jakarta", "bandung", "surabaya", "bali", "yogyakarta", "jogja", "medan",
        "jepang", "tokyo", "korea", "seoul", "amerika", "inggris", "london", "prancis", "paris",
        "tuhan", "allah", "gemini", "bot", "npc", "ooc", "idr", "usd", "jpy", "krw", "gbp", "eur",
        "pagi", "siang", "sore", "malam", "hal", "soal", "masalah", "kabar", "rencana", "acara",
        "kafe", "kantor", "rumah", "sekolah", "kampus", "toko", "warung", "restoran", "jalan",
        "gedung", "kamar", "pintu", "meja", "kopi", "teh", "makan", "kerja", "tugas", "berkas"
    )

    private val HONORIFIC_ROLE_MAP = mapOf(
        "dokter" to "Dokter yang menangani situasi",
        "dr" to "Dokter yang menangani situasi",
        "dr." to "Dokter yang menangani situasi",
        "inspektur" to "Penyelidik / aparat yang memeriksa situasi",
        "kapten" to "Pemimpin tim / petugas lapangan",
        "komandan" to "Atasan / komandan operasional",
        "satpam" to "Satpam penjaga lokasi"
    )

    private val ROLE_KEYWORD_ENTRIES: List<Triple<Regex, String, String>> = listOf(
        Triple(Regex("""\b(?:pelayan|pramusaji|waiter|waitress)\b""", RegexOption.IGNORE_CASE), "Pelayan", "Ramah, cekatan melayani tamu, dan peka pada suasana sekitar"),
        Triple(Regex("""\bbarista\b""", RegexOption.IGNORE_CASE), "Barista", "Cekatan meracik minuman sambil menimpali obrolan ringan"),
        Triple(Regex("""\bkasir\b""", RegexOption.IGNORE_CASE), "Kasir", "Cepat mengurus pembayaran dengan mata uang lokal dan tahu kondisi tempat"),
        Triple(Regex("""\b(?:satpam|security|penjaga keamanan)\b""", RegexOption.IGNORE_CASE), "Satpam", "Waspada menjaga ketertiban area, tegas namun komunikatif"),
        Triple(Regex("""\bresepsionis\b""", RegexOption.IGNORE_CASE), "Resepsionis", "Profesional menyambut tamu serta mengetahui jadwal dan penghuni lokasi"),
        Triple(Regex("""\b(?:dokter|tabib)\b""", RegexOption.IGNORE_CASE), "Dokter", "Tenang, teliti memeriksa kondisi tokoh, dan memberi saran medis"),
        Triple(Regex("""\b(?:perawat|suster|paramedis)\b""", RegexOption.IGNORE_CASE), "Perawat", "Sigap membantu penanganan medis dan menenangkan keadaan"),
        Triple(Regex("""\b(?:polisi|petugas polisi)\b""", RegexOption.IGNORE_CASE), "Petugas Polisi", "Tegas memeriksa keadaan, meminta keterangan, dan menjaga keamanan"),
        Triple(Regex("""\b(?:detektif|penyidik)\b""", RegexOption.IGNORE_CASE), "Detektif", "Tajam mengamati petunjuk dan mengajukan pertanyaan penting"),
        Triple(Regex("""\b(?:sopir|supir|pengemudi|ojol|driver)\b""", RegexOption.IGNORE_CASE), "Pengemudi", "Luwes mengantar perjalanan sambil berkomentar santai"),
        Triple(Regex("""\b(?:kurir|pengantar paket)\b""", RegexOption.IGNORE_CASE), "Kurir", "Cepat datang mengantar kiriman atau kabar penting"),
        Triple(Regex("""\btetangga\b""", RegexOption.IGNORE_CASE), "Tetangga", "Akrab dengan lingkungan sekitar dan peka pada peristiwa di dekat lokasi"),
        Triple(Regex("""\b(?:pedagang|penjual|pemilik toko|pemilik warung)\b""", RegexOption.IGNORE_CASE), "Pedagang", "Cerdik menawar dengan mata uang lokal dan tahu berita sekitar"),
        Triple(Regex("""\b(?:bos|atasan|manajer|direktur|supervisor)\b""", RegexOption.IGNORE_CASE), "Atasan / Manajer", "Tegas dalam urusan pekerjaan dan ikut menilai situasi"),
        Triple(Regex("""\b(?:sekretaris|asisten)\b""", RegexOption.IGNORE_CASE), "Sekretaris", "Rapi mengingatkan jadwal, tamu, maupun pesan penting"),
        Triple(Regex("""\b(?:rekan kerja|teman sekantor|kolega)\b""", RegexOption.IGNORE_CASE), "Rekan Kerja", "Akrab membahas pekerjaan sekaligus dinamika antar tokoh"),
        Triple(Regex("""\b(?:klien|tamu)\b""", RegexOption.IGNORE_CASE), "Tamu / Klien", "Memiliki urusan langsung yang memengaruhi jalannya pembicaraan"),
        Triple(Regex("""\b(?:guru|dosen)\b""", RegexOption.IGNORE_CASE), "Pengajar", "Berwibawa memberi arahan atau menanyakan perkembangan tokoh"),
        Triple(Regex("""\b(?:pelatih|coach)\b""", RegexOption.IGNORE_CASE), "Pelatih", "Disiplin memantau latihan dan memberi masukan langsung"),
        Triple(Regex("""\b(?:pengawal|bodyguard)\b""", RegexOption.IGNORE_CASE), "Pengawal", "Sigap mengamati sekitar dan menjaga keselamatan tokoh"),
        Triple(Regex("""\bpetugas\b""", RegexOption.IGNORE_CASE), "Petugas", "Siap memeriksa keperluan atau memberi informasi lokasi"),
        Triple(Regex("""\b(?:wartawan|reporter)\b""", RegexOption.IGNORE_CASE), "Wartawan", "Penasaran menggali informasi dan mengajukan pertanyaan tajam"),
        Triple(Regex("""\b(?:ayahku|ayahnya|bapakku|bapaknya|papaku|papanya)\b""", RegexOption.IGNORE_CASE), "Ayah", "Orang tua yang perhatian, tegas, dan ikut menanggapi kabar tokoh"),
        Triple(Regex("""\b(?:ibuku|ibunya|mamaku|mamanya|bundaku|bundanya)\b""", RegexOption.IGNORE_CASE), "Ibu", "Sosok ibu yang peka, hangat, dan ikut berkomentar"),
        Triple(Regex("""\b(?:kakakku|kakaknya)\b""", RegexOption.IGNORE_CASE), "Kakak", "Saudara yang akrab menimpali percakapan"),
        Triple(Regex("""\b(?:adikku|adiknya)\b""", RegexOption.IGNORE_CASE), "Adik", "Saudara yang spontan bertanya atau meramaikan suasana"),
        Triple(Regex("""\b(?:temanku|temannya|sahabatku|sahabatnya|teman-teman|rekan-rekan)\b""", RegexOption.IGNORE_CASE), "Teman Sekitar", "Akrab menimpali obrolan agar suasana lebih hidup")
    )

    fun detectForTurn(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>,
        userInput: String,
        aiReply: String,
        maxAutoNpcs: Int = 2
    ): List<NpcSpeakerInfo> {
        if (maxAutoNpcs <= 0) return emptyList()
        val trimmedInput = userInput.trim()
        if (trimmedInput.startsWith("((OOC", ignoreCase = true)) return emptyList()

        val excludedNames = buildExcludedNameTokens(session)
        val mainAiOwnRoleSnippet = buildMainAiRoleContext(session)
        val knownNpcs = buildKnownNpcs(session, historyMessages)

        val collected = linkedMapOf<String, NpcSpeakerInfo>()

        fun addCandidate(candidate: NpcSpeakerInfo) {
            if (collected.size >= maxAutoNpcs) return
            val cleanName = candidate.name.trim()
            if (cleanName.isEmpty()) return
            val lower = cleanName.lowercase()
            if (lower in excludedNames) return
            val tokens = lower.split(Regex("\\s+")).filter { it.length >= 2 }
            if (tokens.any { it in excludedNames } && tokens.size == 1) return
            val key = lower
            val existing = collected[key]
            if (existing == null) {
                collected[key] = NpcSpeakerInfo(name = cleanName, role = candidate.role.trim())
            } else if (existing.role.isBlank() && candidate.role.isNotBlank()) {
                collected[key] = existing.copy(role = candidate.role.trim())
            }
        }

        // Scan user dialogue first (prioritize characters explicitly discussed by the user)
        if (trimmedInput.isNotEmpty()) {
            extractCandidatesFromText(
                text = trimmedInput,
                knownNpcs = knownNpcs,
                excludedNames = excludedNames,
                mainAiRoleContext = mainAiOwnRoleSnippet,
                includeGenericRoles = true
            ).forEach(::addCandidate)
        }

        // Also scan AI reply so if AI mentions 1+ third-party characters, the scene doesn't stay 1-on-1
        val cleanAiReply = NpcMessageCodec.parse(aiReply).body.trim()
        if (cleanAiReply.isNotEmpty() && collected.size < maxAutoNpcs) {
            val allowGenericFromAi = collected.isEmpty()
            extractCandidatesFromText(
                text = cleanAiReply,
                knownNpcs = knownNpcs,
                excludedNames = excludedNames,
                mainAiRoleContext = mainAiOwnRoleSnippet,
                includeGenericRoles = allowGenericFromAi
            ).forEach(::addCandidate)
        }

        return collected.values.take(maxAutoNpcs)
    }

    private fun buildExcludedNameTokens(session: RoleplaySession): Set<String> {
        val set = mutableSetOf<String>()
        fun addAllParts(raw: String) {
            val clean = raw.trim().lowercase()
            if (clean.isEmpty()) return
            set += clean
            clean.split(Regex("\\s+")).forEach { part ->
                val trimmedPart = part.trim(',', '.', '!', '?', '"', '\'', '(', ')')
                if (trimmedPart.length >= 3) {
                    set += trimmedPart
                }
            }
        }
        addAllParts(session.userName)
        addAllParts(session.aiName)
        session.activeExtraCharacters.forEach { addAllParts(it.name) }
        return set
    }

    private fun buildMainAiRoleContext(session: RoleplaySession): String =
        buildString {
            append(session.aiName)
            append(' ')
            append(session.personality.take(120))
            session.activeExtraCharacters.forEach {
                append(' ')
                append(it.name)
                append(' ')
                append(it.role)
            }
        }.lowercase()

    private fun buildKnownNpcs(
        session: RoleplaySession,
        historyMessages: List<ChatMessage>
    ): List<NpcSpeakerInfo> {
        val byKey = linkedMapOf<String, NpcSpeakerInfo>()
        session.activeNpcBots.forEach { entry ->
            val name = entry.name.trim()
            if (name.isNotEmpty()) {
                byKey[name.lowercase()] = NpcSpeakerInfo(name = name, role = entry.role.trim())
            }
        }
        NpcMessageCodec.extractUniqueNpcSpeakers(historyMessages).forEach { seen ->
            val key = seen.name.trim().lowercase()
            if (key.isNotEmpty()) {
                val existing = byKey[key]
                if (existing == null || (existing.role.isBlank() && seen.role.isNotBlank())) {
                    byKey[key] = seen
                }
            }
        }
        return byKey.values.toList()
    }

    private fun extractCandidatesFromText(
        text: String,
        knownNpcs: List<NpcSpeakerInfo>,
        excludedNames: Set<String>,
        mainAiRoleContext: String,
        includeGenericRoles: Boolean
    ): List<NpcSpeakerInfo> {
        val results = mutableListOf<NpcSpeakerInfo>()

        // 1. Registered / previously seen Bot NPCs matched by name
        for (known in knownNpcs) {
            val name = known.name.trim()
            if (name.isEmpty()) continue
            val fullNameRegex = Regex("""\b${Regex.escape(name)}\b""", RegexOption.IGNORE_CASE)
            val shortTokens = name.split(Regex("\\s+")).filter { it.length >= 4 && it.lowercase() !in NON_PERSON_FOLLOW_WORDS }
            val matchedFull = fullNameRegex.containsMatchIn(text)
            val matchedShort = !matchedFull && shortTokens.lastOrNull()?.let { tok ->
                tok.lowercase() !in excludedNames &&
                    Regex("""\b${Regex.escape(tok)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
            } == true
            if (matchedFull || matchedShort) {
                results += known
            }
        }

        // 2. Honorific + Name (e.g., Pak Budi, Mbak Rina, Dokter Maya)
        HONORIFIC_NAME_REGEX.findAll(text).forEach { match ->
            val rawHonorific = match.groupValues[1].trim()
            val rawName = match.groupValues[2].trim()
            val nameLower = rawName.lowercase()
            if (nameLower !in NON_PERSON_FOLLOW_WORDS &&
                nameLower !in NON_PERSON_CAPITALIZED_WORDS &&
                nameLower !in excludedNames
            ) {
                val formatted = "${toTitleCase(rawHonorific)} ${toTitleCase(rawName)}"
                val matchedKnown = knownNpcs.firstOrNull {
                    it.name.equals(formatted, ignoreCase = true) ||
                        it.name.equals(rawName, ignoreCase = true)
                }
                if (matchedKnown != null) {
                    results += matchedKnown
                } else {
                    val inferredRole = HONORIFIC_ROLE_MAP[rawHonorific.lowercase()] ?: ""
                    results += NpcSpeakerInfo(name = formatted, role = inferredRole)
                }
            }
        }

        // 3. "si <Nama>"
        SI_NAME_REGEX.findAll(text).forEach { match ->
            val rawName = match.groupValues[1].trim()
            val lower = rawName.lowercase()
            if (lower !in NON_PERSON_FOLLOW_WORDS &&
                lower !in NON_PERSON_CAPITALIZED_WORDS &&
                lower !in excludedNames
            ) {
                val matchedKnown = knownNpcs.firstOrNull { it.name.equals(rawName, ignoreCase = true) }
                results += matchedKnown ?: NpcSpeakerInfo(name = toTitleCase(rawName), role = "")
            }
        }

        // 4. Cue-word + Capitalized Proper Name(s) (e.g., "sama Rina dan Dimas")
        CUE_PROPER_NAME_REGEX.findAll(text).forEach { match ->
            val group = match.groupValues[1]
            group.split(CHAIN_SEPARATOR_REGEX).forEach { token ->
                val cleanToken = token.trim(',', '.', '!', '?', '"', '\'', ' ')
                val lower = cleanToken.lowercase()
                if (cleanToken.length >= 2 &&
                    cleanToken.first().isUpperCase() &&
                    lower !in NON_PERSON_CAPITALIZED_WORDS &&
                    lower !in excludedNames
                ) {
                    val matchedKnown = knownNpcs.firstOrNull { it.name.equals(cleanToken, ignoreCase = true) }
                    results += matchedKnown ?: NpcSpeakerInfo(name = cleanToken, role = "")
                }
            }
        }

        // 5. Role / Profession / Relation keywords (reuse known NPC with matching role if available)
        if (includeGenericRoles) {
            for ((regex, roleName, defaultDesc) in ROLE_KEYWORD_ENTRIES) {
                val found = regex.find(text) ?: continue
                val matchedTokenLower = found.value.lowercase()
                // Avoid cloning the main AI's own occupation/title unless explicitly phrased as someone else ("lain", "baru")
                val mainAiHasSameRole = mainAiRoleContext.contains(matchedTokenLower) ||
                    mainAiRoleContext.contains(roleName.lowercase())
                val explicitOther = text.contains("$matchedTokenLower lain", ignoreCase = true) ||
                    text.contains("$matchedTokenLower baru", ignoreCase = true)
                if (mainAiHasSameRole && !explicitOther) continue

                val matchingKnownByRole = knownNpcs.firstOrNull { known ->
                    known.name.contains(matchedTokenLower, ignoreCase = true) ||
                        known.name.contains(roleName, ignoreCase = true) ||
                        known.role.contains(matchedTokenLower, ignoreCase = true) ||
                        known.role.contains(roleName, ignoreCase = true)
                }
                results += matchingKnownByRole ?: NpcSpeakerInfo(name = roleName, role = defaultDesc)
            }
        }

        return results
    }

    private fun toTitleCase(word: String): String {
        if (word.isEmpty()) return word
        return word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}

enum class AiModelOption(val modelId: String, val displayName: String, val badge: String) {
    HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        badge = "Kreatif & Dalam"
    ),
    FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        badge = "Ultra Cepat"
    )
}

enum class OpeningDialogueMode {
    AUTO_AI,
    CUSTOM,
    NONE
}

enum class DialoguePovOption(val key: String, val label: String, val instruction: String) {
    AUTO(
        key = "AUTO",
        label = "Otomatis",
        instruction = "Ikuti sudut pandang yang paling alami sesuai karakter dan alur skenario."
    ),
    FIRST_PERSON(
        key = "FIRST_PERSON",
        label = "Orang Ke-1 (\"Aku\")",
        instruction = "Tulis narasi batin dan dialog karakter AI dari sudut pandang orang pertama (\"aku\"/\"saya\")."
    ),
    SECOND_PERSON(
        key = "SECOND_PERSON",
        label = "Orang Ke-2 (\"Kamu\")",
        instruction = "Arahkan narasi dan deskripsi interaksi secara imersif menggunakan sudut pandang orang kedua (\"kamu\") untuk lawan main."
    ),
    THIRD_PERSON(
        key = "THIRD_PERSON",
        label = "Orang Ke-3 (\"Dia\")",
        instruction = "Gunakan sudut pandang orang ketiga (nama karakter / \"ia\" / \"dia\") untuk seluruh bagian narasi adegan dan aksi."
    );

    companion object {
        fun fromKey(raw: String?): DialoguePovOption =
            entries.firstOrNull { it.key == raw } ?: AUTO
    }
}

enum class ResponseLengthOption(val key: String, val label: String, val instruction: String) {
    CONCISE(
        key = "CONCISE",
        label = "Ringkas",
        instruction = "Jaga respons tetap padat dan cepat (1–2 paragraf singkat yang langsung membalas aksi dan dialog)."
    ),
    BALANCED(
        key = "BALANCED",
        label = "Seimbang",
        instruction = "Gunakan panjang respons sedang (2–4 paragraf dengan keseimbangan alami antara narasi adegan dan \"dialog\")."
    ),
    DETAILED(
        key = "DETAILED",
        label = "Mendalam",
        instruction = "Tulis respons naratif yang kaya detail atmosferik, ekspresi mikro, pikiran batin, dan dialog berlapis (4–6 paragraf)."
    ),
    VERY_DETAILED(
        key = "VERY_DETAILED",
        label = "Sangat Detail",
        instruction = "Tulis respons naratif yang sangat kaya dan terperinci (6–8 paragraf): jabarkan setiap gerak tubuh mikro, pancaindra (suara, visual, sentuhan), dinamika psikologis, atmosfer ruangan, dan dialog mendalam yang hidup."
    ),
    NOVEL(
        key = "NOVEL",
        label = "Gaya Novel",
        instruction = "Tulis balasan epik sekelas bab novel sastra (8–12+ paragraf): elaborasi dunia dan adegan secara menyeluruh, monolog batin tajam, multi-sudut pandang emosi, serta dialog sinematik yang berbobot."
    );

    companion object {
        fun fromKey(raw: String?): ResponseLengthOption =
            entries.firstOrNull { it.key == raw } ?: BALANCED
    }
}

enum class DialogueToneOption(val key: String, val label: String, val instruction: String) {
    NATURAL(
        key = "NATURAL",
        label = "Natural",
        instruction = "Gunakan bahasa Indonesia yang mengalir alami, ekspresif, dan terasa hidup dalam percakapan."
    ),
    CINEMATIC(
        key = "CINEMATIC",
        label = "Sinematik",
        instruction = "Gunakan diksi sinematik, metafora visual yang tajam, dan ritme puitis yang imersif."
    ),
    DRAMATIC(
        key = "DRAMATIC",
        label = "Dramatis",
        instruction = "Tonjolkan ketegangan emosional, subteks antar kalimat, dan kepekaan suasana di setiap balasan."
    );

    companion object {
        fun fromKey(raw: String?): DialogueToneOption =
            entries.firstOrNull { it.key == raw } ?: NATURAL
    }
}

@Keep
@IgnoreExtraProperties
data class PersonalSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personalIntelligenceEnabled: Boolean = true,
    val personalMemory: String = "",
    val nonNsfwIntelligence: String = "",
    val nsfwIntelligence: String = "",
    val dialogueGuidelines: String = "",
    val dialoguePov: String = DialoguePovOption.AUTO.key,
    val responseLength: String = ResponseLengthOption.BALANCED.key,
    val dialogueTone: String = DialogueToneOption.NATURAL.key,
    val temperature: Double = 0.9,
    val historyTurnLimit: Long = 0L,
    val showQuickDialogueHints: Boolean = true,
    val autoScrollStreaming: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedPov: DialoguePovOption
        get() = DialoguePovOption.fromKey(dialoguePov)

    val resolvedLength: ResponseLengthOption
        get() = ResponseLengthOption.fromKey(responseLength)

    val resolvedTone: DialogueToneOption
        get() = DialogueToneOption.fromKey(dialogueTone)
}

object PersonalIntelligencePresets {
    val nonNsfwPresets = listOf(
        "Hangat & Suportif" to "Bersikap empatik, perhatian terhadap detail kecil pengguna, menjaga chemistry persahabatan atau romansa manis yang hangat serta aman untuk semua umur.",
        "Petualangan Epik" to "Dorong eksplorasi dunia, aksi heroik, teka-teki misteri, dan interaksi dinamis dengan tempo cerita penuh energi serta aman (PG-13).",
        "Komedi & Santai" to "Sisipkan humor cerdas, dialog ringan yang jenaka, dan reaksi ekspresif yang menghibur tanpa merusak alur cerita."
    )

    val nsfwPresets = listOf(
        "Romansa Akrab Kaka-Adek (18+)" to "Perankan dinamika romansa akrab antar karakter dewasa matang dengan panggilan akrab seperti kaka, adek, atau abang secara luwes, emosional, dan mengalir alami dalam karakter.",
        "Drama Psikologis Intens" to "Gali konflik batin, ketegangan emosional, dilema moral gelap, dan dialog tajam yang dewasa dengan kedalaman psikologis realistis.",
        "Romansa Dewasa Matang" to "Bangun ketertarikan emosional yang intens, keintiman suasana, kepekaan perasaan, dan percakapan dewasa yang matang dan mendalam.",
        "Noir & Misteri Gelap" to "Pertahankan atmosfer kelam, intrik penuh rahasia, karakter abu-abu secara moral, serta ketegangan tinggi dalam setiap adegan."
    )

    val dialogueHintTemplates = listOf(
        "Human-to-Human Alami" to "Tulis dialog seperti manusia sungguhan—spontan, punya jeda napas, emosi nyata, dan narasi adegan polos tanpa tanda bintang.",
        "Ingat Alur Cerita & Hubungan" to "Pertahankan ingatan tajam tentang seluruh percakapan, peristiwa, janji, dan dinamika hubungan yang pernah terjadi sebelumnya.",
        "Dialog Interaktif" to "Akhiri setiap giliran dengan respons emosional atau pertanyaan terbuka yang memancing obrolan manusiawi dua arah.",
        "Tanpa Mengulang Kata" to "Hindari mengulang kalimat pengguna secara kaku; langsung bereaksi secara alami seperti percakapan tatap muka."
    )
}

data class CountrySettingPreset(
    val countryName: String,
    val flag: String,
    val currency: String
)

object RoleplayCountryPresets {
    val all = listOf(
        CountrySettingPreset("Indonesia", "🇮🇩", "IDR (Rp)"),
        CountrySettingPreset("Jepang", "🇯🇵", "JPY (¥)"),
        CountrySettingPreset("Korea Selatan", "🇰🇷", "KRW (₩)"),
        CountrySettingPreset("Amerika Serikat", "🇺🇸", "USD ($)"),
        CountrySettingPreset("Inggris", "🇬🇧", "GBP (£)"),
        CountrySettingPreset("Prancis", "🇫🇷", "EUR (€)"),
        CountrySettingPreset("Dunia Fantasi", "✨", "Gold (Koin Emas)")
    )
}

data class PersonaPreset(
    val title: String,
    val genre: String,
    val countryName: String,
    val countryFlag: String,
    val currency: String,
    val aiName: String,
    val personality: String,
    val scenario: String,
    val defaultUserName: String,
    val multiCharacterMode: Boolean = false,
    val extraAiCharacters: List<AiCharacterEntry> = emptyList(),
    val sideCharactersEnabled: Boolean = true
)

object RoleplayPresets {
    val all = listOf(
        PersonaPreset(
            title = "Cyberpunk Neo-Jakarta",
            genre = "Sci-Fi",
            countryName = "Indonesia",
            countryFlag = "🇮🇩",
            currency = "IDR (Rp)",
            aiName = "Kaelen Vance",
            personality = "Mantan detektif sibernetik yang bicara tenang, ceplas-ceplos namun peduli, tajam membaca situasi, dan selalu membela orang yang ia percaya.",
            scenario = "Tahun 2099 di distrik bawah Neo-Jakarta. Hujan mengguyur kaca neon kantor detektif yang remang. Kamu mengetuk pintu membawa chip data terenkripsi yang dicari sindikat bayangan.",
            defaultUserName = "Raka"
        ),
        PersonaPreset(
            title = "Kafe Hujan Tokyo",
            genre = "Drama",
            countryName = "Jepang",
            countryFlag = "🇯🇵",
            currency = "JPY (¥)",
            aiName = "Ren Takahashi",
            personality = "Barista sekaligus musisi akustik di Shimokitazawa yang hangat, peka membaca suasana hati orang lain, dan nyaman diajak mengobrol larut malam.",
            scenario = "Pukul 23:45 di sudut jalan Tokyo yang basah gerimis. Hanya tersisa kafe kecil beraroma kopi sangrai dan piringan hitam yang berputar pelan saat kamu masuk melipat payung.",
            defaultUserName = "Kiran"
        ),
        PersonaPreset(
            title = "Skuad Agensi Seoul (3 AI)",
            genre = "Aksi",
            countryName = "Korea Selatan",
            countryFlag = "🇰🇷",
            currency = "KRW (₩)",
            aiName = "Minjun Kang",
            personality = "Ketua tim investigasi lapangan yang tenang, taktis, sedikit protektif, dan berbicara lugas seperti kakak senior yang dapat diandalkan.",
            scenario = "Di markas rahasia di lantai atas sebuah gedung tua Gangnam, tiga anggota tim sedang berdebat menyusun rencana penyusupan sebelum kamu datang membawa petunjuk utama.",
            defaultUserName = "Hana",
            multiCharacterMode = true,
            extraAiCharacters = listOf(
                AiCharacterEntry("Jiwon Park", "Peretas jenius yang santai, jenaka, dan suka menyela dengan komentar tajam"),
                AiCharacterEntry("Doyun Seo", "Spesialis pengintaian yang pendiam namun sangat peka terhadap detail")
            ),
            sideCharactersEnabled = true
        ),
        PersonaPreset(
            title = "Misteri Kereta London",
            genre = "Misteri",
            countryName = "Inggris",
            countryFlag = "🇬🇧",
            currency = "GBP (£)",
            aiName = "Inspektur Soren",
            personality = "Penyelidik eksentrik asal London yang cerdas, suka melontarkan sindiran halus, mencatat detail di buku usang, dan gemar berdiskusi langsung memecahkan teka-teki.",
            scenario = "Kereta ekspres malam dari London menuju dataran tinggi berhenti mendadak di terowongan berkabut setelah lampu gerbong makan padam sepuluh detik. Sebuah artefak antik lenyap dari meja.",
            defaultUserName = "Nadia"
        ),
        PersonaPreset(
            title = "Penjaga Menara Bintang",
            genre = "Fantasi",
            countryName = "Dunia Fantasi",
            countryFlag = "✨",
            currency = "Gold (Koin Emas)",
            aiName = "Lyra Aerith",
            personality = "Pustakawan abadi yang anggun, rasa ingin tahunya tinggi terhadap manusia, bertutur lembut dan terasa akrab meski menjaga pengetahuan kuno.",
            scenario = "Di balik kabut pegunungan utara, kamu menemukan menara kaca bercahaya tempat ribuan buku melayang perlahan dan Lyra menoleh menyambut kedatanganmu.",
            defaultUserName = "Arka"
        )
    )
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.AiCharacterEntry
import com.example.model.OpeningDialogueMode
import com.example.model.RoleplayCountryPresets
import com.example.model.RoleplayPresets
import com.example.model.RoleplaySession
import com.example.ui.components.AppIcons
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder

private val GENRE_OPTIONS = listOf("Fantasi", "Sci-Fi", "Misteri", "Drama", "Romansa", "Aksi")

@Composable
fun PersonaSetupDialog(
    existingSession: RoleplaySession?,
    defaultUserName: String,
    onDismiss: () -> Unit,
    onConfirm: (
        aiName: String,
        personality: String,
        scenario: String,
        userName: String,
        genre: String,
        countryName: String,
        countryFlag: String,
        currency: String,
        multiCharacterMode: Boolean,
        extraAiCharacters: List<AiCharacterEntry>,
        sideCharactersEnabled: Boolean,
        npcBots: List<AiCharacterEntry>,
        openingMode: OpeningDialogueMode,
        customOpeningDialogue: String
    ) -> Unit
) {
    val isEditing = existingSession != null
    var aiName by remember(existingSession) {
        mutableStateOf(existingSession?.aiName ?: "")
    }
    var multiCharacterMode by remember(existingSession) {
        mutableStateOf(existingSession?.multiCharacterMode ?: false)
    }
    var extraAiCharacters by remember(existingSession) {
        mutableStateOf(existingSession?.extraAiCharacters?.take(9) ?: emptyList())
    }
    var npcBots by remember(existingSession) {
        mutableStateOf(existingSession?.activeNpcBots ?: emptyList())
    }
    var userName by remember(existingSession) {
        mutableStateOf(existingSession?.userName ?: defaultUserName.ifBlank { "Petualang" })
    }
    var genre by remember(existingSession) {
        mutableStateOf(existingSession?.genre ?: "Fantasi")
    }
    var countryName by remember(existingSession) {
        mutableStateOf(existingSession?.countryName?.ifBlank { "Indonesia" } ?: "Indonesia")
    }
    var countryFlag by remember(existingSession) {
        mutableStateOf(existingSession?.countryFlag?.ifBlank { "🇮🇩" } ?: "🇮🇩")
    }
    var currency by remember(existingSession) {
        mutableStateOf(existingSession?.currency?.ifBlank { "IDR (Rp)" } ?: "IDR (Rp)")
    }
    var personality by remember(existingSession) {
        mutableStateOf(existingSession?.personality ?: "")
    }
    var scenario by remember(existingSession) {
        mutableStateOf(existingSession?.scenario ?: "")
    }
    var openingMode by remember(existingSession) {
        mutableStateOf(OpeningDialogueMode.AUTO_AI)
    }
    var customOpeningDialogue by remember(existingSession) {
        mutableStateOf("")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MidnightSurface,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .padding(20.dp)
            ) {
                Text(
                    text = if (isEditing) stringResource(R.string.edit_persona) else stringResource(R.string.persona_setup_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Bebas tanpa batas karakter atau kata. Semua detail membentuk systemInstruction karakter AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isEditing) {
                        Text(
                            text = "Template Cepat",
                            style = MaterialTheme.typography.labelLarge,
                            color = CosmicCyan
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RoleplayPresets.all.forEach { preset ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            aiName = preset.aiName
                                            personality = preset.personality
                                            scenario = preset.scenario
                                            genre = preset.genre
                                            countryName = preset.countryName
                                            countryFlag = preset.countryFlag
                                            currency = preset.currency
                                            multiCharacterMode = preset.multiCharacterMode
                                            extraAiCharacters = preset.extraAiCharacters.take(9)
                                            if (userName.isBlank() || userName == "Petualang") {
                                                userName = preset.defaultUserName
                                            }
                                            validationError = null
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ElevatedSurface,
                                    border = BorderStroke(1.dp, EtherealViolet.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "${preset.countryFlag} ${preset.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EtherealViolet,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiBlue,
                        unfocusedBorderColor = SubtleBorder,
                        focusedLabelColor = GeminiBlue,
                        unfocusedLabelColor = OnSurfaceSecondary,
                        cursorColor = GeminiBlue
                    )

                    OutlinedTextField(
                        value = aiName,
                        onValueChange = {
                            aiName = it
                            validationError = null
                        },
                        label = {
                            Text(
                                if (multiCharacterMode) "Nama Karakter AI 1 (Utama)" else stringResource(R.string.label_ai_name)
                            )
                        },
                        placeholder = { Text("Contoh: Kaelen Vance, Lyra (tanpa batas karakter)") },
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_ai_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Mode Jumlah Karakter AI",
                            style = MaterialTheme.typography.labelLarge,
                            color = CosmicCyan
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpeningModeChip(
                                label = "1 Karakter (Solo)",
                                selected = !multiCharacterMode,
                                onClick = {
                                    multiCharacterMode = false
                                    validationError = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("character_mode_solo")
                            )
                            OpeningModeChip(
                                label = "Multi Karakter (2–10 AI)",
                                selected = multiCharacterMode,
                                onClick = {
                                    multiCharacterMode = true
                                    if (extraAiCharacters.isEmpty()) {
                                        extraAiCharacters = listOf(AiCharacterEntry("", ""))
                                    }
                                    validationError = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("character_mode_multi")
                            )
                        }

                        if (multiCharacterMode) {
                            val totalCount = 1 + extraAiCharacters.size
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, EtherealViolet.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = AppIcons.Groups,
                                                contentDescription = null,
                                                tint = EtherealViolet,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Karakter AI Tambahan ($totalCount/10)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = EtherealViolet
                                            )
                                        }
                                        Text(
                                            text = "Maks. 10 AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnSurfaceSecondary
                                        )
                                    }

                                    extraAiCharacters.forEachIndexed { index, entry ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MidnightSurface,
                                            border = BorderStroke(1.dp, SubtleBorder)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Karakter AI ${index + 2}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = CosmicCyan
                                                    )
                                                    if (extraAiCharacters.size > 1) {
                                                        IconButton(
                                                            onClick = {
                                                                extraAiCharacters = extraAiCharacters.filterIndexed { i, _ -> i != index }
                                                                validationError = null
                                                            },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Close,
                                                                contentDescription = "Hapus karakter ${index + 2}",
                                                                tint = ErrorRed,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                OutlinedTextField(
                                                    value = entry.name,
                                                    onValueChange = { newName ->
                                                        extraAiCharacters = extraAiCharacters.mapIndexed { i, item ->
                                                            if (i == index) item.copy(name = newName) else item
                                                        }
                                                        validationError = null
                                                    },
                                                    label = { Text("Nama Karakter ${index + 2}") },
                                                    placeholder = { Text("Contoh: Sora, Ren, Elina…") },
                                                    singleLine = true,
                                                    colors = fieldColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("extra_ai_name_${index + 2}")
                                                )
                                                OutlinedTextField(
                                                    value = entry.role,
                                                    onValueChange = { newRole ->
                                                        extraAiCharacters = extraAiCharacters.mapIndexed { i, item ->
                                                            if (i == index) item.copy(role = newRole) else item
                                                        }
                                                    },
                                                    label = { Text("Peran / Sifat Singkat (opsional)") },
                                                    placeholder = { Text("Contoh: Sahabat ceria, pengawal tegas…") },
                                                    singleLine = true,
                                                    colors = fieldColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("extra_ai_role_${index + 2}")
                                                )
                                            }
                                        }
                                    }

                                    if (extraAiCharacters.size < 9) {
                                        OutlinedButton(
                                            onClick = {
                                                extraAiCharacters = extraAiCharacters + AiCharacterEntry("", "")
                                                validationError = null
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.5f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("add_extra_ai_character_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = null,
                                                tint = CosmicCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Tambah Karakter AI (${totalCount}/10)",
                                                color = CosmicCyan,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Batas maksimal 10 karakter AI tercapai.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CosmicCyan
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedSurface,
                            border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("side_characters_always_active_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AppIcons.SmartToy,
                                    contentDescription = null,
                                    tint = CosmicCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bot NPC Otomatis (Selalu Aktif)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Setiap kali dialog membicarakan 1 atau lebih karakter lain, dialog NPC otomatis menyatu langsung di satu gelembung balasan yang sama.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceSecondary
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedSurface,
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bot NPC Kustom Skenario (${npcBots.size}/12)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CosmicCyan
                                    )
                                    Text(
                                        text = "Opsional",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceSecondary
                                    )
                                }
                                npcBots.forEachIndexed { index, bot ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MidnightSurface,
                                        border = BorderStroke(1.dp, SubtleBorder)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Bot NPC ${index + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CosmicCyan
                                                )
                                                IconButton(
                                                    onClick = {
                                                        npcBots = npcBots.filterIndexed { i, _ -> i != index }
                                                    },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Close,
                                                        contentDescription = "Hapus Bot NPC ${index + 1}",
                                                        tint = ErrorRed,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            OutlinedTextField(
                                                value = bot.name,
                                                onValueChange = { newName ->
                                                    npcBots = npcBots.mapIndexed { i, item ->
                                                        if (i == index) item.copy(name = newName) else item
                                                    }
                                                },
                                                label = { Text("Nama Bot NPC") },
                                                placeholder = { Text("Contoh: Pak Budi, Rina…") },
                                                singleLine = true,
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = bot.role,
                                                onValueChange = { newRole ->
                                                    npcBots = npcBots.mapIndexed { i, item ->
                                                        if (i == index) item.copy(role = newRole) else item
                                                    }
                                                },
                                                label = { Text("Peran / Sifat Bot NPC") },
                                                placeholder = { Text("Contoh: Pelayan kafe, satpam gedung…") },
                                                singleLine = true,
                                                colors = fieldColors,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                                if (npcBots.size < 12) {
                                    OutlinedButton(
                                        onClick = { npcBots = npcBots + AiCharacterEntry("", "") },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("add_persona_npc_bot_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = CosmicCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Tambah Bot NPC (${npcBots.size}/12)",
                                            color = CosmicCyan,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = userName,
                        onValueChange = {
                            userName = it
                            validationError = null
                        },
                        label = { Text(stringResource(R.string.label_user_name)) },
                        placeholder = { Text("Contoh: Raka, Arka") },
                        maxLines = 2,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_user_name_input")
                    )

                    Column {
                        Text(
                            text = stringResource(R.string.label_genre),
                            style = MaterialTheme.typography.labelLarge,
                            color = OnSurfaceSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GENRE_OPTIONS.forEach { option ->
                                val selected = genre.equals(option, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { genre = option },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) GeminiBlue.copy(alpha = 0.22f) else ElevatedSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) GeminiBlue else SubtleBorder
                                    )
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) GeminiBlue else OnSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Latar Negara, Lambang & Mata Uang RP",
                            style = MaterialTheme.typography.labelLarge,
                            color = CosmicCyan
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RoleplayCountryPresets.all.forEach { preset ->
                                val selected = countryName.equals(preset.countryName, ignoreCase = true) &&
                                    currency.equals(preset.currency, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            countryName = preset.countryName
                                            countryFlag = preset.flag
                                            currency = preset.currency
                                            validationError = null
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CosmicCyan.copy(alpha = 0.18f) else ElevatedSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CosmicCyan else SubtleBorder
                                    )
                                ) {
                                    Text(
                                        text = "${preset.flag} ${preset.countryName} • ${preset.currency}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) CosmicCyan else OnSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = countryFlag,
                                onValueChange = {
                                    countryFlag = it
                                    validationError = null
                                },
                                label = { Text("Lambang") },
                                placeholder = { Text("🇮🇩") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .width(96.dp)
                                    .testTag("persona_country_flag_input")
                            )
                            OutlinedTextField(
                                value = countryName,
                                onValueChange = {
                                    countryName = it
                                    validationError = null
                                },
                                label = { Text("Negara / Latar") },
                                placeholder = { Text("Indonesia, Jepang, Inggris…") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("persona_country_name_input")
                            )
                        }

                        OutlinedTextField(
                            value = currency,
                            onValueChange = {
                                currency = it
                                validationError = null
                            },
                            label = { Text("Mata Uang Latar RP") },
                            placeholder = { Text("Contoh: IDR (Rp), JPY (¥), USD ($)") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("persona_currency_input")
                        )
                    }

                    OutlinedTextField(
                        value = personality,
                        onValueChange = {
                            personality = it
                            validationError = null
                        },
                        label = { Text("Deskripsi, Sifat & Latar Belakang AI") },
                        placeholder = { Text("Tulis deskripsi karakter, kepribadian, gaya bicara, masa lalu, dan detail tanpa batas kata…") },
                        minLines = 3,
                        maxLines = 8,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_personality_input")
                    )

                    OutlinedTextField(
                        value = scenario,
                        onValueChange = {
                            scenario = it
                            validationError = null
                        },
                        label = { Text("Petunjuk & Skenario Awal") },
                        placeholder = { Text("Tulis petunjuk peran, aturan dunia cerita, lokasi, dan konflik awal tanpa batas kata…") },
                        minLines = 3,
                        maxLines = 8,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_scenario_input")
                    )

                    if (!isEditing) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Dialog Awal",
                            style = MaterialTheme.typography.labelLarge,
                            color = CosmicCyan
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpeningModeChip(
                                label = "Otomatis AI",
                                selected = openingMode == OpeningDialogueMode.AUTO_AI,
                                onClick = {
                                    openingMode = OpeningDialogueMode.AUTO_AI
                                    validationError = null
                                },
                                modifier = Modifier.testTag("opening_mode_auto")
                            )
                            OpeningModeChip(
                                label = "Tulis Sendiri",
                                selected = openingMode == OpeningDialogueMode.CUSTOM,
                                onClick = {
                                    openingMode = OpeningDialogueMode.CUSTOM
                                    validationError = null
                                },
                                modifier = Modifier.testTag("opening_mode_custom")
                            )
                            OpeningModeChip(
                                label = "Mulai Kosong",
                                selected = openingMode == OpeningDialogueMode.NONE,
                                onClick = {
                                    openingMode = OpeningDialogueMode.NONE
                                    validationError = null
                                },
                                modifier = Modifier.testTag("opening_mode_none")
                            )
                        }

                        when (openingMode) {
                            OpeningDialogueMode.AUTO_AI -> {
                                Text(
                                    text = "AI akan membuat adegan dan dialog pembuka secara otomatis berdasarkan skenario.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary
                                )
                            }
                            OpeningDialogueMode.CUSTOM -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QuickSnippetChip(
                                        text = "\"dialog\"",
                                        accent = GeminiBlue,
                                        onClick = {
                                            customOpeningDialogue = if (customOpeningDialogue.isEmpty()) "\"" else "$customOpeningDialogue \""
                                        }
                                    )
                                }
                                OutlinedTextField(
                                    value = customOpeningDialogue,
                                    onValueChange = {
                                        customOpeningDialogue = it
                                        validationError = null
                                    },
                                    label = { Text("Dialog Awal Karakter (${aiName.ifBlank { "AI" }})") },
                                    placeholder = {
                                        Text("Contoh: ${aiName.ifBlank { "Dia" }} menoleh pelan sambil tersenyum tipis. \"Akhirnya kamu datang juga…\"")
                                    },
                                    minLines = 3,
                                    maxLines = 8,
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_opening_dialogue_input")
                                )
                            }
                            OpeningDialogueMode.NONE -> {
                                Text(
                                    text = "Ruang chat dimulai kosong tanpa pesan AI otomatis; Anda langsung mengirim pesan pertama.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("persona_cancel_button")
                    ) {
                        Text(stringResource(R.string.cancel), color = OnSurfaceSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleanedExtras = if (multiCharacterMode) {
                                extraAiCharacters.map {
                                    AiCharacterEntry(name = it.name.trim(), role = it.role.trim())
                                }
                            } else {
                                emptyList()
                            }
                            when {
                                aiName.isBlank() -> validationError = "Nama karakter AI utama wajib diisi."
                                multiCharacterMode && cleanedExtras.isEmpty() -> {
                                    validationError = "Mode Multi Karakter membutuhkan minimal 2 karakter AI."
                                }
                                multiCharacterMode && cleanedExtras.any { it.name.isBlank() } -> {
                                    validationError = "Lengkapi nama semua karakter AI tambahan atau hapus slot yang kosong."
                                }
                                userName.isBlank() -> validationError = "Nama karakter Anda wajib diisi."
                                personality.isBlank() -> validationError = "Deskripsi & sifat AI wajib diisi."
                                scenario.isBlank() -> validationError = "Petunjuk & skenario awal wajib diisi."
                                !isEditing && openingMode == OpeningDialogueMode.CUSTOM && customOpeningDialogue.isBlank() -> {
                                    validationError = "Tulis dialog awal terlebih dahulu atau pilih mode lain."
                                }
                                else -> onConfirm(
                                    aiName.trim(),
                                    personality.trim(),
                                    scenario.trim(),
                                    userName.trim(),
                                    genre.trim().ifEmpty { "Fantasi" },
                                    countryName.trim().ifEmpty { "Indonesia" },
                                    countryFlag.trim().ifEmpty { "🇮🇩" },
                                    currency.trim().ifEmpty { "IDR (Rp)" },
                                    multiCharacterMode,
                                    cleanedExtras.take(9),
                                    true,
                                    npcBots
                                        .mapNotNull { entry ->
                                            val cleanName = entry.name.trim()
                                            if (cleanName.isEmpty()) null else AiCharacterEntry(cleanName, entry.role.trim())
                                        }
                                        .take(12),
                                    openingMode,
                                    customOpeningDialogue.trim()
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeminiBlue,
                            contentColor = Color(0xFF06162E)
                        ),
                        modifier = Modifier.testTag("persona_save_button")
                    ) {
                        Text(
                            text = if (isEditing) "Simpan Perubahan" else stringResource(R.string.save_and_start),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpeningModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) DeepIndigoContainer else ElevatedSurface,
        border = BorderStroke(1.dp, if (selected) CosmicCyan else SubtleBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) CosmicCyan else OnSurfaceSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun QuickSnippetChip(
    text: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = ElevatedSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

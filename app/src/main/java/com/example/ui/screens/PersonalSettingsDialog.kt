package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.AgeVerificationUtils
import com.example.model.AiModelOption
import com.example.model.ContentMode
import com.example.model.DialoguePovOption
import com.example.model.DialogueToneOption
import com.example.model.PersonalIntelligencePresets
import com.example.model.PersonalSettings
import com.example.model.ResponseLengthOption
import com.example.model.UserProfile
import com.example.ui.components.AppIcons
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder
import java.util.Locale

private val HISTORY_TURN_OPTIONS = listOf(
    20L to "20",
    50L to "50",
    100L to "100",
    200L to "200",
    0L to "Maksimal (Semua)"
)

@Composable
fun PersonalSettingsDialog(
    currentSettings: PersonalSettings,
    userProfile: UserProfile?,
    activeContentMode: ContentMode,
    selectedModel: AiModelOption,
    onSelectModel: (AiModelOption) -> Unit,
    onOpenAgeVerification: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (PersonalSettings) -> Unit
) {
    val isAdult = userProfile?.isVerifiedAdult == true

    var intelligenceEnabled by remember {
        mutableStateOf(currentSettings.personalIntelligenceEnabled)
    }
    var personalMemory by remember {
        mutableStateOf(currentSettings.personalMemory)
    }
    var nonNsfwIntelligence by remember {
        mutableStateOf(currentSettings.nonNsfwIntelligence)
    }
    var nsfwIntelligence by remember {
        mutableStateOf(currentSettings.nsfwIntelligence)
    }
    var dialogueGuidelines by remember {
        mutableStateOf(currentSettings.dialogueGuidelines)
    }
    var dialoguePov by remember {
        mutableStateOf(currentSettings.resolvedPov)
    }
    var responseLength by remember {
        mutableStateOf(currentSettings.resolvedLength)
    }
    var dialogueTone by remember {
        mutableStateOf(currentSettings.resolvedTone)
    }
    var temperature by remember {
        mutableDoubleStateOf(currentSettings.temperature.coerceIn(0.4, 1.2))
    }
    var historyTurnLimit by remember {
        mutableLongStateOf(currentSettings.historyTurnLimit)
    }
    var showQuickHints by remember {
        mutableStateOf(currentSettings.showQuickDialogueHints)
    }
    var autoScrollStreaming by remember {
        mutableStateOf(currentSettings.autoScrollStreaming)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GeminiBlue,
        unfocusedBorderColor = SubtleBorder,
        focusedLabelColor = GeminiBlue,
        unfocusedLabelColor = OnSurfaceSecondary,
        cursorColor = GeminiBlue
    )

    val dobSummary = remember(userProfile?.birthYear, userProfile?.birthMonth, userProfile?.birthDay) {
        if (userProfile?.hasBirthDate == true) {
            val formatted = AgeVerificationUtils.formatBirthDate(
                userProfile.birthYear.toInt(),
                userProfile.birthMonth.toInt(),
                userProfile.birthDay.toInt()
            )
            "$formatted (${userProfile.ageYears ?: 0} tahun)"
        } else {
            "Belum mengatur tanggal lahir"
        }
    }

    val listState = rememberLazyListState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .imePadding()
                .fillMaxHeight(0.86f)
                .heightIn(max = 700.dp),
            shape = RoundedCornerShape(24.dp),
            color = MidnightSurface,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(18.dp)
            ) {
                    // Sticky Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = CosmicCyan,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Kecerdasan Personal, Dialog & AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }

                        val isNsfwActive = activeContentMode == ContentMode.NSFW
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isNsfwActive) {
                                EtherealViolet.copy(alpha = 0.18f)
                            } else {
                                GeminiBlue.copy(alpha = 0.14f)
                            },
                            border = BorderStroke(1.dp, if (isNsfwActive) EtherealViolet else GeminiBlue)
                        ) {
                            Text(
                                text = activeContentMode.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isNsfwActive) EtherealViolet else GeminiBlue,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Lazy Scrollable Body (composes only visible sections on open)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "age_gate_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (activeContentMode == ContentMode.NSFW) {
                                                AppIcons.VerifiedUser
                                            } else {
                                                AppIcons.Shield
                                            },
                                            contentDescription = null,
                                            tint = if (activeContentMode == ContentMode.NSFW) EtherealViolet else GeminiBlue,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = activeContentMode.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = dobSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnSurfaceSecondary
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onOpenAgeVerification,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.5f)),
                                        modifier = Modifier.testTag("settings_age_gate_button")
                                    ) {
                                        Text("Ubah", color = CosmicCyan, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        item(key = "header_intelligence") {
                            SettingsSectionHeader(
                                icon = AppIcons.Psychology,
                                title = "Kecerdasan Personal (Sesuai Mode)",
                                tint = CosmicCyan
                            )
                        }

                        item(key = "intelligence_toggle_and_memory") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Aktifkan Kecerdasan Personal",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "AI mengingat preferensi pribadi dan menyesuaikan gaya berdasarkan mode aktif.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = OnSurfaceSecondary
                                            )
                                        }
                                        Switch(
                                            checked = intelligenceEnabled,
                                            onCheckedChange = { intelligenceEnabled = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color(0xFF081020),
                                                checkedTrackColor = CosmicCyan
                                            ),
                                            modifier = Modifier.testTag("personal_intelligence_switch")
                                        )
                                    }

                                    OutlinedTextField(
                                        value = personalMemory,
                                        onValueChange = { personalMemory = it },
                                        enabled = intelligenceEnabled,
                                        label = { Text("Memori & Preferensi Pribadi") },
                                        placeholder = {
                                            Text("Contoh: Saya suka dinamika rival-menjadi-sekutu, panggilan khusus, atau detail latar yang konsisten.")
                                        },
                                        minLines = 2,
                                        maxLines = 5,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("personal_memory_input")
                                    )
                                }
                            }
                        }

                        item(key = "non_nsfw_intelligence_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Kecerdasan Mode Non-NSFW (Semua Umur)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GeminiBlue
                                    )
                                    PresetChipRow(
                                        presets = PersonalIntelligencePresets.nonNsfwPresets,
                                        accentColor = GeminiBlue,
                                        enabled = intelligenceEnabled,
                                        onSelect = { _, value -> nonNsfwIntelligence = value }
                                    )
                                    OutlinedTextField(
                                        value = nonNsfwIntelligence,
                                        onValueChange = { nonNsfwIntelligence = it },
                                        enabled = intelligenceEnabled,
                                        label = { Text("Instruksi Personal Mode Non-NSFW") },
                                        placeholder = {
                                            Text("Gaya kecerdasan AI saat Mode Non-NSFW aktif (tanpa batas kata)…")
                                        },
                                        minLines = 2,
                                        maxLines = 5,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("non_nsfw_intelligence_input")
                                    )
                                }
                            }
                        }

                        item(key = "nsfw_intelligence_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Kecerdasan Mode NSFW / Dewasa (18+)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EtherealViolet,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EtherealViolet.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, EtherealViolet.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = "Safety: OFF",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = EtherealViolet,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Filter safety dimatikan untuk mode 18+. Panggilan akrab (kaka, adek, abang) dan dinamika tema dewasa fiktif didukung penuh tanpa sensor moralis.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceSecondary
                                    )
                                    if (isAdult) {
                                        PresetChipRow(
                                            presets = PersonalIntelligencePresets.nsfwPresets,
                                            accentColor = EtherealViolet,
                                            enabled = intelligenceEnabled,
                                            onSelect = { _, value -> nsfwIntelligence = value }
                                        )
                                        OutlinedTextField(
                                            value = nsfwIntelligence,
                                            onValueChange = { nsfwIntelligence = it },
                                            enabled = intelligenceEnabled,
                                            label = { Text("Instruksi Personal Mode NSFW (18+)") },
                                            placeholder = {
                                                Text("Gaya kecerdasan AI saat Mode NSFW 18+ aktif (tanpa batas kata)…")
                                            },
                                            minLines = 2,
                                            maxLines = 5,
                                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                            colors = fieldColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("nsfw_intelligence_input")
                                        )
                                    } else {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(onClick = onOpenAgeVerification),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MidnightSurface,
                                            border = BorderStroke(1.dp, SubtleBorder)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    tint = OnSurfaceSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Terkunci (<18 / belum verifikasi). Ketuk untuk verifikasi tanggal lahir 18+.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = OnSurfaceSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "header_dialogue") {
                            SettingsSectionHeader(
                                icon = AppIcons.RecordVoiceOver,
                                title = "Petunjuk untuk Dialog",
                                tint = EtherealViolet
                            )
                        }

                        item(key = "dialogue_style_options_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Sudut Pandang (POV)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DialoguePovOption.entries.forEach { option ->
                                            SelectableSettingChip(
                                                label = option.label,
                                                selected = dialoguePov == option,
                                                accentColor = GeminiBlue,
                                                onClick = { dialoguePov = option }
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Panjang & Tingkat Detail Respons",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ResponseLengthOption.entries.forEach { option ->
                                            SelectableSettingChip(
                                                label = option.label,
                                                selected = responseLength == option,
                                                accentColor = CosmicCyan,
                                                onClick = { responseLength = option }
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MidnightSurface,
                                        border = BorderStroke(1.dp, SubtleBorder)
                                    ) {
                                        Text(
                                            text = responseLength.instruction,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CosmicCyan,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }

                                    Text(
                                        text = "Gaya Bahasa Dialog",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DialogueToneOption.entries.forEach { option ->
                                            SelectableSettingChip(
                                                label = option.label,
                                                selected = dialogueTone == option,
                                                accentColor = EtherealViolet,
                                                onClick = { dialogueTone = option },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "dialogue_guidelines_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Template & Petunjuk Khusus Dialog",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    PresetChipRow(
                                        presets = PersonalIntelligencePresets.dialogueHintTemplates,
                                        accentColor = CosmicCyan,
                                        enabled = true,
                                        onSelect = { _, value ->
                                            dialogueGuidelines = if (dialogueGuidelines.isBlank()) {
                                                value
                                            } else {
                                                "${dialogueGuidelines.trim()}\n$value"
                                            }
                                        }
                                    )
                                    OutlinedTextField(
                                        value = dialogueGuidelines,
                                        onValueChange = { dialogueGuidelines = it },
                                        label = { Text("Petunjuk Khusus Dialog") },
                                        placeholder = {
                                            Text("Contoh: Gunakan dialog cepat dengan subteks kuat, hindari mengulang aksi pengguna.")
                                        },
                                        minLines = 2,
                                        maxLines = 5,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("dialogue_guidelines_input")
                                    )
                                }
                            }
                        }

                        item(key = "header_ai_tuning") {
                            SettingsSectionHeader(
                                icon = AppIcons.AutoAwesome,
                                title = "Pengaturan Tambahan AI & Chat",
                                tint = GeminiBlue
                            )
                        }

                        item(key = "ai_model_and_memory_card") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Model AI Aktif",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AiModelOption.entries.forEach { option ->
                                            SelectableSettingChip(
                                                label = if (option == AiModelOption.HYDROGEN) "Hydrogen" else "Flash-Lite",
                                                selected = selectedModel == option,
                                                accentColor = GeminiBlue,
                                                onClick = { onSelectModel(option) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Kreativitas (Temperature)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.2f", temperature),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = CosmicCyan
                                            )
                                        }
                                        Slider(
                                            value = temperature.toFloat(),
                                            onValueChange = { temperature = it.toDouble() },
                                            valueRange = 0.4f..1.2f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = CosmicCyan,
                                                activeTrackColor = GeminiBlue,
                                                inactiveTrackColor = SubtleBorder
                                            ),
                                            modifier = Modifier.testTag("temperature_slider")
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Fokus & Konsisten", style = MaterialTheme.typography.labelSmall, color = OnSurfaceSecondary)
                                            Text("Ekspresif & Liar", style = MaterialTheme.typography.labelSmall, color = OnSurfaceSecondary)
                                        }
                                    }

                                    Text(
                                        text = "Kekuatan Ingatan Riwayat Chat (Memori AI)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (historyTurnLimit == 0L) {
                                            "Memori Maksimal (Semua): AI mengingat seluruh kronologi cerita dari pesan pertama tanpa batas pemotongan konteks."
                                        } else {
                                            "Memori $historyTurnLimit Pesan: AI mengingat $historyTurnLimit pesan terakhir untuk percakapan yang lebih fokus dan cepat."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceSecondary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HISTORY_TURN_OPTIONS.forEach { (limit, label) ->
                                            SelectableSettingChip(
                                                label = label,
                                                selected = historyTurnLimit == limit,
                                                accentColor = EtherealViolet,
                                                onClick = { historyTurnLimit = limit }
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = SubtleBorder)

                                    SettingsToggleRow(
                                        title = "Tampilkan Chip Petunjuk Dialog Cepat",
                                        subtitle = "Menampilkan pintasan \"dialog\", OOC, dan panduan adegan alami di atas kolom ketik.",
                                        checked = showQuickHints,
                                        onCheckedChange = { showQuickHints = it }
                                    )

                                    SettingsToggleRow(
                                        title = "Auto-Scroll Saat AI Menulis",
                                        subtitle = "Gulir layar otomatis mengikuti teks streaming dari Gemini.",
                                        checked = autoScrollStreaming,
                                        onCheckedChange = { autoScrollStreaming = it }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Sticky Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                intelligenceEnabled = true
                                personalMemory = ""
                                nonNsfwIntelligence = ""
                                nsfwIntelligence = ""
                                dialogueGuidelines = ""
                                dialoguePov = DialoguePovOption.AUTO
                                responseLength = ResponseLengthOption.BALANCED
                                dialogueTone = DialogueToneOption.NATURAL
                                temperature = 0.9
                                historyTurnLimit = 0L
                                showQuickHints = true
                                autoScrollStreaming = true
                            },
                            modifier = Modifier.testTag("reset_settings_button")
                        ) {
                            Text("Reset", color = OnSurfaceSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.cancel), color = OnSurfaceSecondary)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onSave(
                                        currentSettings.copy(
                                            personalIntelligenceEnabled = intelligenceEnabled,
                                            personalMemory = personalMemory,
                                            nonNsfwIntelligence = nonNsfwIntelligence,
                                            nsfwIntelligence = if (isAdult) nsfwIntelligence else "",
                                            dialogueGuidelines = dialogueGuidelines,
                                            dialoguePov = dialoguePov.key,
                                            responseLength = responseLength.key,
                                            dialogueTone = dialogueTone.key,
                                            temperature = temperature,
                                            historyTurnLimit = historyTurnLimit,
                                            showQuickDialogueHints = showQuickHints,
                                            autoScrollStreaming = autoScrollStreaming
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GeminiBlue,
                                    contentColor = Color(0xFF06162E)
                                ),
                                modifier = Modifier.testTag("save_personal_settings_button")
                            ) {
                                Text("Simpan", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = tint
        )
    }
}

@Composable
private fun PresetChipRow(
    presets: List<Pair<String, String>>,
    accentColor: Color,
    enabled: Boolean,
    onSelect: (String, String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (label, promptText) ->
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled) { onSelect(label, promptText) },
                shape = RoundedCornerShape(10.dp),
                color = MidnightSurface,
                border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.45f else 0.18f))
            ) {
                Text(
                    text = "+ $label",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) accentColor else OnSurfaceSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectableSettingChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DeepIndigoContainer else MidnightSurface,
        border = BorderStroke(1.dp, if (selected) accentColor else SubtleBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) accentColor else OnSurfaceSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OnSurfaceSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF081020),
                checkedTrackColor = GeminiBlue
            )
        )
    }
}

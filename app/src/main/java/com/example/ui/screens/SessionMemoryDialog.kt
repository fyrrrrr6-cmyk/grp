package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.ChatMessage
import com.example.model.NpcMessageCodec
import com.example.model.RoleplaySession
import com.example.ui.components.AppIcons
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder

@Composable
fun SessionMemoryDialog(
    session: RoleplaySession,
    messages: List<ChatMessage>,
    isSummarizing: Boolean,
    onSummarizeWithAi: (onGenerated: (String) -> Unit) -> Unit,
    onCopyTranscriptFeedback: () -> Unit,
    onSaveMemory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftMemory by remember(session.id) {
        mutableStateOf(session.sessionMemory)
    }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GeminiBlue,
        unfocusedBorderColor = SubtleBorder,
        focusedLabelColor = GeminiBlue,
        unfocusedLabelColor = OnSurfaceSecondary,
        cursorColor = GeminiBlue
    )

    val transcriptText = remember(session, messages) {
        buildString {
            appendLine("=== ${session.aiName} (${session.genre}) ===")
            appendLine("Latar: ${session.countryFlag} ${session.countryName} (${session.currency})")
            appendLine("Pemeran: ${session.userName} & ${session.allMainAiCharacterNames.joinToString(", ")}")
            if (draftMemory.isNotBlank()) {
                appendLine()
                appendLine("[Catatan Memori]")
                appendLine(draftMemory.trim())
            }
            appendLine()
            appendLine("--- Naskah Percakapan ---")
            messages.forEach { msg ->
                appendLine()
                if (msg.role == "user") {
                    appendLine("[${session.userName}]")
                    appendLine(msg.text.trim())
                } else {
                    val parsed = NpcMessageCodec.parse(msg.text)
                    if (parsed.npc != null) {
                        appendLine("[${parsed.npc.name} (Bot NPC)]")
                        appendLine(parsed.body.trim())
                    } else {
                        appendLine("[${session.aiName}]")
                        appendLine(msg.text.trim())
                    }
                }
            }
        }.trim()
    }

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
                .fillMaxHeight(0.84f)
                .heightIn(max = 680.dp)
                .testTag("session_memory_dialog"),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.MenuBook,
                            contentDescription = null,
                            tint = CosmicCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.session_memory_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${session.countryFlag.ifBlank { "🇮🇩" }} ${session.aiName} • ${messages.size} pesan",
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                                text = "Fakta, Hubungan & Alur Penting Skenario Ini",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Catatan di sini selalu disematkan ke ingatan AI selama sesi ini berlangsung agar tokoh, janji, lokasi, dan hubungan tidak terlupakan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnSurfaceSecondary
                            )

                            OutlinedButton(
                                onClick = {
                                    onSummarizeWithAi { generated ->
                                        draftMemory = generated
                                    }
                                },
                                enabled = !isSummarizing && messages.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = DeepIndigoContainer.copy(alpha = 0.55f),
                                    contentColor = CosmicCyan
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("summarize_session_memory_button")
                            ) {
                                if (isSummarizing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = CosmicCyan
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Merangkum riwayat percakapan…", style = MaterialTheme.typography.labelLarge)
                                } else {
                                    Icon(
                                        imageVector = AppIcons.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Rangkum Otomatis dari Chat (AI)", style = MaterialTheme.typography.labelLarge)
                                }
                            }

                            OutlinedTextField(
                                value = draftMemory,
                                onValueChange = { if (it.length <= 8000) draftMemory = it },
                                label = { Text("Catatan Memori Sesi") },
                                placeholder = {
                                    Text("- Status hubungan: akrab / saling percaya\n- Lokasi saat ini: kafe sudut kota\n- Fakta penting: ...")
                                },
                                minLines = 5,
                                maxLines = 12,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("session_memory_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${draftMemory.length}/8000 karakter",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceSecondary
                                )
                                if (draftMemory.isNotBlank()) {
                                    TextButton(
                                        onClick = { draftMemory = "" },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Kosongkan", color = OnSurfaceSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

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
                                text = "Simpan & Bagikan Naskah Cerita",
                                style = MaterialTheme.typography.labelLarge,
                                color = EtherealViolet
                            )
                            Text(
                                text = "Salin atau ekspor seluruh riwayat percakapan skenario ini menjadi teks naskah yang rapi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnSurfaceSecondary
                            )
                            HorizontalDivider(color = SubtleBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(transcriptText))
                                        onCopyTranscriptFeedback()
                                    },
                                    enabled = messages.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, GeminiBlue.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("copy_full_transcript_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.ContentCopy,
                                        contentDescription = null,
                                        tint = GeminiBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Salin Naskah", color = GeminiBlue, style = MaterialTheme.typography.labelMedium)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Naskah G.RP - ${session.aiName}")
                                            putExtra(Intent.EXTRA_TEXT, transcriptText)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Bagikan Naskah Cerita")
                                        )
                                    },
                                    enabled = messages.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, EtherealViolet.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_full_transcript_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        tint = EtherealViolet,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Bagikan", color = EtherealViolet, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = OnSurfaceSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveMemory(draftMemory) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeminiBlue,
                            contentColor = Color(0xFF06162E)
                        ),
                        modifier = Modifier.testTag("save_session_memory_button")
                    ) {
                        Text("Simpan Memori", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

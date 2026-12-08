package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ContentMode
import com.example.model.PersonalSettings
import com.example.ui.components.AppIcons
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder

private data class QuickDialogueTemplate(
    val title: String,
    val snippet: String,
    val accent: Color
)

@Composable
fun DialogueGuideDialog(
    personalSettings: PersonalSettings,
    activeContentMode: ContentMode,
    onInsertTemplate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val templates = listOf(
        QuickDialogueTemplate(
            title = "Narasi Alami + Dialog Hangat",
            snippet = "Aku menarik napas pelan sambil menatap matanya dengan tenang. \"Kita nggak bisa terus menghindar dari kenyataan ini, kan?\"",
            accent = GeminiBlue
        ),
        QuickDialogueTemplate(
            title = "Gestur Halus & Bisikan",
            snippet = "Aku melangkah mendekat dan merendahkan suaraku agar tidak ada yang mendengar. \"Dengarkan baik-baik, waktunya tinggal sebentar lagi.\"",
            accent = EtherealViolet
        ),
        QuickDialogueTemplate(
            title = "Libatkan Multi-Karakter & NPC",
            snippet = "((OOC: Buat semua karakter utama saling menanggapi, dan hadirkan dialog karakter sampingan/NPC sekitar secara alami.))",
            accent = CosmicCyan
        ),
        QuickDialogueTemplate(
            title = "Perkuat Ingatan & Detail Narasi",
            snippet = "((OOC: Ingat dan hubungkan respons dengan peristiwa masa lalu yang pernah kita bahas sebelumnya, dan tulis balasan yang sangat detail serta mendalam.))",
            accent = CosmicCyan
        ),
        QuickDialogueTemplate(
            title = "Arahan Sutradara (OOC)",
            snippet = "((OOC: Buat respons AI semakin natural seperti obrolan manusia sungguhan, tanpa tanda bintang pada narasi.))",
            accent = GeminiBlue
        )
    )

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
                    .heightIn(max = 680.dp)
                    .padding(20.dp)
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
                            text = "Petunjuk & Panduan Dialog",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Narasi polos alami & dialog human-to-human",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Gaya Penulisan Natural",
                                style = MaterialTheme.typography.labelLarge,
                                color = GeminiBlue
                            )
                            GuideRuleRow(
                                syntax = "Narasi & adegan polos (tanpa *)",
                                desc = "Tulis gerakan, ekspresi, dan suasana langsung dalam kalimat biasa tanpa tanda bintang.",
                                color = EtherealViolet
                            )
                            GuideRuleRow(
                                syntax = "\"dialog lisan\"",
                                desc = "Gunakan tanda kutip untuk ucapan karakter agar terasa alami seperti percakapan manusia.",
                                color = GeminiBlue
                            )
                            GuideRuleRow(
                                syntax = "((OOC: arahan))",
                                desc = "Instruksi di luar karakter untuk mengarahkan suasana cerita atau gaya AI.",
                                color = CosmicCyan
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DeepIndigoContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, GeminiBlue.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Konfigurasi Dialog Aktif (${activeContentMode.shortLabel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = CosmicCyan
                            )
                            Text(
                                text = "POV: ${personalSettings.resolvedPov.label} • Panjang: ${personalSettings.resolvedLength.label} • Gaya: ${personalSettings.resolvedTone.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (personalSettings.dialogueGuidelines.isNotBlank()) {
                                Text(
                                    text = "Petunjuk Anda: ${personalSettings.dialogueGuidelines}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }
                    }

                    Text(
                        text = "Ketuk Template untuk Sisipkan ke Kolom Chat",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    templates.forEach { tpl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onInsertTemplate(tpl.snippet)
                                    onDismiss()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedSurface,
                            border = BorderStroke(1.dp, tpl.accent.copy(alpha = 0.38f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tpl.accent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tpl.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GeminiBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("dialogue_guide_open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = GeminiBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Atur Petunjuk", color = GeminiBlue)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeminiBlue,
                            contentColor = Color(0xFF06162E)
                        )
                    ) {
                        Text("Tutup", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideRuleRow(
    syntax: String,
    desc: String,
    color: Color
) {
    Column {
        Text(
            text = syntax,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = OnSurfaceSecondary
        )
    }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.ChatMessage
import com.example.model.NpcMessageCodec
import com.example.model.RoleplaySession
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.SurfaceContainerHighest
import com.example.ui.theme.UserBubbleContainer
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun GeminiSparkleBadge(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    isAnimating: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sparkle")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_rotation"
    )
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        CosmicCyan.copy(alpha = 0.16f),
                        EtherealViolet.copy(alpha = 0.22f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size * 0.62f)
                .then(
                    if (isAnimating) {
                        Modifier
                            .rotate(rotation)
                            .scale(scale)
                    } else {
                        Modifier
                    }
                )
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val inner = w * 0.18f

            val path = Path().apply {
                moveTo(cx, 0f)
                quadraticTo(cx + inner * 0.35f, cy - inner * 0.35f, w, cy)
                quadraticTo(cx + inner * 0.35f, cy + inner * 0.35f, cx, h)
                quadraticTo(cx - inner * 0.35f, cy + inner * 0.35f, 0f, cy)
                quadraticTo(cx - inner * 0.35f, cy - inner * 0.35f, cx, 0f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(CosmicCyan, GeminiBlue, EtherealViolet)
                )
            )
        }
    }
}

@Composable
fun NpcBotAvatarBadge(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    isAnimating: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "npc_bot_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "npc_bot_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        CosmicCyan.copy(alpha = 0.24f),
                        GeminiBlue.copy(alpha = 0.22f)
                    )
                )
            )
            .then(if (isAnimating) Modifier.scale(pulseScale) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = AppIcons.SmartToy,
            contentDescription = stringResource(R.string.npc_bot_cd),
            tint = CosmicCyan,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

@Composable
fun ScenarioContextCard(
    session: RoleplaySession,
    onEditClick: () -> Unit,
    onOpenMemoryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember(session.id) { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = MidnightSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = GeminiBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${session.countryFlag.ifBlank { "🇮🇩" }} ${session.genre.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val extraChars = session.activeExtraCharacters
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (extraChars.isNotEmpty()) {
                                "${session.userName} × ${session.aiName} (+${extraChars.size} AI)"
                            } else {
                                "${session.userName} × ${session.aiName}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("${session.countryName.ifBlank { "Indonesia" }} • ${session.currency.ifBlank { "IDR (Rp)" }}")
                                val botCount = session.activeNpcBots.size
                                if (botCount > 0) {
                                    append(" • $botCount Bot NPC")
                                } else {
                                    append(" • Bot NPC Aktif")
                                }
                                if (session.sessionMemory.isNotBlank()) {
                                    append(" • Memori Aktif")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CosmicCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenMemoryClick != null) {
                        IconButton(
                            onClick = onOpenMemoryClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("scenario_card_memory_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.MenuBook,
                                contentDescription = stringResource(R.string.session_memory_cd),
                                tint = if (session.sessionMemory.isNotBlank()) CosmicCyan else OnSurfaceSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("scenario_card_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.edit_persona),
                            tint = GeminiBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = OnSurfaceSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "Latar Negara & Mata Uang",
                        style = MaterialTheme.typography.labelMedium,
                        color = EtherealViolet
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${session.countryFlag.ifBlank { "🇮🇩" }} ${session.countryName.ifBlank { "Indonesia" }} — ${session.currency.ifBlank { "IDR (Rp)" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val extraChars = session.activeExtraCharacters
                    if (extraChars.isNotEmpty()) {
                        Text(
                            text = "Pemeran Utama AI (${session.allMainAiCharacterNames.size}/10)",
                            style = MaterialTheme.typography.labelMedium,
                            color = GeminiBlue
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "1. ${session.aiName} (Utama)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        extraChars.forEachIndexed { index, extra ->
                            Text(
                                text = "${index + 2}. ${extra.name}" +
                                    if (extra.role.isNotBlank()) " — ${extra.role}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Text(
                        text = "Bot NPC / Karakter Sampingan",
                        style = MaterialTheme.typography.labelMedium,
                        color = CosmicCyan
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val savedBots = session.activeNpcBots
                    Text(
                        text = buildString {
                            append(
                                "Selalu aktif — Dialog NPC otomatis menyatu di satu gelembung balasan saat menyebut 1 atau lebih karakter lain."
                            )
                            if (savedBots.isNotEmpty()) {
                                append("\nTersimpan: ${savedBots.joinToString(", ") { it.name }}")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Sifat ${session.aiName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CosmicCyan
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = session.personality,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Skenario Awal",
                        style = MaterialTheme.typography.labelMedium,
                        color = EtherealViolet
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = session.scenario,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.oneSecondHoldGesture(
    enabled: Boolean,
    key: Any,
    onProgressChange: (Float) -> Unit,
    onTriggered: () -> Unit
): Modifier {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnProgress by rememberUpdatedState(onProgressChange)
    val currentOnTriggered by rememberUpdatedState(onTriggered)
    val haptics = LocalHapticFeedback.current

    return this.pointerInput(key) {
        coroutineScope {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled) return@awaitEachGesture

                val holdDurationMs = 1000L
                val touchSlop = viewConfiguration.touchSlop
                val progressJob = launch {
                    val startTime = System.currentTimeMillis()
                    delay(120L)
                    while (true) {
                        val elapsed = System.currentTimeMillis() - startTime
                        val ratio = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
                        currentOnProgress(ratio)
                        if (ratio >= 1f) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnProgress(0f)
                            currentOnTriggered()
                            break
                        }
                        delay(20L)
                    }
                }

                try {
                    while (progressJob.isActive) {
                        val event = withTimeoutOrNull(40L) {
                            awaitPointerEvent()
                        }
                        if (event != null) {
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed || change.isConsumed ||
                                (change.position - down.position).getDistance() > touchSlop
                            ) {
                                break
                            }
                        }
                    }
                } finally {
                    progressJob.cancel()
                    currentOnProgress(0f)
                }
            }
        }
    }
}

@Composable
fun RoleplayMessageBubble(
    message: ChatMessage,
    aiName: String,
    userName: String,
    canInteract: Boolean,
    isEditing: Boolean,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: (String) -> Unit,
    onRegenerateClick: () -> Unit,
    onLongHold: () -> Unit,
    onContinueClick: (() -> Unit)? = null,
    castBadgeText: String = "Gemini",
    modifier: Modifier = Modifier
) {
    val isModel = message.role == "model"
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id, message.text) { mutableStateOf(false) }
    var holdProgress by remember(message.id) { mutableFloatStateOf(0f) }

    val parsedNpc = remember(message.text, isModel) {
        if (isModel) NpcMessageCodec.parse(message.text) else null
    }
    val isNpcBotMessage = parsedNpc?.npc != null
    val displayBodyText = parsedNpc?.body ?: message.text
    val formattedText = remember(displayBodyText) {
        formatRoleplayText(displayBodyText)
    }

    if (isModel) {
        val speakerTitle = parsedNpc?.npc?.name?.takeIf { it.isNotBlank() } ?: aiName
        val badgeLabel = if (isNpcBotMessage) {
            val npcRole = parsedNpc?.npc?.role.orEmpty()
            if (npcRole.isNotBlank()) "BOT NPC • $npcRole" else "BOT NPC"
        } else {
            castBadgeText
        }
        val speakerColor = if (isNpcBotMessage) CosmicCyan else GeminiBlue
        val badgeColor = if (isNpcBotMessage) CosmicCyan else EtherealViolet
        val defaultBubbleBorder = if (isNpcBotMessage) {
            CosmicCyan.copy(alpha = 0.42f)
        } else {
            SubtleBorder.copy(alpha = 0.65f)
        }

        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (isNpcBotMessage) {
                NpcBotAvatarBadge(
                    size = 30.dp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            } else {
                GeminiSparkleBadge(
                    size = 30.dp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = speakerTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = speakerColor
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .oneSecondHoldGesture(
                            enabled = canInteract && !isEditing,
                            key = message.id,
                            onProgressChange = { holdProgress = it },
                            onTriggered = onLongHold
                        )
                        .testTag("ai_message_bubble_${message.id}"),
                    shape = RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    ),
                    color = ElevatedSurface.copy(alpha = if (isNpcBotMessage) 0.80f else 0.72f),
                    border = BorderStroke(
                        if (holdProgress > 0f) 1.4.dp else 1.dp,
                        if (holdProgress > 0f) CosmicCyan.copy(alpha = 0.75f) else defaultBubbleBorder
                    )
                ) {
                    Column {
                        Text(
                            text = formattedText,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)
                        )
                        if (holdProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { holdProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = CosmicCyan,
                                trackColor = SubtleBorder.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(displayBodyText.ifBlank { message.text }))
                            copied = true
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else AppIcons.ContentCopy,
                            contentDescription = "Salin pesan",
                            tint = if (copied) CosmicCyan else OnSurfaceSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = canInteract, onClick = onRegenerateClick)
                            .testTag("regenerate_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.regenerate_response),
                                tint = if (canInteract) OnSurfaceSecondary else OnSurfaceSecondary.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.regenerate_response),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                color = if (canInteract) OnSurfaceSecondary else OnSurfaceSecondary.copy(alpha = 0.4f)
                            )
                        }
                    }
                    if (onContinueClick != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = canInteract, onClick = onContinueClick)
                                .testTag("bubble_continue_button"),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.continue_ai_helper),
                                    tint = if (canInteract) CosmicCyan else CosmicCyan.copy(alpha = 0.4f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Lanjutkan",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (canInteract) CosmicCyan else CosmicCyan.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = userName,
                style = MaterialTheme.typography.labelMedium,
                color = OnSurfaceSecondary,
                modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)
            )
            if (isEditing) {
                var draftText by remember(message.id, message.text) { mutableStateOf(message.text) }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = UserBubbleContainer,
                    border = BorderStroke(1.2.dp, GeminiBlue.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_user_message_field"),
                            textStyle = MaterialTheme.typography.bodyLarge,
                            maxLines = 8,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GeminiBlue,
                                unfocusedBorderColor = SubtleBorder,
                                cursorColor = GeminiBlue
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onCancelEdit,
                                modifier = Modifier.testTag("cancel_edit_message_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.cancel),
                                    color = OnSurfaceSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onSaveEdit(draftText) },
                                enabled = draftText.isNotBlank() && canInteract,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GeminiBlue,
                                    contentColor = Color(0xFF081020)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("save_edit_message_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.save_and_regenerate),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .oneSecondHoldGesture(
                            enabled = canInteract,
                            key = message.id,
                            onProgressChange = { holdProgress = it },
                            onTriggered = onLongHold
                        )
                        .testTag("user_message_bubble_${message.id}"),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 4.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    ),
                    color = UserBubbleContainer,
                    border = BorderStroke(
                        if (holdProgress > 0f) 1.5.dp else 1.dp,
                        if (holdProgress > 0f) CosmicCyan.copy(alpha = 0.85f) else GeminiBlue.copy(alpha = 0.25f)
                    )
                ) {
                    Column {
                        Text(
                            text = formattedText,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                        )
                        if (holdProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { holdProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = CosmicCyan,
                                trackColor = SubtleBorder.copy(alpha = 0.35f)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = canInteract, onClick = onStartEdit)
                            .testTag("edit_user_message_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.edit_message_cd),
                                tint = if (canInteract) OnSurfaceSecondary else OnSurfaceSecondary.copy(alpha = 0.4f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canInteract) OnSurfaceSecondary else OnSurfaceSecondary.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageActionDialog(
    message: ChatMessage,
    speakerName: String,
    canInteract: Boolean,
    onEditClick: () -> Unit,
    onCopyClick: () -> Unit,
    onRegenerateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isUserMessage = message.role == "user"
    val parsedNpc = remember(message.text, isUserMessage) {
        if (!isUserMessage) NpcMessageCodec.parse(message.text) else null
    }
    val isNpcBot = parsedNpc?.npc != null
    val previewText = parsedNpc?.body?.ifBlank { message.text } ?: message.text
    val clipboard = LocalClipboardManager.current
    var confirmingDelete by remember(message.id) { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("message_action_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MidnightSurface,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = parsedNpc?.npc?.name?.ifBlank { speakerName } ?: speakerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isUserMessage || isNpcBot) CosmicCyan else GeminiBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isUserMessage || isNpcBot) CosmicCyan.copy(alpha = 0.14f) else EtherealViolet.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = when {
                                isUserMessage -> "Dialog Anda"
                                isNpcBot -> "Bot NPC"
                                else -> "Dialog AI"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUserMessage || isNpcBot) CosmicCyan else EtherealViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElevatedSurface,
                    border = BorderStroke(1.dp, SubtleBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                if (confirmingDelete) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ErrorContainerDark,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Hapus dialog ini dari riwayat percakapan secara permanen?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { confirmingDelete = false }) {
                                    Text(stringResource(R.string.cancel), color = OnSurfaceSecondary)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onDeleteClick,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ErrorRed,
                                        contentColor = Color(0xFF2B0606)
                                    ),
                                    modifier = Modifier.testTag("dialog_action_confirm_delete")
                                ) {
                                    Text("Ya, Hapus", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    if (isUserMessage) {
                        MessageOptionRow(
                            icon = Icons.Outlined.Edit,
                            title = stringResource(R.string.edit_dialogue),
                            subtitle = "Ubah teks dialog Anda lalu buat ulang respons AI setelahnya.",
                            accentColor = GeminiBlue,
                            enabled = canInteract,
                            onClick = onEditClick,
                            modifier = Modifier.testTag("dialog_action_edit")
                        )
                    }

                    MessageOptionRow(
                        icon = AppIcons.ContentCopy,
                        title = stringResource(R.string.copy_dialogue),
                        subtitle = "Salin seluruh teks dialog ini ke clipboard.",
                        accentColor = GeminiBlue,
                        enabled = true,
                        onClick = {
                            clipboard.setText(AnnotatedString(message.text))
                            onCopyClick()
                        },
                        modifier = Modifier.testTag("dialog_action_copy")
                    )

                    MessageOptionRow(
                        icon = Icons.Rounded.Refresh,
                        title = stringResource(R.string.reload_dialogue),
                        subtitle = if (isUserMessage) {
                            "Buat ulang respons AI baru untuk dialog Anda ini."
                        } else {
                            "Ganti respons AI ini dengan variasi balasan yang baru."
                        },
                        accentColor = CosmicCyan,
                        enabled = canInteract,
                        onClick = onRegenerateClick,
                        modifier = Modifier.testTag("dialog_action_reload")
                    )

                    MessageOptionRow(
                        icon = Icons.Outlined.Delete,
                        title = stringResource(R.string.delete_dialogue),
                        subtitle = "Hapus pesan dialog ini dari percakapan.",
                        accentColor = ErrorRed,
                        enabled = canInteract,
                        onClick = { confirmingDelete = true },
                        modifier = Modifier.testTag("dialog_action_delete")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Tutup", color = OnSurfaceSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ElevatedSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.32f else 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) accentColor else OnSurfaceSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else OnSurfaceSecondary.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceSecondary
                )
            }
        }
    }
}

@Composable
fun StreamingRoleplayBubble(
    aiName: String,
    partialText: String?,
    streamingNpcLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val parsedPartial = remember(partialText) {
        partialText?.let { NpcMessageCodec.parse(it) }
    }
    val isNpcStreaming = !streamingNpcLabel.isNullOrBlank() || parsedPartial?.npc != null
    val displaySpeakerName = parsedPartial?.npc?.name
        ?.takeIf { it.isNotBlank() && it != "Bot NPC" }
        ?: streamingNpcLabel?.takeIf { it.isNotBlank() }
        ?: aiName
    val displayPartialBody = parsedPartial?.body ?: partialText

    val thinkingPhases = remember(isNpcStreaming) {
        if (isNpcStreaming) {
            listOf(
                "Menghidupkan Bot NPC…",
                "Menyiapkan reaksi NPC…",
                "Merangkai dialog NPC…"
            )
        } else {
            listOf(
                "Menghayati peran…",
                "Merangkai dialog & narasi…",
                "Menyiapkan respons…"
            )
        }
    }
    var phaseIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(displayPartialBody.isNullOrBlank(), isNpcStreaming) {
        if (displayPartialBody.isNullOrBlank()) {
            phaseIndex = 0
            while (true) {
                delay(1700L)
                phaseIndex = (phaseIndex + 1) % thinkingPhases.size
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "gemini_shimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            SurfaceContainerHighest.copy(alpha = 0.45f),
            GeminiBlue.copy(alpha = 0.28f),
            CosmicCyan.copy(alpha = 0.34f),
            EtherealViolet.copy(alpha = 0.24f),
            SurfaceContainerHighest.copy(alpha = 0.45f)
        ),
        start = Offset(shimmerOffset - 220f, 0f),
        end = Offset(shimmerOffset + 220f, 120f)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isNpcStreaming) {
            NpcBotAvatarBadge(
                size = 30.dp,
                isAnimating = true,
                modifier = Modifier.padding(top = 2.dp)
            )
        } else {
            GeminiSparkleBadge(
                size = 30.dp,
                isAnimating = true,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = displaySpeakerName,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isNpcStreaming) CosmicCyan else GeminiBlue
                )
                if (isNpcStreaming) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CosmicCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "BOT NPC",
                            style = MaterialTheme.typography.labelSmall,
                            color = CosmicCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                if (displayPartialBody.isNullOrBlank()) {
                    AnimatedContent(
                        targetState = thinkingPhases[phaseIndex],
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) },
                        label = "thinking_phase"
                    ) { phase ->
                        Text(
                            text = phase,
                            style = MaterialTheme.typography.labelSmall,
                            color = CosmicCyan
                        )
                    }
                } else {
                    Text(
                        text = "Menulis langsung…",
                        style = MaterialTheme.typography.labelSmall,
                        color = CosmicCyan
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = ElevatedSurface.copy(alpha = 0.72f),
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            CosmicCyan.copy(alpha = 0.55f),
                            GeminiBlue.copy(alpha = 0.45f),
                            EtherealViolet.copy(alpha = 0.55f)
                        )
                    )
                )
            ) {
                if (displayPartialBody.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.52f)
                                .height(13.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(shimmerBrush)
                        )
                    }
                } else {
                    Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                        Text(
                            text = formatRoleplayText(displayPartialBody),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CosmicCyan.copy(alpha = cursorAlpha))
                            )
                            Text(
                                text = if (isNpcStreaming) "Bot NPC sedang menanggapi" else "Gemini sedang melanjutkan",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnSurfaceSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatInputBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    onOpenDialogueGuide: () -> Unit,
    showQuickDialogueHints: Boolean,
    isStreaming: Boolean,
    enabled: Boolean,
    canContinue: Boolean = false,
    onContinueClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Quick Roleplay Formatting, Continue Turn & Dialogue Guide Chips
        if (showQuickDialogueHints || (canContinue && !isStreaming)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp, start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canContinue && !isStreaming) {
                    RoleplayFormatChip(
                        label = "▶ ${stringResource(R.string.continue_ai_helper)}",
                        accentColor = CosmicCyan,
                        onClick = onContinueClick,
                        modifier = Modifier.testTag("continue_ai_chip")
                    )
                }
                if (showQuickDialogueHints) {
                    RoleplayFormatChip(
                        label = stringResource(R.string.dialogue_helper),
                        accentColor = GeminiBlue,
                        onClick = { onInputChange(if (inputText.isEmpty()) "\"" else "$inputText \"") }
                    )
                    RoleplayFormatChip(
                        label = stringResource(R.string.ooc_helper),
                        accentColor = CosmicCyan,
                        onClick = { onInputChange(if (inputText.isEmpty()) "((OOC: ))" else "$inputText ((OOC: ))") }
                    )
                    RoleplayFormatChip(
                        label = stringResource(R.string.dialogue_guide_helper),
                        accentColor = EtherealViolet,
                        onClick = onOpenDialogueGuide
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = SurfaceContainerHighest,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                TextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                    enabled = enabled,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.input_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = OnSurfaceSecondary
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions.Default,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = GeminiBlue
                    )
                )

                Spacer(modifier = Modifier.width(6.dp))

                if (isStreaming) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        GeminiBlue.copy(alpha = 0.24f),
                                        EtherealViolet.copy(alpha = 0.28f)
                                    )
                                )
                            )
                            .clickable(onClick = onStopGeneration)
                            .testTag("stop_generation_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Stop,
                            contentDescription = stringResource(R.string.stop_cd),
                            tint = CosmicCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    val canSend = enabled && inputText.isNotBlank()
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(listOf(GeminiBlue, EtherealViolet))
                                } else {
                                    Brush.linearGradient(listOf(ElevatedSurface, ElevatedSurface))
                                }
                            )
                            .clickable(enabled = canSend, onClick = onSend)
                            .testTag("send_message_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.send_cd),
                            tint = if (canSend) Color(0xFF081020) else OnSurfaceSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleplayFormatChip(
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = ElevatedSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = accentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

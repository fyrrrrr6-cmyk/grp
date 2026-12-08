package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.model.AgeVerificationUtils
import com.example.model.AiModelOption
import com.example.model.ChatMessage
import com.example.model.ContentMode
import com.example.model.NpcMessageCodec
import com.example.model.OpeningDialogueMode
import com.example.model.RoleplayPresets
import com.example.model.RoleplaySession
import com.example.ui.components.AppIcons
import com.example.ui.components.ChatInputBar
import com.example.ui.components.MessageActionDialog
import com.example.ui.components.RoleplayMessageBubble
import com.example.ui.components.ScenarioContextCard
import com.example.ui.components.StreamingRoleplayBubble
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder
import com.example.viewmodel.RoleplayViewModel
import com.example.viewmodel.StreamingUiState
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleplayChatScreen(
    viewModel: RoleplayViewModel,
    userDisplayName: String,
    userEmail: String
) {
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
    val regeneratingMessageId by viewModel.regeneratingMessageId.collectAsStateWithLifecycle()
    val activeStreamingNpcLabel by viewModel.activeStreamingNpcLabel.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val personalSettings by viewModel.personalSettingsState.collectAsStateWithLifecycle()
    val userNotice by viewModel.userNotice.collectAsStateWithLifecycle()
    val isSummarizingMemory by viewModel.isSummarizingMemory.collectAsStateWithLifecycle()

    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val userProfile = (userProfileState as? UiState.Success)?.data
    val activeContentMode = userProfile?.resolvedContentMode ?: ContentMode.NON_NSFW
    val activeSession = sessions.firstOrNull { it.id == activeSessionId }
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }

    var inputText by remember(activeSessionId) { mutableStateOf("") }
    var editingMessageId by remember(activeSessionId) { mutableStateOf<String?>(null) }
    var actionMenuMessage by remember(activeSessionId) { mutableStateOf<ChatMessage?>(null) }
    var showSessionMemoryDialog by remember(activeSessionId) { mutableStateOf(false) }
    var isChatSearchOpen by remember(activeSessionId) { mutableStateOf(false) }
    var chatSearchQuery by remember(activeSessionId) { mutableStateOf("") }
    var showChatMenu by remember(activeSessionId) { mutableStateOf(false) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<RoleplaySession?>(null) }
    var sessionToDelete by remember { mutableStateOf<RoleplaySession?>(null) }
    var showAgeVerificationDialog by remember { mutableStateOf(false) }
    var showRestartConfirmDialog by remember { mutableStateOf(false) }
    var showPersonalSettingsDialog by remember { mutableStateOf(false) }
    var showDialogueGuideDialog by remember { mutableStateOf(false) }
    var pendingRequestedMode by remember { mutableStateOf(ContentMode.NON_NSFW) }

    val isStreamingBusy = streamingState is StreamingUiState.Thinking ||
        streamingState is StreamingUiState.Streaming

    LaunchedEffect(isStreamingBusy) {
        if (isStreamingBusy) {
            editingMessageId = null
            actionMenuMessage = null
        }
    }

    LaunchedEffect(userNotice) {
        val notice = userNotice
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice)
            viewModel.dismissNotice()
        }
    }

    if (activeSession != null) {
        BackHandler(enabled = !drawerState.isOpen) {
            if (isChatSearchOpen) {
                isChatSearchOpen = false
                chatSearchQuery = ""
            } else {
                editingMessageId = null
                viewModel.returnToHome()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MidnightSurface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(316.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E121D),
                            border = BorderStroke(
                                1.dp,
                                Brush.linearGradient(listOf(CosmicCyan.copy(alpha = 0.6f), EtherealViolet.copy(alpha = 0.6f)))
                            )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.grp_app_icon_fg),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "G.RP",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Gemini Role Play",
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingMessageId = null
                                viewModel.returnToHome()
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("drawer_home_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeSession == null) GeminiBlue.copy(alpha = 0.22f) else ElevatedSurface,
                                contentColor = if (activeSession == null) CosmicCyan else MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.home_title),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Button(
                            onClick = {
                                editingSession = null
                                showPersonaDialog = true
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("drawer_new_scenario_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepIndigoContainer,
                                contentColor = GeminiBlue
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Baru",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Content Mode & 18+ Age Verification Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mode Konten",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnSurfaceSecondary
                        )
                        Text(
                            text = if (userProfile?.hasBirthDate == true) {
                                val dob = AgeVerificationUtils.formatBirthDate(
                                    userProfile.birthYear.toInt(),
                                    userProfile.birthMonth.toInt(),
                                    userProfile.birthDay.toInt()
                                )
                                "$dob (${userProfile.ageYears ?: 0} thn)"
                            } else {
                                "Atur Tgl Lahir"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CosmicCyan,
                            modifier = Modifier
                                .clickable {
                                    pendingRequestedMode = activeContentMode
                                    showAgeVerificationDialog = true
                                }
                                .testTag("drawer_edit_dob_button")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val nonSelected = activeContentMode == ContentMode.NON_NSFW
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (userProfile?.hasBirthDate == true) {
                                        viewModel.switchContentMode(ContentMode.NON_NSFW)
                                    } else {
                                        pendingRequestedMode = ContentMode.NON_NSFW
                                        showAgeVerificationDialog = true
                                    }
                                }
                                .testTag("drawer_mode_non_nsfw"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (nonSelected) GeminiBlue.copy(alpha = 0.16f) else ElevatedSurface,
                            border = BorderStroke(1.dp, if (nonSelected) GeminiBlue else SubtleBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AppIcons.Shield,
                                    contentDescription = null,
                                    tint = if (nonSelected) GeminiBlue else OnSurfaceSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "Non-NSFW",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (nonSelected) GeminiBlue else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Aman / <18+",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceSecondary
                                    )
                                }
                            }
                        }

                        val nsfwSelected = activeContentMode == ContentMode.NSFW
                        val isAdult = userProfile?.isVerifiedAdult == true
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (userProfile?.hasBirthDate == true && isAdult) {
                                        viewModel.switchContentMode(ContentMode.NSFW)
                                    } else {
                                        pendingRequestedMode = ContentMode.NSFW
                                        showAgeVerificationDialog = true
                                    }
                                }
                                .testTag("drawer_mode_nsfw"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (nsfwSelected) EtherealViolet.copy(alpha = 0.2f) else ElevatedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (nsfwSelected) EtherealViolet else SubtleBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isAdult) AppIcons.VerifiedUser else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (nsfwSelected) EtherealViolet else OnSurfaceSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "NSFW 18+",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (nsfwSelected) EtherealViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isAdult) "Terverifikasi" else "Verifikasi 18+",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAdult) CosmicCyan else OnSurfaceSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Model AI",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiModelOption.entries.forEach { option ->
                            val isSelected = selectedModel == option
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.selectModel(option) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) GeminiBlue.copy(alpha = 0.16f) else ElevatedSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) GeminiBlue else SubtleBorder
                                )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = if (option == AiModelOption.HYDROGEN) "Hydrogen" else "Flash-Lite",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) GeminiBlue else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Skenario Tersimpan",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (sessions.isEmpty()) {
                            item {
                                Text(
                                    text = "Belum ada skenario. Buat yang pertama!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        } else {
                            items(sessions, key = { it.id }) { session ->
                                val isSelected = session.id == activeSessionId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.selectSession(session.id)
                                            scope.launch { drawerState.close() }
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) DeepIndigoContainer else Color.Transparent,
                                    border = if (isSelected) BorderStroke(1.dp, GeminiBlue.copy(alpha = 0.35f)) else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                val extraCount = session.activeExtraCharacters.size
                                                Text(
                                                    text = buildString {
                                                        append("${session.countryFlag.ifBlank { "🇮🇩" }} ${session.aiName}")
                                                        if (extraCount > 0) append(" (+$extraCount AI)")
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isSelected) GeminiBlue else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "• ${session.genre} • ${session.currency.ifBlank { "IDR (Rp)" }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EtherealViolet,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (session.lastMessagePreview.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = session.lastMessagePreview,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = OnSurfaceSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { sessionToDelete = session }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Hapus skenario",
                                                tint = OnSurfaceSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SubtleBorder, modifier = Modifier.padding(vertical = 8.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                scope.launch {
                                    drawerState.close()
                                    showPersonalSettingsDialog = true
                                }
                            }
                            .testTag("drawer_settings_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = CosmicCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pengaturan & Kecerdasan AI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Personalitas mode, petunjuk dialog & AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Pemain G.RP" },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = ErrorRed
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = ObsidianBackground,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianBackground.copy(alpha = 0.96f),
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        if (activeSession != null) {
                            IconButton(
                                onClick = {
                                    editingMessageId = null
                                    viewModel.returnToHome()
                                },
                                modifier = Modifier.testTag("back_to_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.back_to_home_cd)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = stringResource(R.string.menu_cd)
                                )
                            }
                        }
                    },
                    title = {
                        if (activeSession != null) {
                            val extraCount = activeSession.activeExtraCharacters.size
                            Column {
                                Text(
                                    text = if (extraCount > 0) {
                                        "${activeSession.aiName} (+$extraCount AI)"
                                    } else {
                                        activeSession.aiName
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("${activeSession.countryFlag.ifBlank { "🇮🇩" }} ${activeSession.countryName.ifBlank { "Indonesia" }} (${activeSession.currency.ifBlank { "IDR (Rp)" }}) • ${activeSession.genre}")
                                        val botCount = activeSession.activeNpcBots.size
                                        if (botCount > 0) {
                                            append(" • $botCount Bot NPC")
                                        } else {
                                            append(" • Bot NPC Aktif")
                                        }
                                        append(" • ${selectedModel.displayName}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CosmicCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "G.RP",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.home_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CosmicCyan
                                )
                            }
                        }
                    },
                    actions = {
                        val isNsfw = activeContentMode == ContentMode.NSFW
                        Surface(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    pendingRequestedMode = if (isNsfw) ContentMode.NON_NSFW else ContentMode.NSFW
                                    showAgeVerificationDialog = true
                                }
                                .testTag("topbar_mode_chip"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isNsfw) EtherealViolet.copy(alpha = 0.18f) else GeminiBlue.copy(alpha = 0.14f),
                            border = BorderStroke(
                                1.dp,
                                if (isNsfw) EtherealViolet.copy(alpha = 0.6f) else GeminiBlue.copy(alpha = 0.45f)
                            )
                        ) {
                            Text(
                                text = activeContentMode.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isNsfw) EtherealViolet else GeminiBlue,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }

                        if (activeSession != null) {
                            IconButton(
                                onClick = { showSessionMemoryDialog = true },
                                modifier = Modifier.testTag("open_session_memory_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.MenuBook,
                                    contentDescription = stringResource(R.string.session_memory_cd),
                                    tint = if (activeSession.sessionMemory.isNotBlank()) CosmicCyan else GeminiBlue
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showChatMenu = true },
                                    modifier = Modifier.testTag("chat_more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "Menu lainnya",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                DropdownMenu(
                                    expanded = showChatMenu,
                                    onDismissRequest = { showChatMenu = false },
                                    containerColor = MidnightSurface
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isChatSearchOpen) "Tutup Pencarian Pesan" else "Cari Pesan"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Search,
                                                contentDescription = null,
                                                tint = CosmicCyan
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            if (isChatSearchOpen) {
                                                isChatSearchOpen = false
                                                chatSearchQuery = ""
                                            } else {
                                                isChatSearchOpen = true
                                            }
                                        },
                                        modifier = Modifier.testTag("menu_search_messages")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.edit_persona)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AppIcons.Tune,
                                                contentDescription = null,
                                                tint = GeminiBlue
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            editingSession = activeSession
                                            showPersonaDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_persona_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.restart_conversation)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = AppIcons.RestartAlt,
                                                contentDescription = null,
                                                tint = CosmicCyan
                                            )
                                        },
                                        enabled = !isStreamingBusy,
                                        onClick = {
                                            showChatMenu = false
                                            showRestartConfirmDialog = true
                                        },
                                        modifier = Modifier.testTag("restart_conversation_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Pengaturan & Kecerdasan AI") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Settings,
                                                contentDescription = null,
                                                tint = CosmicCyan
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            showPersonalSettingsDialog = true
                                        },
                                        modifier = Modifier.testTag("open_settings_button")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.new_roleplay)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Add,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            showChatMenu = false
                                            editingSession = null
                                            showPersonaDialog = true
                                        },
                                        modifier = Modifier.testTag("top_new_scenario_button")
                                    )
                                }
                            }
                        } else {
                            IconButton(
                                onClick = { showPersonalSettingsDialog = true },
                                modifier = Modifier.testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.settings_cd),
                                    tint = CosmicCyan
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingSession = null
                                    showPersonaDialog = true
                                },
                                modifier = Modifier.testTag("top_new_scenario_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.new_roleplay),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (activeSession != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ChatInputBar(
                            inputText = inputText,
                            onInputChange = { inputText = it },
                            onSend = {
                                val messageToSend = inputText
                                inputText = ""
                                viewModel.sendMessage(messageToSend, activeSession)
                            },
                            onStopGeneration = { viewModel.stopGeneration() },
                            onOpenDialogueGuide = { showDialogueGuideDialog = true },
                            showQuickDialogueHints = personalSettings.showQuickDialogueHints,
                            isStreaming = isStreamingBusy,
                            enabled = true,
                            canContinue = messages.isNotEmpty() && !isChatSearchOpen && chatSearchQuery.isBlank(),
                            onContinueClick = { viewModel.continueRoleplayTurn(activeSession) },
                            modifier = Modifier.widthIn(max = 820.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                when (val state = sessionsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = GeminiBlue)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ErrorContainerDark,
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = ErrorRed,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        AnimatedContent(
                            targetState = activeSession,
                            contentKey = { it?.id ?: "home" },
                            transitionSpec = {
                                if (targetState != null) {
                                    (fadeIn(tween(260)) + slideInHorizontally(tween(280)) { it / 8 }) togetherWith
                                        (fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { -it / 10 })
                                } else {
                                    (fadeIn(tween(260)) + slideInHorizontally(tween(280)) { -it / 8 }) togetherWith
                                        (fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { it / 10 })
                                }
                            },
                            label = "home_chat_transition"
                        ) { session ->
                            if (session == null) {
                                RoleplayHomeScreen(
                                    defaultUserName = userDisplayName,
                                    sessions = sessions,
                                    selectedModel = selectedModel,
                                    activeContentMode = activeContentMode,
                                    isVerifiedAdult = userProfile?.isVerifiedAdult == true,
                                    hasBirthDate = userProfile?.hasBirthDate == true,
                                    personalIntelligenceActive = personalSettings.personalIntelligenceEnabled,
                                    onOpenAgeVerification = {
                                        pendingRequestedMode = ContentMode.NSFW
                                        showAgeVerificationDialog = true
                                    },
                                    onOpenSettings = { showPersonalSettingsDialog = true },
                                    onCreateCustom = {
                                        editingSession = null
                                        showPersonaDialog = true
                                    },
                                    onSelectSession = { chosen -> viewModel.selectSession(chosen.id) },
                                    onDeleteSession = { chosen -> sessionToDelete = chosen },
                                    onSelectPreset = { preset ->
                                        viewModel.createSession(
                                            aiName = preset.aiName,
                                            personality = preset.personality,
                                            scenario = preset.scenario,
                                            userName = userDisplayName.ifBlank { preset.defaultUserName },
                                            genre = preset.genre,
                                            countryName = preset.countryName,
                                            countryFlag = preset.countryFlag,
                                            currency = preset.currency,
                                            multiCharacterMode = preset.multiCharacterMode,
                                            extraAiCharacters = preset.extraAiCharacters,
                                            sideCharactersEnabled = true,
                                            openingMode = OpeningDialogueMode.AUTO_AI
                                        )
                                    },
                                    modifier = Modifier
                                        .widthIn(max = 820.dp)
                                        .fillMaxSize()
                                )
                            } else {
                                RoleplayConversationPane(
                                    activeSession = session,
                                    messagesState = messagesState,
                                    messages = messages,
                                    streamingState = streamingState,
                                    activeStreamingNpcLabel = activeStreamingNpcLabel,
                                    regeneratingMessageId = regeneratingMessageId,
                                    editingMessageId = editingMessageId,
                                    autoScrollStreaming = personalSettings.autoScrollStreaming,
                                    isChatSearchOpen = isChatSearchOpen,
                                    chatSearchQuery = chatSearchQuery,
                                    onChatSearchQueryChange = { chatSearchQuery = it },
                                    onCloseChatSearch = {
                                        isChatSearchOpen = false
                                        chatSearchQuery = ""
                                    },
                                    onOpenSessionMemory = { showSessionMemoryDialog = true },
                                    onEditPersona = {
                                        editingSession = session
                                        showPersonaDialog = true
                                    },
                                    onStartEditMessage = { msg -> editingMessageId = msg.id },
                                    onCancelEditMessage = { editingMessageId = null },
                                    onSaveEditMessage = { msg, newText ->
                                        editingMessageId = null
                                        viewModel.editUserMessageAndRegenerate(
                                            activeSession = session,
                                            userMessage = msg,
                                            newText = newText
                                        )
                                    },
                                    onRegenerateMessage = { msg ->
                                        editingMessageId = null
                                        viewModel.regenerateMessage(session, msg)
                                    },
                                    onOpenMessageActions = { msg ->
                                        actionMenuMessage = msg
                                    },
                                    onRetryLast = {
                                        viewModel.regenerateLastResponse(session)
                                    },
                                    onContinueLastMessage = {
                                        viewModel.continueRoleplayTurn(session)
                                    },
                                    onDismissStreamingError = {
                                        viewModel.dismissStreamingError()
                                    },
                                    modifier = Modifier
                                        .widthIn(max = 820.dp)
                                        .fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPersonaDialog) {
        PersonaSetupDialog(
            existingSession = editingSession,
            defaultUserName = userDisplayName,
            onDismiss = { showPersonaDialog = false },
            onConfirm = { aiName, personality, scenario, userName, genre, countryName, countryFlag, currency, multiCharacterMode, extraAiCharacters, sideCharactersEnabled, npcBots, openingMode, customOpeningDialogue ->
                showPersonaDialog = false
                val target = editingSession
                if (target != null) {
                    viewModel.updateSessionPersona(
                        sessionId = target.id,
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
                        sideCharactersEnabled = sideCharactersEnabled,
                        npcBots = npcBots
                    )
                } else {
                    viewModel.createSession(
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
                        sideCharactersEnabled = sideCharactersEnabled,
                        npcBots = npcBots,
                        openingMode = openingMode,
                        customOpeningDialogue = customOpeningDialogue
                    )
                }
            }
        )
    }

    if (showAgeVerificationDialog) {
        AgeVerificationDialog(
            existingProfile = userProfile,
            initialRequestedMode = pendingRequestedMode,
            onDismiss = { showAgeVerificationDialog = false },
            onSave = { year, month, day, mode ->
                showAgeVerificationDialog = false
                viewModel.saveBirthDateAndContentMode(
                    birthYear = year,
                    birthMonth = month,
                    birthDay = day,
                    requestedMode = mode
                )
            }
        )
    }

    val pendingDelete = sessionToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            containerColor = MidnightSurface,
            title = { Text("Hapus Skenario?") },
            text = {
                Text("Skenario bersama ${pendingDelete.aiName} dan seluruh riwayat percakapannya akan dihapus permanen.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession(pendingDelete.id)
                        sessionToDelete = null
                    }
                ) {
                    Text("Hapus", color = ErrorRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) {
                    Text("Batal", color = OnSurfaceSecondary)
                }
            }
        )
    }

    if (showRestartConfirmDialog && activeSession != null) {
        AlertDialog(
            onDismissRequest = { showRestartConfirmDialog = false },
            containerColor = MidnightSurface,
            title = { Text("Buat Ulang Percakapan?") },
            text = {
                Text("Seluruh pesan di sesi bersama ${activeSession.aiName} akan dihapus, lalu Gemini akan otomatis memulai ulang adegan pembuka dari awal.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartConfirmDialog = false
                        editingMessageId = null
                        viewModel.restartConversation(activeSession, autoGenerateOpening = true)
                    },
                    modifier = Modifier.testTag("confirm_restart_conversation_button")
                ) {
                    Text("Mulai Ulang", color = CosmicCyan, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartConfirmDialog = false }) {
                    Text("Batal", color = OnSurfaceSecondary)
                }
            }
        )
    }
    if (showPersonalSettingsDialog) {
        PersonalSettingsDialog(
            currentSettings = personalSettings,
            userProfile = userProfile,
            activeContentMode = activeContentMode,
            selectedModel = selectedModel,
            onSelectModel = { viewModel.selectModel(it) },
            onOpenAgeVerification = {
                showPersonalSettingsDialog = false
                pendingRequestedMode = activeContentMode
                showAgeVerificationDialog = true
            },
            onDismiss = { showPersonalSettingsDialog = false },
            onSave = { updatedSettings ->
                showPersonalSettingsDialog = false
                viewModel.savePersonalSettings(updatedSettings)
            }
        )
    }

    if (showDialogueGuideDialog) {
        DialogueGuideDialog(
            personalSettings = personalSettings,
            activeContentMode = activeContentMode,
            onInsertTemplate = { snippet ->
                inputText = if (inputText.isBlank()) {
                    snippet
                } else {
                    "${inputText.trimEnd()}\n$snippet"
                }
            },
            onOpenSettings = {
                showDialogueGuideDialog = false
                showPersonalSettingsDialog = true
            },
            onDismiss = { showDialogueGuideDialog = false }
        )
    }

    if (showSessionMemoryDialog && activeSession != null) {
        SessionMemoryDialog(
            session = activeSession,
            messages = messages,
            isSummarizing = isSummarizingMemory,
            onSummarizeWithAi = { onGenerated ->
                viewModel.summarizeSessionMemoryWithAi(activeSession, onGenerated)
            },
            onCopyTranscriptFeedback = {
                scope.launch {
                    snackbarHostState.showSnackbar("Seluruh naskah percakapan disalin.")
                }
            },
            onSaveMemory = { newMemory ->
                showSessionMemoryDialog = false
                viewModel.saveSessionMemory(activeSession.id, newMemory)
            },
            onDismiss = { showSessionMemoryDialog = false }
        )
    }

    val selectedActionMsg = actionMenuMessage
    if (selectedActionMsg != null && activeSession != null) {
        val speakerName = if (selectedActionMsg.role == "user") {
            activeSession.userName
        } else {
            NpcMessageCodec.parse(selectedActionMsg.text).npc?.name ?: activeSession.aiName
        }
        MessageActionDialog(
            message = selectedActionMsg,
            speakerName = speakerName,
            canInteract = !isStreamingBusy,
            onEditClick = {
                val msgId = selectedActionMsg.id
                actionMenuMessage = null
                if (selectedActionMsg.role == "user") {
                    editingMessageId = msgId
                }
            },
            onCopyClick = {
                actionMenuMessage = null
                scope.launch {
                    snackbarHostState.showSnackbar("Dialog disalin ke clipboard.")
                }
            },
            onRegenerateClick = {
                actionMenuMessage = null
                editingMessageId = null
                viewModel.regenerateMessage(activeSession, selectedActionMsg)
            },
            onDeleteClick = {
                actionMenuMessage = null
                if (editingMessageId == selectedActionMsg.id) {
                    editingMessageId = null
                }
                viewModel.deleteMessage(activeSession, selectedActionMsg)
            },
            onDismiss = { actionMenuMessage = null }
        )
    }
}

@Composable
private fun RoleplayConversationPane(
    activeSession: RoleplaySession,
    messagesState: UiState<List<ChatMessage>>,
    messages: List<ChatMessage>,
    streamingState: StreamingUiState,
    activeStreamingNpcLabel: String?,
    regeneratingMessageId: String?,
    editingMessageId: String?,
    autoScrollStreaming: Boolean,
    isChatSearchOpen: Boolean,
    chatSearchQuery: String,
    onChatSearchQueryChange: (String) -> Unit,
    onCloseChatSearch: () -> Unit,
    onOpenSessionMemory: () -> Unit,
    onEditPersona: () -> Unit,
    onStartEditMessage: (ChatMessage) -> Unit,
    onCancelEditMessage: () -> Unit,
    onSaveEditMessage: (ChatMessage, String) -> Unit,
    onRegenerateMessage: (ChatMessage) -> Unit,
    onOpenMessageActions: (ChatMessage) -> Unit,
    onRetryLast: () -> Unit,
    onContinueLastMessage: () -> Unit,
    onDismissStreamingError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val canInteract = streamingState is StreamingUiState.Idle ||
        streamingState is StreamingUiState.Error

    val trimmedSearch = chatSearchQuery.trim()
    val displayedMessages = remember(messages, isChatSearchOpen, trimmedSearch) {
        if (!isChatSearchOpen || trimmedSearch.isEmpty()) {
            messages
        } else {
            messages.filter { it.text.contains(trimmedSearch, ignoreCase = true) }
        }
    }

    val streamPartial = (streamingState as? StreamingUiState.Streaming)?.partialText
    val streamScrollTrigger = if (autoScrollStreaming) streamPartial?.length else null
    val isAppendingBottomStream = streamingState is StreamingUiState.Error ||
        ((streamingState is StreamingUiState.Thinking || streamingState is StreamingUiState.Streaming) &&
            regeneratingMessageId == null)

    LaunchedEffect(
        messages.size,
        streamingState is StreamingUiState.Thinking,
        regeneratingMessageId,
        streamScrollTrigger,
        isChatSearchOpen,
        trimmedSearch
    ) {
        if (editingMessageId == null && (!isChatSearchOpen || trimmedSearch.isEmpty())) {
            val isStreamingActive = streamingState is StreamingUiState.Thinking ||
                streamingState is StreamingUiState.Streaming
            if (isStreamingActive && !autoScrollStreaming) {
                return@LaunchedEffect
            }
            if (regeneratingMessageId != null && isStreamingActive) {
                val regenIndex = displayedMessages.indexOfFirst { it.id == regeneratingMessageId }
                if (regenIndex >= 0) {
                    listState.animateScrollToItem(1 + regenIndex)
                }
            } else {
                val totalItems = 1 + displayedMessages.size + if (isAppendingBottomStream) 1 else 0
                if (totalItems > 0) {
                    listState.animateScrollToItem(totalItems - 1)
                }
            }
        }
    }

    val showJumpToBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 2 && listState.canScrollForward && lastVisibleIndex < total - 2
        }
    }

    Column(modifier = modifier) {
        AnimatedVisibility(visible = isChatSearchOpen) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                color = MidnightSurface,
                border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatSearchQuery,
                        onValueChange = onChatSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_messages_cd),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = CosmicCyan
                            )
                        },
                        trailingIcon = {
                            Text(
                                text = "${displayedMessages.size}/${messages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CosmicCyan,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GeminiBlue,
                            unfocusedBorderColor = SubtleBorder,
                            cursorColor = GeminiBlue
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_search_input")
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onCloseChatSearch,
                        modifier = Modifier.testTag("close_chat_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup pencarian",
                            tint = OnSurfaceSecondary
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "scenario_banner_${activeSession.id}") {
                    ScenarioContextCard(
                        session = activeSession,
                        onEditClick = onEditPersona,
                        onOpenMemoryClick = onOpenSessionMemory,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (messagesState is UiState.Loading && messages.isEmpty()) {
                    item(key = "messages_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = GeminiBlue, modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (messagesState is UiState.Error) {
                    item(key = "messages_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ErrorContainerDark,
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorRed,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else if (messages.isEmpty() && streamingState is StreamingUiState.Idle) {
                    item(key = "empty_session_hint") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = ElevatedSurface.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Panggung Siap — ${activeSession.aiName} Menunggu",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GeminiBlue
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tulis narasi adegan secara alami tanpa tanda bintang (*), dan gunakan tanda kutip \"dialog\" untuk percakapan. Gunakan ((OOC: ...)) jika ingin berdiskusi di luar karakter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }
                    }
                } else if (displayedMessages.isEmpty() && isChatSearchOpen && trimmedSearch.isNotEmpty()) {
                    item(key = "empty_search_results") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = ElevatedSurface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, SubtleBorder)
                        ) {
                            Text(
                                text = "Tidak ada dialog yang cocok dengan \"$trimmedSearch\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    val totalMainAi = 1 + activeSession.activeExtraCharacters.size
                    val displayAiName = if (totalMainAi > 1) "${activeSession.aiName} dkk." else activeSession.aiName
                    val castBadgeText = buildString {
                        append(if (totalMainAi > 1) "$totalMainAi AI" else "Gemini")
                        val botCount = activeSession.activeNpcBots.size
                        if (botCount > 0) {
                            append(" • $botCount Bot NPC")
                        } else {
                            append(" • Bot NPC Aktif")
                        }
                    }
                    val latestMessageId = messages.lastOrNull()?.id
                    val isSearchFiltered = isChatSearchOpen && trimmedSearch.isNotEmpty()
                    items(displayedMessages, key = { it.id }) { msg ->
                        val isReplacingThisMessage = msg.id == regeneratingMessageId &&
                            (streamingState is StreamingUiState.Thinking || streamingState is StreamingUiState.Streaming)
                        val showContinueOnBubble = !isSearchFiltered &&
                            msg.role == "model" &&
                            msg.id == latestMessageId &&
                            streamingState !is StreamingUiState.Thinking &&
                            streamingState !is StreamingUiState.Streaming
                        if (isReplacingThisMessage) {
                            val replacingNpcLabel = activeStreamingNpcLabel
                                ?: NpcMessageCodec.parse(msg.text).npc?.name
                            StreamingRoleplayBubble(
                                aiName = displayAiName,
                                partialText = (streamingState as? StreamingUiState.Streaming)?.partialText,
                                streamingNpcLabel = replacingNpcLabel
                            )
                        } else {
                            RoleplayMessageBubble(
                                message = msg,
                                aiName = displayAiName,
                                userName = activeSession.userName,
                                canInteract = canInteract,
                                isEditing = editingMessageId == msg.id,
                                onStartEdit = { onStartEditMessage(msg) },
                                onCancelEdit = onCancelEditMessage,
                                onSaveEdit = { newText -> onSaveEditMessage(msg, newText) },
                                onRegenerateClick = { onRegenerateMessage(msg) },
                                onLongHold = { onOpenMessageActions(msg) },
                                onContinueClick = if (showContinueOnBubble) onContinueLastMessage else null,
                                castBadgeText = castBadgeText
                            )
                        }
                    }
                }

                val streamAiName = if (activeSession.activeExtraCharacters.isNotEmpty()) {
                    "${activeSession.aiName} dkk."
                } else {
                    activeSession.aiName
                }

                when (streamingState) {
                    is StreamingUiState.Thinking -> {
                        if (regeneratingMessageId == null) {
                            item(key = "streaming_thinking") {
                                StreamingRoleplayBubble(
                                    aiName = streamAiName,
                                    partialText = null,
                                    streamingNpcLabel = activeStreamingNpcLabel
                                )
                            }
                        }
                    }
                    is StreamingUiState.Streaming -> {
                        if (regeneratingMessageId == null) {
                            item(key = "streaming_live") {
                                StreamingRoleplayBubble(
                                    aiName = streamAiName,
                                    partialText = streamingState.partialText,
                                    streamingNpcLabel = activeStreamingNpcLabel
                                )
                            }
                        }
                    }
                    is StreamingUiState.Error -> {
                        item(key = "streaming_error") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = ErrorContainerDark,
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = streamingState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ErrorRed
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = onRetryLast) {
                                            Text("Coba Lagi", color = GeminiBlue, fontWeight = FontWeight.SemiBold)
                                        }
                                        TextButton(onClick = onDismissStreamingError) {
                                            Text("Tutup", color = OnSurfaceSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StreamingUiState.Idle -> Unit
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showJumpToBottom,
                enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 14.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            scope.launch {
                                val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(target)
                            }
                        }
                        .testTag("jump_to_bottom_button"),
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.scroll_to_bottom),
                            tint = CosmicCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.scroll_to_bottom),
                            style = MaterialTheme.typography.labelMedium,
                            color = CosmicCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleplayHomeScreen(
    defaultUserName: String,
    sessions: List<RoleplaySession>,
    selectedModel: AiModelOption,
    activeContentMode: ContentMode,
    isVerifiedAdult: Boolean,
    hasBirthDate: Boolean,
    personalIntelligenceActive: Boolean,
    onOpenAgeVerification: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateCustom: () -> Unit,
    onSelectSession: (RoleplaySession) -> Unit,
    onDeleteSession: (RoleplaySession) -> Unit,
    onSelectPreset: (com.example.model.PersonaPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        contentVisible = true
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag("roleplay_home_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(tween(320)) + slideInVertically(tween(340)) { -it / 4 }
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightSurface,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(CosmicCyan.copy(alpha = 0.45f), EtherealViolet.copy(alpha = 0.45f))
                    )
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0E121D),
                        border = BorderStroke(
                            1.4.dp,
                            Brush.linearGradient(listOf(CosmicCyan.copy(alpha = 0.7f), EtherealViolet.copy(alpha = 0.7f)))
                        )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.grp_app_icon_fg),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Halo, ${defaultUserName.ifBlank { "Petualang" }}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${selectedModel.displayName} • ${activeContentMode.shortLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CosmicCyan
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Siap melanjutkan cerita atau membangun dunia baru?",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceSecondary
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(tween(380, delayMillis = 60)) + slideInVertically(tween(380, delayMillis = 60)) { it / 5 }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onCreateCustom)
                    .testTag("create_custom_scenario_button"),
                shape = RoundedCornerShape(20.dp),
                color = DeepIndigoContainer,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(CosmicCyan.copy(alpha = 0.6f), EtherealViolet.copy(alpha = 0.6f)))
                )
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.AutoAwesome,
                        contentDescription = null,
                        tint = CosmicCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Buat Persona & Skenario Kustom",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Atur nama AI, sifat, dialog awal, dan dunia ceritamu sendiri.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnSurfaceSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = CosmicCyan
                    )
                }
            }
        }

        if (sessions.isNotEmpty()) {
            var homeSearchQuery by remember { mutableStateOf("") }
            val trimmedHomeSearch = homeSearchQuery.trim()
            val filteredSessions = remember(sessions, trimmedHomeSearch) {
                if (trimmedHomeSearch.isEmpty()) {
                    sessions
                } else {
                    sessions.filter { s ->
                        s.aiName.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.userName.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.genre.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.countryName.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.scenario.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.lastMessagePreview.contains(trimmedHomeSearch, ignoreCase = true) ||
                            s.activeExtraCharacters.any { it.name.contains(trimmedHomeSearch, ignoreCase = true) }
                    }
                }
            }

            Text(
                text = "Lanjutkan Cerita (${sessions.size})",
                style = MaterialTheme.typography.labelLarge,
                color = CosmicCyan,
                modifier = Modifier.padding(top = 4.dp)
            )

            if (sessions.size >= 2) {
                OutlinedTextField(
                    value = homeSearchQuery,
                    onValueChange = { homeSearchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_scenarios_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnSurfaceSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = CosmicCyan
                        )
                    },
                    trailingIcon = {
                        if (homeSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { homeSearchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = OnSurfaceSecondary
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiBlue,
                        unfocusedBorderColor = SubtleBorder,
                        cursorColor = GeminiBlue
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_scenario_search_input")
                )
            }

            if (filteredSessions.isEmpty() && trimmedHomeSearch.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ElevatedSurface,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Text(
                        text = "Tidak ada skenario yang cocok dengan \"$trimmedHomeSearch\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            } else {
                filteredSessions.forEach { session ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectSession(session) }
                            .testTag("home_session_card_${session.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = ElevatedSurface,
                        border = BorderStroke(1.dp, SubtleBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val extraCount = session.activeExtraCharacters.size
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = buildString {
                                            append("${session.countryFlag.ifBlank { "🇮🇩" }} ${session.aiName}")
                                            if (extraCount > 0) append(" (+$extraCount AI)")
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = GeminiBlue.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = session.genre,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GeminiBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = buildString {
                                        append("${session.countryName.ifBlank { "Indonesia" }} • ${session.currency.ifBlank { "IDR (Rp)" }}")
                                        val botCount = session.activeNpcBots.size
                                        if (botCount > 0) {
                                            append(" • $botCount Bot NPC")
                                        } else {
                                            append(" • Bot NPC")
                                        }
                                        if (session.sessionMemory.isNotBlank()) append(" • Memori")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CosmicCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = session.lastMessagePreview.ifBlank { session.scenario },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteSession(session) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Hapus skenario",
                                    tint = OnSurfaceSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Age Verification & Content Mode Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenAgeVerification)
                .testTag("welcome_age_verification_card"),
            shape = RoundedCornerShape(18.dp),
            color = ElevatedSurface,
            border = BorderStroke(
                1.dp,
                if (activeContentMode == ContentMode.NSFW) EtherealViolet.copy(alpha = 0.55f) else SubtleBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        activeContentMode == ContentMode.NSFW -> AppIcons.VerifiedUser
                        hasBirthDate && !isVerifiedAdult -> Icons.Outlined.Lock
                        else -> AppIcons.Shield
                    },
                    contentDescription = null,
                    tint = if (activeContentMode == ContentMode.NSFW) EtherealViolet else CosmicCyan,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeContentMode.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (activeContentMode == ContentMode.NSFW) EtherealViolet else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            !hasBirthDate -> "Ketuk untuk mengisi tanggal lahir & membuka opsi Mode NSFW (18+)."
                            isVerifiedAdult -> "Umur 18+ terverifikasi. Ketuk untuk ganti antara Non-NSFW dan NSFW."
                            else -> "Usia di bawah 18 tahun. Mode dikunci ke Non-NSFW."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary
                    )
                }
            }
        }

        // Personal Intelligence & Dialogue Settings Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenSettings)
                .testTag("welcome_personal_settings_card"),
            shape = RoundedCornerShape(18.dp),
            color = ElevatedSurface,
            border = BorderStroke(1.dp, CosmicCyan.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AppIcons.Psychology,
                    contentDescription = null,
                    tint = CosmicCyan,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kecerdasan Personal & Petunjuk Dialog",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (personalIntelligenceActive) {
                            "Aktif (${activeContentMode.shortLabel}) • Atur memori pribadi, POV, gaya dialog & pengaturan AI."
                        } else {
                            "Nonaktif • Ketuk untuk mengaktifkan kecerdasan personal & pengaturan lanjutan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary
                    )
                }
            }
        }

        Text(
            text = "Mulai Cepat dengan Skenario Pilihan",
            style = MaterialTheme.typography.labelLarge,
            color = OnSurfaceSecondary,
            modifier = Modifier.padding(top = 6.dp)
        )

        RoleplayPresets.all.forEach { preset ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectPreset(preset) },
                shape = RoundedCornerShape(18.dp),
                color = ElevatedSurface,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${preset.countryFlag} ${preset.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EtherealViolet.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = preset.genre,
                                style = MaterialTheme.typography.labelSmall,
                                color = EtherealViolet,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val presetTotalAi = if (preset.multiCharacterMode) {
                        1 + preset.extraAiCharacters.size
                    } else {
                        1
                    }
                    val presetCharText = buildString {
                        if (presetTotalAi > 1) {
                            append("Karakter ($presetTotalAi AI): ${preset.aiName}, ")
                            append(preset.extraAiCharacters.joinToString(", ") { it.name })
                        } else {
                            append("Karakter: ${preset.aiName}")
                        }
                        append(" • ${preset.countryName} (${preset.currency}) • Bot NPC")
                    }
                    Text(
                        text = presetCharText,
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiBlue,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = preset.scenario,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BoardCard
import com.example.model.GameUiState
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.LeaveRoomDialog
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.WarmTabletopBackground
import com.example.ui.theme.playerAccentColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayingScreen(
    uiState: GameUiState,
    onRevealMine: () -> Unit,
    onNewRound: () -> Unit,
    onBackToLobby: () -> Unit,
    onLeaveRoom: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showRevealDialog by remember { mutableStateOf(false) }
    var zoomedCard by remember { mutableStateOf<BoardCard?>(null) }

    BackHandler { showLeaveDialog = true }

    if (showLeaveDialog) {
        LeaveRoomDialog(
            isHost = uiState.isHost,
            onConfirm = {
                showLeaveDialog = false
                onLeaveRoom()
            },
            onDismiss = { showLeaveDialog = false },
        )
    }

    if (showRevealDialog) {
        AlertDialog(
            onDismissRequest = { showRevealDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.reveal_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reveal_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevealDialog = false
                        onRevealMine()
                    },
                    modifier = Modifier.testTag("confirm_reveal_button"),
                ) {
                    Text(text = stringResource(R.string.action_confirm_reveal))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRevealDialog = false },
                    modifier = Modifier.testTag("cancel_reveal_button"),
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }

    zoomedCard?.let { card ->
        ZoomIdentityDialog(
            card = card,
            onDismiss = { zoomedCard = null },
        )
    }

    WarmTabletopBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.playing_title, uiState.roundNumber),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showLeaveDialog = true },
                            modifier = Modifier.testTag("playing_leave_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = stringResource(R.string.action_leave_room),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                val columns = if (maxWidth >= 600.dp) 2 else 1

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                        .padding(horizontal = 20.dp),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                    ) {
                        if (uiState.errorMessage != null || uiState.infoMessage != null) {
                            item(span = { GridItemSpan(columns) }, key = "feedback_banner") {
                                FeedbackBanner(
                                    message = uiState.errorMessage ?: uiState.infoMessage,
                                    isError = uiState.errorMessage != null,
                                    onDismiss = onDismissMessage,
                                )
                            }
                        }

                        // Self Mystery Card (ALWAYS hidden until explicitly revealed!)
                        uiState.selfCard?.let { selfCard ->
                            item(span = { GridItemSpan(columns) }, key = "self_card") {
                                SelfMysteryCard(
                                    card = selfCard,
                                    onRequestReveal = { showRevealDialog = true },
                                )
                            }
                        }

                        // Other Players Header
                        item(span = { GridItemSpan(columns) }, key = "others_header") {
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                SectionHeader(
                                    title = stringResource(R.string.others_section_title),
                                    icon = Icons.Rounded.People,
                                )
                                Text(
                                    text = stringResource(R.string.others_section_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Other Players' Revealed Identities
                        items(
                            items = uiState.otherCards,
                            key = { it.playerId },
                        ) { card ->
                            OtherPlayerIdentityCard(
                                card = card,
                                onClick = { zoomedCard = card },
                            )
                        }
                    }

                    // Host Round Controls
                    if (uiState.isHost) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onBackToLobby,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("back_to_lobby_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_back_to_lobby))
                            }

                            Button(
                                onClick = onNewRound,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .height(52.dp)
                                    .testTag("new_round_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_new_round))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelfMysteryCard(
    card: BoardCard,
    onRequestReveal: () -> Unit,
) {
    val secretCd = stringResource(R.string.cd_secret_card)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = secretCd }
            .testTag("self_mystery_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        colors = if (card.hasRevealed) {
                            listOf(secondary, secondary.copy(alpha = 0.82f))
                        } else {
                            listOf(primary, Color(0xFFC43314))
                        },
                    ),
                )
                .padding(22.dp),
        ) {
            AnimatedContent(
                targetState = card.hasRevealed,
                label = "self_card_reveal_transition",
            ) { revealed ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        contentColor = Color.White,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (revealed) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (revealed) R.string.your_card_revealed_label else R.string.your_card_label,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (!revealed) {
                        Text(
                            text = "???",
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.your_card_hidden_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OutlinedButton(
                            onClick = onRequestReveal,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reveal_mine_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_reveal_mine),
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        Text(
                            text = card.identity.orEmpty(),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("self_revealed_word"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherPlayerIdentityCard(
    card: BoardCard,
    onClick: () -> Unit,
) {
    val accent = playerAccentColor(card.colorIndex)
    val expandCd = stringResource(R.string.cd_expand_card, card.playerName)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = expandCd }
            .testTag("player_card_${card.playerId}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Color accent top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(accent),
            )

            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerAvatar(
                        name = card.playerName,
                        colorIndex = card.colorIndex,
                        size = 40.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = card.playerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (card.writtenByMe) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.written_by_you),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (card.hasRevealed) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.badge_revealed),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }

                // Giant readable identity pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.11f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = card.identity.orEmpty(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomIdentityDialog(
    card: BoardCard,
    onDismiss: () -> Unit,
) {
    val accent = playerAccentColor(card.colorIndex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlayerAvatar(
                    name = card.playerName,
                    colorIndex = card.colorIndex,
                    size = 44.dp,
                )
                Text(
                    text = card.playerName,
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        },
        text = {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = card.identity.orEmpty(),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 26.dp),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_zoom_card_button"),
            ) {
                Text(text = stringResource(R.string.action_close))
            }
        },
    )
}

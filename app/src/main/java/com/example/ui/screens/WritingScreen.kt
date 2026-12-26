package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.GameUiState
import com.example.model.WritingProgressItem
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.LeaveRoomDialog
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.WarmTabletopBackground
import com.example.ui.theme.playerAccentColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WritingScreen(
    uiState: GameUiState,
    onWordDraftChange: (String) -> Unit,
    onSubmitWord: () -> Unit,
    onLeaveRoom: () -> Unit,
    onDismissMessage: () -> Unit,
) {
    var showLeaveDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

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

    WarmTabletopBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.writing_title, uiState.roundNumber),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showLeaveDialog = true },
                            modifier = Modifier.testTag("writing_leave_button"),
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    FeedbackBanner(
                        message = uiState.errorMessage ?: uiState.infoMessage,
                        isError = uiState.errorMessage != null,
                        onDismiss = onDismissMessage,
                    )

                    AnimatedContent(
                        targetState = uiState.hasSubmittedWord,
                        label = "writing_phase_transition",
                    ) { submitted ->
                        if (!submitted) {
                            WriteTargetCard(
                                targetName = uiState.targetPlayerName,
                                targetColorIndex = uiState.targetColorIndex,
                                wordDraft = uiState.wordDraft,
                                onWordDraftChange = onWordDraftChange,
                                onSubmit = {
                                    focusManager.clearFocus()
                                    onSubmitWord()
                                },
                            )
                        } else {
                            SubmittedWaitingCard(
                                targetName = uiState.targetPlayerName,
                                readyCount = uiState.readyCount,
                                totalCount = uiState.writingProgress.size,
                                progress = uiState.writingProgress,
                            )
                        }
                    }

                    // Show compact live readiness progress even while writing
                    if (!uiState.hasSubmittedWord && uiState.writingProgress.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.writing_progress_label,
                                        uiState.readyCount,
                                        uiState.writingProgress.size,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LinearProgressIndicator(
                                    progress = {
                                        if (uiState.writingProgress.isEmpty()) {
                                            0f
                                        } else {
                                            uiState.readyCount.toFloat() / uiState.writingProgress.size.toFloat()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.secondaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WriteTargetCard(
    targetName: String,
    targetColorIndex: Int,
    wordDraft: String,
    onWordDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val targetAccent = playerAccentColor(targetColorIndex)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.5.dp, targetAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.writing_prompt_label),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PlayerAvatar(
                name = targetName,
                colorIndex = targetColorIndex,
                size = 68.dp,
            )

            Text(
                text = targetName,
                style = MaterialTheme.typography.displaySmall,
                color = targetAccent,
                textAlign = TextAlign.Center,
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.writing_secret_tip, targetName),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            OutlinedTextField(
                value = wordDraft,
                onValueChange = onWordDraftChange,
                label = { Text(stringResource(R.string.writing_input_label)) },
                placeholder = { Text(stringResource(R.string.writing_input_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (wordDraft.trim().isNotEmpty()) {
                            onSubmit()
                        }
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("secret_word_input"),
            )

            Button(
                onClick = onSubmit,
                enabled = wordDraft.trim().isNotEmpty(),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_word_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_submit_secret),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun SubmittedWaitingCard(
    targetName: String,
    readyCount: Int,
    totalCount: Int,
    progress: List<WritingProgressItem>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = stringResource(R.string.writing_done_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = stringResource(R.string.writing_done_subtitle, targetName),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.writing_progress_label, readyCount, totalCount),
                    style = MaterialTheme.typography.titleMedium,
                )
                progress.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerAvatar(
                            name = item.playerName,
                            colorIndex = item.colorIndex,
                            size = 38.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = item.playerName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (item.isReady) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.HourglassTop
                            },
                            contentDescription = null,
                            tint = if (item.isReady) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (item.isReady) R.string.status_ready else R.string.status_writing,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.isReady) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

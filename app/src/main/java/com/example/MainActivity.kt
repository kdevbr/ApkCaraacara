package com.example

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bluetooth.BluetoothPermissions
import com.example.game.CaraACaraViewModel
import com.example.model.AppScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JoinDiscoveryScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.PlayingScreen
import com.example.ui.screens.WritingScreen
import com.example.ui.theme.CaraACaraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CaraACaraTheme {
                CaraACaraApp()
            }
        }
    }
}

@Composable
fun CaraACaraApp(
    viewModel: CaraACaraViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBluetoothStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshBluetoothStatus()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshBluetoothStatus()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshBluetoothStatus()
    }

    Crossfade(
        targetState = uiState.screen,
        animationSpec = tween(durationMillis = 220),
        label = "screen_transition",
    ) { screen ->
        when (screen) {
            AppScreen.Home -> HomeScreen(
                uiState = uiState,
                onPlayerNameChange = viewModel::updatePlayerName,
                onCreateRoomClick = viewModel::startHostingRoom,
                onJoinRoomClick = viewModel::openJoinScreen,
                onRequestPermissions = {
                    permissionLauncher.launch(BluetoothPermissions.requiredPermissions())
                },
                onEnableBluetooth = {
                    enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                },
                onDismissMessage = viewModel::clearMessages,
            )

            AppScreen.JoinDiscovery -> JoinDiscoveryScreen(
                uiState = uiState,
                onBack = viewModel::navigateBackToHome,
                onStartScan = viewModel::startBluetoothScan,
                onStopScan = viewModel::stopBluetoothScan,
                onDeviceSelected = viewModel::connectToDevice,
                onDismissMessage = viewModel::clearMessages,
            )

            AppScreen.Lobby -> LobbyScreen(
                uiState = uiState,
                onMakeDiscoverable = {
                    val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                    }
                    discoverableLauncher.launch(intent)
                },
                onStartRound = viewModel::startRoundAsHost,
                onLeaveRoom = viewModel::navigateBackToHome,
                onDismissMessage = viewModel::clearMessages,
            )

            AppScreen.Writing -> WritingScreen(
                uiState = uiState,
                onWordDraftChange = viewModel::updateWordDraft,
                onSubmitWord = viewModel::submitWrittenWord,
                onLeaveRoom = viewModel::navigateBackToHome,
                onDismissMessage = viewModel::clearMessages,
            )

            AppScreen.Playing -> PlayingScreen(
                uiState = uiState,
                onRevealMine = viewModel::revealMyIdentity,
                onNewRound = viewModel::startRoundAsHost,
                onBackToLobby = viewModel::returnToLobbyAsHost,
                onLeaveRoom = viewModel::navigateBackToHome,
                onDismissMessage = viewModel::clearMessages,
            )
        }
    }
}

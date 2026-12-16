package com.zevan.soundparty.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zevan.soundparty.sync.WebSocketConnectionState
import com.zevan.soundparty.ui.components.BluetoothLatencyControl

@Composable
fun LobbyScreen(
    connectionState: WebSocketConnectionState,
    serverError: String?,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Boolean,
    bluetoothOffsetMs: Int,
    onBluetoothOffsetChange: (Int) -> Unit
) {
    var roomCode by rememberSaveable { mutableStateOf("") }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }

    val isConnected = connectionState == WebSocketConnectionState.CONNECTED
    val statusColor = when (connectionState) {
        WebSocketConnectionState.CONNECTED -> Color(0xFF4CAF50)
        WebSocketConnectionState.CONNECTING -> Color(0xFFFF9800)
        else -> MaterialTheme.colorScheme.error
    }
    val statusLabel = when (connectionState) {
        WebSocketConnectionState.CONNECTED -> "Connected"
        WebSocketConnectionState.CONNECTING -> "Connecting…"
        WebSocketConnectionState.DISCONNECTED -> "Disconnected"
        WebSocketConnectionState.ERROR -> "Connection error"
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("🎵 SoundParty", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(statusColor, CircleShape)
            )
            Text(
                " $statusLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor
            )
        }
        Spacer(Modifier.height(24.dp))
        Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Start a listening party", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onCreateRoom,
                    enabled = isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Create Room")
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = roomCode,
                    onValueChange = { roomCode = it.uppercase().take(6) },
                    label = { Text("Room Code") },
                    placeholder = { Text("e.g. AB3X7K") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                serverError?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onJoinRoom(roomCode.trim()) },
                    enabled = roomCode.isNotBlank() && isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Join Room")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { showAdvanced = !showAdvanced },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (showAdvanced) "Hide Advanced ▲" else "Advanced Settings ▼")
        }
        AnimatedVisibility(visible = showAdvanced) {
            Column(Modifier.padding(top = 8.dp)) {
                BluetoothLatencyControl(
                    offsetMs = bluetoothOffsetMs,
                    onOffsetChange = onBluetoothOffsetChange,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.NetworkConnectionState
import com.example.data.repository.MtaaniRepository
import com.example.ui.theme.AccentEmerald
import kotlinx.coroutines.delay

/**
 * Global persistent network connectivity alert banner that observes internet changes
 * and displays offline warning snackbar during active rides and platform operations.
 */
@Composable
fun GlobalNetworkBanner(
    repository: MtaaniRepository,
    modifier: Modifier = Modifier
) {
    val connectionState by repository.networkConnectionState.collectAsState()
    GlobalNetworkBanner(connectionState = connectionState, modifier = modifier)
}

@Composable
fun GlobalNetworkBanner(
    connectionState: NetworkConnectionState,
    modifier: Modifier = Modifier
) {
    var showRestoredNotice by remember { mutableStateOf(false) }
    var wasPreviouslyOffline by remember { mutableStateOf(false) }

    LaunchedEffect(connectionState) {
        if (connectionState == NetworkConnectionState.DISCONNECTED) {
            wasPreviouslyOffline = true
            showRestoredNotice = false
        } else if (connectionState == NetworkConnectionState.CONNECTED && wasPreviouslyOffline) {
            showRestoredNotice = true
            delay(3500)
            showRestoredNotice = false
            wasPreviouslyOffline = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Persistent Offline Alert Banner
        AnimatedVisibility(
            visible = connectionState == NetworkConnectionState.DISCONNECTED,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFD50000),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_persistent_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.WifiOff,
                        contentDescription = "Offline",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "You are currently offline",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Live GPS tracking & ride sync paused. Retrying connection...",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                }
            }
        }

        // Connection Restored Snackbar
        AnimatedVisibility(
            visible = showRestoredNotice,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AccentEmerald,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("online_restored_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Online",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Connection Restored • Synchronized with Mtaani Cloud",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

package com.blocker.riddhiramansarkar.com.view.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blocker.riddhiramansarkar.com.services.vpn.VpnStatus
import com.blocker.riddhiramansarkar.com.ui.theme.ShieldActiveGreen
import com.blocker.riddhiramansarkar.com.ui.theme.ShieldInactiveGray
import com.blocker.riddhiramansarkar.com.ui.theme.ShieldWarningAmber

@Composable
fun ExpressiveVpnButton(
    status: VpnStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = status == VpnStatus.CONNECTED
    val isConnecting = status == VpnStatus.CONNECTING
    val isError = status == VpnStatus.ERROR

    val targetColor = when {
        isConnected -> ShieldActiveGreen
        isConnecting -> ShieldWarningAmber
        isError -> MaterialTheme.colorScheme.error
        else -> ShieldInactiveGray
    }

    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 500),
        label = "ButtonColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "PulseTransition")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isConnected || isConnecting) 1.08f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(200.dp)
                .scale(if (isConnected || isConnecting) pulseScale else 1.0f)
                .clip(CircleShape)
                .background(animatedColor.copy(alpha = 0.15f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(animatedColor.copy(alpha = 0.3f))
            ) {
                Surface(
                    shape = CircleShape,
                    color = animatedColor,
                    shadowElevation = 12.dp,
                    modifier = Modifier.size(110.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        val icon = when {
                            isError -> Icons.Default.Warning
                            isConnected -> Icons.Default.Shield
                            else -> Icons.Default.PowerSettingsNew
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = "VPN Toggle",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        val statusText = when (status) {
            VpnStatus.CONNECTED -> "PROTECTION ACTIVE"
            VpnStatus.CONNECTING -> "CONNECTING..."
            VpnStatus.STOPPING -> "DISCONNECTING..."
            VpnStatus.ERROR -> "CONNECTION ERROR"
            VpnStatus.DISCONNECTED -> "PROTECTION OFF"
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            ),
            color = animatedColor
        )
    }
}

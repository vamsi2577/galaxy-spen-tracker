package com.vamsi.spenguard.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.ui.theme.PenRemoved
import com.vamsi.spenguard.ui.theme.PenSafe
import com.vamsi.spenguard.ui.theme.PenApprox
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToMap: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("S Pen Guard", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(Icons.Default.History, contentDescription = "History")
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                PenStatusCard(
                    penIsOut = state.penIsOut,
                    activeEvent = state.activeEvent,
                    onIHaveIt = viewModel::onIHaveIt,
                    onViewMap = { state.activeEvent?.id?.let(onNavigateToMap) }
                )
            }

            if (state.recentEvents.isNotEmpty()) {
                item {
                    Text(
                        "Recent Events",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.recentEvents) { event ->
                    EventListItem(
                        event = event,
                        onClick = { onNavigateToMap(event.id) }
                    )
                }
                item {
                    TextButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View full history")
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            } else {
                item {
                    EmptyStateCard()
                }
            }
        }
    }
}

@Composable
private fun PenStatusCard(
    penIsOut: Boolean,
    activeEvent: SpenEvent?,
    onIHaveIt: () -> Unit,
    onViewMap: () -> Unit
) {
    val targetColor = if (penIsOut) PenRemoved else PenSafe
    val cardColor by animateColorAsState(
        targetValue = targetColor.copy(alpha = 0.12f),
        animationSpec = tween(600),
        label = "card_color"
    )
    val borderColor by animateColorAsState(
        targetValue = targetColor.copy(alpha = 0.4f),
        animationSpec = tween(600),
        label = "border_color"
    )

    // Pulsing ring animation when pen is out
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (penIsOut) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .scale(if (penIsOut) pulseScale else 1f)
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status dot
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(targetColor)
                )
                Text(
                    text = if (penIsOut) "S PEN REMOVED" else "S PEN SECURE",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = targetColor,
                    letterSpacing = 1.sp
                )
            }

            if (penIsOut && activeEvent != null) {
                val timeStr = remember(activeEvent.removedAt) {
                    SimpleDateFormat("h:mm a · MMM d", Locale.getDefault())
                        .format(Date(activeEvent.removedAt))
                }
                Text(
                    text = if (activeEvent.isApproximate) "≈ ${activeEvent.address ?: "Location unavailable"}"
                           else activeEvent.address ?: "Location unavailable",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Removed at $timeStr",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (activeEvent.isApproximate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = PenApprox,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Approximate location — GPS was unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = PenApprox
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onViewMap,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View on Map")
                    }
                    OutlinedButton(
                        onClick = onIHaveIt,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("I have it ✓")
                    }
                }
            } else if (!penIsOut) {
                Text(
                    text = "S Pen is safely in the slot. Monitoring active.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun EventListItem(event: SpenEvent, onClick: () -> Unit) {
    val statusColor = when {
        event.alertFired && event.returnedAt == null && !event.manuallyDismissed -> PenRemoved
        event.returnedAt != null || event.manuallyDismissed -> PenSafe
        else -> PenRemoved
    }

    val statusLabel = when {
        event.manuallyDismissed -> "Manually dismissed"
        event.returnedAt != null -> {
            val dur = ((event.returnedAt - event.removedAt) / 60_000).coerceAtLeast(1)
            "Returned in ${dur}m"
        }
        event.alertFired -> "Alert fired — not returned"
        else -> "Removed — no alert"
    }

    val timeStr = remember(event.removedAt) {
        SimpleDateFormat("h:mm a, MMM d", Locale.getDefault()).format(Date(event.removedAt))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (event.isApproximate) "≈ ${event.address ?: "Location unavailable"}"
                           else event.address ?: "Location unavailable",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = "$timeStr · $statusLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
private fun EmptyStateCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Text("No events yet", style = MaterialTheme.typography.titleMedium)
            Text(
                "Remove your S Pen from the slot and we'll start tracking",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

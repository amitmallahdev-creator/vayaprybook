package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.R
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.core.util.DateUtils
import com.example.data.remote.SyncUiState
import com.example.data.remote.SyncVisualStatus
import com.example.ui.design.BoxTokens
import com.example.ui.design.BusinessTypeTile
import com.example.ui.theme.LocalGymColors

private data class SyncBadgeStyle(
    val background: Color,
    val foreground: Color,
    val icon: ImageVector,
    val label: String
)

@Composable
fun SyncStatusBadgeChip(
    syncState: SyncUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gymColors = LocalGymColors.current
    val style = when (syncState.status) {
        SyncVisualStatus.SYNCING -> SyncBadgeStyle(
            gymColors.accentPill,
            gymColors.accent,
            Icons.Filled.CloudSync,
            if (syncState.isRestoringInitial || syncState.isUploadingInitial) {
                "${syncState.progressCurrent}/${syncState.progressTotal}"
            } else {
                stringResource(R.string.sync_status_syncing)
            }
        )
        SyncVisualStatus.OFFLINE -> SyncBadgeStyle(
            gymColors.warningTint,
            gymColors.warning,
            Icons.Filled.CloudOff,
            if (syncState.pendingCount > 0) {
                "${stringResource(R.string.sync_status_offline)} (${syncState.pendingCount})"
            } else {
                stringResource(R.string.sync_status_offline)
            }
        )
        SyncVisualStatus.ERROR -> SyncBadgeStyle(
            gymColors.errorTint,
            gymColors.error,
            Icons.Filled.ErrorOutline,
            "${stringResource(R.string.sync_status_failed)} (${syncState.failedCount.coerceAtLeast(1)})"
        )
        SyncVisualStatus.PAUSED -> SyncBadgeStyle(
            gymColors.warningTint,
            gymColors.warning,
            Icons.Filled.PauseCircle,
            stringResource(R.string.sync_status_paused)
        )
        SyncVisualStatus.IDLE -> SyncBadgeStyle(
            gymColors.successTint,
            gymColors.success,
            Icons.Filled.CloudDone,
            if (syncState.pendingCount > 0) {
                "${stringResource(R.string.sync_status_pending)} (${syncState.pendingCount})"
            } else {
                stringResource(R.string.sync_status_synced)
            }
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("sync_status_badge"),
        shape = RoundedCornerShape(10.dp),
        color = style.background
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (syncState.status == SyncVisualStatus.SYNCING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = style.foreground
                )
            } else {
                Icon(
                    imageVector = style.icon,
                    contentDescription = style.label,
                    tint = style.foreground,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = style.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = style.foreground,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SyncDetailsModalDialog(
    syncState: SyncUiState,
    onSyncNow: () -> Unit,
    onRetryFailed: () -> Unit,
    onDismiss: () -> Unit
) {
    val gymColors = LocalGymColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sync_details_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(R.string.sync_last_synced)}: ${
                        if (syncState.lastSyncTimeMillis > 0L) {
                            DateUtils.formatDateTime(syncState.lastSyncTimeMillis)
                        } else {
                            stringResource(R.string.sync_never)
                        }
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.navyHeading
                )
                Text(
                    text = "${stringResource(R.string.sync_pending_changes)}: ${syncState.pendingCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = gymColors.bodyText
                )
                Text(
                    text = "${stringResource(R.string.sync_failed_changes)}: ${syncState.failedCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncState.failedCount > 0) gymColors.error else gymColors.bodyText
                )
                Text(
                    text = "Session reads: ${syncState.sessionReads} • Writes: ${syncState.sessionWrites}",
                    style = MaterialTheme.typography.labelSmall,
                    color = gymColors.secondaryText
                )
                if (!syncState.lastErrorMessage.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = gymColors.errorTint) {
                        Text(
                            text = syncState.lastErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = gymColors.error,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (syncState.failedItems.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.sync_problems_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gymColors.error
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((syncState.failedItems.size.coerceAtMost(4) * 34).dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        syncState.failedItems.forEach { item ->
                            Text(
                                text = "• ${item.collection}/${item.docId}: ${item.lastError ?: "Sync error"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = gymColors.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (syncState.failedCount > 0 || syncState.failedItems.isNotEmpty()) {
                    TextButton(
                        onClick = onRetryFailed,
                        modifier = Modifier.testTag("sync_retry_failed_button")
                    ) {
                        Text(stringResource(R.string.sync_retry_failed))
                    }
                }
                TextButton(
                    enabled = syncState.status != SyncVisualStatus.SYNCING,
                    onClick = onSyncNow
                ) {
                    Text(stringResource(R.string.sync_now_btn))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun QuickStartChecklistCard(
    businessType: BusinessType,
    isHindi: Boolean,
    completedIds: Set<String>,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onToggleItem: (String, Boolean) -> Unit,
    onOpenDestination: (String) -> Unit
) {
    val gymColors = LocalGymColors.current
    val items = BusinessConfig.quickStartItems(businessType)
    val doneCount = items.count { it.id in completedIds }

    GymCard(
        modifier = Modifier.testTag("quick_start_card"),
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleCollapsed),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.quick_start_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = gymColors.navyHeading
                )
                Text(
                    text = "$doneCount / ${items.size} ${stringResource(R.string.quick_start_completed)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = gymColors.accent
                )
            }
            Icon(
                imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = null,
                tint = gymColors.secondaryText
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (items.isEmpty()) 0f else doneCount.toFloat() / items.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = gymColors.accent,
            trackColor = gymColors.accentPill
        )

        AnimatedVisibility(visible = !collapsed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { item ->
                    val checked = item.id in completedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenDestination(item.destinationKey) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleItem(item.id, it) }
                        )
                        Text(
                            text = if (isHindi) item.titleHi else item.titleEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (checked) gymColors.secondaryText else gymColors.bodyText,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = gymColors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BusinessTypeSelectionScreen(
    isHindi: Boolean,
    onSelectType: (BusinessType) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    val gymColors = LocalGymColors.current
    var selectedType by rememberSaveable { mutableStateOf<BusinessType?>(null) }

    Scaffold(
        containerColor = gymColors.screenBackground,
        topBar = {
            GymTopBar(
                title = stringResource(R.string.app_name),
                actions = {
                    if (onSignOut != null) {
                        IconButton(onClick = onSignOut) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = stringResource(R.string.auth_sign_out)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = gymColors.cardBackground,
                border = BorderStroke(BoxTokens.CardBorderWidth, gymColors.cardBorder),
                shadowElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = BoxTokens.ScreenPadding, vertical = 12.dp)
                ) {
                    GymPrimaryButton(
                        text = stringResource(R.string.action_continue),
                        enabled = selectedType != null,
                        onClick = { selectedType?.let(onSelectType) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_type_continue_button")
                    )
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("business_type_selection_screen")
        ) {
            val columns = BoxTokens.columnsForWidth(maxWidth)
            val rows = BusinessType.entries.chunked(columns)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(BoxTokens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(BoxTokens.GridGap)
            ) {
                item(key = "bt_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.auth_choose_business_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = gymColors.navyHeading
                        )
                        Text(
                            text = stringResource(R.string.auth_choose_business_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = gymColors.secondaryText
                        )
                    }
                }

                items(
                    count = rows.size,
                    key = { rowIndex -> "bt_select_${rows[rowIndex].first().key}" }
                ) { rowIndex ->
                    val rowItems = rows[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(BoxTokens.GridGap)
                    ) {
                        rowItems.forEach { type ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                BusinessTypeTile(
                                    icon = type.icon,
                                    title = if (isHindi) type.titleHi else type.titleEn,
                                    description = if (isHindi) type.descHi else type.descEn,
                                    selected = selectedType == type,
                                    onClick = { selectedType = type },
                                    modifier = Modifier.testTag("business_type_card_${type.key}")
                                )
                            }
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

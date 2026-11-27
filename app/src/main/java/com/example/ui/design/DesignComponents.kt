package com.example.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGymColors

/**
 * Clean container card: white surface, 16dp corners, 1dp #E3E8F0 border, 1dp soft shadow.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = BoxTokens.CardInnerPadding,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val gymColors = LocalGymColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressModifier = if (onClick != null) {
        Modifier
            .boxPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(pressModifier),
        shape = RoundedCornerShape(BoxTokens.CardCornerRadius),
        color = containerColor ?: gymColors.cardBackground,
        border = BorderStroke(BoxTokens.CardBorderWidth, borderColor ?: gymColors.cardBorder),
        shadowElevation = BoxTokens.CardShadowElevation
    ) {
        Column(modifier = Modifier.padding(contentPadding)) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = gymColors.navyHeading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            content()
        }
    }
}

/**
 * Icon holder badge: 44dp rounded square (12dp radius) with #E8F0FD tint and Primary icon.
 */
@Composable
fun BoxIconHolder(
    icon: ImageVector,
    contentDescription: String? = null,
    tint: Color? = null,
    backgroundColor: Color? = null,
    size: Dp = BoxTokens.IconHolderSize,
    iconSize: Dp = 22.dp
) {
    val gymColors = LocalGymColors.current
    val holderBg = backgroundColor ?: if (gymColors.isDark) gymColors.accentPill else BoxTokens.IconHolderTintLight
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(BoxTokens.IconHolderRadius))
            .background(holderBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: gymColors.accent,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Onboarding / pre-signup selection grid tile for choosing BusinessType.
 */
@Composable
fun BusinessTypeTile(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gymColors = LocalGymColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor = when {
        selected && !gymColors.isDark -> BoxTokens.SelectedTileBgLight
        selected && gymColors.isDark -> gymColors.accentPill
        else -> gymColors.cardBackground
    }
    val borderStroke = BorderStroke(
        width = if (selected) BoxTokens.SelectedBorderWidth else BoxTokens.CardBorderWidth,
        color = if (selected) gymColors.accent else gymColors.cardBorder
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = BoxTokens.MinTileHeight)
            .boxPressScale(interactionSource)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = RoundedCornerShape(BoxTokens.CardCornerRadius),
        color = bgColor,
        border = borderStroke,
        shadowElevation = BoxTokens.TileShadowElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BoxTokens.CardInnerPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                BoxIconHolder(
                    icon = icon,
                    contentDescription = title,
                    tint = gymColors.accent
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = gymColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = gymColors.navyHeading,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = gymColors.secondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Standard horizontal menu/action list row used inside grouped list SectionCards.
 */
@Composable
fun MenuListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val gymColors = LocalGymColors.current
    val resolvedAccent = accentColor ?: gymColors.accent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoxIconHolder(
            icon = icon,
            contentDescription = null,
            tint = resolvedAccent,
            size = 38.dp,
            iconSize = 20.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = gymColors.navyHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = gymColors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = gymColors.secondaryText
            )
        }
    }
}

/**
 * Compact overview/stat list row with icon, label, and right-aligned value.
 */
@Composable
fun StatListRow(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val gymColors = LocalGymColors.current
    val rowBg = when {
        selected && !gymColors.isDark -> BoxTokens.SelectedTileBgLight
        selected && gymColors.isDark -> gymColors.accentPill
        else -> Color.Transparent
    }
    val clickModifier = if (onClick != null) {
        Modifier
            .semantics { if (selected) this.selected = true }
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .background(rowBg)
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) gymColors.accent else gymColors.bodyText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor ?: gymColors.navyHeading,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Horizontal switch list row for Settings > Features.
 */
@Composable
fun SwitchListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val gymColors = LocalGymColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoxIconHolder(
            icon = icon,
            contentDescription = null,
            tint = gymColors.accent,
            size = 38.dp,
            iconSize = 20.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = gymColors.navyHeading,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = gymColors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Clean entry card for member, payment, customer, item, due-list, plan, and admin list rows.
 */
@Composable
fun EntryCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleBadge: String? = null,
    secondaryLine: String? = null,
    secondaryLineColor: Color? = null,
    amountText: String? = null,
    amountColor: Color? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    statusChip: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val gymColors = LocalGymColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onClick != null) {
        Modifier
            .boxPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier),
        shape = RoundedCornerShape(BoxTokens.CompactCornerRadius),
        color = gymColors.cardBackground,
        border = BorderStroke(BoxTokens.CardBorderWidth, gymColors.cardBorder),
        shadowElevation = BoxTokens.CardShadowElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = gymColors.navyHeading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!titleBadge.isNullOrBlank()) {
                            Text(
                                text = titleBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = gymColors.secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = gymColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!secondaryLine.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = secondaryLine,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = secondaryLineColor ?: gymColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (statusChip != null || !amountText.isNullOrBlank() || trailingActions != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        if (statusChip != null) {
                            statusChip()
                        }
                        if (!amountText.isNullOrBlank()) {
                            if (statusChip != null) Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = amountText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = amountColor ?: gymColors.navyHeading,
                                maxLines = 1
                            )
                        }
                        if (trailingActions != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                content = trailingActions
                            )
                        }
                    }
                }
            }

            if (bottomContent != null) {
                Spacer(modifier = Modifier.height(10.dp))
                bottomContent()
            }
        }
    }
}

/**
 * Simple monogram circle avatar used in EntryCards (e.g. Shop customers / SuperAdmin gyms).
 */
@Composable
fun InitialAvatarCircle(
    text: String,
    accent: Color? = null,
    background: Color? = null,
    size: Dp = 42.dp
) {
    val gymColors = LocalGymColors.current
    val initial = remember(text) {
        text.trim().split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }
    }
    val bg = background ?: if (gymColors.isDark) gymColors.accentPill else BoxTokens.IconHolderTintLight
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = accent ?: gymColors.navyHeading,
            maxLines = 1
        )
    }
}

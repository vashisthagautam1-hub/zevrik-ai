package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZevrikCharcoal
import com.example.ui.theme.ZevrikHairline
import com.example.ui.theme.ZevrikLime
import com.example.ui.theme.ZevrikLimeVibrant
import com.example.ui.theme.ZevrikTextMuted

/**
 * Minimalist Apple-inspired elevated white card with subtle shadow and 1dp warm hairline.
 */
@Composable
fun ZevrikCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = ZevrikHairline,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 3.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val shadowMod = Modifier.shadow(
        elevation = shadowElevation,
        shape = shape,
        ambientColor = ZevrikCharcoal.copy(alpha = 0.06f),
        spotColor = ZevrikCharcoal.copy(alpha = 0.07f)
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.then(shadowMod),
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor)
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier.then(shadowMod),
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor)
        ) {
            Column(content = content)
        }
    }
}

/**
 * Clean one-handed bottom navigation bar with an elevated center Camera Scanner primary action.
 * Respects WindowInsets.navigationBars and reserves >= 48.dp touch targets on every action.
 */
@Composable
fun ZevrikBottomBar(
    isHome: Boolean,
    isScan: Boolean,
    isWeekly: Boolean,
    homeLabel: String,
    scanLabel: String,
    weeklyLabel: String,
    onSelectHome: () -> Unit,
    onSelectScan: () -> Unit,
    onSelectWeekly: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            HorizontalDivider(thickness = 1.dp, color = ZevrikHairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    selected = isHome,
                    icon = if (isHome) Icons.Filled.Home else Icons.Outlined.Home,
                    label = homeLabel,
                    onClick = onSelectHome,
                    testTag = "nav_home",
                    modifier = Modifier.weight(1f)
                )

                // Primary Camera Scanner Action (thumb-zone anchor)
                val scanBg by animateColorAsState(
                    targetValue = if (isScan) ZevrikCharcoal else ZevrikCharcoal,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "scan_pill_bg"
                )
                Surface(
                    onClick = onSelectScan,
                    shape = RoundedCornerShape(28.dp),
                    color = scanBg,
                    border = BorderStroke(
                        width = if (isScan) 2.dp else 1.5.dp,
                        color = if (isScan) ZevrikLimeVibrant else ZevrikLime.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = ZevrikCharcoal.copy(alpha = 0.16f),
                            spotColor = ZevrikCharcoal.copy(alpha = 0.18f)
                        )
                        .testTag("nav_scan")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ZevrikLimeVibrant)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = scanLabel,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = scanLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                BottomNavItem(
                    selected = isWeekly,
                    icon = if (isWeekly) Icons.Filled.BarChart else Icons.Outlined.BarChart,
                    label = weeklyLabel,
                    onClick = onSelectWeekly,
                    testTag = "nav_weekly",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (selected) ZevrikCharcoal else ZevrikTextMuted,
        label = "nav_tint"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint
        )
    }
}

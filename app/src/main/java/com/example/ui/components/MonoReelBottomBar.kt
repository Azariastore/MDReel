package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FeedInkPrimary
import com.example.ui.theme.FeedInkSecondary
import com.example.ui.theme.FeedScrimDark
import com.example.ui.viewmodel.AppScreen

@Composable
fun MonoReelBottomBar(
    currentScreen: AppScreen,
    immersiveDark: Boolean,
    onSelect: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = if (immersiveDark) FeedInkPrimary else MaterialTheme.colorScheme.primary
    val inactiveColor = if (immersiveDark) FeedInkSecondary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    val dividerColor = if (immersiveDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outline

    val backgroundModifier = if (immersiveDark) {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    FeedScrimDark.copy(alpha = 0.72f),
                    FeedScrimDark.copy(alpha = 0.90f)
                )
            )
        )
    } else {
        Modifier.background(MaterialTheme.colorScheme.surface)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(backgroundModifier)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab(
                label = stringResource(R.string.nav_home),
                selected = currentScreen == AppScreen.HOME,
                activeIcon = Icons.Filled.Home,
                inactiveIcon = Icons.Outlined.Home,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_home_button",
                onClick = { onSelect(AppScreen.HOME) },
                modifier = Modifier.weight(1f)
            )
            BottomNavTab(
                label = stringResource(R.string.nav_account),
                selected = currentScreen == AppScreen.ACCOUNT,
                activeIcon = Icons.Filled.Person,
                inactiveIcon = Icons.Outlined.Person,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                testTag = "nav_account_button",
                onClick = { onSelect(AppScreen.ACCOUNT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavTab(
    label: String,
    selected: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    activeColor: Color,
    inactiveColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (selected) activeColor else inactiveColor
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = activeColor.copy(alpha = 0.2f)),
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = if (selected) activeIcon else inactiveIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = contentColor
            )
            Box(
                modifier = Modifier
                    .width(if (selected) 16.dp else 0.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (selected) activeColor else Color.Transparent)
            )
        }
    }
}

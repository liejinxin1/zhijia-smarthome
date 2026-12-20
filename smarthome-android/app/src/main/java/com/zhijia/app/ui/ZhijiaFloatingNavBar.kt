package com.zhijia.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhijia.app.navigation.ZhijiaDestination
import com.zhijia.app.ui.theme.CoShellWelcomeHero

@Composable
fun ZhijiaFloatingNavBar(
    currentRoute: String?,
    onNavigate: (ZhijiaDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(CoShellWelcomeHero)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZhijiaDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                FloatingNavItem(
                    destination = destination,
                    selected = selected,
                    onClick = { onNavigate(destination) },
                )
            }
        }
    }
}

@Composable
private fun FloatingNavItem(
    destination: ZhijiaDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(destination.labelRes)
    val contentColor = if (selected) Color.White else Color(0xFF8E8E8E)
    val chipColor = if (selected) Color(0xFF2E2E2E) else Color.Transparent
    Row(
        modifier = Modifier
            .animateContentSize(animationSpec = tween(durationMillis = 180))
            .clip(RoundedCornerShape(20.dp))
            .background(chipColor)
            .clickable(onClick = onClick)
            .semantics { role = Role.Tab }
            .padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = if (selected) null else label,
            modifier = Modifier.size(22.dp),
            tint = contentColor,
        )
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150)) + expandHorizontally(tween(180)),
            exit = fadeOut(tween(100)) + shrinkHorizontally(tween(180)),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                modifier = Modifier.padding(end = 2.dp),
            )
        }
    }
}
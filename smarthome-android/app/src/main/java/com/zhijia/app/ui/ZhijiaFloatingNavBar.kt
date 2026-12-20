package com.zhijia.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

/** 设计 Navbar 358×56：圆角矩形条，非胶囊 */
private val NavBarOuterCorner = 12.dp
private val NavBarChipCorner = 8.dp
private val NavBarBarHeight = 56.dp
/** 条内留白：选中底嵌在深色条里，空隙计入 56dp 高度内 */
private val NavBarInset = 6.dp

@Composable
fun ZhijiaFloatingNavBar(
    currentRoute: String?,
    onNavigate: (ZhijiaDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(NavBarBarHeight)
                .clip(RoundedCornerShape(NavBarOuterCorner))
                .background(CoShellWelcomeHero)
                .padding(
                    horizontal = NavBarInset,
                    vertical = NavBarInset,
                ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZhijiaDestination.entries.forEach { destination ->
                val selected = currentRoute == destination.route
                FloatingNavItem(
                    destination = destination,
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    modifier = Modifier.weight(1f),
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
    modifier: Modifier = Modifier,
) {
    val label = stringResource(destination.labelRes)
    val contentColor = if (selected) Color.White else Color(0xFF8E8E8E)
    val chipColor = if (selected) Color(0xFF2E2E2E) else Color.Transparent
    // 固定等分宽度：选中底铺满条内格子（已留 NavBarInset），内容格内居中
    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(NavBarChipCorner))
            .background(chipColor)
            .clickable(onClick = onClick)
            .semantics { role = Role.Tab },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = if (selected) null else label,
                modifier = Modifier.size(22.dp),
                tint = contentColor,
            )
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(100)),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}
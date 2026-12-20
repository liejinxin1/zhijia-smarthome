package com.zhijia.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry

/** 底部主导航三项路由，用于判断是否需要页面切换动画 */
private val bottomTabRoutes: Set<String> =
    ZhijiaDestination.entries.map { it.route }.toSet()

private fun isBottomTabSwitch(
    initial: NavBackStackEntry,
    target: NavBackStackEntry,
): Boolean {
    val from = initial.destination.route
    val to = target.destination.route
    return from != null && to != null && from in bottomTabRoutes && to in bottomTabRoutes
}

internal fun bottomTabEnterTransition(
    initial: NavBackStackEntry,
    target: NavBackStackEntry,
): EnterTransition =
    if (isBottomTabSwitch(initial, target)) {
        EnterTransition.None
    } else {
        fadeIn(animationSpec = tween(300))
    }

internal fun bottomTabExitTransition(
    initial: NavBackStackEntry,
    target: NavBackStackEntry,
): ExitTransition =
    if (isBottomTabSwitch(initial, target)) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = tween(300))
    }
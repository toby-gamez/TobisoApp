package com.tobiso.tobisoappnative.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute

/*
 * Predictive back (Navigation 2.10+). During the gesture, destinations do NOT fall back to their own
 * popEnter/popExit, only to the NavHost-level predictivePop* transitions, whose default is a shrinking
 * "scale + reveal". These route the gesture through the same animations a normal back uses, so the
 * design is unchanged; the library drives them with the gesture progress.
 *
 * Destinations without their own transitions use the NavHost defaults (fade + scale); every other
 * destination slides horizontally (see AppNavHost).
 */

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

/** Destinations declared in [AppNavHost] without per-destination transitions. */
private fun NavBackStackEntry.usesDefaultTransitions(): Boolean = destination.let {
    it.hasRoute<HomeRoute>() ||
        it.hasRoute<CalendarRoute>() ||
        it.hasRoute<CalendarWithDateRoute>() ||
        it.hasRoute<ProfileRoute>() ||
        it.hasRoute<YouTubePlayerRoute>() ||
        it.hasRoute<AllQuestionsRoute>()
}

/** Screen revealed by the predictive back gesture. */
@Suppress("UNUSED_PARAMETER")
fun NavScope.predictivePopEnter(swipeEdge: Int): EnterTransition =
    if (targetState.usesDefaultTransitions()) {
        fadeIn(tween(380, delayMillis = 60, easing = FastOutSlowInEasing)) +
            scaleIn(tween(420, easing = FastOutSlowInEasing), initialScale = 0.96f)
    } else {
        slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(400))
    }

/** Screen leaving through the predictive back gesture. */
@Suppress("UNUSED_PARAMETER")
fun NavScope.predictivePopExit(swipeEdge: Int): ExitTransition =
    if (initialState.usesDefaultTransitions()) {
        fadeOut(tween(200, easing = FastOutSlowInEasing))
    } else {
        slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(400))
    }

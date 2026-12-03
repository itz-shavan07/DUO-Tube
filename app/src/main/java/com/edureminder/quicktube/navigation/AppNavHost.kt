package com.edureminder.quicktube.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController

/** Android entry point: the app's navigation graph is intentionally YouTube-only. */
@Composable
fun AppNavHost(nav: NavHostController) {
    YouTubeOnlyNavHost(nav)
}

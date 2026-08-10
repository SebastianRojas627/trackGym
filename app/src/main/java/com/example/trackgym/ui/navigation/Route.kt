package com.example.trackgym.ui.navigation

/**
 * Typed navigation destinations. Add feature routes here as screens land.
 * ViewModels emit these; the NavHost executes navigation.
 */
sealed class Route(
    val path: String,
) {
    data object Home : Route("home")
}

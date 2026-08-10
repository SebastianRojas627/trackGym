package com.example.trackgym.di

import android.content.Context

/**
 * Manual composition root. Build Room, DataStore, repositories, and use cases here as features land.
 * ViewModels receive dependencies via factories — never construct persistence inside a ViewModel.
 */
class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext

    // Placeholder until data layer is introduced; keeps the composition root discoverable.
    val applicationContext: Context
        get() = appContext
}

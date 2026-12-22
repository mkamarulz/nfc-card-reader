package com.example.domain.model

enum class DarkThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class AppSettings(
    val darkThemeMode: DarkThemeMode = DarkThemeMode.DARK,
    val vibrateOnScan: Boolean = true,
    val soundOnScan: Boolean = true,
    val demoModeEnabled: Boolean = false
)

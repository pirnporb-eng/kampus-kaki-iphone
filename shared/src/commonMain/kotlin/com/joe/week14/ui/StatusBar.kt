package com.joe.week14.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** The iPhone asks here if the clock and battery icons at the top must be white. */
object StatusBar {
    var areIconsWhite: Boolean = false
        private set

    /** The iPhone part sets this, to hear when the answer changes. */
    var onChange: () -> Unit = {}

    fun setWhite(areWhite: Boolean) {
        if (areWhite == areIconsWhite) return
        areIconsWhite = areWhite
        onChange()
    }
}

/** White clock and battery icons on dark colours, and black ones on light colours. The last page that asks wins. */
@Composable
fun StatusBarIcons(areWhite: Boolean) {
    val isDark = LocalIsDark.current
    DisposableEffect(areWhite, isDark) {
        StatusBar.setWhite(areWhite)
        onDispose { StatusBar.setWhite(isDark) }
    }
}

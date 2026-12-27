package com.joe.week14.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color

/** What the bar with the clock and the battery must look like. The iPhone app and the web app read it. */
object StatusBar {
    var areIconsWhite: Boolean = false
        private set

    /** The colour at the top of the page. Only the web app needs it, because its page starts below the bar. */
    var color: Color = Color.Unspecified
        private set

    /** True in the web app: the page starts below the bar and cannot draw behind it. */
    var isAbovePage: Boolean = false

    /** The iPhone part and the web part set this, to hear when the answer changes. */
    var onChange: () -> Unit = {}

    fun set(areWhite: Boolean, newColor: Color) {
        if (areWhite == areIconsWhite && newColor == color) return
        areIconsWhite = areWhite
        color = newColor
        onChange()
    }
}

/** White clock and battery icons on dark colours, and black ones on light colours. The last page that asks wins. */
@Composable
fun StatusBarIcons(areWhite: Boolean, color: Color, isDarkAfter: Boolean, colorAfter: Color) {
    DisposableEffect(areWhite, color, isDarkAfter, colorAfter) {
        StatusBar.set(areWhite, color)
        onDispose { StatusBar.set(isDarkAfter, colorAfter) }
    }
}

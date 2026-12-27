@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalWasmJsInterop::class)

package com.joe.week14

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.joe.week14.phone.NoSecrets
import com.joe.week14.phone.NoSignInPage
import com.joe.week14.phone.NoWeb
import com.joe.week14.phone.Phone
import com.joe.week14.phone.WebFiles
import com.joe.week14.phone.WebNotifications
import com.joe.week14.ui.Week14App
import com.joe.week14.ui.Week14Theme
import kotlinx.coroutines.MainScope
import kotlin.js.ExperimentalWasmJsInterop

private fun removeLoadingText(): Unit = js("document.getElementById('loading')?.remove()")

fun main() {
    val phone = Phone(WebFiles(), WebNotifications(), NoWeb(), NoSecrets(), NoSignInPage(), firebase = null)
    val model = AppModel(phone, MainScope())
    removeLoadingText()
    ComposeViewport(viewportContainerId = "app") {
        Week14Theme(model.data.look, model.background) {
            Week14App(viewModel = model, onOpenNotificationSettings = {})
        }
    }
}

@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalWasmJsInterop::class)

package com.joe.week14

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.joe.week14.json.JSONObject
import com.joe.week14.phone.BrowserSecrets
import com.joe.week14.phone.BrowserSignInPage
import com.joe.week14.phone.BrowserWeb
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.phone.Phone
import com.joe.week14.phone.WebFiles
import com.joe.week14.phone.WebNotifications
import com.joe.week14.ui.Week14App
import com.joe.week14.ui.Week14Theme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlin.js.ExperimentalWasmJsInterop

private fun removeLoadingText(): Unit = js("document.getElementById('loading')?.remove()")
private fun saveReminders(): Unit = js("window.kakiReminders.saveNow()")
private fun websiteAddress(): String = js("window.location.origin + '/'")
private fun onVisibleChange(listener: (Boolean) -> Unit): Unit =
    js("document.addEventListener('visibilitychange', () => listener(!document.hidden))")

fun main() {
    val scope = MainScope()
    scope.launch {
        val web = BrowserWeb()
        val phone = Phone(
            WebFiles(), WebNotifications(), web, BrowserSecrets(), BrowserSignInPage(), readFirebaseProject(web),
        )
        val model = AppModel(phone, scope)
        onVisibleChange { isVisible -> 
            if (isVisible) {
                model.onAppOpened()
            } else {
                saveReminders()
                model.onAppLeft()
            }
        }
        ComposeViewport(viewportContainerId = "app") {
            Week14Theme(model.data.look, model.background) {
                LaunchedEffect(Unit) { removeLoadingText() } // only when the screens are really there
                Week14App(viewModel = model, onOpenNotificationSettings = model::askForNotifications)
            }
        }
    }
}

/** Reads firebase-config.json, which Firebase gives for a website. Null when the website was made without it. */
private suspend fun readFirebaseProject(web: BrowserWeb): FirebaseProject? = try {
    val config = JSONObject(web.send("GET", websiteAddress() + "firebase-config.json").text)
    val normal = FirebaseProject("", "", "", "", "")
    FirebaseProject(
        projectId = config.getString("projectId"),
        apiKey = config.getString("apiKey"),
        clientId = config.getString("clientId"),
        returnScheme = websiteAddress(),
        bundleId = "",
        isWebsite = true,
        // Only the tests change these
        authAddress = config.optString("authAddress").ifEmpty { normal.authAddress },
        tokenAddress = config.optString("tokenAddress").ifEmpty { normal.tokenAddress },
        databaseAddress = config.optString("databaseAddress").ifEmpty { normal.databaseAddress },
    )
} catch (error: Exception) {
    null
}

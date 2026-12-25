@file:OptIn(ExperimentalForeignApi::class, ExperimentalEncodingApi::class)

package com.joe.week14.phone

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.Foundation.NSURL
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault
import platform.UIKit.UIWindow
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Opens Google's page in the iPhone's own sign-in sheet. [window] is where the sheet appears. */
class IosSignInPage(private val window: () -> UIWindow) : SignInPage {

    private val place = object : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
        override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor =
            window()
    }

    override suspend fun open(address: String, returnScheme: String): String? = suspendCancellableCoroutine { waiting ->
        val session = ASWebAuthenticationSession(
            uRL = NSURL(string = address),
            callbackURLScheme = returnScheme,
            completionHandler = { url, _ -> if (waiting.isActive) waiting.resume(url?.absoluteString) },
        )
        session.presentationContextProvider = place
        waiting.invokeOnCancellation { session.cancel() }
        if (!session.start() && waiting.isActive) waiting.resume(null)
    }

    override fun randomText(): String {
        val bytes = ByteArray(32)
        val result = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, bytes.size.toULong(), it.addressOf(0)) }
        check(result == errSecSuccess) { "No random numbers" }
        return base64Url(bytes)
    }

    override fun sha256(text: String): String {
        val input = text.encodeToByteArray()
        val output = UByteArray(CC_SHA256_DIGEST_LENGTH)
        input.usePinned { from ->
            output.usePinned { to -> CC_SHA256(from.addressOf(0), input.size.toUInt(), to.addressOf(0)) }
        }
        return base64Url(output.asByteArray())
    }

    private fun base64Url(bytes: ByteArray) = Base64.UrlSafe.encode(bytes).trimEnd('=')
}

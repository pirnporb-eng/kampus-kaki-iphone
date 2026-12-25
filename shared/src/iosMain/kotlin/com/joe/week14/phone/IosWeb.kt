@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.joe.week14.phone

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURLSessionTaskDelegateProtocol
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val MAX_WAIT_SECONDS = 20.0

/** Sends questions to web addresses. Everything goes over https, which is encrypted. */
class IosWeb : Web {

    // "Ephemeral" keeps no copy of the answers on the phone
    private val normal = NSURLSession.sessionWithConfiguration(NSURLSessionConfiguration.ephemeralSessionConfiguration)
    private val withoutRedirects = NSURLSession.sessionWithConfiguration(
        NSURLSessionConfiguration.ephemeralSessionConfiguration, StopRedirects(), null,
    )

    override suspend fun send(
        method: String,
        address: String,
        headers: Map<String, String>,
        body: String?,
        followRedirects: Boolean,
    ): WebAnswer {
        val url = NSURL.URLWithString(address) ?: error("Not a web address")
        val request = NSMutableURLRequest.requestWithURL(url, NSURLRequestReloadIgnoringLocalCacheData, MAX_WAIT_SECONDS)
        request.setHTTPMethod(method)
        for ((name, value) in headers) request.setValue(value, forHTTPHeaderField = name)
        if (body != null) request.setHTTPBody(NSString.create(string = body).dataUsingEncoding(NSUTF8StringEncoding))

        return suspendCancellableCoroutine { waiting ->
            val session = if (followRedirects) normal else withoutRedirects
            val task = session.dataTaskWithRequest(request) { data: NSData?, response: NSURLResponse?, _ ->
                val answer = response as? NSHTTPURLResponse
                if (answer == null) {
                    waiting.resumeWithException(NoAnswerException())
                } else {
                    val text = data?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }.orEmpty()
                    waiting.resume(WebAnswer(answer.statusCode.toInt(), text))
                }
            }
            waiting.invokeOnCancellation { task.cancel() }
            task.resume()
        }
    }
}

private class StopRedirects : NSObject(), NSURLSessionTaskDelegateProtocol {
    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        willPerformHTTPRedirection: NSHTTPURLResponse,
        newRequest: NSURLRequest,
        completionHandler: (NSURLRequest?) -> Unit,
    ) = completionHandler(null)
}

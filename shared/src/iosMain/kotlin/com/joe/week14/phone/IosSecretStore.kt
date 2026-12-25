@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.joe.week14.phone

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/** Keeps the sign-in key in the Keychain. It is encrypted and never leaves this iPhone. */
class IosSecretStore : SecretStore {

    override fun load(): String? = withQuery { query ->
        CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)
        memScoped {
            val answer = alloc<CFTypeRefVar>()
            if (SecItemCopyMatching(query, answer.ptr) != errSecSuccess) return@withQuery null
            val data = CFBridgingRelease(answer.value) as? NSData ?: return@withQuery null
            NSString.create(data, NSUTF8StringEncoding)?.toString()
        }
    }

    override fun save(secret: String?) {
        withQuery { query -> SecItemDelete(query) }
        if (secret == null) return
        withQuery { query ->
            val data = CFBridgingRetain(NSString.create(string = secret).dataUsingEncoding(NSUTF8StringEncoding))
            CFDictionaryAddValue(query, kSecValueData, data)
            CFDictionaryAddValue(query, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            // If this ever fails, the student only has to sign in again the next time
            SecItemAdd(query, null)
            CFRelease(data)
        }
    }

    /** Every question to the Keychain names the same place. */
    private fun <T> withQuery(use: (CFMutableDictionaryRef?) -> T): T {
        val query = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        val service = CFBridgingRetain("com.joe.week14")
        val name = CFBridgingRetain("firebase-session")
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, service)
        CFDictionaryAddValue(query, kSecAttrAccount, name)
        try {
            return use(query)
        } finally {
            CFRelease(query)
            CFRelease(service)
            CFRelease(name)
        }
    }
}

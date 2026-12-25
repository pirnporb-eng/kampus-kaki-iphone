package com.joe.week14

import com.joe.week14.sync.formText
import com.joe.week14.sync.fromWebText
import com.joe.week14.sync.valuesIn
import com.joe.week14.sync.webText
import kotlin.test.Test
import kotlin.test.assertEquals

class WebTextTest {

    @Test
    fun strangeLettersSurvive() {
        val text = "a b&c=d/é你~."
        assertEquals("a%20b%26c%3Dd%2F%C3%A9%E4%BD%A0~.", webText(text))
        assertEquals(text, fromWebText(webText(text)))
        assertEquals("100% ok", fromWebText("100% ok"))
    }

    @Test
    fun readsTheAnswerOfGoogle() {
        val values = valuesIn("com.google.x:/signed-in?state=S1&code=4%2F0Abc&scope=email%20profile#end")
        assertEquals(mapOf("state" to "S1", "code" to "4/0Abc", "scope" to "email profile"), values)
        assertEquals("a=1&b=x%20y", formText("a" to "1", "b" to "x y"))
        assertEquals(emptyMap(), valuesIn("com.google.x:/signed-in"))
    }
}

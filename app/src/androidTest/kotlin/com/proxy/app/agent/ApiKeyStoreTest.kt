package com.proxy.app.agent

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Needs a device, because the encryption key lives in the Android Keystore. */
class ApiKeyStoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("sarvam", Context.MODE_PRIVATE)

    @After
    fun forget() {
        preferences.edit().clear().commit()
    }

    @Test
    fun keepsTheKeyWithoutWritingItInTheClear() {
        ApiKeyStore(context).save("made-up-key-123")
        assertEquals("made-up-key-123", ApiKeyStore(context).read())
        val stored = preferences.all.values.joinToString()
        assertTrue(stored.isNotEmpty())
        assertFalse(stored.contains("made-up-key-123"))
    }
}

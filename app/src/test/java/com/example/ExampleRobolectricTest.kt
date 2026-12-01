package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.ActionSuggestionType
import com.example.service.GeminiService
import com.example.service.OnlineServicesModule
import com.example.service.YesminAIService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("YESMIN AI", appName)
    }

    @Test
    fun `detects youtube music and app launch intents`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = YesminAIService(GeminiService(context))

        val ytResult = aiService.analyzeLocalIntent("Yesmin, YouTube par Arijit Singh ka gana chalao")
        assertEquals(ActionSuggestionType.YOUTUBE_SEARCH, ytResult.actionSuggestion?.type)

        val waResult = aiService.analyzeLocalIntent("Yesmin WhatsApp kholo")
        assertEquals(ActionSuggestionType.OPEN_APP, waResult.actionSuggestion?.type)
        assertEquals("WhatsApp", waResult.actionSuggestion?.payload)

        val memResult = aiService.analyzeLocalIntent("Yesmin is baat ko yaad rakhna mujhe chai pasand hai")
        assertTrue(memResult.memoryToSave?.contains("chai", ignoreCase = true) == true)
    }

    @Test
    fun `online services module has verified up portals`() {
        assertTrue(OnlineServicesModule.portals.any { it.officialUrl == "https://edistrict.up.gov.in" })
        assertTrue(OnlineServicesModule.portals.any { it.officialUrl == "https://parivahan.gov.in" })
    }
}

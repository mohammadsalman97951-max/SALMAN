package com.example.service

import android.graphics.Bitmap
import com.example.model.YesminSettings

class VisionService(
    private val geminiService: GeminiService,
    private val aiService: YesminAIService
) {
    suspend fun analyzePhoto(
        settings: YesminSettings,
        bitmap: Bitmap,
        question: String
    ): String {
        val effectivePrompt = question.ifBlank {
            "Look closely at this photo and explain clearly what is in it. If there is any text, number plate, or document, read it accurately."
        }
        val systemPrompt = aiService.buildSystemPrompt(settings, "")
        return geminiService.analyzeImage(
            settings = settings,
            systemPrompt = systemPrompt,
            bitmap = bitmap,
            prompt = effectivePrompt
        )
    }
}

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
            "Is photo ko dhyaan se dekho aur Hindi/Hinglish mein samjhao ki ismein kya hai. Agar koi text, number plate, ya document hai toh saaf padh kar batao."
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

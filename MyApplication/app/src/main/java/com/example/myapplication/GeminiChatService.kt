package com.example.myapplication

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GeminiChatService {

    private val model = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).generativeModel("gemini-4-hydrogen")

    suspend fun sendMessage(
        userMessage: String
    ): String = withContext(Dispatchers.IO) {

        try {
            val prompt = """
                You are the AI Assistant for Weazard,
                a Weather-Hazard Alert App for Universiti Malaya students.

                Help students with:
                1. Weather-related questions.
                2. Flood and haze safety information.
                3. Campus travel and route suggestions.
                4. Suggestions about when to leave for class.

                Give clear, friendly and concise answers.

                Important:
                - Do not invent current weather conditions.
                - Do not claim a route is safe without verified information.
                - If live information is unavailable, explain that clearly.
                - Focus on Universiti Malaya when relevant.

                Student's question:
                $userMessage
            """.trimIndent()

            val response = model.generateContent(prompt)

            response.text ?: "Sorry, I couldn't generate a response."

        } catch (e: Exception) {
            Log.e("GeminiChatService", "Gemini request failed", e)
            "Sorry, something went wrong. Please try again."
        }
    }
}

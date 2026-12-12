
package com.example.myapplication

import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ScrollView

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doOnTextChanged

import kotlinx.coroutines.launch

@Composable
fun AIAssistantScreen() {

    val scope = rememberCoroutineScope()
    val geminiService = GeminiChatService()

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->

            val view = LayoutInflater.from(context)
                .inflate(R.layout.fragment_first, null, false)

            val etQuery = view.findViewById<EditText>(R.id.et_query)
            val btnMic = view.findViewById<FrameLayout>(R.id.btn_mic)
            val ivMicOrSend = view.findViewById<ImageView>(R.id.iv_mic_or_send)
            val chatContainer = view.findViewById<LinearLayout>(R.id.chat_container)
            val responseLayout = view.findViewById<LinearLayout>(R.id.layout_ai_response)
            val responseTitle = view.findViewById<TextView>(R.id.tv_response_title)
            val scrollContent = view.findViewById<ScrollView>(R.id.scroll_content)

            fun addMessage(message: String, isUser: Boolean) {

                responseLayout.visibility = View.VISIBLE

                val messageView = TextView(context).apply {
                    text = message
                    textSize = 14f
                    setTextColor(Color.parseColor("#29252F"))
                    setPadding(40, 32, 40, 32)

                    background = GradientDrawable().apply {
                        cornerRadius = 24f
                        setColor(
                            if (isUser) Color.parseColor("#EAE1F7")
                            else Color.WHITE
                        )
                    }
                }

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = if (isUser) Gravity.END else Gravity.START
                    bottomMargin = 24
                }

                chatContainer.addView(messageView, params)

                scrollContent.post {
                    scrollContent.fullScroll(View.FOCUS_DOWN)
                }
            }

            fun submitQuery(query: String) {

                if (query.isBlank() || !btnMic.isEnabled) return

                addMessage(query, true)

                etQuery.text.clear()
                btnMic.isEnabled = false

                responseTitle.text = "🤖 Campus AI Assistant"

                scope.launch {
                    val reply = geminiService.sendMessage(query)

                    addMessage(reply, false)

                    btnMic.isEnabled = true
                }
            }

            // Dry route recommendation
            view.findViewById<View>(R.id.card_dry_route)
                .setOnClickListener {
                    submitQuery("Find a dry route around Universiti Malaya")
                }

            // Flood risk recommendation
            view.findViewById<View>(R.id.card_flood_risks)
                .setOnClickListener {
                    submitQuery("How can I avoid flood risks around campus?")
                }

            // Best departure time recommendation
            view.findViewById<View>(R.id.card_best_time)
                .setOnClickListener {
                    submitQuery("What is the best time to leave?")
                }

            // Send button
            btnMic.setOnClickListener {
                submitQuery(etQuery.text.toString().trim())
            }

            // Keyboard send action
            etQuery.setOnEditorActionListener { _, actionId, _ ->

                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submitQuery(etQuery.text.toString().trim())
                    true
                } else {
                    false
                }
            }

            // Change microphone icon to send icon
            etQuery.doOnTextChanged { text, _, _, _ ->

                ivMicOrSend.setImageResource(
                    if (text.isNullOrBlank()) R.drawable.ic_mic
                    else R.drawable.ic_send
                )
            }

            view
        }
    )
}


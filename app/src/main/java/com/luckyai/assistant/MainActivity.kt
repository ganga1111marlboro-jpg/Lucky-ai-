package com.luckyai.assistant

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private lateinit var messages: LinearLayout
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8,16,34)
        window.navigationBarColor = Color.rgb(8,16,34)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20,24,20,16)
            setBackgroundColor(Color.rgb(8,16,34))
        }
        root.addView(TextView(this).apply {
            text = "LUCKY AI"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(73,205,255))
        }, match())
        root.addView(TextView(this).apply {
            text = "Personal AI assistant • Android foundation"
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(0,8,0,18)
        }, match())
        root.addView(TextView(this).apply {
            text = "CORE: STARTED\nAI ENGINE: NOT CONNECTED"
            setTextColor(Color.WHITE)
            setPadding(14,14,14,14)
            setBackgroundColor(Color.rgb(19,36,62))
        }, match())
        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0,16,0,16) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        addMessage("Lucky AI", "Welcome. The Android shell is running. Connect an AI provider to enable real AI replies.")
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val input = EditText(this).apply { hint = "Type a message"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setSingleLine(true) }
        bar.addView(input, LinearLayout.LayoutParams(0,-2,1f))
        bar.addView(Button(this).apply {
            text = "Send"
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    addMessage("You", value)
                    addMessage("System", "No AI engine is connected yet. I will not invent an AI response.")
                    input.text.clear()
                }
            }
        })
        root.addView(bar, match())
        setContentView(root)
    }
    private fun addMessage(who: String, body: String) {
        messages.addView(TextView(this).apply {
            text = "$who\n$body"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(14,12,14,12)
            setBackgroundColor(Color.rgb(19,36,62))
        }, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = 12 })
    }
    private fun match() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

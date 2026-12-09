package com.luckyai.assistant

import android.app.Activity
import android.app.AlertDialog
import android.app.ActivityManager
import android.os.StatFs
import android.os.Environment
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var tts: TextToSpeech
    private val prefs by lazy { getSharedPreferences("lucky_ai_private", MODE_PRIVATE) }
    private val history = JSONArray()
    private val navy = Color.rgb(8,16,34)
    private val panel = Color.rgb(19,36,62)
    private val blue = Color.rgb(73,205,255)
    private val voiceRequest = 701

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        restoreHistory()
        window.statusBarColor = navy
        window.navigationBarColor = navy
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16,18,16,12)
            setBackgroundColor(navy)
        }
        root.addView(TextView(this).apply {
            text = "LUCKY AI"; textSize = 27f; gravity = Gravity.CENTER; setTextColor(blue)
        }, match())
        status = TextView(this).apply {
            text = "ONLINE ENGINE: " + (if (prefs.getString("api_key", "").isNullOrBlank()) "API KEY REQUIRED" else "CONFIGURED") + "  •  OFFLINE MODEL: NOT INSTALLED"
            textSize = 11f; gravity = Gravity.CENTER; setTextColor(Color.LTGRAY); setPadding(0,8,0,12)
        }
        root.addView(status, match())
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions.addView(Button(this).apply { text = "Settings"; setOnClickListener { showSettings() } })
        actions.addView(Button(this).apply { text = "Device info"; setOnClickListener { showDeviceInfo() } })
        actions.addView(Button(this).apply { text = "Clear chat"; setOnClickListener { clearMemory() } })
        root.addView(actions, match())
        scroll = ScrollView(this)
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0,12,0,12) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        if (history.length() == 0) addMessage("Lucky AI", "Welcome! Set your AI API key in Settings to enable real online answers. Voice input and on-device chat memory are available. An offline AI model is not installed yet.")
        else for (i in 0 until history.length()) {
            val item = history.optJSONObject(i) ?: continue
            addMessage(if (item.optString("role") == "user") "You" else "Lucky AI", item.optString("content"))
        }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply { hint = "Ask Lucky AI..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setSingleLine(true) }
        bar.addView(input, LinearLayout.LayoutParams(0,-2,1f))
        bar.addView(Button(this).apply { text = "Mic"; setOnClickListener { startVoiceInput() } })
        bar.addView(Button(this).apply { text = "Send"; setOnClickListener { sendMessage() } })
        root.addView(bar, match())
        setContentView(root)
    }

    private fun showDeviceInfo() {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val totalRamGb = memory.totalMem / (1024.0 * 1024.0 * 1024.0)
        val freeRamGb = memory.availMem / (1024.0 * 1024.0 * 1024.0)
        val storage = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = storage.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalStorageGb = storage.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val details = "RAM: %.1f GB total\\nRAM available now: %.1f GB\\nInternal storage: %.1f GB total\\nFree internal storage: %.1f GB".format(
            totalRamGb, freeRamGb, totalStorageGb, freeStorageGb
        )
        AlertDialog.Builder(this).setTitle("Phone capability check")
            .setMessage(details + "\\n\\nSend me these values so I can choose a compatible offline AI model.")
            .setPositiveButton("OK", null).show()
    }

    private fun showSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22,8,22,0) }
        val endpoint = EditText(this).apply { hint = "API endpoint"; setSingleLine(true); setText(prefs.getString("endpoint", "https://api.openai.com/v1/chat/completions")) }
        val model = EditText(this).apply { hint = "Model name"; setSingleLine(true); setText(prefs.getString("model", "gpt-4o-mini")) }
        val key = EditText(this).apply { hint = "API key"; setSingleLine(true); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setText(prefs.getString("api_key", "")) }
        box.addView(TextView(this).apply { text = "Online AI provider"; setTextColor(Color.WHITE) })
        box.addView(endpoint); box.addView(model); box.addView(key)
        box.addView(TextView(this).apply {
            text = "Offline AI: no local model is bundled yet. A compatible model must be installed after checking your phone's RAM and free storage."
            setTextColor(Color.LTGRAY); setPadding(0,16,0,4)
        })
        AlertDialog.Builder(this).setTitle("Lucky AI Settings").setView(box)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("endpoint", endpoint.text.toString().trim())
                    .putString("model", model.text.toString().trim()).putString("api_key", key.text.toString().trim()).apply()
                updateStatus()
                Toast.makeText(this, "Settings saved on this device", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun updateStatus() {
        val online = if (prefs.getString("api_key", "").isNullOrBlank()) "API KEY REQUIRED" else "CONFIGURED"
        status.text = "ONLINE ENGINE: $online  •  OFFLINE MODEL: NOT INSTALLED"
    }

    private fun sendMessage() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        input.text.clear()
        addMessage("You", prompt)
        history.put(JSONObject().put("role", "user").put("content", prompt))
        saveHistory()
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isBlank()) {
            addMessage("Lucky AI", "Online AI is not connected. Open Settings and add your provider API key. No fake answer was generated.")
            return
        }
        addMessage("Lucky AI", "Thinking...")
        val endpoint = prefs.getString("endpoint", "https://api.openai.com/v1/chat/completions").orEmpty()
        val model = prefs.getString("model", "gpt-4o-mini").orEmpty()
        Thread {
            try {
                val conn = URL(endpoint).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.connectTimeout = 20000; conn.readTimeout = 60000; conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "Bearer $key")
                val requestMessages = JSONArray()
                requestMessages.put(JSONObject().put("role", "system").put("content", "You are Lucky AI, a helpful Hindi and English personal assistant. Be accurate and concise."))
                val start = (history.length() - 20).coerceAtLeast(0)
                for (i in start until history.length()) requestMessages.put(history.getJSONObject(i))
                val body = JSONObject().put("model", model).put("messages", requestMessages).put("temperature", 0.7)
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw Exception("Provider error HTTP $code: " + response.take(300))
                val answer = JSONObject(response).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                conn.disconnect()
                runOnUiThread {
                    if (messages.childCount > 0) messages.removeViewAt(messages.childCount - 1)
                    addMessage("Lucky AI", answer)
                    history.put(JSONObject().put("role", "assistant").put("content", answer))
                    saveHistory()
                    if (::tts.isInitialized) tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "lucky-reply")
                }
            } catch (e: Exception) {
                val error = "AI connection failed: " + (e.message ?: "unknown error") + ". Check internet, endpoint, model and API key."
                runOnUiThread {
                    if (messages.childCount > 0) messages.removeViewAt(messages.childCount - 1)
                    addMessage("Lucky AI", error)
                }
            }
        }.start()
    }

    private fun startVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Lucky AI")
            }
            startActivityForResult(intent, voiceRequest)
        } catch (_: Exception) {
            Toast.makeText(this, "Speech recognition is not available on this phone", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated by Android; kept for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == voiceRequest && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) { input.setText(spoken); input.setSelection(input.text.length) }
        }
    }

    private fun addMessage(who: String, body: String) {
        messages.addView(TextView(this).apply {
            text = "$who\n$body"; textSize = 14f; setTextColor(Color.WHITE); setPadding(14,12,14,12); setBackgroundColor(panel)
        }, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = 10 })
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun restoreHistory() {
        try {
            val arr = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
            for (i in 0 until arr.length()) history.put(arr.getJSONObject(i))
        } catch (_: Exception) { prefs.edit().remove("chat_history").apply() }
    }

    private fun saveHistory() { prefs.edit().putString("chat_history", history.toString()).apply() }

    private fun clearMemory() {
        AlertDialog.Builder(this).setMessage("Delete saved chat memory on this device?")
            .setPositiveButton("Delete") { _, _ ->
                while (history.length() > 0) history.remove(history.length()-1)
                prefs.edit().remove("chat_history").apply()
                messages.removeAllViews()
                addMessage("Lucky AI", "Chat memory cleared.")
            }.setNegativeButton("Cancel", null).show()
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts.language = Locale("hi", "IN")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }

    private fun match() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

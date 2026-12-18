package ai.astra.mobile

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val bg = Color.rgb(10, 12, 18)
    private val panel = Color.rgb(22, 26, 36)
    private val accent = Color.rgb(126, 92, 255)
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var apiKey: EditText
    private lateinit var baseUrl: EditText
    private lateinit var model: EditText
    private lateinit var chat: LinearLayout
    private lateinit var prompt: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 12)
            setBackgroundColor(bg)
        }
        root.addView(TextView(this).apply {
            text = "✦  ASTRA AI"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(4, 8, 4, 18)
        })
        status = TextView(this).apply {
            text = "Connect your AI provider to begin"
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }
        root.addView(status)
        apiKey = field("API key", true); root.addView(apiKey)
        baseUrl = field("API base URL", false).apply { setText("https://api.experientiallabs.ai/v1") }; root.addView(baseUrl)
        model = field("Model ID"); root.addView(model)
        root.addView(button("Load available models") { loadModels() })
        val scroll = ScrollView(this).apply { setBackgroundColor(panel); isFillViewport = true }
        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12) }
        scroll.addView(chat)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        prompt = EditText(this).apply {
            hint = "Message ASTRA AI…"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setBackgroundColor(panel); minLines = 2; maxLines = 4; setPadding(12, 10, 12, 10)
        }
        root.addView(prompt)
        root.addView(button("Send message  ➤") { sendMessage() })
        addBubble("ASTRA AI is ready. Add your API key above.")
        setContentView(root)
    }

    private fun field(hintText: String, secret: Boolean = false) = EditText(this).apply {
        hint = hintText; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        setBackgroundColor(panel); setPadding(12, 4, 12, 4); textSize = 14f
        if (secret) inputType = 129
        layoutParams = LinearLayout.LayoutParams(-1, 52).apply { bottomMargin = 8 }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; setTextColor(Color.WHITE); setBackgroundColor(accent)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, 50).apply { bottomMargin = 8 }
    }

    private fun addBubble(text: String) {
        val bubble = TextView(this).apply {
            this.text = text; textSize = 14f; setTextColor(Color.WHITE)
            setPadding(12, 10, 12, 10); setBackgroundColor(panel)
        }
        chat.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun loadModels() {
        val key = apiKey.text.toString().trim()
        if (key.isEmpty()) { status.text = "Enter your API key first."; return }
        status.text = "Loading models…"
        worker.execute {
            try {
                val conn = URL(baseUrl.text.toString().trim().trimEnd('/') + "/models").openConnection() as HttpURLConnection
                conn.requestMethod = "GET"; conn.setRequestProperty("Authorization", "Bearer $key")
                conn.connectTimeout = 15000; conn.readTimeout = 20000
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val data = JSONObject(response).optJSONArray("data") ?: JSONArray()
                val ids = (0 until data.length()).mapNotNull { data.optJSONObject(it)?.optString("id") }.filter { it.isNotBlank() }
                runOnUiThread {
                    if (ids.isNotEmpty()) {
                        model.setText(ids.first())
                        val choices = ids.toTypedArray()
                        AlertDialog.Builder(this).setTitle("Available models").setItems(choices) { _, i -> model.setText(choices[i]) }.setPositiveButton("OK", null).show()
                        status.text = "Loaded ${ids.size} models."
                    } else status.text = "No model IDs found in provider response."
                }
                conn.disconnect()
            } catch (e: Exception) { runOnUiThread { status.text = "Could not load models: ${e.message}" } }
        }
    }

    private fun sendMessage() {
        val key = apiKey.text.toString().trim()
        val text = prompt.text.toString().trim()
        val modelId = model.text.toString().trim()
        if (key.isEmpty() || text.isEmpty() || modelId.isEmpty()) {
            status.text = "Enter API key, model ID, and a message."; return
        }
        addBubble("YOU\n$text"); prompt.setText(""); status.text = "ASTRA AI is thinking…"
        worker.execute {
            try {
                val conn = URL(baseUrl.text.toString().trim().trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.connectTimeout = 15000; conn.readTimeout = 60000
                val body = JSONObject().put("model", modelId)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", text)))
                    .put("stream", false)
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val responseStream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val response = responseStream.bufferedReader().use { it.readText() }
                if (conn.responseCode !in 200..299) throw Exception("HTTP ${conn.responseCode}: $response")
                val answer = JSONObject(response).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "Empty response")
                runOnUiThread { addBubble("ASTRA AI\n$answer"); status.text = "Connected · $modelId" }
                conn.disconnect()
            } catch (e: Exception) { runOnUiThread { status.text = "Request failed: ${e.message}" } }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}

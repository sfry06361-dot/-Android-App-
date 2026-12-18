package ai.astra.mobile

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 11, 18)
    private val surface = Color.rgb(19, 23, 34)
    private val surface2 = Color.rgb(27, 32, 46)
    private val accent = Color.rgb(133, 103, 255)
    private val muted = Color.rgb(151, 160, 180)
    private val worker = Executors.newSingleThreadExecutor()
    private val messages = JSONArray()
    private lateinit var apiKey: EditText
    private lateinit var baseUrl: EditText
    private lateinit var model: EditText
    private lateinit var settingsPanel: LinearLayout
    private lateinit var chat: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var prompt: EditText
    private lateinit var status: TextView
    private lateinit var sendButton: Button
    private lateinit var modelsButton: Button
    private var keyVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(14))
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("ASTRA AI", 23f, Color.WHITE, true))
        brand.addView(label("YOUR AI WORKSPACE", 9f, muted, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        val newChat = smallButton("＋ New chat") { clearChat() }
        header.addView(newChat)
        root.addView(header)

        val connectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        connectionHeader.addView(label("CONNECTION", 10f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        val settingsToggle = smallButton("Hide settings") {
            settingsPanel.visibility = if (settingsPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            (it as Button).text = if (settingsPanel.visibility == View.VISIBLE) "Hide settings" else "Show settings"
        }
        connectionHeader.addView(settingsToggle)
        root.addView(connectionHeader)

        settingsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(surface, 18)
        }
        apiKey = field("Paste your provider API key", true)
        val keyRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        keyRow.addView(apiKey, LinearLayout.LayoutParams(0, dp(48), 1f))
        keyRow.addView(smallButton("Show") {
            keyVisible = !keyVisible
            apiKey.inputType = if (keyVisible) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            apiKey.setSelection(apiKey.text.length)
            (it as Button).text = if (keyVisible) "Hide" else "Show"
        })
        settingsPanel.addView(keyRow)
        baseUrl = field("API base URL")
        baseUrl.setText("https://api.experientiallabs.ai/v1")
        settingsPanel.addView(baseUrl, matchWrap(8))
        val modelRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        model = field("Model ID")
        modelRow.addView(model, LinearLayout.LayoutParams(0, dp(48), 1f))
        modelsButton = smallButton("Load") { loadModels() }
        modelRow.addView(modelsButton)
        settingsPanel.addView(modelRow, matchWrap(8))
        root.addView(settingsPanel, matchWrap(10))

        status = label("●  Not connected · Add your API key", 11f, muted)
        status.setPadding(dp(2), dp(3), 0, dp(10))
        root.addView(status)

        val chatCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, 20)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val chatTitle = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        chatTitle.addView(label("Conversation", 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        chatTitle.addView(label("PRIVATE SESSION", 9f, muted, true))
        chatCard.addView(chatTitle)
        chatScroll = ScrollView(this).apply { isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(14), 0, dp(4)) }
        chatScroll.addView(chat)
        chatCard.addView(chatScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(chatCard, LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(12) })
        addWelcome()

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface2, 18)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        prompt = EditText(this).apply {
            hint = "Message ASTRA AI…"
            setTextColor(Color.WHITE); setHintTextColor(muted)
            textSize = 15f; minLines = 1; maxLines = 4
            background = null
            setPadding(dp(4), dp(5), dp(4), dp(8))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        composer.addView(prompt)
        val composerBottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        composerBottom.addView(label("Responses powered by your API provider", 9f, muted), LinearLayout.LayoutParams(0, -2, 1f))
        sendButton = button("Send  ➤") { sendMessage() }
        composerBottom.addView(sendButton)
        composer.addView(composerBottom)
        root.addView(composer, matchWrap())
        setContentView(root)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), Color.rgb(42, 47, 63))
    }
    private fun matchWrap(bottom: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { if (bottom > 0) bottomMargin = dp(bottom) }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun field(hintText: String, secret: Boolean = false) = EditText(this).apply {
        hint = hintText; setTextColor(Color.WHITE); setHintTextColor(muted)
        textSize = 13f; setSingleLine(true)
        background = null
        inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
        setPadding(dp(8), 0, dp(8), 0)
    }

    private fun smallButton(textValue: String, action: (View) -> Unit) = Button(this).apply {
        text = textValue; textSize = 11f; isAllCaps = false
        setTextColor(Color.WHITE); background = rounded(surface2, 12)
        setPadding(dp(10), 0, dp(10), 0)
        minHeight = dp(38); minimumHeight = dp(38)
        setOnClickListener { action(it) }
    }

    private fun button(textValue: String, action: () -> Unit) = Button(this).apply {
        text = textValue; textSize = 12f; isAllCaps = false
        setTextColor(Color.WHITE); background = rounded(accent, 13)
        setPadding(dp(14), 0, dp(14), 0)
        minHeight = dp(42); minimumHeight = dp(42)
        setOnClickListener { action() }
    }

    private fun addBubble(who: String, text: String, isUser: Boolean) {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, 0, 0, dp(12))
        }
        wrapper.addView(label(who.uppercase(), 9f, if (isUser) accent else muted, true))
        val bubble = TextView(this).apply {
            this.text = text; textSize = 14f; setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(if (isUser) Color.rgb(43, 39, 69) else surface2, 15)
            maxWidth = (resources.displayMetrics.widthPixels * 0.82f).toInt()
        }
        wrapper.addView(bubble)
        chat.addView(wrapper, LinearLayout.LayoutParams(-1, -2))
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addWelcome() {
        addBubble("ASTRA AI", "Welcome. Connect your API provider, choose a model, and start a conversation.", false)
    }

    private fun clearChat() {
        messages.put(JSONObject().put("role", "system").put("content", "You are ASTRA AI, a helpful AI assistant."))
        chat.removeAllViews()
        addWelcome()
        status.text = "●  New conversation"
    }

    private fun loadModels() {
        val key = apiKey.text.toString().trim()
        val base = baseUrl.text.toString().trim().trimEnd('/')
        if (key.isEmpty() || base.isEmpty()) { status.text = "●  Enter your API key and base URL first"; return }
        modelsButton.isEnabled = false
        status.text = "●  Connecting and loading models…"
        worker.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$base/models").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $key")
                    connectTimeout = 15000; readTimeout = 20000
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw Exception("HTTP $code: $response")
                val json = JSONObject(response)
                val data = json.optJSONArray("data") ?: json.optJSONArray("models") ?: JSONArray()
                val ids = (0 until data.length()).mapNotNull { i ->
                    val item = data.optJSONObject(i)
                    item?.optString("id")?.takeIf { !it.isNullOrBlank() && it != "null" }
                }
                runOnUiThread {
                    modelsButton.isEnabled = true
                    if (ids.isEmpty()) status.text = "●  Connected, but no model IDs were found"
                    else {
                        model.setText(ids.first())
                        status.text = "●  Connected · ${ids.size} models available"
                        AlertDialog.Builder(this).setTitle("Choose a model").setItems(ids.toTypedArray()) { _, index ->
                            model.setText(ids[index])
                        }.setNegativeButton("Close", null).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { modelsButton.isEnabled = true; status.text = "●  Connection error: ${e.message ?: "Unknown error"}" }
            } finally { conn?.disconnect() }
        }
    }

    private fun sendMessage() {
        val key = apiKey.text.toString().trim()
        val base = baseUrl.text.toString().trim().trimEnd('/')
        val modelId = model.text.toString().trim()
        val text = prompt.text.toString().trim()
        if (key.isEmpty() || base.isEmpty() || modelId.isEmpty() || text.isEmpty()) {
            status.text = "●  Complete the API key, base URL, model, and message"; return
        }
        if (messages.length() == 0) messages.put(JSONObject().put("role", "system").put("content", "You are ASTRA AI, a helpful AI assistant."))
        messages.put(JSONObject().put("role", "user").put("content", text))
        addBubble("YOU", text, true)
        prompt.setText("")
        sendButton.isEnabled = false
        status.text = "●  ASTRA AI is thinking…"
        worker.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$base/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; doOutput = true
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 15000; readTimeout = 60000
                }
                val body = JSONObject().put("model", modelId).put("messages", messages).put("stream", false)
                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                if (code !in 200..299) throw Exception("HTTP $code: $response")
                val answer = JSONObject(response).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "The provider returned an empty response.")
                messages.put(JSONObject().put("role", "assistant").put("content", answer))
                runOnUiThread {
                    addBubble("ASTRA AI", answer, false)
                    status.text = "●  Connected · $modelId"
                    sendButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "●  Request failed: ${e.message ?: "Unknown error"}"
                    sendButton.isEnabled = true
                }
            } finally { conn?.disconnect() }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }
}

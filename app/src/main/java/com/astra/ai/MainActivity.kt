package com.astra.ai

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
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
    private val worker = Executors.newSingleThreadExecutor()
    private val base = "https://api.experientiallabs.ai/v1"
    private var apiKey = ""
    private var selectedModel = ""
    private lateinit var keyInput: EditText
    private lateinit var modelSpinner: Spinner
    private lateinit var chatInput: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 8, 10)
        window.navigationBarColor = Color.rgb(8, 8, 10)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 18)
            setBackgroundColor(Color.rgb(8, 8, 10))
        }
        val title = TextView(this).apply {
            text = "ASTRA AI"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(title, matchWrap())
        status = TextView(this).apply {
            text = "Connect your API key to load available models."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 10, 0, 14)
        }
        root.addView(status, matchWrap())

        keyInput = EditText(this).apply {
            hint = "Paste your XPL API key"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            inputType = 129
            setSingleLine(true)
            setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(30, 30, 34))
        }
        root.addView(keyInput, matchWrap())

        val load = makeButton("Load available models")
        root.addView(load, matchWrap())
        modelSpinner = Spinner(this)
        root.addView(modelSpinner, matchWrap())

        output = TextView(this).apply {
            text = "Your conversation will appear here."
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(24, 24, 28))
        }
        val scroll = ScrollView(this)
        scroll.addView(output)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        chatInput = EditText(this).apply {
            hint = "Message ASTRA AI..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(30, 30, 34))
        }
        root.addView(chatInput, matchWrap())
        val send = makeButton("Send message")
        root.addView(send, matchWrap())

        load.setOnClickListener { loadModels() }
        send.setOnClickListener { sendMessage() }
        setContentView(root)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)

    private fun makeButton(label: String) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(74, 55, 180))
    }

    private fun loadModels() {
        apiKey = keyInput.text.toString().trim()
        if (apiKey.isBlank()) {
            status.text = "Enter your API key first."
            return
        }
        status.text = "Loading models..."
        worker.execute {
            try {
                val response = request("GET", "$base/models", null)
                val json = JSONObject(response)
                val data = json.optJSONArray("data") ?: json.optJSONArray("models") ?: JSONArray()
                val names = ArrayList<String>()
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id", item.optString("name"))
                    if (id.isNotBlank()) names.add(id)
                }
                runOnUiThread {
                    if (names.isEmpty()) status.text = "No model IDs were returned. Check the provider response."
                    else {
                        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                        modelSpinner.adapter = adapter
                        selectedModel = names.first()
                        status.text = "Loaded ${names.size} real model(s) from XPL."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Model loading failed: ${e.message}" }
            }
        }
    }

    private fun sendMessage() {
        apiKey = keyInput.text.toString().trim()
        val prompt = chatInput.text.toString().trim()
        if (apiKey.isBlank() || prompt.isBlank()) {
            status.text = "Enter your API key and a message."
            return
        }
        if (modelSpinner.selectedItem == null) {
            status.text = "Load models before sending a message."
            return
        }
        selectedModel = modelSpinner.selectedItem.toString()
        chatInput.setText("")
        output.text = "You: $prompt\n\nASTRA AI: Thinking..."
        status.text = "Sending request to XPL..."
        worker.execute {
            try {
                val body = JSONObject()
                    .put("model", selectedModel)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                val response = request("POST", "$base/chat/completions", body)
                val json = JSONObject(response)
                val choices = json.optJSONArray("choices")
                val answer = choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                    ?: "The provider returned a response, but no message content was found."
                runOnUiThread {
                    output.text = "You: $prompt\n\nASTRA AI: $answer"
                    status.text = "Response received."
                }
            } catch (e: Exception) {
                runOnUiThread {
                    output.text = "Request failed: ${e.message}"
                    status.text = "Check your API key, model access, and internet connection."
                }
            }
        }
    }

    private fun request(method: String, endpoint: String, body: JSONObject?): String {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20000
            readTimeout = 30000
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (body != null) doOutput = true
        }
        try {
            if (body != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
            return text
        } finally {
            connection.disconnect()
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}

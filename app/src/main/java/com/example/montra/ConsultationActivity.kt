package com.example.montra

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ConsultationActivity : AppCompatActivity() {

    private lateinit var rvChat: RecyclerView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: ImageButton
    private lateinit var progressBar: ProgressBar

    private val chatList = ArrayList<ChatMessage>()
    private lateinit var adapter: ChatAdapter

    private val apiKey = ""
    private val generativeModel = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = apiKey
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_consultation)

        rvChat = findViewById(R.id.rvChat)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)
        progressBar = findViewById(R.id.progressBar)

        adapter = ChatAdapter(chatList)
        rvChat.layoutManager = LinearLayoutManager(this)
        rvChat.adapter = adapter

        addMessage("Halo! Saya Montra. Mau target nabung apa hari ini? Ceritakan rencanamu!", false)

        btnSend.setOnClickListener {
            val question = etMessage.text.toString().trim()
            if (question.isNotEmpty()) {
                sendMessageToAi(question)
                etMessage.text.clear()
            }
        }
    }

    private fun addMessage(message: String, isUser: Boolean) {
        chatList.add(ChatMessage(message, isUser))
        adapter.notifyItemInserted(chatList.size - 1)
        rvChat.scrollToPosition(chatList.size - 1)
    }

    private fun sendMessageToAi(question: String) {
        addMessage(question, true)

        progressBar.visibility = View.VISIBLE
        btnSend.isEnabled = false

        val finalPrompt = """
            Kamu adalah konsultan keuangan pribadi yang bijak, ramah, dan solutif.
            User bertanya: "$question"
            
            Berikan jawaban yang:
            1. Praktis dan ada hitungan angkanya (jika relevan).
            2. Gunakan bahasa Indonesia yang santai tapi sopan.
            3. Berikan list langkah konkrit (To-Do List).
            4. Jangan terlalu panjang, ringkas saja.
            
            Contoh jika user ingin nabung 2 juta dalam 3 bulan:
            Berikan rincian berapa harus nabung per bulan, per hari, dan tips hemat kopi/makan.
        """.trimIndent()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = generativeModel.generateContent(finalPrompt)
                val aiReply = response.text ?: "Maaf, saya tidak bisa memberikan saran saat ini."

                withContext(Dispatchers.Main) {
                    addMessage(aiReply, false)
                    progressBar.visibility = View.GONE
                    btnSend.isEnabled = true
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    addMessage("Error: ${e.message}", false)
                    progressBar.visibility = View.GONE
                    btnSend.isEnabled = true
                }
            }
        }
    }
}
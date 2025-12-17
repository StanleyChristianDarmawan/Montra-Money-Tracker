package com.example.montra

import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class ChatMessage(
    val message: String,
    val isUser: Boolean
)

class ChatAdapter(private val chatList: ArrayList<ChatMessage>) :
    RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    class ChatViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val layout: LinearLayout = view.findViewById(R.id.chatLayout)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_chat, parent, false)
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val chat = chatList[position]
        holder.tvMessage.text = chat.message

        val roundedCorner = 16 * holder.itemView.context.resources.displayMetrics.density

        val params = holder.tvMessage.layoutParams as ViewGroup.MarginLayoutParams

        if (chat.isUser) {
            holder.layout.gravity = Gravity.END
            holder.tvMessage.setBackgroundColor(Color.parseColor("#673AB7"))
            holder.tvMessage.setTextColor(Color.WHITE)
            params.setMargins(100, 8, 0, 8)
        } else {
            holder.layout.gravity = Gravity.START
            holder.tvMessage.setBackgroundColor(Color.parseColor("#333333"))
            holder.tvMessage.setTextColor(Color.WHITE)
            params.setMargins(0, 8, 100, 8)
        }
        holder.tvMessage.setPadding(30, 20, 30, 20)
    }

    override fun getItemCount() = chatList.size
}
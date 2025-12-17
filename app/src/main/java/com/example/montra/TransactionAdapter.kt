package com.example.montra

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.NumberFormat
import java.util.Locale

class TransactionAdapter(
    private val transactionList: List<Transaction>,
    private val onLongClick: (Transaction) -> Unit,
    private val onClick: (Transaction) -> Unit
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    class TransactionViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTitle: TextView = itemView.findViewById(R.id.tvTransactionTitle)
        val tvDate: TextView = itemView.findViewById(R.id.tvTransactionDate)
        val tvAmount: TextView = itemView.findViewById(R.id.tvTransactionAmount)
        val imgIcon: android.widget.ImageView = itemView.findViewById(R.id.imgIconCategory)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun getItemCount(): Int {
        return transactionList.size
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val currentItem = transactionList[position]

        holder.tvTitle.text = currentItem.title
        holder.tvDate.text = currentItem.date

        val formatRupiah = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
        val formattedAmount = formatRupiah.format(currentItem.amount)

        if (currentItem.isExpense) {
            holder.tvAmount.text = "- $formattedAmount"
            holder.tvAmount.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.colorExpense))
        } else {
            holder.tvAmount.text = "+ $formattedAmount"
            holder.tvAmount.setTextColor(ContextCompat.getColor(holder.itemView.context, R.color.colorIncome))
        }

        val iconRes = when (currentItem.category) {
            "Makanan" -> R.drawable.ic_cat_food
            "Transport" -> R.drawable.ic_cat_transport
            "Belanja" -> R.drawable.ic_cat_shopping
            "Gaji" -> R.drawable.ic_cat_salary
            else -> R.drawable.ic_cat_other
        }

        holder.imgIcon.setImageResource(iconRes)
        holder.itemView.setOnLongClickListener {
            onLongClick(currentItem)
            true
        }

        holder.itemView.setOnClickListener {
            onClick(currentItem)
        }
    }
}
package com.example.montra

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var tvTotalIncome: TextView
    private lateinit var tvTotalExpense: TextView
    private lateinit var layoutEmptyState: LinearLayout

    private lateinit var adapter: TransactionAdapter
    private var transactionList = mutableListOf<Transaction>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val btnConsultation = findViewById<View>(R.id.btnConsultation)

        btnConsultation.setOnClickListener {
            val intent = Intent(this, ConsultationActivity::class.java)
            startActivity(intent)
        }


        recyclerView = findViewById(R.id.recyclerView)
        tvTotalIncome = findViewById(R.id.tvTotalIncome)
        tvTotalExpense = findViewById(R.id.tvTotalExpense)
        layoutEmptyState = findViewById(R.id.layoutEmptyState)
        val fabAdd = findViewById<FloatingActionButton>(R.id.fabAdd)
        val btnNavHome = findViewById<ImageView>(R.id.btnNavHome)
        val btnNavChart = findViewById<ImageView>(R.id.btnNavChart)

        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = TransactionAdapter(
            transactionList,
            onLongClick = { transaction -> showDeleteDialog(transaction) },
            onClick = { transaction ->
                val intent = Intent(this, AddTransactionActivity::class.java)
                intent.putExtra("id", transaction.id)
                intent.putExtra("title", transaction.title)
                intent.putExtra("amount", transaction.amount)
                intent.putExtra("isExpense", transaction.isExpense)
                intent.putExtra("date", transaction.date)
                intent.putExtra("category", transaction.category)
                startActivity(intent)
            }
        )
        recyclerView.adapter = adapter

        setupSwipeToDelete()

        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddTransactionActivity::class.java))
        }


        btnNavHome.setOnClickListener {
            recyclerView.smoothScrollToPosition(0)
            Toast.makeText(this, "Halaman Utama", Toast.LENGTH_SHORT).show()
        }

        btnNavChart.setOnClickListener {
            val intent = Intent(this, StatsActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        loadDataFromDatabase()
    }

    private fun loadDataFromDatabase() {
        val db = AppDatabase.getDatabase(this)
        val newData = db.transactionDao().getAll()

        transactionList.clear()
        transactionList.addAll(newData)
        adapter.notifyDataSetChanged()

        if (transactionList.isEmpty()) {
            layoutEmptyState.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            layoutEmptyState.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
        }

        var totalIncome = 0.0
        var totalExpense = 0.0

        for (item in transactionList) {
            if (item.isExpense) {
                totalExpense += item.amount
            } else {
                totalIncome += item.amount
            }
        }

        val formatRupiah = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
        tvTotalIncome.text = formatRupiah.format(totalIncome)
        tvTotalExpense.text = formatRupiah.format(totalExpense)
    }

    private fun setupSwipeToDelete() {
        val deleteIcon = ContextCompat.getDrawable(this, R.drawable.ic_delete)
        val background = ColorDrawable(Color.parseColor("#E53935"))

        val itemTouchHelperCallback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(r: RecyclerView, vh: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val transactionToDelete = transactionList[position]

                val builder = AlertDialog.Builder(this@MainActivity)
                builder.setTitle("Hapus Transaksi")
                builder.setMessage("Apakah Anda yakin ingin menghapus '${transactionToDelete.title}'?")
                builder.setCancelable(false)

                builder.setPositiveButton("Hapus") { dialog, _ ->
                    deleteTransaction(transactionToDelete)
                    dialog.dismiss()
                }

                builder.setNegativeButton("Batal") { dialog, _ ->
                    adapter.notifyItemChanged(position)
                    dialog.dismiss()
                }

                builder.show()
            }

            override fun onChildDraw(c: Canvas, r: RecyclerView, vh: RecyclerView.ViewHolder, dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean) {
                val itemView = vh.itemView
                val iconMargin = (itemView.height - deleteIcon!!.intrinsicHeight) / 2

                if (dX > 0) {
                    background.setBounds(itemView.left, itemView.top, itemView.left + dX.toInt(), itemView.bottom)
                    deleteIcon.setBounds(itemView.left + iconMargin, itemView.top + iconMargin, itemView.left + iconMargin + deleteIcon.intrinsicWidth, itemView.bottom - iconMargin)
                } else {
                    background.setBounds(itemView.right + dX.toInt(), itemView.top, itemView.right, itemView.bottom)
                    deleteIcon.setBounds(itemView.right - iconMargin - deleteIcon.intrinsicWidth, itemView.top + iconMargin, itemView.right - iconMargin, itemView.bottom - iconMargin)
                }

                background.draw(c)
                deleteIcon.draw(c)

                super.onChildDraw(c, r, vh, dX, dY, actionState, isCurrentlyActive)
            }
        }

        val itemTouchHelper = ItemTouchHelper(itemTouchHelperCallback)
        itemTouchHelper.attachToRecyclerView(recyclerView)
    }

    private fun deleteTransaction(transaction: Transaction) {
        val db = AppDatabase.getDatabase(this)
        db.transactionDao().delete(transaction)
        Toast.makeText(this, "Data berhasil dihapus", Toast.LENGTH_SHORT).show()
        loadDataFromDatabase()
    }

    private fun showDeleteDialog(transaction: Transaction) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Hapus Transaksi")
        builder.setMessage("Hapus ${transaction.title}?")
        builder.setPositiveButton("Hapus") { _, _ -> deleteTransaction(transaction) }
        builder.setNegativeButton("Batal") { dialog, _ -> dialog.dismiss() }
        builder.show()
    }
}
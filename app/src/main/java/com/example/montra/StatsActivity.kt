package com.example.montra

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.utils.ColorTemplate
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.io.InputStreamReader
import android.content.ContentValues
import android.provider.MediaStore
import java.io.OutputStream

class StatsActivity : AppCompatActivity() {

    private lateinit var pieChart: PieChart
    private lateinit var tvEmptyChart: TextView
    private lateinit var btnExport: ImageButton
    private lateinit var btnImport: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stats)

        pieChart = findViewById(R.id.pieChart)
        tvEmptyChart = findViewById(R.id.tvEmptyChart)
        btnExport = findViewById(R.id.btnExport)
        btnImport = findViewById(R.id.btnImport)

        val btnNavHome = findViewById<ImageView>(R.id.btnNavHome)
        val fabAdd = findViewById<FloatingActionButton>(R.id.fabAdd)

        btnNavHome.setOnClickListener { finish() }
        fabAdd.setOnClickListener { startActivity(Intent(this, AddTransactionActivity::class.java)) }

        btnExport.setOnClickListener { exportDataToCSV() }

        val filePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                importDataFromCSV(uri)
            }
        }

        btnImport.setOnClickListener {
            filePicker.launch("text/*")
        }
    }

    override fun onResume() {
        super.onResume()
        loadDataAndShowChart()
    }

    private fun importDataFromCSV(uri: Uri) {
        Toast.makeText(this, "Sedang membaca file...", Toast.LENGTH_SHORT).show()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val inputStream = contentResolver.openInputStream(uri)
                val reader = BufferedReader(InputStreamReader(inputStream))
                val lines = reader.readLines()

                if (lines.size <= 1) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@StatsActivity, "File kosong atau format salah", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val db = AppDatabase.getDatabase(this@StatsActivity)
                var successCount = 0

                for (i in 1 until lines.size) {
                    val row = lines[i]
                    val parts = row.split(",")

                    if (parts.size >= 6) {
                        val date = parts[1]
                        val title = parts[2]
                        val category = parts[3]
                        val typeStr = parts[4]
                        val amount = parts[5].toDoubleOrNull() ?: 0.0
                        val location = if (parts.size > 6) parts[6] else ""

                        val isExpense = typeStr.equals("Pengeluaran", ignoreCase = true)

                        val transaction = Transaction(
                            id = 0,
                            title = title,
                            amount = amount,
                            date = date,
                            category = category,
                            isExpense = isExpense,
                            location = location
                        )
                        db.transactionDao().insert(transaction)
                        successCount++
                    }
                }

                reader.close()
                inputStream?.close()

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StatsActivity, "Berhasil import $successCount transaksi!", Toast.LENGTH_LONG).show()
                    loadDataAndShowChart()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StatsActivity, "Gagal Import: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun exportDataToCSV() {
        Toast.makeText(this, "Sedang mengekspor...", Toast.LENGTH_SHORT).show()

        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@StatsActivity)
            val allTransactions = db.transactionDao().getAll()

            if (allTransactions.isEmpty()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StatsActivity, "Data kosong!", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            val csvHeader = "ID,Tanggal,Judul,Kategori,Tipe,Jumlah,Lokasi\n"
            val sb = StringBuilder()
            sb.append(csvHeader)

            for (trx in allTransactions) {
                val tipe = if (trx.isExpense) "Pengeluaran" else "Pemasukan"
                val cleanTitle = trx.title.replace(",", " ")
                val cleanLoc = trx.location.replace(",", " ")

                val line = "${trx.id},${trx.date},$cleanTitle,${trx.category},$tipe,${trx.amount},$cleanLoc\n"
                sb.append(line)
            }

            try {
                val fileName = "Montra_Backup_${System.currentTimeMillis()}.csv"

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }

                val resolver = contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

                if (uri != null) {
                    val outputStream: OutputStream? = resolver.openOutputStream(uri)
                    outputStream?.use { stream ->
                        stream.write(sb.toString().toByteArray())
                    }

                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@StatsActivity, "Sukses! Cek folder Download.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    throw IOException("Gagal membuat file MediaStore")
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StatsActivity, "Gagal export: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadDataAndShowChart() {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@StatsActivity)
            val allTransactions = db.transactionDao().getAll()
            val expenseList = allTransactions.filter { it.isExpense }

            withContext(Dispatchers.Main) {
                if (expenseList.isEmpty()) {
                    pieChart.visibility = View.GONE
                    tvEmptyChart.visibility = View.VISIBLE
                } else {
                    pieChart.visibility = View.VISIBLE
                    tvEmptyChart.visibility = View.GONE
                    setupPieChart(expenseList)
                }
            }
        }
    }

    private fun setupPieChart(transactions: List<Transaction>) {
        val categoryMap = HashMap<String, Double>()
        for (item in transactions) {
            val currentTotal = categoryMap.getOrDefault(item.category, 0.0)
            categoryMap[item.category] = currentTotal + item.amount
        }

        val entries = ArrayList<PieEntry>()
        for ((category, amount) in categoryMap) {
            entries.add(PieEntry(amount.toFloat(), category))
        }

        val dataSet = PieDataSet(entries, "Kategori")
        dataSet.colors = ColorTemplate.MATERIAL_COLORS.toList()
        dataSet.valueTextSize = 14f
        dataSet.valueTextColor = Color.WHITE

        val data = PieData(dataSet)
        pieChart.data = data

        pieChart.setEntryLabelColor(Color.WHITE)
        pieChart.legend.textColor = Color.WHITE
        pieChart.isDrawHoleEnabled = true
        pieChart.setHoleColor(Color.parseColor("#121212"))
        pieChart.setCenterTextColor(Color.WHITE)
        pieChart.description.isEnabled = false
        pieChart.animateY(1000)
        pieChart.invalidate()
    }
}
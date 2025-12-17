package com.example.montra

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AddTransactionActivity : AppCompatActivity() {

    private var transactionId = 0
    private val categories = arrayOf("Makanan", "Transport", "Belanja", "Gaji", "Lainnya")

    private lateinit var etTitle: TextInputEditText
    private lateinit var etAmount: TextInputEditText
    private lateinit var etDate: TextInputEditText
    private lateinit var etLocation: TextInputEditText
    private lateinit var spinnerCategory: Spinner
    private lateinit var radioGroup: RadioGroup
    private lateinit var rbExpense: android.widget.RadioButton
    private lateinit var rbIncome: android.widget.RadioButton

    private lateinit var ivReceipt: ImageView
    private lateinit var btnCamera: Button
    private lateinit var btnScanAI: Button
    private var selectedImageUri: Uri? = null

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val apiKey = ""
    private val generativeModel = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = apiKey
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_transaction)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        etTitle = findViewById(R.id.etTitle)
        etAmount = findViewById(R.id.etAmount)
        etDate = findViewById(R.id.etDate)
        etLocation = findViewById(R.id.etLocation)
        spinnerCategory = findViewById(R.id.spinnerCategory)
        radioGroup = findViewById(R.id.radioGroupType)
        rbExpense = findViewById(R.id.rbExpense)
        rbIncome = findViewById(R.id.rbIncome)
        val btnSave = findViewById<Button>(R.id.btnSave)
        ivReceipt = findViewById(R.id.ivReceipt)
        btnCamera = findViewById(R.id.btnCamera)
        btnScanAI = findViewById(R.id.btnScanAI)

        val adapter = ArrayAdapter(this, R.layout.spinner_item_bold, categories)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = adapter

        checkLocationPermissionAndGet()

        val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                selectedImageUri = uri
                ivReceipt.setImageURI(uri)
                ivReceipt.scaleType = ImageView.ScaleType.CENTER_INSIDE
                btnScanAI.isEnabled = true
                btnScanAI.text = "Scan Struk Belanja"
            }
        }

        btnCamera.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        btnScanAI.setOnClickListener {
            if (selectedImageUri != null) analyzeReceipt(selectedImageUri!!)
        }

        val calendar = Calendar.getInstance()
        fun updateDateInView() {
            val myFormat = "dd MMM yyyy"
            val sdf = SimpleDateFormat(myFormat, Locale.getDefault())
            etDate.setText(sdf.format(calendar.time))
        }

        etDate.setOnClickListener {
            DatePickerDialog(this, { _, year, month, day ->
                calendar.set(Calendar.YEAR, year)
                calendar.set(Calendar.MONTH, month)
                calendar.set(Calendar.DAY_OF_MONTH, day)
                updateDateInView()
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        if (intent.hasExtra("id")) {
            transactionId = intent.getIntExtra("id", 0)
            etTitle.setText(intent.getStringExtra("title"))
            etAmount.setText(intent.getDoubleExtra("amount", 0.0).toInt().toString())
            etDate.setText(intent.getStringExtra("date"))
            etLocation.setText(intent.getStringExtra("location"))

            val oldCat = intent.getStringExtra("category")
            val pos = categories.indexOf(oldCat)
            if (pos >= 0) spinnerCategory.setSelection(pos)

            if (intent.getBooleanExtra("isExpense", true)) rbExpense.isChecked = true else rbIncome.isChecked = true
            btnSave.text = "UPDATE DATA"
        } else {
            updateDateInView()
        }

        btnSave.setOnClickListener {
            val title = etTitle.text.toString()
            val amountStr = etAmount.text.toString()
            val dateStr = etDate.text.toString()
            val locStr = etLocation.text.toString()

            if (title.isEmpty() || amountStr.isEmpty()) {
                Toast.makeText(this, "Isi data dulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val amount = amountStr.toDouble()
            val isExpense = radioGroup.checkedRadioButtonId == R.id.rbExpense
            val selectedCategory = spinnerCategory.selectedItem.toString()

            lifecycleScope.launch(Dispatchers.IO) {
                val db = AppDatabase.getDatabase(this@AddTransactionActivity)
                val transaction = Transaction(
                    id = transactionId,
                    title = title,
                    amount = amount,
                    date = dateStr,
                    category = selectedCategory,
                    isExpense = isExpense,
                    location = locStr
                )

                if (transactionId == 0) db.transactionDao().insert(transaction)
                else db.transactionDao().update(transaction)

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddTransactionActivity, "Tersimpan!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }

    private fun checkLocationPermissionAndGet() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                100
            )
            return
        }

        etLocation.setText("Mengambil koordinat...")

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                val latLongString = "${location.latitude}, ${location.longitude}"
                etLocation.setText(latLongString)

                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val geocoder = Geocoder(this@AddTransactionActivity, Locale.getDefault())
                        val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)

                        if (!addresses.isNullOrEmpty()) {
                            val address = addresses[0]
                            val placeName = address.featureName ?: ""
                            val fullAddress = address.getAddressLine(0) ?: ""

                            withContext(Dispatchers.Main) {
                                autoSetCategory(placeName, fullAddress)
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("GeoError", "Gagal geocoding: ${e.message}")
                    }
                }
            } else {
                etLocation.setText("GPS tidak terdeteksi")
            }
        }
    }

    private fun autoSetCategory(place: String, fullAddress: String) {
        val lowerPlace = place.lowercase()
        val lowerAddr = fullAddress.lowercase()

        var detectedCategory = ""

        if (lowerPlace.contains("resto") || lowerPlace.contains("cafe") ||
            lowerPlace.contains("warung") || lowerPlace.contains("makan") ||
            lowerPlace.contains("coffee") || lowerPlace.contains("kitchen") ||
            lowerAddr.contains("restaurant")) {
            detectedCategory = "Makanan"
        }
        else if (lowerPlace.contains("mart") || lowerPlace.contains("mall") ||
            lowerPlace.contains("market") || lowerPlace.contains("toko")) {
            detectedCategory = "Belanja"
        }

        if (detectedCategory.isNotEmpty()) {
            val pos = categories.indexOf(detectedCategory)
            if (pos >= 0) {
                spinnerCategory.setSelection(pos)
                Toast.makeText(this, "Kategori otomatis: $detectedCategory", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            checkLocationPermissionAndGet()
        }
    }

    private fun analyzeReceipt(uri: Uri) {
        Toast.makeText(this, "Sedang menganalisa...", Toast.LENGTH_SHORT).show()
        btnScanAI.isEnabled = false
        btnScanAI.text = "Loading..."
        btnCamera.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val bitmap = uriToBitmap(uri)
                val prompt = """
                    Analisa struk ini. Return JSON:
                    { "title": "Nama Toko", "amount": 10000, "date": "16 Dec 2025", "category": "Makanan" }
                    Pilih kategori: Makanan, Transport, Belanja, Gaji, Lainnya.
                """.trimIndent()

                val response = generativeModel.generateContent(content { image(bitmap); text(prompt) })
                val text = response.text

                withContext(Dispatchers.Main) {
                    if (text != null) parseAiResponse(text)
                    else Toast.makeText(this@AddTransactionActivity, "Gagal", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { Toast.makeText(this@AddTransactionActivity, "Error AI", Toast.LENGTH_SHORT).show() }
            } finally {
                withContext(Dispatchers.Main) {
                    btnScanAI.isEnabled = true
                    btnScanAI.text = "Scan Struk Belanja"
                    btnCamera.isEnabled = true
                }
            }
        }
    }

    private fun parseAiResponse(jsonString: String) {
        try {
            val start = jsonString.indexOf("{")
            val end = jsonString.lastIndexOf("}")
            if (start != -1 && end != -1) {
                val json = JSONObject(jsonString.substring(start, end + 1))
                etTitle.setText(json.optString("title"))
                etAmount.setText(json.optDouble("amount").toInt().toString())
                etDate.setText(json.optString("date"))

                val cat = json.optString("category")
                val pos = categories.indexOf(cat)
                if (pos >= 0) spinnerCategory.setSelection(pos)

                Toast.makeText(this, "Sukses Scan!", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) { }
    }

    private fun uriToBitmap(uri: Uri): Bitmap {
        val stream: InputStream? = contentResolver.openInputStream(uri)
        return BitmapFactory.decodeStream(stream)
    }
}
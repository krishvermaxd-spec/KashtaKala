package com.example.kashtakala

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.FileProvider
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var etPrompt: EditText
    private lateinit var spinnerMaterial: Spinner
    private lateinit var spinnerStyle: Spinner
    private lateinit var spinnerRoom: Spinner
    private lateinit var spinnerBudget: Spinner
    private lateinit var btnGenerate: Button
    private lateinit var btnSave: Button
    private lateinit var btnShare: Button
    private lateinit var btnGallery: Button
    private lateinit var ivResult: ImageView
    private lateinit var tvAiBadge: TextView
    private lateinit var tvResultDesc: TextView
    private lateinit var cardResult: CardView
    private lateinit var cardPlaceholder: CardView
    private lateinit var llVariations: LinearLayout
    private lateinit var hsvVariations: HorizontalScrollView
    private lateinit var tvVariationsLabel: TextView

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val materials = listOf("Teak wood", "Plywood", "MDF", "Sheesham", "Bamboo")
    private val styles    = listOf("Minimal", "Classic", "Royal", "Industrial", "Rustic")
    private val rooms     = listOf("Medium room", "Small room", "Large room")
    private val budgets   = listOf("₹20k – 50k", "₹50k – 1L", "₹1L – 2L", "₹2L+")
    private val variationStyles = listOf("Minimal", "Classic", "Royal")

    private var isGenerating    = false
    private var lastDescription = ""
    private var lastPrompt      = ""

    data class DesignVariation(
        val style: String,
        var description: String = "",
        var bitmap: Bitmap? = null,
        var isLoading: Boolean = true
    )

    private val variations = mutableListOf<DesignVariation>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupSpinners()
        setupListeners()
    }

    private fun bindViews() {
        etPrompt          = findViewById(R.id.et_prompt)
        spinnerMaterial   = findViewById(R.id.spinner_material)
        spinnerStyle      = findViewById(R.id.spinner_style)
        spinnerRoom       = findViewById(R.id.spinner_room)
        spinnerBudget     = findViewById(R.id.spinner_budget)
        btnGenerate       = findViewById(R.id.btn_generate)
        btnSave           = findViewById(R.id.btn_save)
        btnShare          = findViewById(R.id.btn_share)
        btnGallery        = findViewById(R.id.btn_gallery)
        ivResult          = findViewById(R.id.iv_result)
        tvAiBadge         = findViewById(R.id.tv_ai_badge)
        tvResultDesc      = findViewById(R.id.tv_result_desc)
        cardResult        = findViewById(R.id.card_result)
        cardPlaceholder   = findViewById(R.id.card_placeholder)
        llVariations      = findViewById(R.id.ll_variations)
        hsvVariations     = findViewById(R.id.hsv_variations)
        tvVariationsLabel = findViewById(R.id.tv_variations_label)
    }

    private fun setupSpinners() {
        spinnerMaterial.adapter = makeAdapter(materials)
        spinnerStyle.adapter    = makeAdapter(styles)
        spinnerRoom.adapter     = makeAdapter(rooms)
        spinnerBudget.adapter   = makeAdapter(budgets)
    }

    private fun makeAdapter(items: List<String>): ArrayAdapter<String> {
        return ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
            .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun setupListeners() {
        btnGenerate.setOnClickListener { onGenerateTapped() }
        btnSave.setOnClickListener { saveDesign() }
        btnShare.setOnClickListener { shareDesign() }
        btnGallery.setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
    }

    private fun onGenerateTapped() {
        val prompt = etPrompt.text.toString().trim()
        if (prompt.isEmpty()) {
            etPrompt.error = "Please describe the furniture first"
            etPrompt.requestFocus()
            return
        }
        if (isGenerating) return
        lastPrompt = prompt
        isGenerating = true
        btnGenerate.isEnabled = false
        btnGenerate.text = "Generating…"
        btnSave.isEnabled = false
        btnShare.isEnabled = false
        cardPlaceholder.visibility = View.GONE
        cardResult.visibility = View.GONE
        tvVariationsLabel.visibility = View.GONE
        hsvVariations.visibility = View.GONE
        llVariations.removeAllViews()
        variations.clear()

        variationStyles.forEachIndexed { index, style ->
            variations.add(DesignVariation(style))
            addVariationCard(index, style)
        }

        tvVariationsLabel.visibility = View.VISIBLE
        hsvVariations.visibility = View.VISIBLE

        scope.launch {
            variationStyles.forEachIndexed { index, style ->
                launch {
                    try {
                        val desc = withContext(Dispatchers.IO) {
                            fetchDescription(buildPrompt(prompt, style))
                        }
                        variations[index].description = desc
                        variations[index].isLoading = false
                        updateVariationCard(index)

                        val bmp = withContext(Dispatchers.IO) {
                            loadImage(prompt, style)
                        }
                        variations[index].bitmap = bmp
                        updateVariationCard(index)

                    } catch (e: Exception) {
                        variations[index].description = "Could not load this variation."
                        variations[index].isLoading = false
                        updateVariationCard(index)
                    }
                }
            }
        }.invokeOnCompletion {
            scope.launch {
                isGenerating = false
                btnGenerate.isEnabled = true
                btnGenerate.text = "Generate Designs"
            }
        }
    }

    private fun addVariationCard(index: Int, style: String) {
        val dp = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 16f * dp
            cardElevation = 0f
            setCardBackgroundColor(0xFFFFFFFF.toInt())
            val lp = LinearLayout.LayoutParams(
                (220 * dp).toInt(),
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins(0, 0, (8 * dp).toInt(), 0)
            layoutParams = lp
            tag = "card_$index"
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val imageView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (140 * dp).toInt()
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFFEAF3DE.toInt())
            setImageResource(android.R.drawable.ic_menu_gallery)
            tag = "img_$index"
            val pulse = android.animation.ObjectAnimator.ofFloat(this, "alpha", 1f, 0.3f).apply {
                duration = 800
                repeatMode = android.animation.ValueAnimator.REVERSE
                repeatCount = android.animation.ValueAnimator.INFINITE
            }
            pulse.start()
            setTag(R.id.btn_generate, pulse)
        }

        val styleLabel = TextView(this).apply {
            text = style
            textSize = 11f
            setTextColor(0xFF3B6D11.toInt())
            val pad = (10 * dp).toInt()
            setPadding(pad, pad, pad, 4)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val descText = TextView(this).apply {
            text = "Loading…"
            textSize = 11f
            setTextColor(0xFF639922.toInt())
            val pad = (10 * dp).toInt()
            setPadding(pad, 0, pad, pad)
            maxLines = 4
            ellipsize = android.text.TextUtils.TruncateAt.END
            tag = "desc_$index"
        }

        inner.addView(imageView)
        inner.addView(styleLabel)
        inner.addView(descText)
        card.addView(inner)
        card.setOnClickListener { selectVariation(index) }
        llVariations.addView(card)
    }

    private fun updateVariationCard(index: Int) {
        val imgView = llVariations.findViewWithTag<ImageView>("img_$index") ?: return
        val descView = llVariations.findViewWithTag<TextView>("desc_$index") ?: return
        val v = variations[index]
        descView.text = if (v.isLoading) "Loading…" else v.description
        if (v.bitmap != null) {
            val pulse = imgView.getTag(R.id.btn_generate) as? android.animation.ObjectAnimator
            pulse?.cancel()
            imgView.alpha = 1f
            imgView.setImageBitmap(v.bitmap)
        }
    }

    private fun selectVariation(index: Int) {
        val v = variations[index]
        lastDescription = v.description
        tvResultDesc.text = v.description
        if (v.bitmap != null) {
            ivResult.setImageBitmap(v.bitmap)
        } else {
            ivResult.setImageResource(android.R.drawable.ic_menu_gallery)
        }
        tvAiBadge.visibility = View.VISIBLE
        cardResult.visibility = View.VISIBLE
        btnSave.isEnabled = true
        btnShare.isEnabled = true

        for (i in variationStyles.indices) {
            val card = llVariations.findViewWithTag<CardView>("card_$i")
            if (i == index) {
                card?.setCardBackgroundColor(0xFFE0F0D0.toInt())
            } else {
                card?.setCardBackgroundColor(0xFFFFFFFF.toInt())
            }
        }
    }

    private fun buildPrompt(userText: String, style: String): String {
        return "Design a $style furniture for a ${spinnerRoom.selectedItem}. " +
                "Description: $userText. Material: ${spinnerMaterial.selectedItem}. " +
                "Budget: ${spinnerBudget.selectedItem}. Keep it practical for Indian carpenters."
    }

    private fun fetchDescription(prompt: String): String {
        val apiKey = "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"
        val url = java.net.URL("https://api.groq.com/openai/v1/chat/completions")
        val safePrompt = prompt.replace("\"", "'")
        val body = "{\"model\":\"llama-3.3-70b-versatile\",\"max_tokens\":120,\"messages\":[{\"role\":\"system\",\"content\":\"You are a furniture design assistant for Indian carpenters.\"},{\"role\":\"user\",\"content\":\"$safePrompt Respond with 2-3 practical sentences.\"}]}"

        val conn = url.openConnection() as java.net.HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Authorization", "Bearer $apiKey")
        conn.doOutput = true
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        conn.outputStream.use { it.write(body.toByteArray()) }

        val code = conn.responseCode
        val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
            .bufferedReader().readText()
        conn.disconnect()

        if (code !in 200..299) throw Exception("API error $code")

        val contentStart = response.indexOf("\"content\":\"") + 11
        val contentEnd = response.indexOf("\"", contentStart)
        if (contentStart < 11 || contentEnd < 0) throw Exception("Bad response format")
        return response.substring(contentStart, contentEnd).replace("\\n", "\n")
    }

    private fun loadImage(prompt: String, style: String): Bitmap? {
        return try {
            val material = spinnerMaterial.selectedItem.toString()
            val fullPrompt = "$style furniture $prompt made of $material, professional product photo, white background, high quality"
            val encoded = java.net.URLEncoder.encode(fullPrompt, "UTF-8")
            val imageUrl = "https://image.pollinations.ai/prompt/$encoded?width=400&height=300&nologo=true&seed=${System.currentTimeMillis()}"
            val conn = java.net.URL(imageUrl).openConnection() as java.net.HttpURLConnection
            conn.doInput = true
            conn.connectTimeout = 30000
            conn.readTimeout = 90000
            conn.connect()
            BitmapFactory.decodeStream(conn.inputStream)
        } catch (e: Exception) {
            null
        }
    }

    private fun saveDesign() {
        if (lastDescription.isEmpty()) return
        val prefs = getSharedPreferences("kashtakala", Context.MODE_PRIVATE)
        val json  = prefs.getString("saved_designs", "[]")
        val array = JSONArray(json)
        val obj   = JSONObject()
        obj.put("prompt", lastPrompt)
        obj.put("description", lastDescription)
        obj.put("timestamp", System.currentTimeMillis())
        array.put(obj)
        prefs.edit().putString("saved_designs", array.toString()).apply()
        showSnackbar("Design saved to gallery ✓")
    }

    private fun shareDesign() {
        if (lastDescription.isEmpty()) return

        val shareText = "*KashtaKala - Furniture Design*\n\n" +
                etPrompt.text.toString().trim() + "\n\n" +
                "*Design Details:*\n" +
                lastDescription + "\n\n" +
                "Material: ${spinnerMaterial.selectedItem}\n" +
                "Room: ${spinnerRoom.selectedItem}\n" +
                "Budget: ${spinnerBudget.selectedItem}\n\n" +
                "_Generated by KashtaKala AI_"

        val bitmap = (ivResult.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
        if (bitmap != null) {
            try {
                val file = java.io.File(cacheDir, "kashtakala_design.jpg")
                val fos = java.io.FileOutputStream(file)
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                fos.flush()
                fos.close()

                val uri = FileProvider.getUriForFile(
                    this,
                    "${packageName}.provider",
                    file
                )

                val intent = Intent(Intent.ACTION_SEND)
                intent.type = "image/jpeg"
                intent.putExtra(Intent.EXTRA_TEXT, shareText)
                intent.putExtra(Intent.EXTRA_STREAM, uri)
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(intent, "Share design with client"))
                return
            } catch (e: Exception) {
                // Fall through to text-only share
            }
        }

        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "text/plain"
        intent.putExtra(Intent.EXTRA_TEXT, shareText)
        startActivity(Intent.createChooser(intent, "Share design with client"))
    }

    private fun showSnackbar(msg: String) {
        Snackbar.make(findViewById(android.R.id.content), msg, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
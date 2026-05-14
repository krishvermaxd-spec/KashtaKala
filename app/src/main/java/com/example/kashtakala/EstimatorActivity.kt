package com.example.kashtakala

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView

class EstimatorActivity : AppCompatActivity() {

    private lateinit var spinnerFurnitureType: Spinner
    private lateinit var spinnerThickness: Spinner
    private lateinit var etLength: EditText
    private lateinit var etWidth: EditText
    private lateinit var etHeight: EditText
    private lateinit var btnCalculate: Button
    private lateinit var cardResults: CardView
    private lateinit var tvResults: TextView

    private val furnitureTypes = listOf("Bed", "Wardrobe", "Dining Table", "Chair", "Sofa Frame", "Cabinet", "Bookshelf", "TV Unit")
    private val thicknesses = listOf("0.75 inch (18mm)", "1.0 inch (25mm)", "1.5 inch (38mm)", "2.0 inch (50mm)")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_estimator)

        spinnerFurnitureType = findViewById(R.id.spinner_furniture_type)
        spinnerThickness     = findViewById(R.id.spinner_thickness)
        etLength             = findViewById(R.id.et_length)
        etWidth              = findViewById(R.id.et_width)
        etHeight             = findViewById(R.id.et_height)
        btnCalculate         = findViewById(R.id.btn_calculate)
        cardResults          = findViewById(R.id.card_results)
        tvResults            = findViewById(R.id.tv_results)

        findViewById<ImageView>(R.id.btn_back).setOnClickListener { finish() }

        spinnerFurnitureType.adapter = makeAdapter(furnitureTypes)
        spinnerThickness.adapter     = makeAdapter(thicknesses)

        btnCalculate.setOnClickListener { calculate() }
    }

    private fun makeAdapter(items: List<String>): ArrayAdapter<String> {
        return ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
            .also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun calculate() {
        val lengthStr = etLength.text.toString().trim()
        val widthStr  = etWidth.text.toString().trim()
        val heightStr = etHeight.text.toString().trim()

        if (lengthStr.isEmpty() || widthStr.isEmpty() || heightStr.isEmpty()) {
            Toast.makeText(this, "Please enter all dimensions", Toast.LENGTH_SHORT).show()
            return
        }

        val length = lengthStr.toDouble()
        val width  = widthStr.toDouble()
        val height = heightStr.toDouble()

        val thicknessInches = when (spinnerThickness.selectedItemPosition) {
            0 -> 0.75
            1 -> 1.0
            2 -> 1.5
            else -> 2.0
        }
        val thicknessFt = thicknessInches / 12.0

        val furnitureType = spinnerFurnitureType.selectedItem.toString()

        // Calculate panels based on furniture type
        val panels = when (furnitureType) {
            "Bed" -> listOf(
                "Top/Base" to (length * width),
                "2 Side Panels" to (2 * length * height * 0.3),
                "Headboard" to (width * height * 0.6),
                "2 Support Slats" to (2 * length * 0.5 * thicknessFt)
            )
            "Wardrobe" -> listOf(
                "Top Panel" to (width * length * thicknessFt * 12),
                "Bottom Panel" to (width * length * thicknessFt * 12),
                "2 Side Panels" to (2 * height * length),
                "Back Panel" to (height * width * 0.5),
                "2 Doors" to (2 * height * (width / 2))
            )
            "Dining Table" -> listOf(
                "Table Top" to (length * width),
                "4 Legs" to (4 * 0.25 * 0.25 * height),
                "2 Side Rails" to (2 * length * 0.3 * thicknessFt),
                "2 End Rails" to (2 * width * 0.3 * thicknessFt)
            )
            "Bookshelf" -> listOf(
                "2 Side Panels" to (2 * height * length),
                "Top + Bottom" to (2 * width * length),
                "4 Shelves" to (4 * width * length),
                "Back Panel" to (height * width * 0.5)
            )
            else -> listOf(
                "Surface Area" to (length * width),
                "Side Panels" to (2 * height * length + 2 * height * width),
                "Top/Bottom" to (2 * length * width)
            )
        }

        val totalSqFt = panels.sumOf { it.second }
        val totalCuFt = totalSqFt * thicknessFt
        val boardFeet = totalCuFt * 12
        val wastageBuffer = totalSqFt * 0.15

        val result = buildString {
            append("Furniture: $furnitureType\n")
            append("Dimensions: ${length}ft × ${width}ft × ${height}ft\n")
            append("Wood Thickness: $thicknessInches inches\n\n")
            append("── Panel Breakdown ──\n")
            panels.forEach { (name, area) ->
                append("$name: ${"%.2f".format(area)} sq.ft\n")
            }
            append("\n── Summary ──\n")
            append("Total Wood Area: ${"%.2f".format(totalSqFt)} sq.ft\n")
            append("Volume of Wood: ${"%.2f".format(totalCuFt)} cu.ft\n")
            append("Board Feet: ${"%.1f".format(boardFeet)} BF\n")
            append("Wastage Buffer (15%): ${"%.2f".format(wastageBuffer)} sq.ft\n")
            append("Total Required: ${"%.2f".format(totalSqFt + wastageBuffer)} sq.ft\n\n")
            append("── Plywood Sheets ──\n")
            val sheets8x4 = Math.ceil((totalSqFt + wastageBuffer) / 32.0)
            append("8×4 ft sheets needed: ${sheets8x4.toInt()} sheets")
        }

        tvResults.text = result
        cardResults.visibility = View.VISIBLE
    }
}
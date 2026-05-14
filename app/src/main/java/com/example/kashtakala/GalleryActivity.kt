package com.example.kashtakala

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray

class GalleryActivity : AppCompatActivity() {

    private lateinit var listView: ListView
    private lateinit var tvEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gallery)

        listView = findViewById(R.id.lv_designs)
        tvEmpty  = findViewById(R.id.tv_empty)

        findViewById<ImageView>(R.id.btn_back).setOnClickListener { finish() }

        loadDesigns()
    }

    private fun loadDesigns() {
        val prefs = getSharedPreferences("kashtakala", Context.MODE_PRIVATE)
        val json  = prefs.getString("saved_designs", "[]")
        val array = JSONArray(json)

        if (array.length() == 0) {
            tvEmpty.visibility  = View.VISIBLE
            listView.visibility = View.GONE
            return
        }

        tvEmpty.visibility  = View.GONE
        listView.visibility = View.VISIBLE

        val designs = mutableListOf<Pair<String, String>>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            designs.add(Pair(obj.getString("prompt"), obj.getString("description")))
        }

        // Reverse so newest is first
        designs.reverse()

        val adapter = object : ArrayAdapter<Pair<String, String>>(
            this, R.layout.item_design, designs
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = convertView ?: LayoutInflater.from(context)
                    .inflate(R.layout.item_design, parent, false)
                val item = getItem(position)!!
                view.findViewById<TextView>(R.id.tv_item_prompt).text = item.first
                view.findViewById<TextView>(R.id.tv_item_desc).text   = item.second
                view.findViewById<TextView>(R.id.tv_item_number).text = "#${designs.size - position}"

                view.findViewById<ImageView>(R.id.btn_delete).setOnClickListener {
                    deleteDesign(position, designs.size)
                    loadDesigns()
                }
                return view
            }
        }
        listView.adapter = adapter
    }

    private fun deleteDesign(reversedPosition: Int, total: Int) {
        val prefs    = getSharedPreferences("kashtakala", Context.MODE_PRIVATE)
        val json     = prefs.getString("saved_designs", "[]")
        val array    = JSONArray(json)
        val newArray = JSONArray()

        // Original index (before reversing)
        val originalIndex = total - 1 - reversedPosition

        for (i in 0 until array.length()) {
            if (i != originalIndex) newArray.put(array.get(i))
        }

        prefs.edit().putString("saved_designs", newArray.toString()).apply()
        Toast.makeText(this, "Design deleted", Toast.LENGTH_SHORT).show()
    }
}
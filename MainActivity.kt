package com.esfsp.dtxdrum

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var soundPool: SoundPool
    private val soundIds = mutableMapOf<String, Int>()
    private val pads = listOf("KICK", "SNARE", "HI-HAT", "TOM 1", "TOM 2", "FLOOR TOM", "CRASH", "RIDE", "COWBELL", "CLAP", "PERC 1", "PERC 2")
    private val kitSounds = mutableMapOf<String, Uri>()
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        soundPool = SoundPool.Builder().setMaxStreams(12)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 18, 16, 16)
            setBackgroundColor(0xFF101010.toInt())
        }
        val title = TextView(this).apply {
            text = "DTX DRUM PORTABLE\nES/FSP"
            textSize = 24f; gravity = Gravity.CENTER
            setTextColor(0xFFFFD54F.toInt())
        }
        root.addView(title, LinearLayout.LayoutParams(-1, -2))
        status = TextView(this).apply {
            text = "Kit: Default • Custom format .ed4"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(0xFFE0E0E0.toInt()); setPadding(0, 10, 0, 12)
        }
        root.addView(status)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val load = Button(this).apply { text = "LOAD .ED4"; setOnClickListener { pickEd4() } }
        val save = Button(this).apply { text = "EXPORT .ED4"; setOnClickListener { exportEd4() } }
        actions.addView(load, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(save, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 4; setPadding(0, 12, 0, 0) }
        pads.forEachIndexed { index, pad ->
            val b = Button(this).apply {
                text = pad
                textSize = 14f
                setTextColor(0xFF111111.toInt())
                setBackgroundColor(if (index % 3 == 0) 0xFFFFC107.toInt() else 0xFFBDBDBD.toInt())
                setOnClickListener { trigger(pad) }
                setOnLongClickListener { chooseSound(pad); true }
            }
            val lp = GridLayout.LayoutParams().apply {
                width = 0; height = 0
                columnSpec = GridLayout.spec(index % 3, 1f)
                rowSpec = GridLayout.spec(index / 3, 1f)
                setMargins(5, 5, 5, 5)
            }
            grid.addView(b, lp)
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        val hint = TextView(this).apply {
            text = "Tap pad = play • Long press = assign audio file\n.ED4 is DTX Drum Kit format v1 (JSON package)"
            textSize = 12f; gravity = Gravity.CENTER
            setTextColor(0xFFAAAAAA.toInt()); setPadding(0, 8, 0, 0)
        }
        root.addView(hint)
        setContentView(root)
    }

    private fun trigger(pad: String) {
        val uri = kitSounds[pad]
        if (uri != null) {
            try {
                val id = soundPool.load(contentResolver.openAssetFileDescriptor(uri, "r"), 1)
                soundPool.setOnLoadCompleteListener { pool, sampleId, statusCode ->
                    if (statusCode == 0) pool.play(sampleId, 1f, 1f, 1, 0, 1f)
                }
            } catch (_: Exception) { Toast.makeText(this, "Audio gagal dimuat", Toast.LENGTH_SHORT).show() }
        } else {
            Toast.makeText(this, "$pad • assign audio via long press", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseSound(pad: String) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "audio/*"
        }
        pendingPad = pad
        startActivityForResult(intent, 10)
    }
    private var pendingPad = ""

    @Deprecated("Legacy callback used for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            if (requestCode == 10) {
                kitSounds[pendingPad] = uri
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                status.text = "Audio assigned: $pendingPad"
            } else if (requestCode == 11) {
                try {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        val json = JSONObject().put("format", "ED4").put("version", 1)
                        val mapping = JSONObject()
                        pads.forEach { pad -> kitSounds[pad]?.let { mapping.put(pad, it.toString()) } }
                        json.put("padMapping", mapping)
                        out.write(json.toString(2).toByteArray())
                    }
                    status.text = "Export .ed4 complete"
                } catch (_: Exception) { status.text = "Export failed" }
            }
        }
    }

    private fun pickEd4() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
        }
        startActivityForResult(i, 12)
    }

    private fun exportEd4() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "My_DTX_Kit.ed4")
        }
        startActivityForResult(i, 11)
    }

    override fun onDestroy() {
        super.onDestroy()
        soundPool.release()
    }
}

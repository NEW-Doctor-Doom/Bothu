package com.example.ttsmaker

import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private var ready = false
    private var selectedFiles: List<Uri> = emptyList()

    private val pickFiles = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        selectedFiles = uris
        findViewById<TextView>(R.id.status).text = "${uris.size} txt file chuni gayi"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val seekRate = findViewById<SeekBar>(R.id.seekRate)
        val seekPitch = findViewById<SeekBar>(R.id.seekPitch)
        val btnPick = findViewById<Button>(R.id.btnPick)
        val btnGenerate = findViewById<Button>(R.id.btnGenerate)
        val status = findViewById<TextView>(R.id.status)

        // Google TTS engine force kar rahe hain, wahi wali voice milegi
        tts = TextToSpeech(this, this, "com.google.android.tts")

        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                runOnUiThread { status.text = "Ban gayi: $utteranceId" }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                runOnUiThread { status.text = "Error: $utteranceId" }
            }
        })

        btnPick.setOnClickListener {
            pickFiles.launch(arrayOf("text/plain"))
        }

        btnGenerate.setOnClickListener {
            if (!ready) {
                status.text = "TTS abhi ready nahi hai"
                return@setOnClickListener
            }
            if (selectedFiles.isEmpty()) {
                status.text = "Pehle txt files chuno"
                return@setOnClickListener
            }

            tts.setSpeechRate(seekRate.progress / 100f)
            tts.setPitch(seekPitch.progress / 100f)

            val dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC)!!

            selectedFiles.forEach { uri ->
                val text = contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?.trim() ?: return@forEach
                if (text.isEmpty()) return@forEach

                val name = getFileName(uri).removeSuffix(".txt")
                val file = File(dir, "$name.wav")
                tts.synthesizeToFile(text, Bundle(), file, name)
            }

            status.text = "${selectedFiles.size} file ka audio ban raha hai..."
        }
    }

    private fun getFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return "audio_${System.currentTimeMillis()}"
    }

    override fun onInit(status: Int) {
        val statusView = findViewById<TextView>(R.id.status)
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale("hi", "IN"))
            ready = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            statusView.text = if (ready) {
                "Ready. Txt files chuno aur audio banao"
            } else {
                "Hindi voice missing hai, Manage voice data se download karo"
            }
        } else {
            statusView.text = "TTS engine start nahi hua"
        }
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }
}

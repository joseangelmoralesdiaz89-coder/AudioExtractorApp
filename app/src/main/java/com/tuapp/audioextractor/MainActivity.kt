package com.tuapp.audioextractor

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var etUrl: TextInputEditText
    private lateinit var btnPaste: MaterialButton
    private lateinit var btnDownload: MaterialButton
    private lateinit var layoutProgress: LinearLayout
    private lateinit var progressBar: LinearProgressIndicator
    private lateinit var tvPercent: TextView
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.etUrl)
        btnPaste = findViewById(R.id.btnPaste)
        btnDownload = findViewById(R.id.btnDownload)
        layoutProgress = findViewById(R.id.layoutProgress)
        progressBar = findViewById(R.id.progressBar)
        tvPercent = findViewById(R.id.tvPercent)
        tvStatus = findViewById(R.id.tvStatus)

        btnDownload.isEnabled = false
        tvStatus.text = "Inicializando motor interno yt-dlp + FFmpeg..."

        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                etUrl.setText(sharedText.trim())
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                withContext(Dispatchers.Main) {
                    btnDownload.isEnabled = true
                    tvStatus.text = "Listo. Pega o comparte un enlace para extraer MP3."
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Error al iniciar motor: ${e.message}"
                }
            }
        }

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
            if (!clipText.isNullOrEmpty()) {
                etUrl.setText(clipText)
                tvStatus.text = "Enlace pegado desde el portapapeles."
            } else {
                tvStatus.text = "El portapapeles está vacío."
            }
        }

        btnDownload.setOnClickListener {
            val url = etUrl.text.toString().trim()
            if (url.isEmpty()) {
                tvStatus.text = "Por favor, ingresa un enlace válido."
                return@setOnClickListener
            }
            descargarAudio(url)
        }
    }

    private fun descargarAudio(url: String) {
        btnDownload.isEnabled = false
        btnPaste.isEnabled = false
        layoutProgress.visibility = View.VISIBLE
        progressBar.progress = 0
        tvPercent.text = "0%"
        tvStatus.text = "Analizando enlace y descargando pista de audio..."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadDir.exists()) downloadDir.mkdirs()

                val request = YoutubeDLRequest(url)
                request.addOption("-x")
                request.addOption("--audio-format", "mp3")
                request.addOption("--audio-quality", "0")
                request.addOption("-o", "${downloadDir.absolutePath}/%(title)s.%(ext)s")

                YoutubeDL.getInstance().execute(request) { progress, _, line ->
                    runOnUiThread {
                        if (progress >= 0) {
                            val pct = progress.toInt()
                            progressBar.progress = pct
                            tvPercent.text = "$pct%"
                        }
                        tvStatus.text = line
                    }
                }

                withContext(Dispatchers.Main) {
                    layoutProgress.visibility = View.GONE
                    btnDownload.isEnabled = true
                    btnPaste.isEnabled = true
                    tvStatus.text = "¡Completado! MP3 guardado en tu carpeta Descargas."
                    etUrl.text?.clear()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    layoutProgress.visibility = View.GONE
                    btnDownload.isEnabled = true
                    btnPaste.isEnabled = true
                    tvStatus.text = "Error: ${e.message}"
                }
            }
        }
    }
}

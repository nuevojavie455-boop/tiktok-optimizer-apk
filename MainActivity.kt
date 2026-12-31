package com.tuapp.tiktokoptimizer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private var selectedVideoUri: Uri? = null
    private lateinit var tvStatus: TextView

    private val pickVideo = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selectedVideoUri = result.data?.data
            tvStatus.text = "Video seleccionado listo para optimizar."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        val btnPick = findViewById<Button>(R.id.btnPick)
        val btnAntiLag = findViewById<Button>(R.id.btnAntiLag)
        val btnOriginal = findViewById<Button>(R.id.btnOriginal)
        val btnUltra = findViewById<Button>(R.id.btnUltra)

        btnPick.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
            }
            pickVideo.launch(intent)
        }

        btnAntiLag.setOnClickListener { runOptimizer("antilag") }
        btnOriginal.setOnClickListener { runOptimizer("original") }
        btnUltra.setOnClickListener { runOptimizer("ultra") }
    }

    private fun copyUriToCache(uri: Uri): File {
        val tempFile = File(cacheDir, "input_video.mp4")
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
        }
        return tempFile
    }

    private fun runOptimizer(mode: String) {
        val uri = selectedVideoUri ?: run {
            Toast.makeText(this, "Primero elige un video", Toast.LENGTH_SHORT).show()
            return
        }

        tvStatus.text = "Preparando video..."
        val inputFile = copyUriToCache(uri)
        val outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val outputFile = File(outDir, "TikTok_${mode}_${System.currentTimeMillis()}.mp4")

        val cmd = when (mode) {
            // 1080p 60fps, 9 Mbps CBR/VBR controlado (evita lag y recompresión agresiva)
            "antilag" -> "-y -i \"${inputFile.absolutePath}\" -vf \"scale=1080:-2:flags=lanczos,fps=60\" -c:v libx264 -preset fast -b:v 9M -maxrate 10M -bufsize 18M -pix_fmt yuv420p -c:a aac -b:a 192k -ar 48000 -movflags +faststart \"${outputFile.absolutePath}\""
            // Alta calidad 1080p 60fps, CRF 18
            "original" -> "-y -i \"${inputFile.absolutePath}\" -vf \"scale=1080:-2:flags=lanczos,fps=60\" -c:v libx264 -preset medium -crf 18 -maxrate 18M -bufsize 30M -pix_fmt yuv420p -c:a aac -b:a 192k -ar 48000 -movflags +faststart \"${outputFile.absolutePath}\""
            // Ultra: más nitidez + ligero realce de contraste/color
            else -> "-y -i \"${inputFile.absolutePath}\" -vf \"scale=1080:-2:flags=lanczos,fps=60,unsharp=5:5:0.8:3:3:0.4,eq=contrast=1.06:saturation=1.10\" -c:v libx264 -preset medium -crf 17 -maxrate 22M -bufsize 36M -pix_fmt yuv420p -c:a aac -b:a 256k -ar 48000 -movflags +faststart \"${outputFile.absolutePath}\""
        }

        tvStatus.text = "Optimizando con modo $mode..."
        FFmpegKit.executeAsync(cmd) { session ->
            runOnUiThread {
                if (ReturnCode.isSuccess(session.returnCode)) {
                    tvStatus.text = "¡Listo! Guardado en Descargas:\n${outputFile.name}"
                } else {
                    tvStatus.text = "Error al procesar:\n${session.failStackTrace ?: "Revisa el formato"}"
                }
            }
        }
    }
}

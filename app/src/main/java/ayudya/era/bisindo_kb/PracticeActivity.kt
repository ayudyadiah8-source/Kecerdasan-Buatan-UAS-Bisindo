package ayudya.era.bisindo_kb

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Locale
import java.util.concurrent.Executors

class PracticeActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "BISINDO"
        private const val CONF_THRESHOLD = 0.6f
    }

    private lateinit var classifier: Classifier
    private lateinit var tts: TextToSpeech
    private lateinit var previewView: PreviewView
    private lateinit var spinnerTarget: Spinner
    private lateinit var switchAuto: MaterialSwitch
    private lateinit var tvResult: TextView
    private lateinit var tvFeedback: TextView
    private lateinit var btnDetect: Button

    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var wantCapture = false
    @Volatile private var captureIsAuto = false
    private var lastLetter: String? = null
    private var cameraStarted = false

    private val autoRunnable = object : Runnable {
        override fun run() {
            requestDetect(auto = true)
            handler.postDelayed(this, 3000)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else showPermissionDenied()
    }

    private val analyzer = ImageAnalysis.Analyzer { imageProxy ->
        try {
            if (wantCapture) {
                wantCapture = false
                val auto = captureIsAuto
                val upright = rotate(imageProxy.toBitmap(), imageProxy.imageInfo.rotationDegrees)
                val square = centerSquareCrop(upright)
                val (letter, confidence) = classifier.predict(square)
                Log.d(TAG, "Prediksi: $letter ($confidence)")
                runOnUiThread { showResult(letter, confidence, auto) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memproses frame", e)
            runOnUiThread {
                tvFeedback.text = "Gagal membaca frame kamera: ${e.message ?: "coba lagi"}"
            }
        } finally {
            imageProxy.close()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_practice)

        previewView = findViewById(R.id.previewView)
        spinnerTarget = findViewById(R.id.spinnerTarget)
        switchAuto = findViewById(R.id.switchAuto)
        tvResult = findViewById(R.id.tvResult)
        tvFeedback = findViewById(R.id.tvFeedback)
        btnDetect = findViewById(R.id.btnDetect)

        classifier = Classifier(this)
        spinnerTarget.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            classifier.labels
        )

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = tts.setLanguage(Locale.forLanguageTag("id-ID"))
                if (result < TextToSpeech.LANG_AVAILABLE) {
                    tts.setLanguage(tts.defaultVoice?.locale ?: Locale.getDefault())
                }
            }
        }

        btnDetect.setOnClickListener { requestDetect(auto = false) }
        switchAuto.setOnCheckedChangeListener { _, checked ->
            handler.removeCallbacks(autoRunnable)
            lastLetter = null
            if (checked) handler.post(autoRunnable)
        }
        checkCameraPermission()
    }

    override fun onResume() {
        super.onResume()
        if (!cameraStarted && hasCameraPermission()) startCamera()
    }

    private fun hasCameraPermission(): Boolean =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun checkCameraPermission() {
        if (hasCameraPermission()) startCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun showPermissionDenied() {
        tvFeedback.text = "Izin kamera ditolak. Tekan di sini untuk membuka pengaturan izin aplikasi."
        tvFeedback.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }
    }

    private fun startCamera() {
        if (cameraStarted) return
        tvFeedback.text = "Menyiapkan kamera..."
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }

                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                cameraStarted = true
                tvFeedback.text = "Posisikan tangan utuh di tengah kamera, lalu tekan Deteksi & Bicara."
                tvFeedback.setOnClickListener(null)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal membuka kamera", e)
                tvFeedback.text = "Gagal membuka kamera: ${e.message ?: "coba lagi"}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun requestDetect(auto: Boolean) {
        if (!cameraStarted) {
            tvFeedback.text = "Kamera belum aktif. Pastikan izin kamera sudah diberikan."
            return
        }
        captureIsAuto = auto
        tvFeedback.text = "Membaca gambar... pastikan tangan terlihat jelas di tengah kamera."
        wantCapture = true
    }

    private fun showResult(letter: String, confidence: Float, auto: Boolean) {
        val percent = String.format(Locale.US, "%.1f", confidence * 100)
        tvResult.text = "Hasil: $letter  $percent%"
        if (auto && letter == lastLetter) return
        lastLetter = letter

        val target = spinnerTarget.selectedItem?.toString() ?: "A"
        val yakin = confidence >= CONF_THRESHOLD
        val benar = letter == target
        val feedback = when {
            !yakin -> "Terbaca sementara sebagai $letter, tetapi belum yakin. Tampilkan tangan utuh di tengah dan pastikan cahaya cukup."
            benar -> "Bagus! Huruf $letter sudah tepat. Pertahankan posisi jarimu."
            else -> "Terdeteksi huruf $letter. Coba sesuaikan bentuk tangan untuk target $target."
        }
        tvFeedback.text = feedback
        val intro = when {
            !yakin -> "Prediksi sementara huruf $letter."
            benar -> "Benar, huruf $letter."
            else -> "Terdeteksi huruf $letter."
        }
        tts.speak("$intro $feedback", TextToSpeech.QUEUE_FLUSH, null, "bisindo")
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun centerSquareCrop(bitmap: Bitmap): Bitmap {
        val side = minOf(bitmap.width, bitmap.height)
        val x = (bitmap.width - side) / 2
        val y = (bitmap.height - side) / 2
        return Bitmap.createBitmap(bitmap, x, y, side, side)
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoRunnable)
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        analysisExecutor.shutdown()
        if (::classifier.isInitialized) classifier.close()
        super.onDestroy()
    }
}
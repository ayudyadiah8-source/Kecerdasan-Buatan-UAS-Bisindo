package ayudya.era.bisindo_kb

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import java.util.Locale

class LearnActivity : AppCompatActivity() {
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitializing = false
    private var pendingSpeech: String? = null

    private val instructions = mapOf(
        'A' to "Pertemukan ujung telunjuk kedua tangan di bagian atas dan ibu jari di bagian bawah hingga membentuk segitiga.",
        'B' to "Rentangkan jari-jari satu tangan. Letakkan telunjuk tangan lainnya melintang seperti pada gambar.",
        'C' to "Lengkungkan jari dan ibu jari satu tangan hingga membentuk ruang seperti huruf C.",
        'D' to "Bentuk sudut dengan telunjuk tegak dan ibu jari mengarah ke samping, ikuti arah telapak pada gambar.",
        'E' to "Buka telapak tangan dan rapatkan jari-jari. Posisikan ibu jari seperti contoh.",
        'F' to "Silangkan telunjuk dan jari tengah pada satu tangan, lalu posisikan tangan lainnya seperti gambar.",
        'G' to "Kepalkan satu tangan. Arahkan ibu jari ke bawah dan dekatkan lengan lainnya seperti pada gambar.",
        'H' to "Gunakan kedua tangan untuk membentuk sisi-sisi huruf H seperti yang terlihat pada gambar.",
        'I' to "Kepalkan tangan dan tegakkan jari kelingking. Jaga ibu jari tetap di sisi telapak.",
        'J' to "Kepalkan tangan, keluarkan ibu jari, lalu arahkan tangan mengikuti bentuk pada gambar.",
        'K' to "Tegakkan telunjuk dan jari tengah, lalu silangkan atau sandarkan pada tangan lainnya seperti contoh.",
        'L' to "Tegakkan telunjuk dan buka ibu jari ke samping hingga membentuk huruf L.",
        'M' to "Buka telapak tangan. Gunakan jari tangan lainnya untuk menyentuh bagian telapak seperti pada gambar.",
        'N' to "Buka telapak tangan dan posisikan jari tangan lainnya pada telapak mengikuti contoh.",
        'O' to "Lengkungkan jari-jari dan dekatkan ujungnya hingga membentuk lingkaran seperti huruf O.",
        'P' to "Bentuk posisi jari seperti pada gambar, lalu arahkan telapak tangan dengan cara yang sama.",
        'Q' to "Pertemukan ibu jari dan telunjuk hingga membentuk lingkaran kecil, lalu posisikan tangan lainnya seperti contoh.",
        'R' to "Silangkan telunjuk dan jari tengah, kemudian arahkan telapak tangan seperti pada gambar.",
        'S' to "Buat lingkaran dengan ibu jari dan telunjuk, lalu dekatkan jari tangan lainnya seperti contoh.",
        'T' to "Tegakkan satu telunjuk dan letakkan telunjuk tangan lainnya melintang di dekatnya.",
        'U' to "Kepalkan tangan dan keluarkan jari sesuai bentuk pada gambar. Perhatikan arah ibu jari.",
        'V' to "Tegakkan telunjuk dan jari tengah, rapatkan jari lainnya ke telapak, lalu ikuti arah gambar.",
        'W' to "Gunakan kedua tangan untuk membentuk puncak-puncak huruf W seperti pada gambar.",
        'X' to "Silangkan telunjuk kedua tangan di tengah, kemudian bentuk jari lainnya mengikuti contoh.",
        'Y' to "Posisikan jari-jari kedua tangan saling bersilangan seperti bentuk pada gambar.",
        'Z' to "Ikuti bentuk dan arah jari pada gambar. Pastikan posisi telapak menghadap ke arah yang sama."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_learn)
        window.statusBarColor = Color.rgb(63, 81, 181)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = 0
        initializeTextToSpeech()

        val grid = findViewById<GridLayout>(R.id.containerLetters)
        ('A'..'Z').forEach { letter ->
            val button = MaterialButton(this).apply {
                text = letter.toString()
                textSize = 20f
                isAllCaps = false
                setTextColor(Color.WHITE)
                backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(63, 81, 181))
                cornerRadius = dp(28)
                insetTop = 0
                insetBottom = 0
                minHeight = dp(48)
                contentDescription = "Belajar huruf $letter"
                setOnClickListener { showLetter(letter) }
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(48)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(5), dp(7), dp(5), dp(7))
            }
            grid.addView(button, params)
        }
    }

    private fun showLetter(letter: Char) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_guide, null)
        val imageView = dialogView.findViewById<ImageView>(R.id.imgHand)
        val bigLetter = dialogView.findViewById<TextView>(R.id.tvBigLetter)
        val description = dialogView.findViewById<TextView>(R.id.tvDescription)
        assets.open("letters/$letter.jpg").use { stream ->
            imageView.setImageBitmap(BitmapFactory.decodeStream(stream))
        }
        imageView.contentDescription = "Contoh isyarat huruf $letter"
        bigLetter.visibility = View.GONE
        val guidance = instructions[letter] ?: "Tirukan posisi jari dan arah telapak seperti pada gambar."
        description.text = guidance

        val dialog = AlertDialog.Builder(this)
            .setTitle("Huruf $letter")
            .setView(dialogView)
            .setPositiveButton("Dengarkan", null)
            .setNegativeButton("Tutup", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                speakWhenReady("Huruf $letter. $guidance")
            }
            speakWhenReady("Huruf $letter. $guidance")
        }
        dialog.setOnDismissListener { textToSpeech?.stop() }
        dialog.show()
    }

    private fun initializeTextToSpeech() {
        if (ttsInitializing) return
        ttsInitializing = true
        textToSpeech?.shutdown()
        textToSpeech = TextToSpeech(this) { status ->
            ttsInitializing = false
            if (status == TextToSpeech.SUCCESS) {
                val engine = textToSpeech ?: return@TextToSpeech
                val indonesia = engine.setLanguage(Locale("id", "ID"))
                if (indonesia < TextToSpeech.LANG_AVAILABLE) {
                    val fallbackLocale = engine.defaultVoice?.locale ?: Locale.getDefault()
                    engine.setLanguage(fallbackLocale)
                }
                // Pakai suara default engine Android bila paket suara Indonesia tidak tersedia.
                ttsReady = true
                pendingSpeech?.let { queued ->
                    pendingSpeech = null
                    speak(queued)
                }
            } else {
                ttsReady = false
            }
        }
    }

    private fun speakWhenReady(text: String) {
        if (ttsReady) speak(text) else pendingSpeech = text
    }

    private fun speak(text: String) {
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "letter-guide")
    }

    override fun onResume() {
        super.onResume()
        if (!ttsReady && !ttsInitializing) initializeTextToSpeech()
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onDestroy()
    }
}
package ayudya.era.bisindo_kb

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private data class TutorSource(val id: String, val title: String, val url: String, val text: String)

class TutorActivity : AppCompatActivity() {
    private val ink = Color.rgb(37, 32, 57)
    private val purple = Color.rgb(63, 81, 181)
    private val page = Color.rgb(252, 246, 252)
    private lateinit var thread: LinearLayout
    private lateinit var scroller: ScrollView
    private lateinit var input: EditText
    private lateinit var send: MaterialButton
    private lateinit var sources: List<TutorSource>
    private val history = mutableListOf<Pair<String, String>>()
    private val prefs by lazy { getSharedPreferences("tutor_settings", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sources = loadSources()
        window.statusBarColor = purple
        window.navigationBarColor = Color.BLACK
        buildUi()
        addMessage("assistant", "Halo! Aku Tutor BISINDO. Kamu bisa bertanya tentang abjad, perbedaan BISINDO dan SIBI, atau cara belajar. Jawabanku memakai materi bersumber dan akan menyebutkan rujukannya.")
        if (prefs.getString("gemini_api_key", null).isNullOrBlank()) {
            Toast.makeText(this, "Tambahkan API key Gemini agar jawaban LLM aktif.", Toast.LENGTH_LONG).show()
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(page) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(12), dp(10)); setBackgroundColor(Color.rgb(240, 233, 247))
        }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(TextView(this).apply { text = "Tutor BISINDO"; setTextColor(ink); textSize = 20f; setTypeface(null, Typeface.BOLD) })
        titleBox.addView(TextView(this).apply { text = "RAG materi • Gemini"; setTextColor(Color.DKGRAY); textSize = 12f })
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(MaterialButton(this).apply {
            text = "API"; isAllCaps = false; minWidth = dp(56); setOnClickListener { showApiKeyDialog() }
        })
        root.addView(header)

        val quick = android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), dp(5), dp(8), dp(4)) }
        listOf("BISINDO vs SIBI", "Tips menghafal", "Belajar abjad").forEach { q ->
            chips.addView(MaterialButton(this).apply {
                text = q; isAllCaps = false; textSize = 12f; minHeight = dp(38); insetTop = 0; insetBottom = 0
                setOnClickListener { input.setText(q); sendQuestion() }
            }, LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(6) })
        }
        quick.addView(chips); root.addView(quick)

        scroller = ScrollView(this).apply { isFillViewport = true }
        thread = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(10)) }
        scroller.addView(thread); root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(10), dp(7)); setBackgroundColor(Color.WHITE)
        }
        input = EditText(this).apply {
            hint = "Tulis pertanyaan…"; textSize = 15f; maxLines = 4; minHeight = dp(48)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnEditorActionListener { _, actionId, _ -> if (actionId == EditorInfo.IME_ACTION_SEND) { sendQuestion(); true } else false }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = MaterialButton(this).apply { text = "Kirim"; isAllCaps = false; setOnClickListener { sendQuestion() } }
        composer.addView(send); root.addView(composer)
        setContentView(root)
    }

    private fun addMessage(role: String, text: String, retrieved: List<TutorSource> = emptyList()) {
        val card = MaterialCardView(this).apply {
            radius = dp(14).toFloat(); cardElevation = dp(2).toFloat()
            setCardBackgroundColor(if (role == "user") Color.rgb(232, 236, 255) else Color.WHITE)
            strokeWidth = 0
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(10), dp(13), dp(10)) }
        body.addView(TextView(this).apply {
            this.text = if (role == "user") "Kamu" else "Tutor"; setTextColor(purple); textSize = 12f; setTypeface(null, Typeface.BOLD)
        })
        body.addView(TextView(this).apply { this.text = text; setTextColor(ink); textSize = 15f; setPadding(0, dp(3), 0, 0) })
        if (retrieved.isNotEmpty()) {
            body.addView(TextView(this).apply { this.text = "Sumber materi"; setTextColor(Color.DKGRAY); textSize = 11f; setPadding(0, dp(8), 0, 0) })
            retrieved.forEach { source ->
                val link = TextView(this).apply {
                    this.text = "[${source.id}] ${source.title}"; textSize = 12f; setTextColor(purple); setPadding(0, dp(3), 0, 0)
                    paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
                    setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.url))) }
                }
                body.addView(link)
            }
        }
        card.addView(body)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = if (role == "user") Gravity.END else Gravity.START }
        row.addView(card, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * .84f).toInt(), -2))
        thread.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        scroller.post { scroller.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendQuestion() {
        val question = input.text.toString().trim()
        if (question.isEmpty()) return
        val key = prefs.getString("gemini_api_key", "").orEmpty()
        if (key.isBlank()) { showApiKeyDialog(); return }
        input.text?.clear(); send.isEnabled = false
        addMessage("user", question)
        val relevant = retrieve(question)
        val status = TextView(this).apply { text = "Tutor sedang mencari materi yang relevan…"; setTextColor(Color.DKGRAY); textSize = 13f }
        thread.addView(status); scroller.post { scroller.fullScroll(View.FOCUS_DOWN) }
        Thread {
            try {
                val answer = askGemini(key, question, relevant)
                runOnUiThread {
                    history += "user" to question
                    history += "model" to answer
                    while (history.size > 8) history.removeAt(0)
                    thread.removeView(status); addMessage("assistant", answer, relevant)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    thread.removeView(status)
                    addMessage("assistant", "Aku belum bisa mengambil jawaban AI (${e.message ?: "koneksi/API gagal"}). Coba cek internet dan API key Gemini. Sumber lokal yang dicari tetap kutampilkan.", relevant)
                }
            } finally { runOnUiThread { send.isEnabled = true } }
        }.start()
    }

    private fun retrieve(question: String): List<TutorSource> {
        val q = tokens(question)
        if (q.isEmpty()) return sources.take(2)
        return sources.map { source ->
            val words = tokens(source.title + " " + source.text)
            val overlap = q.count { it in words }.toDouble() / q.size
            val phraseBonus = if (source.text.contains(question, ignoreCase = true)) .5 else 0.0
            source to (overlap + phraseBonus)
        }.sortedByDescending { it.second }.take(3).filter { it.second > 0.0 }.map { it.first }
            .ifEmpty { sources.filter { it.id == "S1" || it.id == "S2" }.take(2) }
    }

    private fun tokens(text: String): Set<String> = Regex("[\\p{L}]{2,}").findAll(text.lowercase(Locale("id", "ID")))
        .map { it.value }.filterNot { it in stopWords }.toSet()

    private fun askGemini(key: String, question: String, retrieved: List<TutorSource>): String {
        val context = retrieved.joinToString("\n\n") { "[${it.id}] ${it.title}\n${it.text}\nRujukan: ${it.url}" }
        val system = """Kamu Tutor BISINDO untuk aplikasi belajar. Jawab dalam bahasa Indonesia yang ramah dan ringkas.
Gunakan hanya fakta yang didukung materi RAG di bawah. Jangan mengarang gerakan tangan, aturan, atau klaim sejarah.
Jika materi tidak cukup, katakan bahwa sumber belum memberi informasi itu dan sarankan belajar dengan pengajar Tuli/Pusbisindo.
Bedakan BISINDO dan SIBI dengan hormat; jangan menyebut keduanya saling menggantikan. BISINDO dapat bervariasi menurut daerah.
Cantumkan penanda sumber seperti [S1] di kalimat yang didukungnya. Untuk tips belajar, beri saran praktis umum tanpa mengklaimnya sebagai aturan linguistik.

MATERI RAG:
$context"""
        val contents = JSONArray()
        history.takeLast(6).forEach { (role, text) -> contents.put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", text)))) }
        contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", question))))
        val payload = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.2).put("maxOutputTokens", 500))
        val connection = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", key)
        }
        try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val parts = JSONObject(response).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            return (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text") }.joinToString("\n").trim()
                .ifBlank { "Aku belum mendapat jawaban dari model. Coba tanyakan dengan cara lain." }
        } finally { connection.disconnect() }
    }

    private fun showApiKeyDialog() {
        val edit = EditText(this).apply { hint = "Tempel API key dari Google AI Studio"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; setText(prefs.getString("gemini_api_key", "")) }
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(4), dp(22), 0); addView(edit) }
        AlertDialog.Builder(this).setTitle("Aktifkan tutor LLM")
            .setMessage("Masukkan API key Gemini. Key disimpan lokal di perangkat untuk demo. Untuk aplikasi publik, panggil LLM melalui backend agar key tidak ditanam di aplikasi.")
            .setView(wrap)
            .setPositiveButton("Simpan") { _, _ ->
                val key = edit.text.toString().trim()
                if (key.isNotBlank()) prefs.edit().putString("gemini_api_key", key).apply()
                Toast.makeText(this, if (key.isBlank()) "Key kosong" else "API key tersimpan di perangkat", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hapus key") { _, _ -> prefs.edit().remove("gemini_api_key").apply() }
            .setNeutralButton("Batal", null).show()
    }

    private fun loadSources(): List<TutorSource> {
        val root = JSONObject(assets.open("bisindo_sources.json").bufferedReader().use { it.readText() })
        val arr = root.getJSONArray("sources")
        return (0 until arr.length()).map { i -> arr.getJSONObject(i).let { TutorSource(it.getString("id"), it.getString("title"), it.getString("url"), it.getString("text")) } }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private val stopWords = setOf("yang", "dan", "atau", "dari", "untuk", "dengan", "pada", "apa", "bagaimana", "saya", "aku", "ini", "itu", "bisa", "kah", "nya", "ke", "di", "the", "of", "a", "is", "are")
    }
}

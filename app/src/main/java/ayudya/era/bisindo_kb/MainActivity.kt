package ayudya.era.bisindo_kb

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btnBelajar).setOnClickListener {
            startActivity(Intent(this, LearnActivity::class.java))
        }

        findViewById<Button>(R.id.btnLatihan).setOnClickListener {
            startActivity(Intent(this, PracticeActivity::class.java))
        }

        findViewById<Button>(R.id.btnTutor).setOnClickListener {
            startActivity(Intent(this, TutorActivity::class.java))
        }
    }
}

package az.azerivoice.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.*
import android.graphics.Color
import android.view.ViewGroup
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var notes: EditText
    private lateinit var status: TextView
    private var mode = "lecture"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 18, 28)
        window.navigationBarColor = Color.rgb(13, 18, 28)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 20)
            setBackgroundColor(Color.rgb(13, 18, 28))
        }
        val title = TextView(this).apply {
            text = "AzeriVoice AI"
            textSize = 27f
            setTextColor(Color.WHITE)
        }
        root.addView(title)
        val subtitle = TextView(this).apply {
            text = "Səsdən mətnə • Dərs qeydləri • Tərcümə köməkçisi"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 6, 0, 18)
        }
        root.addView(subtitle)

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.addView(makeButton("Dərs qeydi") { mode = "lecture"; status.text = "Dərs qeydi rejimi seçildi" })
        tabs.addView(makeButton("Turist") { mode = "tourist"; status.text = "Danışıq tanıma rejimi. Tərcümə xidməti növbəti mərhələdə qoşulacaq." })
        root.addView(tabs)

        status = TextView(this).apply {
            text = "Mikrofon düyməsinə toxunaraq danışığı mətnə çevirin."
            textSize = 15f
            setTextColor(Color.rgb(230, 190, 95))
            setPadding(0, 18, 0, 12)
        }
        root.addView(status)

        val mic = makeButton("🎙 Danışığı dinlə və mətnə çevir") { startSpeech() }
        root.addView(mic, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 58))

        notes = EditText(this).apply {
            hint = "Tanınmış mətn burada görünəcək. Mətni redaktə edib saxlaya bilərsiniz."
            textSize = 17f
            gravity = android.view.Gravity.TOP
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(29, 38, 52))
            minLines = 7
        }
        val editParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        editParams.topMargin = 14
        root.addView(notes, editParams)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(makeButton("Yadda saxla") { saveNote() })
        actions.addView(makeButton("Təmizlə") { notes.text.clear() })
        actions.addView(makeButton("Paylaş") { shareNote() })
        root.addView(actions)
        setContentView(root)
        notes.setText(getPreferences(MODE_PRIVATE).getString("saved_note", ""))
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setOnClickListener { action() }
        }

    private fun startSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (mode == "lecture") "az-AZ" else Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Danışın")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, 1001)
            status.text = "Dinləmə başladı. Nəticə cihazın nitq tanıma xidmətindən asılıdır."
        } catch (_: Exception) {
            status.text = "Bu cihazda nitq tanıma xidməti tapılmadı. Google tətbiqini və mikrofon icazəsini yoxlayın."
        }
    }

    @Deprecated("Deprecated by Android; kept for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            val result = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!result.isNullOrBlank()) {
                val old = notes.text.toString()
                notes.setText(if (old.isBlank()) result else "$old\n$result")
                status.text = "Mətn tanındı. Yadda saxlaya bilərsiniz."
            } else status.text = "Nitq tanınmadı. Yenidən cəhd edin."
        }
    }

    private fun saveNote() {
        getPreferences(MODE_PRIVATE).edit().putString("saved_note", notes.text.toString()).apply()
        status.text = "Qeyd bu cihazda saxlanıldı."
    }

    private fun shareNote() {
        val text = notes.text.toString()
        if (text.isBlank()) { status.text = "Paylaşmaq üçün əvvəlcə mətn yazın."; return }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Mətni paylaş"))
    }
}

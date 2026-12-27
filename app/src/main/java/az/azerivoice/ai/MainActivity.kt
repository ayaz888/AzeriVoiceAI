package az.azerivoice.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.graphics.Color
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var notes: EditText
    private lateinit var status: TextView
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner
    private lateinit var tts: TextToSpeech
    private val worker = Executors.newSingleThreadExecutor()
    private var mode = "lecture"
    private val languages = listOf(
        "Azərbaycan dili" to "az", "English" to "en", "Türkçe" to "tr",
        "Русский" to "ru", "العربية" to "ar", "Deutsch" to "de",
        "Français" to "fr", "Español" to "es", "فارسی" to "fa",
        "ქართული" to "ka", "中文" to "zh-CN"
    )
    private var sourceCode = "az"
    private var targetCode = "en"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(10, 13, 18)
        window.navigationBarColor = Color.rgb(10, 13, 18)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 18)
            setBackgroundColor(Color.rgb(10, 13, 18))
        }
        root.addView(TextView(this).apply {
            text = "AzeriVoice AI"; textSize = 28f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER; setPadding(0, 8, 0, 4)
        })
        root.addView(TextView(this).apply {
            text = "Danışığı mətnə çevir • Qeydləri saxla • Tərcümə et"
            textSize = 13f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        })
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.addView(makeButton("Dərs qeydi") {
            mode = "lecture"; status.text = "Dərs qeydi rejimi"; sourceSpinner.visibility = android.view.View.GONE
            targetSpinner.visibility = android.view.View.GONE
        })
        tabs.addView(makeButton("Turist tərcüməsi") {
            mode = "tourist"; status.text = "Danışıq və tərcümə rejimi"
            sourceSpinner.visibility = android.view.View.VISIBLE
            targetSpinner.visibility = android.view.View.VISIBLE
        })
        root.addView(tabs)
        sourceSpinner = Spinner(this)
        targetSpinner = Spinner(this)
        val labels = languages.map { it.first }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        sourceSpinner.adapter = adapter
        targetSpinner.adapter = adapter
        sourceSpinner.setSelection(0)
        targetSpinner.setSelection(1)
        sourceSpinner.onItemSelectedListener = spinnerListener { sourceCode = languages[it].second }
        targetSpinner.onItemSelectedListener = spinnerListener { targetCode = languages[it].second }
        sourceSpinner.visibility = android.view.View.GONE
        targetSpinner.visibility = android.view.View.GONE
        root.addView(sourceSpinner)
        val swap = makeButton("⇄ Dilləri dəyiş") {
            val old = sourceSpinner.selectedItemPosition
            sourceSpinner.setSelection(targetSpinner.selectedItemPosition)
            targetSpinner.setSelection(old)
        }
        root.addView(swap)
        root.addView(targetSpinner)
        status = TextView(this).apply {
            text = "Mikrofon düyməsinə toxunaraq danışın."
            textSize = 14f; setTextColor(Color.rgb(255, 204, 90)); setPadding(2, 14, 2, 10)
        }
        root.addView(status)
        val mic = makeButton("🎙 Danışığı dinlə və mətnə çevir") { startSpeech() }
        root.addView(mic, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 56))
        notes = EditText(this).apply {
            hint = "Danışıq mətni burada görünəcək. Mətni redaktə edə bilərsiniz."
            textSize = 17f; gravity = Gravity.TOP
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(29, 34, 43)); minLines = 6
        }
        root.addView(notes, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = 10 })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(makeButton("Tərcümə et") { translateText() })
        actions.addView(makeButton("Səsləndir") { speakText() })
        root.addView(actions)
        val actions2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions2.addView(makeButton("Yadda saxla") { saveNote() })
        actions2.addView(makeButton("Paylaş") { shareNote() })
        actions2.addView(makeButton("Təmizlə") { notes.text.clear() })
        root.addView(actions2)
        root.addView(TextView(this).apply {
            text = "Nitqin tanınması və səsləndirmə telefondakı dil paketlərindən asılıdır. Tərcümə üçün internet lazımdır."
            textSize = 11f; setTextColor(Color.LTGRAY); setPadding(2, 10, 2, 0)
        })
        setContentView(root)
        notes.setText(getPreferences(MODE_PRIVATE).getString("saved_note", ""))
    }

    private fun spinnerListener(onSelect: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onNothingSelected(parent: AdapterView<*>?) {}
        override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { onSelect(position) }
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label; isAllCaps = false; textSize = 12f
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(2, 3, 2, 3) }
        }

    private fun startSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (mode == "lecture") "az-AZ" else sourceCode)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (mode == "lecture") "az-AZ" else sourceCode)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Danışın")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, 1001)
            status.text = "Dinləyir..."
        } catch (_: Exception) {
            status.text = "Nitq tanıma xidməti tapılmadı. Google nitq xidmətini yoxlayın."
        }
    }

    @Deprecated("Deprecated by Android; retained for compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val old = notes.text.toString()
                notes.setText(if (old.isBlank() || mode == "tourist") spoken else "$old\n$spoken")
                status.text = "Nitq mətnə çevrildi"
                if (mode == "tourist") translateText()
            } else status.text = "Nitq tanınmadı. Yenidən cəhd edin."
        }
    }

    private fun translateText() {
        val original = notes.text.toString().trim()
        if (original.isEmpty()) { status.text = "Əvvəlcə danışın və ya mətn daxil edin."; return }
        if (mode != "tourist") { status.text = "Tərcümə üçün Turist tərcüməsi rejiminə keçin."; return }
        if (sourceCode == targetCode) { status.text = "Mənbə və hədəf dillər fərqlənməlidir."; return }
        status.text = "Tərcümə edilir..."
        worker.execute {
            try {
                val q = URLEncoder.encode(original, "UTF-8")
                val pair = URLEncoder.encode("$sourceCode|$targetCode", "UTF-8")
                val conn = URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair").openConnection() as HttpURLConnection
                conn.connectTimeout = 15000; conn.readTimeout = 15000
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val translated = JSONObject(json).getJSONObject("responseData").getString("translatedText")
                runOnUiThread { notes.setText(translated); status.text = "Tərcümə hazırdır: $sourceCode → $targetCode" }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Tərcümə alınmadı. İnterneti yoxlayın və yenidən cəhd edin." }
            }
        }
    }

    private fun speakText() {
        val text = notes.text.toString().trim()
        if (text.isEmpty()) { status.text = "Səsləndirmək üçün mətn yoxdur."; return }
        val code = if (mode == "lecture") "az" else targetCode
        val locale = Locale.forLanguageTag(code)
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED)
            status.text = "Bu dil üçün telefonda TTS səs paketi yoxdur."
        else tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "azerivoice")
    }

    private fun saveNote() {
        getPreferences(MODE_PRIVATE).edit().putString("saved_note", notes.text.toString()).apply()
        status.text = "Qeyd telefonda saxlanıldı."
    }

    private fun shareNote() {
        val text = notes.text.toString()
        if (text.isBlank()) { status.text = "Paylaşmaq üçün mətn yoxdur."; return }
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        startActivity(Intent.createChooser(send, "Mətni paylaş"))
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale.forLanguageTag("az")
    }

    override fun onDestroy() {
        tts.shutdown(); worker.shutdown(); super.onDestroy()
    }
}

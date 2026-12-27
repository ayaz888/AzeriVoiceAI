package az.azerivoice.ai

import android.app.Activity
import android.content.Intent
import android.content.ContentValues
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import java.io.ByteArrayOutputStream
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
    private lateinit var testPreview: ImageView
    private lateinit var testStatus: TextView
    private lateinit var testResult: TextView
    private lateinit var testApiKey: EditText
    private var testImageBytes: ByteArray? = null
    private var testImageMime = "image/jpeg"
    private var cameraImageUri: Uri? = null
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
        tabs.addView(makeButton("Şəkildən test") { buildTestScreen() })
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


    private fun buildTestScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 14, 18, 14)
            setBackgroundColor(Color.rgb(8, 12, 18))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(makeButton("‹ Geri") { buildScreen() }, LinearLayout.LayoutParams(88, 48))
        header.addView(TextView(this).apply {
            text = "AI TEST HƏLLİ"; textSize = 20f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL; setPadding(12, 0, 0, 0)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, 48, 1f))
        page.addView(header)
        page.addView(TextView(this).apply {
            text = "Şəkli əlavə et — süni intellekt sualları özü oxuyub həll etsin."
            textSize = 14f; setTextColor(Color.rgb(177, 190, 207)); setPadding(2, 8, 2, 12)
        })

        val keyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(14, 10, 14, 10)
            setBackgroundColor(Color.rgb(23, 31, 43))
        }
        keyCard.addView(TextView(this).apply {
            text = "AI BAĞLANTISI"; textSize = 13f; setTextColor(Color.rgb(105, 190, 255))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        testApiKey = EditText(this).apply {
            hint = "Gemini API açarını daxil edin"; textSize = 14f; setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE); setHintTextColor(Color.rgb(130, 145, 164))
            setPadding(12, 8, 12, 8); setBackgroundColor(Color.rgb(35, 46, 61))
            setText(getPreferences(MODE_PRIVATE).getString("gemini_api_key", ""))
        }
        keyCard.addView(testApiKey, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 8 })
        keyCard.addView(TextView(this).apply {
            text = "Açar telefonda saxlanılır • aistudio.google.com/app/apikey"
            textSize = 11f; setTextColor(Color.rgb(160, 174, 192)); setPadding(1, 5, 1, 0)
        })
        page.addView(keyCard)

        val imageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(23, 31, 43))
        }
        imageCard.addView(TextView(this).apply {
            text = "TEST ŞƏKLİ"; textSize = 13f; setTextColor(Color.rgb(255, 204, 90))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        testPreview = ImageView(this).apply {
            setBackgroundColor(Color.rgb(13, 19, 28)); scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Test şəklinin önizləməsi"
        }
        imageCard.addView(testPreview, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 160
        ).apply { topMargin = 8; bottomMargin = 8 })
        val pickers = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pickers.addView(makeButton("📷 Şəkil çək") {
            try {
                val values = ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "test_${System.currentTimeMillis()}.jpg")
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AzeriVoiceAI")
                }
                cameraImageUri = contentResolver.insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                )
                val capture = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    putExtra(android.provider.MediaStore.EXTRA_OUTPUT, cameraImageUri)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivityForResult(capture, 2002)
            } catch (_: Exception) { testStatus.text = "Kamera açıla bilmədi." }
        }, LinearLayout.LayoutParams(0, 48, 1f))
        pickers.addView(makeButton("▧ Qalereya") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }
            startActivityForResult(intent, 2001)
        }, LinearLayout.LayoutParams(0, 48, 1f))
        imageCard.addView(pickers)
        page.addView(imageCard, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 10 })

        testStatus = TextView(this).apply {
            text = "Şəkil seçilən kimi həll avtomatik başlayacaq."
            textSize = 13f; setTextColor(Color.rgb(255, 204, 90)); setPadding(3, 10, 3, 8)
        }
        page.addView(testStatus)
        page.addView(TextView(this).apply {
            text = "CAVABLAR VƏ İZAH"; textSize = 13f
            setTextColor(Color.rgb(105, 190, 255)); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(2, 2, 2, 7)
        })
        val resultScroll = ScrollView(this).apply {
            isFillViewport = true; setBackgroundColor(Color.rgb(23, 31, 43))
        }
        testResult = TextView(this).apply {
            text = "Hər sualın cavabı və izahı burada görünəcək."
            textSize = 15f; setTextColor(Color.WHITE); setPadding(14, 14, 14, 14)
        }
        resultScroll.addView(testResult)
        page.addView(resultScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = 2 })
        setContentView(page)
    }

    private fun setTestImage(bitmap: Bitmap) {
        val scale = minOf(1f, 1600f / maxOf(bitmap.width, bitmap.height))
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true
        ) else bitmap
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, output)
        testImageBytes = output.toByteArray()
        testImageMime = "image/jpeg"
        testPreview.setImageBitmap(scaled)
        testStatus.text = "Şəkil hazırdır. Sualları oxutmaq üçün düyməyə toxunun."
        testResult.text = "Hələ cavab təhlili aparılmayıb."
    }


    private fun highlightCorrectAnswers(answer: String): CharSequence {
        val styled = SpannableString(answer)
        var start = 0
        while (start < answer.length) {
            val foundEnd = answer.indexOf('\n', start)
            val end = if (foundEnd < 0) answer.length else foundEnd
            val line = answer.substring(start, end)
            if (line.contains("Düzgün cavab", ignoreCase = true)) {
                styled.setSpan(
                    ForegroundColorSpan(Color.rgb(80, 220, 120)),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            start = end + 1
        }
        return styled
    }

    private fun analyzeTestImage() {
        val image = testImageBytes
        if (image == null) { testStatus.text = "Əvvəlcə şəkil çəkin və ya qalereyadan seçin."; return }
        val key = testApiKey.text.toString().trim()
        if (key.isEmpty()) { testStatus.text = "Gemini API açarını daxil edin."; return }
        getPreferences(MODE_PRIVATE).edit().putString("gemini_api_key", key).apply()
        testStatus.text = "Şəkil oxunur və suallar təhlil edilir..."
        testResult.text = "Zəhmət olmasa gözləyin..."
        worker.execute {
            try {
                val prompt = """
                    You are an accurate educational test-solving assistant.
                    Read every visible question and all answer options in this image.
                    Identify the correct option for each question.
                    Format each question as a separate block. Start the answer line exactly with "Düzgün cavab: [A/B/C/D] — [answer text]". Add a short "İzah:" line in Azerbaijani.
                    If the image is unclear or the answer cannot be established confidently, write "Əmin deyiləm" instead of a guessed answer.
                    Do not omit visible questions. Separate each answer clearly.
                """.trimIndent()
                val parts = org.json.JSONArray()
                    .put(JSONObject().put("text", prompt))
                    .put(JSONObject().put("inline_data", JSONObject()
                        .put("mime_type", testImageMime)
                        .put("data", Base64.encodeToString(image, Base64.NO_WRAP))))
                val body = JSONObject().put("contents", org.json.JSONArray().put(
                    JSONObject().put("parts", parts)
                )).put("generationConfig", JSONObject().put("temperature", 0.1))
                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:streamGenerateContent?alt=sse"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("x-goog-api-key", key)
                }
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val response = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    conn.disconnect()
                    val detail = try { JSONObject(response).optJSONObject("error")?.optString("message") }
                        catch (_: Exception) { null }
                    throw IllegalStateException(detail?.takeIf { it.isNotBlank() } ?: "Server xətası: HTTP $code")
                }
                val answer = StringBuilder()
                conn.inputStream.bufferedReader().use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (!line.startsWith("data:")) continue
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isEmpty() || payload == "[DONE]") continue
                        try {
                            val candidates = JSONObject(payload).optJSONArray("candidates") ?: continue
                            val partsOut = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                                ?: continue
                            for (i in 0 until partsOut.length()) {
                                val piece = partsOut.optJSONObject(i)?.optString("text").orEmpty()
                                if (piece.isNotEmpty()) answer.append(piece)
                            }
                            val liveText = answer.toString()
                            runOnUiThread { testResult.text = highlightCorrectAnswers(liveText) }
                        } catch (_: Exception) { /* ignore non-text stream events */ }
                    }
                }
                conn.disconnect()
                if (answer.isEmpty()) throw IllegalStateException("AI cavab qaytarmadı.")
                runOnUiThread {
                    testResult.text = highlightCorrectAnswers(answer.toString())
                    testStatus.text = "Həll tamamlandı. Cavablar addım-addım göstərildi."
                }
            } catch (e: Exception) {
                runOnUiThread {
                    testStatus.text = "Təhlil alınmadı: ${e.message ?: "Naməlum xəta"}"
                    testResult.text = "API açarını, internet bağlantısını və şəklin aydınlığını yoxlayın."
                }
            }
        }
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
        if (resultCode == RESULT_OK && requestCode == 2001) {
            val uri: Uri? = data?.data
            if (uri != null) {
                try {
                    val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    if (bitmap != null) setTestImage(bitmap) else testStatus.text = "Şəkil oxuna bilmədi."
                } catch (_: Exception) { testStatus.text = "Şəkli açmaq mümkün olmadı." }
            }
            return
        }
        if (resultCode == RESULT_OK && requestCode == 2002) {
            try {
                val bitmap = cameraImageUri?.let { uri ->
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                } ?: (data?.extras?.get("data") as? Bitmap)
                if (bitmap != null) setTestImage(bitmap)
                else testStatus.text = "Kameradan şəkil alınmadı. Yenidən cəhd edin."
            } catch (_: Exception) {
                testStatus.text = "Kamera şəkli oxuna bilmədi."
            }
            return
        }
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

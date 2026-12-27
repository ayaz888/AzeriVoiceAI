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
import android.graphics.drawable.GradientDrawable
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.app.AlertDialog
import android.text.InputType
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.SecretKey
import java.security.KeyStore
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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var notes: EditText
    private lateinit var status: TextView
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner
    private lateinit var tts: TextToSpeech
    private lateinit var testPreview: ImageView
    private lateinit var testStatus: TextView
    private lateinit var testResult: TextView
    private lateinit var testAnswer: TextView
    private var testImageBytes: ByteArray? = null
    private var testImageMime = "image/jpeg"
    private var cameraImageUri: Uri? = null
    private var originalTestBitmap: Bitmap? = null
    private var recognizedLines: List<Pair<String, Rect>> = emptyList()
    private var aiRequestInProgress = false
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
        window.statusBarColor = Color.rgb(8, 15, 25)
        window.navigationBarColor = Color.rgb(8, 15, 25)
        tts = TextToSpeech(this, this)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(14))
            setBackgroundColor(Color.rgb(8, 15, 25))
        }
        root.addView(TextView(this).apply {
            text = "AzeriVoice AI"; textSize = 29f; setTextColor(Color.rgb(235, 250, 250))
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(4))
        })
        root.addView(TextView(this).apply {
            text = "Danışığı mətnə çevir • Qeydləri saxla • Tərcümə et"
            textSize = 13f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(12))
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
            textSize = 14f; setTextColor(Color.rgb(255, 204, 90)); setPadding(dp(2), dp(10), dp(2), dp(8))
        }
        root.addView(status)
        val mic = makeButton("🎙 Danışığı dinlə və mətnə çevir") { startSpeech() }
        root.addView(mic, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)))
        notes = EditText(this).apply {
            hint = "Danışıq mətni burada görünəcək. Mətni redaktə edə bilərsiniz."
            textSize = 17f; gravity = Gravity.TOP
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setPadding(dp(12), dp(12), dp(12), dp(12))
            background = roundedBackground(Color.rgb(20, 32, 45), 18); minLines = 4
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
            textSize = 11f; setTextColor(Color.LTGRAY); setPadding(dp(2), dp(8), dp(2), 0)
        })
        setContentView(root)
        notes.setText(getPreferences(MODE_PRIVATE).getString("saved_note", ""))
    }


    private fun buildTestScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(Color.rgb(8, 15, 25))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(makeButton("‹ Geri") { buildScreen() }, LinearLayout.LayoutParams(dp(76), dp(44)))
        header.addView(TextView(this).apply {
            text = "ŞƏKİLDƏN TEST"; textSize = 19f; setTextColor(Color.rgb(235, 250, 250))
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), 0, 0, 0)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        page.addView(header)
        page.addView(TextView(this).apply {
            text = "Şəkli çək və ya qalereyadan seç. Oxuma və cavablandırma avtomatik başlayacaq."
            textSize = 14f; setTextColor(Color.rgb(177, 190, 207)); setPadding(dp(2), dp(6), dp(2), dp(8))
        })

        page.addView(TextView(this).apply {
            text = "AÇARSIZ TEST REJİMİ • Telefon şəkildən yazıları oxuyur. Cavabın avtomatik həlli hələ məhduddur."
            textSize = 13f; setTextColor(Color.rgb(105, 190, 255))
            setPadding(dp(4), dp(6), dp(4), dp(8))
        })

        val imageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(10), dp(10), dp(10))
            background = roundedBackground(Color.rgb(18, 31, 45), 18)
        }
        imageCard.addView(TextView(this).apply {
            text = "TEST ŞƏKLİ"; textSize = 13f; setTextColor(Color.rgb(255, 204, 90))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        testPreview = ImageView(this).apply {
            background = roundedBackground(Color.rgb(10, 20, 31), 14); scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Test şəklinin önizləməsi"
        }
        imageCard.addView(testPreview, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(minOf(110, (resources.displayMetrics.heightPixels / resources.displayMetrics.density * 0.14f).toInt()))
        ).apply { topMargin = dp(6); bottomMargin = dp(6) })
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
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        pickers.addView(makeButton("▧ Qalereya") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }
            startActivityForResult(intent, 2001)
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        imageCard.addView(pickers)
        testStatus = TextView(this).apply {
            text = "Əvvəlcə şəkil çəkin və ya qalereyadan seçin."
            textSize = 13f; setTextColor(Color.rgb(255, 204, 90)); setPadding(dp(3), dp(5), dp(3), dp(3))
        }
        imageCard.addView(testStatus)
        page.addView(imageCard, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 10 })
        val resultScroll = ScrollView(this).apply {
            isFillViewport = true; setBackgroundColor(Color.rgb(23, 31, 43))
        }
        val resultContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(12))
        }
        resultContent.addView(TextView(this).apply {
            text = "OXUNAN TEST MƏTNİ"; textSize = 13f
            setTextColor(Color.rgb(105, 190, 255)); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(2), dp(2), dp(5))
        })
        testResult = TextView(this).apply {
            text = "Şəkildəki suallar və cavab variantları burada görünəcək."
            textSize = 15f; setTextColor(Color.WHITE); setPadding(dp(2), dp(6), dp(2), dp(14))
        }
        resultContent.addView(testResult)
        resultContent.addView(android.view.View(this).apply {
            setBackgroundColor(Color.rgb(65, 83, 101))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            bottomMargin = dp(10)
        })
        resultContent.addView(TextView(this).apply {
            text = "CAVABLAR VƏ İZAH"; textSize = 13f
            setTextColor(Color.rgb(80, 220, 120)); typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(2), dp(2), dp(5))
        })
        testAnswer = TextView(this).apply {
            text = "Cavablar bu hissədə sual nömrəsi ilə ayrıca göstəriləcək."
            textSize = 15f; setTextColor(Color.rgb(220, 230, 240))
            setPadding(dp(2), dp(6), dp(2), dp(6))
        }
        resultContent.addView(testAnswer)
        resultScroll.addView(resultContent)
        page.addView(resultScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = dp(2) })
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
        originalTestBitmap = scaled.copy(Bitmap.Config.ARGB_8888, true)
        recognizedLines = emptyList()
        aiRequestInProgress = false
        testStatus.text = "Şəkil seçildi. Avtomatik oxunur və cavablandırılır..."
        testResult.text = "Şəkildəki mətn oxunur..."
        testAnswer.text = "Süni intellekt cavabları hazırlayır..."
        analyzeTestImage()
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

    // Şəkil seçilən kimi OCR başlayır, sonra OpenAI Responses API şəkli təhlil edir.
    private fun analyzeTestImage() {
        val image = testImageBytes
        if (image == null) {
            testStatus.text = "Əvvəlcə şəkil çəkin və ya qalereyadan seçin."
            return
        }
        if (aiRequestInProgress) return
        testStatus.text = "Şəkildəki yazılar telefonda oxunur..."
        testResult.text = "Bir az gözləyin..."
        testAnswer.text = "Mətn oxunduqdan sonra cavablar bu hissədə ayrıca göstəriləcək."
        try {
            val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size)
            val input = InputImage.fromBitmap(bitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(input)
                .addOnSuccessListener { result ->
                    val recognized = result.text.trim()
                    recognizedLines = result.textBlocks.flatMap { block -> block.lines.mapNotNull { line -> line.boundingBox?.let { line.text to Rect(it) } } }
                    if (recognized.isBlank()) {
                        testStatus.text = "Mətn tapılmadı. Şəkli daha aydın və düz çəkin."
                        testResult.text = "Heç bir yazı tanınmadı."
                        testAnswer.text = "Cavab hazırlamaq mümkün deyil: əvvəlcə test mətni oxunmalıdır."
                    } else {
                        testStatus.text = "Mətn tanındı. Süni intellekt cavabları yoxlayır..."
                        testResult.text = recognized
                        testAnswer.text = "Cavablar hazırlanır..."
                        requestAiAnswers(image, recognized)
                    }
                    recognizer.close()
                }
                .addOnFailureListener { error ->
                    testStatus.text = "Mətn oxunmadı: ${error.localizedMessage ?: "Naməlum xəta"}"
                    testResult.text = "Şəkli yenidən çəkin və ya qalereyadan başqa şəkil seçin."
                    testAnswer.text = "Oxunmuş test olmadığı üçün cavab göstərilmir."
                    recognizer.close()
                }
        } catch (e: Exception) {
            testStatus.text = "Şəkil emal edilə bilmədi: ${e.localizedMessage ?: "Naməlum xəta"}"
            testResult.text = "Başqa şəkil ilə yenidən yoxlayın."
            testAnswer.text = "Oxunmuş test olmadığı üçün cavab göstərilmir."
        }
    }


    private fun requestAiAnswers(imageBytes: ByteArray, recognized: String) {
        val key = readApiKey()
        if (key.isNullOrBlank()) { showApiKeyDialog(imageBytes, recognized); return }
        if (aiRequestInProgress) return
        aiRequestInProgress = true
        testStatus.text = "Süni intellekt bütün sualları həll edir..."
        worker.execute {
            try {
                val base64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                val prompt = """
                    Bu şəkil test sualları və cavab variantlarıdır. Bütün görünən sualları ardıcıllıqla həll et.
                    Əvvəlcə OCR mətni: $recognized
                    Yalnız JSON qaytar:
                    {"answers":[{"question":1,"option":"A","option_text":"variantın şəkildəki tam mətni","explanation":"qısa izah","confidence":"high"}]}
                    Əmin olmadıqda option boş saxla. Heç bir sualı uydurma.
                """.trimIndent()
                val content = org.json.JSONArray()
                    .put(JSONObject().put("type","input_text").put("text",prompt))
                    .put(JSONObject().put("type","input_image").put("image_url","data:image/jpeg;base64,$base64").put("detail","high"))
                val body = JSONObject().put("model","gpt-4.1-mini")
                    .put("input",org.json.JSONArray().put(JSONObject().put("role","user").put("content",content)))
                val conn = URL("https://api.openai.com/v1/responses").openConnection() as HttpURLConnection
                conn.requestMethod="POST"; conn.connectTimeout=30000; conn.readTimeout=90000; conn.doOutput=true
                conn.setRequestProperty("Authorization","Bearer $key")
                conn.setRequestProperty("Content-Type","application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code=conn.responseCode
                val stream=if(code in 200..299) conn.inputStream else conn.errorStream
                val responseText=stream.bufferedReader().use{it.readText()}
                conn.disconnect()
                if(code !in 200..299) throw Exception(parseApiError(responseText,code))
                val outputText=extractResponseText(JSONObject(responseText))
                val start=outputText.indexOf('{'); val end=outputText.lastIndexOf('}')
                if(start<0 || end<=start) throw Exception("AI cavabı JSON formatında deyil")
                val answers=JSONObject(outputText.substring(start,end+1)).optJSONArray("answers") ?: org.json.JSONArray()
                val display=StringBuilder()
                for(i in 0 until answers.length()) {
                    val a=answers.optJSONObject(i) ?: continue
                    val q=a.optInt("question",i+1); val option=a.optString("option","").uppercase(Locale.ROOT)
                    val explanation=a.optString("explanation","")
                    if(option.isBlank()) display.append("$q. Cavab dəqiq müəyyən edilmədi.").append('\n')
                    else {
                        display.append("$q. $option").append('\n')
                        if(explanation.isNotBlank()) display.append("   İzah: $explanation").append('\n')
                    }
                    display.append('\n')
                }
                val resultText=if(display.isBlank()) "Cavab tapılmadı. Şəkli daha aydın çəkin." else display.toString().trim()
                runOnUiThread {
                    testAnswer.text=resultText
                    val marked=drawAnswerMarks(answers)
                    testStatus.text=if(marked>0) "Hazırdır: $marked cavab şəklin üzərində işarələndi."
                        else "Cavablar hazırdır, amma variantların yeri şəkildə dəqiq tapılmadı."
                    aiRequestInProgress=false
                }
            } catch(e:Exception) {
                runOnUiThread {
                    val errorMessage = e.message ?: "Xəta"
                    testStatus.text="Süni intellekt cavabı alınmadı: $errorMessage"
                    testAnswer.text="İnterneti və API açarını yoxlayın. Yenidən şəkil seçərək təkrar cəhd edə bilərsiniz."
                    aiRequestInProgress=false
                }
            }
        }
    }

    private fun extractResponseText(response: JSONObject): String {
        val direct=response.optString("output_text","")
        if(direct.isNotBlank()) return direct
        val output=response.optJSONArray("output") ?: return ""
        val parts=StringBuilder()
        for(i in 0 until output.length()) {
            val item=output.optJSONObject(i) ?: continue
            val content=item.optJSONArray("content") ?: continue
            for(j in 0 until content.length()) {
                val part=content.optJSONObject(j) ?: continue
                if(part.optString("type")=="output_text") parts.append(part.optString("text"))
            }
        }
        return parts.toString()
    }

    private fun parseApiError(body:String,code:Int):String =
        try { JSONObject(body).getJSONObject("error").optString("message","HTTP $code") }
        catch(_:Exception) { "HTTP $code" }

    private fun drawAnswerMarks(answers:org.json.JSONArray):Int {
        val source=originalTestBitmap ?: return 0
        val marked=source.copy(Bitmap.Config.ARGB_8888,true)
        val canvas=Canvas(marked)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=Color.rgb(25,210,100); style=Paint.Style.STROKE
            strokeWidth=maxOf(5f,source.width/250f)
        }
        var count=0
        for(i in 0 until answers.length()) {
            val answer=answers.optJSONObject(i) ?: continue
            val option=answer.optString("option","").uppercase(Locale.ROOT)
            if(option.isBlank()) continue
            val exactText=answer.optString("option_text","").trim()
            // Əvvəlcə AI-nin qaytardığı tam variant mətnini axtarırıq.
            // OCR xırda fərqlə oxuyubsa, sonra variant hərfi ilə ehtiyat axtarış edirik.
            val exactCandidates=recognizedLines.filter { (line,_) ->
                exactText.length>=5 && line.contains(exactText,ignoreCase=true)
            }
            val letterPattern=Regex("^\\s*[\\(\\[]?\\s*${Regex.escape(option)}\\s*[\\)\\].、:;\\-]\\s*.*",RegexOption.IGNORE_CASE)
            val fallbackCandidates=recognizedLines.filter { (line,_) -> letterPattern.matches(line) }
            val box=(exactCandidates.firstOrNull() ?: fallbackCandidates.firstOrNull())?.second ?: continue
            val expanded=Rect(box).apply { inset(-dp(4),-dp(3)) }
            canvas.drawRoundRect(expanded.left.toFloat(),expanded.top.toFloat(),expanded.right.toFloat(),
                expanded.bottom.toFloat(),10f,10f,paint)
            count++
        }
        if(count>0) testPreview.setImageBitmap(marked)
        return count
    }

    private fun showApiKeyDialog(imageBytes:ByteArray,recognized:String) {
        val input=EditText(this).apply {
            hint="sk-... API açarı"
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle("OpenAI API açarı")
            .setMessage("Avtomatik cavablandırma üçün şəxsi OpenAI API açarınızı bir dəfə daxil edin. Açar Android Keystore ilə şifrələnərək telefonda saxlanacaq. Onu söhbətdə paylaşmayın.")
            .setView(input).setNegativeButton("Sonra",null)
            .setPositiveButton("Yadda saxla və davam et") { _,_ ->
                val key=input.text.toString().trim()
                if(!key.startsWith("sk-") || key.length<20) testStatus.text="API açarı düzgün görünmür. Yenidən şəkil seçin."
                else { saveApiKey(key); requestAiAnswers(imageBytes,recognized) }
            }.show()
    }

    private fun saveApiKey(value:String) {
        try {
            val keyStore=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
            val secret=keyStore.getKey("AzeriVoiceAI_OpenAI",null) as? SecretKey ?: generateEncryptionKey()
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,secret)
            val packed=cipher.iv+cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            getPreferences(MODE_PRIVATE).edit().putString("openai_key_enc",Base64.encodeToString(packed,Base64.NO_WRAP)).apply()
        } catch(e:Exception) { val errorMessage = e.message ?: "Xəta"; testStatus.text="Açarı təhlükəsiz saxlamaq mümkün olmadı: $errorMessage" }
    }

    private fun readApiKey():String? {
        return try {
            val packedText=getPreferences(MODE_PRIVATE).getString("openai_key_enc",null) ?: return null
            val packed=Base64.decode(packedText,Base64.NO_WRAP)
            val iv=packed.copyOfRange(0,12); val encrypted=packed.copyOfRange(12,packed.size)
            val keyStore=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
            val secret=keyStore.getKey("AzeriVoiceAI_OpenAI",null) as SecretKey
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,secret,GCMParameterSpec(128,iv))
            String(cipher.doFinal(encrypted),Charsets.UTF_8)
        } catch(_:Exception) { null }
    }

    private fun generateEncryptionKey():SecretKey {
        val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("AzeriVoiceAI_OpenAI",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }


    private fun spinnerListener(onSelect: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onNothingSelected(parent: AdapterView<*>?) {}
        override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { onSelect(position) }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun roundedBackground(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = if (resources.displayMetrics.widthPixels / resources.displayMetrics.density < 360f) 10.5f else 12f
            minHeight = dp(44)
            setTextColor(Color.rgb(235, 250, 250))
            background = roundedBackground(Color.rgb(25, 65, 75), 14)
            elevation = 2f
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }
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

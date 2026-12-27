package az.azerivoice.ai

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val bg = Color.rgb(9, 13, 20)
    private val card = Color.rgb(20, 34, 43)
    private val green = Color.rgb(53, 190, 157)
    private val blue = Color.rgb(67, 139, 224)
    private val muted = Color.rgb(165, 181, 194)
    private val white = Color.WHITE
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private var isLectureRecording = false
    private var lectureFinalizing = false
    private var lectureAutoSaveOnFinish = false
    private var isTouristRecording = false
    private var touristFinalizing = false
    private var touristDraft = ""
    private var touristFromCode = "az"
    private var touristToCode = "en"
    private var conversationActive = false
    private var isTranslating = false
    private var listeningCode = "az"
    private var lectureLanguageCode = "en"
    private var lectureTranslation = ""
    private var lectureLanguageSpinner: Spinner? = null
    private var lectureTranslatedView: TextView? = null
    private var sourceCode = "az"
    private var targetCode = "en"
    private var latestTranslation = ""
    private var latestTranslationCode = "en"
    private var lectureNotesBox: LinearLayout? = null
    private var touristHistoryBox: LinearLayout? = null
    private var conversationHistoryBox: LinearLayout? = null
    private var activeConversation: JSONObject? = null

    private lateinit var page: LinearLayout
    private var statusView: TextView? = null
    private var lectureText: EditText? = null
    private var touristInput: EditText? = null
    private var translatedView: TextView? = null
    private var sourceSpinner: Spinner? = null
    private var targetSpinner: Spinner? = null
    private var lectureButton: Button? = null
    private var liveButton: Button? = null
    private var touristVoiceButton: Button? = null
    private val languages = listOf(
        Language("🇦🇿 Azərbaycan dili", "az", "az-AZ"),
        Language("🇬🇧 English", "en", "en-US"),
        Language("🇹🇷 Türkçe", "tr", "tr-TR"),
        Language("🇷🇺 Русский", "ru", "ru-RU"),
        Language("🇸🇦 العربية", "ar", "ar-SA"),
        Language("🇩🇪 Deutsch", "de", "de-DE"),
        Language("🇫🇷 Français", "fr", "fr-FR"),
        Language("🇪🇸 Español", "es", "es-ES"),
        Language("🇮🇷 فارسی", "fa", "fa-IR"),
        Language("🇬🇪 ქართული", "ka", "ka-GE"),
        Language("🇨🇳 中文", "zh-CN", "zh-CN")
    )
    private data class Language(val title: String, val code: String, val speechTag: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        tts = TextToSpeech(this, this)
        showHome()
    }

    private fun basePage(): LinearLayout {
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(26))
            setBackgroundColor(bg)
        }
        return page
    }

    private fun showHome() {
        val root = basePage()
        root.addView(row(
            label("◉", 27f, green, true),
            column(
                label("VoiceMate", 27f, white, true),
                label("Səsin və sözlərin köməkçisi", 12f, muted)
            )
        ))
        root.addView(label("Salam! 👋", 29f, white, true).apply { setPadding(0, dp(34), 0, dp(3)) })
        root.addView(label("Bu gün nə etmək istəyirsən?", 18f, white, true))
        root.addView(label("Qeydlərini saxla, dilləri asanlıqla tərcümə et.", 13f, muted).apply {
            setPadding(0, dp(7), 0, dp(22))
        })
        root.addView(homeCard(
            "01  ·  QEYD", "Dərs qeydi", "Danış, yaz və qeydlərini mətn şəklində saxla.",
            "🎙  Səsli qeyd", "✍  Yazılı qeyd", green
        ) { showLecture() })
        root.addView(homeCard(
            "02  ·  TƏRCÜMƏ", "Turist tərcümə", "Dünyanın hər yerində insanlarla öz dilində danış.",
            "⇄  Canlı danışıq", "文  Yazılı tərcümə", blue
        ) { showTourist() })
        root.addView(label("Sadə  •  Sürətli  •  Rahat", 12f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        })
        setContentView(root)
    }

    private fun homeCard(
        tag: String, title: String, description: String,
        first: String, second: String, accent: Int, action: () -> Unit
    ): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(17), dp(17), dp(17))
            background = rounded(if (accent == green) Color.rgb(17, 45, 43) else Color.rgb(20, 37, 59), accent, 18)
        }
        box.addView(label(tag, 11f, accent, true))
        box.addView(label(title, 24f, white, true).apply { setPadding(0, dp(10), 0, dp(5)) })
        box.addView(label(description, 13f, muted))
        val actions = row(
            chip(first, accent),
            chip(second, accent)
        ).apply { setPadding(0, dp(14), 0, 0) }
        box.addView(actions)
        box.setOnClickListener { action() }
        box.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) }
        return box
    }

    private fun showLecture() {
        val root = basePage()
        root.addView(header("Dərs qeydi"))
        root.addView(label("Səsi yaz, mətnə çevir və qeydlərini saxla.", 13f, muted).apply {
            setPadding(0, 0, 0, dp(15))
        })
        val status = label("Hazırdır. Yazmağa başlamaq üçün düyməyə toxun.", 13f, green)
        statusView = status
        root.addView(panel(status))
        lectureLanguageSpinner = languageSpinner().apply {
            setSelection(languages.indexOfFirst { it.code == lectureLanguageCode }.coerceAtLeast(0))
            onItemSelectedListener = spinnerListener { lectureLanguageCode = languages[it].code }
        }
        root.addView(spinnerPanel("DANIŞIQ / DƏRSİN DİLİ", lectureLanguageSpinner!!))
        root.addView(label("Danışılan dilə uyğun seçim edin.",11f,muted))
        val rec = actionButton("●  Səsli qeydə başla", green) { toggleLectureRecording() }
        lectureButton = rec
        root.addView(rec)
        root.addView(actionButton("Mətnə çevir / yazını tamamla", blue) {
            completeLectureNote()
        })
        root.addView(label("Yazı ilə qeyd", 17f, white, true).apply {
            setPadding(0, dp(18), 0, dp(8))
        })
        val edit = EditText(this).apply {
            hint = "Qeydinizi burada yazın və ya səsdən tanınan mətni redaktə edin..."
            setHintTextColor(Color.rgb(112, 128, 143))
            setTextColor(white)
            textSize = 16f
            gravity = Gravity.TOP
            minLines = 6
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(13), dp(13), dp(13), dp(13))
            background = rounded(Color.rgb(24, 31, 42), Color.rgb(48, 62, 76), 14)
        }
        lectureText = edit
        root.addView(edit, LinearLayout.LayoutParams(-1, dp(170)))
        root.addView(actionButton("Azərbaycan dilinə tərcümə et", blue) { translateLectureDraft() })
        lectureTranslatedView = label("Azərbaycan dilinə tərcümə burada görünəcək.",14f,white)
        root.addView(panel(lectureTranslatedView!!))
        root.addView(row(
            actionButton("Yadda saxla", green) { saveLectureNote() },
            actionButton("Qeydlərim", blue) { showNoteHistory() }
        ))
        root.addView(label("SAXLANILMIŞ QEYDLƏR", 14f, green, true).apply { setPadding(0, dp(18), 0, dp(8)) })
        lectureNotesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(lectureNotesBox)
        renderLectureNotes()
        root.addView(actionButton("‹  Əsas menyu", Color.rgb(48, 58, 70)) { stopLectureRecording(); showHome() })
        setContentView(root)
    }

    private fun showTourist() {
        val root = basePage()
        root.addView(header("Turist tərcümə"))
        root.addView(label("Danışın — VoiceMate hər iki tərəfin sözlərini tərcümə etsin.", 13f, muted).apply {
            setPadding(0, 0, 0, dp(14))
        })
        val status = label("Danışıq dillərini seçin.", 13f, blue)
        statusView = status
        root.addView(panel(status))

        root.addView(label("DANIŞIQ DİLLƏRİ", 11f, muted, true).apply {
            setPadding(0, dp(14), 0, dp(6))
        })
        val languageRow = row()
        sourceSpinner = languageSpinner()
        targetSpinner = languageSpinner()
        sourceSpinner?.setSelection(0)
        targetSpinner?.setSelection(1)
        sourceSpinner?.onItemSelectedListener = spinnerListener { sourceCode = languages[it].code }
        targetSpinner?.onItemSelectedListener = spinnerListener { targetCode = languages[it].code }
        languageRow.addView(spinnerPanel("Sənin dilin", sourceSpinner!!), LinearLayout.LayoutParams(0, -2, 1f))
        languageRow.addView(spinnerPanel("Qarşı tərəf", targetSpinner!!), LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(languageRow)
        root.addView(actionButton("⇄  Dilləri dəyiş", Color.rgb(44, 65, 88)) {
            val a = sourceSpinner?.selectedItemPosition ?: 0
            val b = targetSpinner?.selectedItemPosition ?: 1
            sourceSpinner?.setSelection(b)
            targetSpinner?.setSelection(a)
        })

        root.addView(actionButton("🎙  Səs yaz və tərcümə et", green) {
            if (isTouristRecording) stopTouristRecording() else startTouristRecording()
        }.also { touristVoiceButton = it })
        root.addView(actionButton("⇄  İkitərəfli canlı danışığı başlat", blue) {
            if (conversationActive) stopConversation() else startConversation()
        }.also { liveButton = it })
        root.addView(label("Yazılı tərcümə", 17f, white, true).apply {
            setPadding(0, dp(17), 0, dp(7))
        })
        val input = EditText(this).apply {
            hint = "Mətni bura yazın..."
            setHintTextColor(Color.rgb(112, 128, 143))
            setTextColor(white)
            textSize = 16f
            minLines = 3
            gravity = Gravity.TOP
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(13), dp(13), dp(13), dp(13))
            background = rounded(Color.rgb(24, 31, 42), Color.rgb(48, 62, 76), 14)
        }
        touristInput = input
        root.addView(input, LinearLayout.LayoutParams(-1, dp(105)))
        root.addView(actionButton("Mətni tərcümə et", green) { translateManualText() })
        val result = label("Tərcümə burada görünəcək.", 16f, white)
        translatedView = result
        val resultRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(8), dp(14))
            background = rounded(card, Color.rgb(42, 64, 75), 13)
            addView(result, LinearLayout.LayoutParams(0, -2, 1f))
            addView(actionButton("🔊", blue) { speakTranslated() }.apply {
                textSize = 19f
                layoutParams = LinearLayout.LayoutParams(dp(54), dp(48)).apply { marginStart = dp(8) }
                contentDescription = "Tərcüməni səsləndir"
            })
        }
        root.addView(resultRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        root.addView(actionButton("Tarixçəyə saxla", green) { saveCurrentTranslation() })
        root.addView(actionButton("Paylaş", Color.rgb(48, 58, 70)) { shareTranslated() })
        root.addView(label("TƏRCÜMƏ TARİXÇƏSİ", 14f, blue, true).apply { setPadding(0, dp(18), 0, dp(8)) })
        touristHistoryBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(touristHistoryBox)
        renderTouristHistory()
        root.addView(label("İKİTƏRƏFLİ DANIŞIQ QEYDLƏRİ", 14f, green, true).apply { setPadding(0, dp(20), 0, dp(8)) })
        conversationHistoryBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(conversationHistoryBox)
        renderConversationHistory()
        root.addView(actionButton("‹  Əsas menyu", Color.rgb(48, 58, 70)) { stopTouristRecording(); stopConversation(); showHome() })
        // Keep translation controls and history reachable on smaller screens.
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(root, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(scroll)
    }

    private fun startConversation() {
        if (sourceCode == targetCode) {
            statusView?.text = "Mənbə və hədəf dilləri fərqli seçin."
            return
        }
        ensurePermission {
            conversationActive = true
            isTranslating = false
            translatedView?.text = ""
            activeConversation = JSONObject()
                .put("date", System.currentTimeMillis())
                .put("from", sourceCode)
                .put("to", targetCode)
                .put("lines", JSONArray())
                .put("ended", false)
            persistActiveConversation()
            listeningCode = sourceCode
            liveButton?.text = "■  Söhbəti dayandır"
            statusView?.text = "Dinləyir: ${languageName(listeningCode)}. İndi danışa bilərsiniz."
            startRecognizer(listeningCode)
        }
    }

    private fun stopConversation() {
        conversationActive = false
        isTranslating = false
        activeConversation?.put("ended", true)
        persistActiveConversation()
        activeConversation = null
        stopRecognizer()
        tts.stop()
        liveButton?.text = "🎙  İkitərəfli canlı danışığı başlat"
        renderConversationHistory()
        statusView?.text = "Canlı danışıq dayandırıldı və tarixçəyə saxlanıldı."
    }

    private fun toggleLectureRecording() {
        if (isLectureRecording) {
            stopLectureRecording()
        } else {
            ensurePermission { startLectureRecording() }
        }
    }

    private fun startLectureRecording() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusView?.text = "Bu telefonda nitq tanıma xidməti yoxdur. Google nitq xidmətini quraşdırın."
            return
        }
        isLectureRecording = true
        lectureFinalizing = false
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lectureButton?.text = "■  Səsli qeydi dayandır"
        statusView?.text = "Mikrofon yoxlanır... ${languageName(lectureLanguageCode)} dilində danışın."
        listeningCode = lectureLanguageCode
        startRecognizer(lectureLanguageCode)
    }

    private fun completeLectureNote() {
        lectureAutoSaveOnFinish = true
        if (isLectureRecording) {
            stopLectureRecording()
        } else {
            saveLectureNote()
        }
    }

    private fun stopLectureRecording() {
        if (!isLectureRecording) return
        isLectureRecording = false
        lectureFinalizing = true
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lectureButton?.text = "●  Səsli qeydə başla"
        statusView?.text = "Nitq mətni tamamlanır və orfoqrafiya yoxlanılır..."
        try { recognizer?.stopListening() } catch (_: Exception) { lectureFinalizing = false }
        handler.postDelayed({
            if (lectureFinalizing) { lectureFinalizing = false; finishLectureRecognition() }
        }, 5000)
    }


    private fun startTouristRecording() {
        if (sourceCode == targetCode) { statusView?.text = "Mənbə və hədəf dilləri fərqli seçin."; return }
        ensurePermission {
            isTouristRecording = true; touristFinalizing = false; touristDraft = ""; listeningCode = sourceCode
            touristFromCode = sourceCode
            touristToCode = targetCode
            touristVoiceButton?.text = "■  Dayandır və tərcümə et"
            statusView?.text = "Dinləyir: ${languageName(sourceCode)}. Bitirdikdə dayandırın."
            startRecognizer(sourceCode)
        }
    }
    private fun stopTouristRecording() {
        if (!isTouristRecording) return
        isTouristRecording = false; touristFinalizing = true
        touristVoiceButton?.text = "🎙  Səs yaz və tərcümə et"
        statusView?.text = "Səs emal olunur, tərcümə hazırlanır..."
        try {
            recognizer?.stopListening()
            // Speech services may need several seconds to return their final result.
            handler.postDelayed({
                if (touristFinalizing) {
                    touristFinalizing = false
                    if (touristDraft.isNotBlank()) translateTouristVoice(touristDraft.trim())
                    else statusView?.text = "Səs tanınmadı. Bir az daha aydın danışıb yenidən cəhd edin."
                }
            }, 4000)
        } catch (_: Exception) {
            touristFinalizing = false
            if (touristDraft.isNotBlank()) translateTouristVoice(touristDraft.trim())
            else statusView?.text = "Səs tanınmadı. Yenidən cəhd edin."
        }
    }
    private fun translateTouristVoice(spoken: String) {
        val from = touristFromCode
        val to = touristToCode
        statusView?.text = "Səs mətni tərcümə edilir..."
        worker.execute { try {
            val corrected = correctSpelling(spoken, from)
            val translated=requestTranslation(corrected,from,to)
            runOnUiThread {
                latestTranslation=translated; latestTranslationCode=to
                touristInput?.setText(corrected); translatedView?.text=translated
                statusView?.text="Mətn yoxlanıldı, tərcümə hazırdır. Saxlamaq üçün aşağıdakı düyməyə toxunun."
            }
        } catch (_:Exception) { runOnUiThread { statusView?.text="Tərcümə alınmadı. İnternet bağlantısını yoxlayın." } } }
    }
    private fun saveTouristTranslation(original:String, translated:String, from:String, to:String) {
        if(original.isBlank()||translated.isBlank()) return
        val prefs=getSharedPreferences("voicemate",MODE_PRIVATE)
        val records=try{JSONArray(prefs.getString("translations","[]"))}catch(_:Exception){JSONArray()}
        records.put(JSONObject().put("original",original).put("translated",translated).put("from",from).put("to",to).put("date",System.currentTimeMillis()))
        while(records.length()>100) records.remove(0)
        prefs.edit().putString("translations",records.toString()).apply(); renderTouristHistory()
    }
    private fun renderLectureNotes() {
        val box=lectureNotesBox?:return; box.removeAllViews()
        val records=try{JSONArray(getSharedPreferences("voicemate",MODE_PRIVATE).getString("notes","[]"))}catch(_:Exception){JSONArray()}
        if(records.length()==0){box.addView(label("Hələ saxlanılmış qeyd yoxdur.",13f,muted));return}
        for(i in records.length()-1 downTo 0) {
            val obj=records.getJSONObject(i)
            val note=obj.optString("text")
            val date=java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm",Locale.getDefault()).format(java.util.Date(obj.optLong("date")))
            val preview=note.replace("\\n"," ").take(82).let{if(note.length>82) "$it…" else it}
            val item=LinearLayout(this).apply{
                orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(12),dp(10),dp(8),dp(10)); background=rounded(card,Color.rgb(42,64,75),12)
            }
            val noteLanguage = obj.optString("language","az")
            item.addView(column(label(date+"  ·  "+languageName(noteLanguage),10f,green,true),label(preview,14f,white,true).apply{setPadding(0,dp(5),0,0)}),LinearLayout.LayoutParams(0,-2,1f))
            item.addView(label("›",26f,muted,true).apply{gravity=Gravity.CENTER}.also{it.layoutParams=LinearLayout.LayoutParams(dp(30),dp(40))})
            item.layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)}
            item.setOnClickListener{showLectureNoteDetail(i)}
            box.addView(item)
        }
    }

    private fun showLectureNoteDetail(index:Int) {
        val prefs=getSharedPreferences("voicemate",MODE_PRIVATE)
        val records=try{JSONArray(prefs.getString("notes","[]"))}catch(_:Exception){JSONArray()}
        if(index !in 0 until records.length())return
        val obj=records.getJSONObject(index)
        val editor=EditText(this).apply{
            setText(obj.optString("text")); minLines=5; gravity=Gravity.TOP
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(12),dp(12),dp(12),dp(12)); background=rounded(Color.rgb(24,31,42),Color.rgb(48,62,76),12); setTextColor(white)
        }
        val date=java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm",Locale.getDefault()).format(java.util.Date(obj.optLong("date")))
        val noteLang=obj.optString("language","az")
        val translatedEditor=EditText(this).apply {
            setText(obj.optString("translatedAz")); minLines=4; gravity=Gravity.TOP
            hint="Azərbaycan dilinə tərcümə"
            setPadding(dp(12),dp(12),dp(12),dp(12)); background=rounded(Color.rgb(24,31,42),Color.rgb(48,62,76),12); setTextColor(white)
        }
        val detail=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        detail.addView(label("ORİJİNAL · "+languageName(noteLang),11f,green,true))
        detail.addView(editor)
        detail.addView(actionButton("Azərbaycan dilinə tərcümə et",blue) {
            val source=editor.text.toString().trim()
            if(source.isNotBlank()) {
                statusView?.text="Qeyd Azərbaycan dilinə tərcümə olunur..."
                worker.execute {
                    try {
                        val tr=if(noteLang=="az") source else requestTranslation(source,noteLang,"az")
                        runOnUiThread { translatedEditor.setText(tr); statusView?.text="Tərcümə hazırdır." }
                    } catch(_:Exception) { runOnUiThread { statusView?.text="Tərcümə alınmadı. İnterneti yoxlayın." } }
                }
            }
        })
        detail.addView(label("AZƏRBAYCAN DİLİNDƏ",11f,blue,true))
        detail.addView(translatedEditor)
        AlertDialog.Builder(this).setTitle("Dərs qeydi · $date").setView(detail)
            .setPositiveButton("Yadda saxla"){_,_->
                val updated=editor.text.toString().trim()
                if(updated.isNotEmpty()){
                    obj.put("text",updated).put("translatedAz",translatedEditor.text.toString().trim())
                    prefs.edit().putString("notes",records.toString()).apply()
                    lectureText?.setText(updated)
                    lectureTranslation=translatedEditor.text.toString().trim()
                    lectureTranslatedView?.text=lectureTranslation.ifBlank{"Azərbaycan dilinə tərcümə burada görünəcək."}
                    renderLectureNotes();statusView?.text="Qeyd yeniləndi."
                }
            }
            .setNegativeButton("Sil"){_,_->
                records.remove(index);prefs.edit().putString("notes",records.toString()).apply();renderLectureNotes();statusView?.text="Qeyd silindi."
            }
            .setNeutralButton("Bağla",null).show()
    }

    private fun renderTouristHistory() {
        val box=touristHistoryBox?:return; box.removeAllViews()
        val records=try{JSONArray(getSharedPreferences("voicemate",MODE_PRIVATE).getString("translations","[]"))}catch(_:Exception){JSONArray()}
        if(records.length()==0){box.addView(label("Hələ tərcümə tarixçəsi yoxdur.",13f,muted));return}
        for(i in records.length()-1 downTo 0) {
            val obj=records.getJSONObject(i)
            val original=obj.optString("original"); val translated=obj.optString("translated")
            val from=obj.optString("from",sourceCode); val to=obj.optString("to",targetCode)
            val date=java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm",Locale.getDefault()).format(java.util.Date(obj.optLong("date")))
            val preview=translated.replace("\\n"," ").take(76).let{if(translated.length>76) "$it…" else it}
            val item=LinearLayout(this).apply{
                orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
                setPadding(dp(12),dp(10),dp(8),dp(10));background=rounded(card,Color.rgb(42,64,75),12)
            }
            item.addView(column(label(date+"  ·  "+languageName(from)+" → "+languageName(to),10f,blue,true),label(preview,14f,white,true).apply{setPadding(0,dp(5),0,0)}),LinearLayout.LayoutParams(0,-2,1f))
            item.addView(actionButton("🔊",blue){
                speakWithLanguage(translated,to,"history_translation_$i")
            }.apply{
                textSize=18f
                layoutParams=LinearLayout.LayoutParams(dp(48),dp(44)).apply{marginStart=dp(6)}
                contentDescription="Tarixçədəki tərcüməni səsləndir"
            })
            item.layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)}
            item.setOnClickListener{
                latestTranslation=translated;latestTranslationCode=to
                touristInput?.setText(original);translatedView?.text=translated
                statusView?.text="Tərcümə açıldı. İstəsəniz səsləndirin."
                showTranslationDetail(i)
            }
            box.addView(item)
        }
    }

    private fun showTranslationDetail(index:Int) {
        val prefs=getSharedPreferences("voicemate",MODE_PRIVATE)
        val records=try{JSONArray(prefs.getString("translations","[]"))}catch(_:Exception){JSONArray()}
        if(index !in 0 until records.length())return
        val obj=records.getJSONObject(index)
        val originalEdit=EditText(this).apply{
            setText(obj.optString("original"));minLines=2;gravity=Gravity.TOP;setTextColor(white)
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(10),dp(8),dp(10),dp(8));background=rounded(Color.rgb(24,31,42),Color.rgb(48,62,76),10)
        }
        val translatedEdit=EditText(this).apply{
            setText(obj.optString("translated"));minLines=3;gravity=Gravity.TOP;setTextColor(white)
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(10),dp(8),dp(10),dp(8));background=rounded(Color.rgb(24,31,42),Color.rgb(48,62,76),10)
        }
        val from=obj.optString("from",sourceCode);val to=obj.optString("to",targetCode)
        val date=java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm",Locale.getDefault()).format(java.util.Date(obj.optLong("date")))
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(4))}
        content.addView(label("SƏNİN DEDİYİN",11f,muted,true));content.addView(originalEdit)
        content.addView(label("TƏRCÜMƏ · "+languageName(to),11f,blue,true).apply{setPadding(0,dp(12),0,dp(5))})
        content.addView(translatedEdit)
        content.addView(actionButton("🔊  Tərcüməni səsləndir",blue){
            speakWithLanguage(translatedEdit.text.toString(),to,"history_detail_$index")
        }.apply{layoutParams=LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)}})
        AlertDialog.Builder(this).setTitle("Tərcümə · $date").setView(content)
            .setPositiveButton("Yadda saxla"){_,_->
                val original=originalEdit.text.toString().trim();val translated=translatedEdit.text.toString().trim()
                if(original.isNotEmpty()&&translated.isNotEmpty()){
                    obj.put("original",original).put("translated",translated)
                    prefs.edit().putString("translations",records.toString()).apply()
                    latestTranslation=translated;latestTranslationCode=to
                    touristInput?.setText(original);translatedView?.text=translated;renderTouristHistory()
                    statusView?.text="Tərcümə yeniləndi."
                }
            }
            .setNegativeButton("Sil"){_,_->
                records.remove(index);prefs.edit().putString("translations",records.toString()).apply()
                renderTouristHistory();statusView?.text="Tərcümə tarixçədən silindi."
            }
            .setNeutralButton("Bağla",null).show()
    }
    private fun ensurePermission(action: () -> Unit) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            pendingPermissionAction = action
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 701)
        }
    }

    private var pendingPermissionAction: (() -> Unit)? = null

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 701) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingPermissionAction?.invoke()
            } else {
                statusView?.text = "Səs funksiyası üçün mikrofon icazəsi lazımdır."
            }
            pendingPermissionAction = null
        }
    }

    private fun startRecognizer(code: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusView?.text = "Telefonda nitq tanıma xidməti yoxdur. Google nitq xidmətini quraşdırın."
            return
        }
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(this)
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        statusView?.text = "Dinləyir: ${languageName(listeningCode)}"
                    }
                    override fun onBeginningOfSpeech() {
                        statusView?.text = "Danışın..."
                    }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        statusView?.text = "Sözlər emal edilir..."
                    }
                    override fun onError(error: Int) {
                        val active = isLectureRecording || isTouristRecording || conversationActive
                        if (lectureFinalizing) {
                            lectureFinalizing = false
                            statusView?.text = "Bu dildə səs tanınmadı. İnternet bağlantısını və telefonda həmin dil üçün nitq paketinin quraşdırıldığını yoxlayın."
                            finishLectureRecognition()
                            return
                        }
                        if (active && !isTranslating) {
                            try { recognizer?.cancel() } catch (_: Exception) {}
                            try { recognizer?.destroy() } catch (_: Exception) {}
                            recognizer = null
                            val delay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1000L else 700L
                            handler.postDelayed({
                                if (isLectureRecording || isTouristRecording || conversationActive) startRecognizer(listeningCode)
                            }, delay)
                        } else if (!active) {
                            statusView?.text = when (error) {
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "İnternet bağlantısı yoxdur və ya nitq xidməti cavab vermir."
                                SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Seçilmiş dil üçün nitq paketi mövcud deyil. Telefonda həmin dili endirin."
                                SpeechRecognizer.ERROR_AUDIO -> "Mikrofon səsi alınmadı. Mikrofon icazəsini və digər tətbiqləri yoxlayın."
                                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Səs eşidilmədi. Telefona yaxın və aydın danışın."
                                else -> "Nitq tanınmadı (xəta kodu: $error). Yenidən cəhd edin."
                            }
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val candidates = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val confidences = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val spoken = if (candidates.isEmpty()) null else if (confidences != null && confidences.size == candidates.size) {
                            candidates.indices.maxByOrNull { confidences[it] }?.let { candidates[it] }
                        } else candidates.firstOrNull()
                        if (!spoken.isNullOrBlank()) {
                            when {
                                lectureFinalizing -> {
                                    val edit = lectureText
                                    if (edit != null) {
                                        val old = edit.text.toString().trim()
                                        edit.setText(if (old.isBlank()) spoken else "$old\\n$spoken")
                                        edit.setSelection(edit.text.length)
                                    }
                                    lectureFinalizing = false
                                    finishLectureRecognition()
                                }
                                touristFinalizing -> {
                                    touristDraft = (touristDraft + " " + spoken).trim()
                                    touristFinalizing = false
                                    translateTouristVoice(touristDraft)
                                }
                                isTouristRecording -> {
                                    touristDraft = (touristDraft + " " + spoken).trim()
                                    handler.postDelayed({ if (isTouristRecording) startRecognizer(sourceCode) }, 350)
                                }
                                else -> handleRecognized(spoken)
                            }
                        } else if (touristFinalizing) {
                            touristFinalizing = false
                            if (touristDraft.isNotBlank()) translateTouristVoice(touristDraft.trim())
                            else statusView?.text = "Səs tanınmadı. Yenidən cəhd edin."
                        } else if (isLectureRecording || isTouristRecording || conversationActive) handler.postDelayed({
                            if (isLectureRecording || isTouristRecording || conversationActive) startRecognizer(listeningCode)
                        }, 350)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partial.isNullOrBlank() && (isLectureRecording || isTouristRecording)) statusView?.text = "Tanıyır: $partial"
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            listeningCode = code
            val lang = languages.firstOrNull { it.code == code }?.speechTag ?: code
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
                // Give Android speech services extra time to finalize longer lecture sentences.
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 5000L)
                if (android.os.Build.VERSION.SDK_INT >= 33) {
                    putStringArrayListExtra(
                        RecognizerIntent.EXTRA_BIASING_STRINGS,
                        arrayListOf("Azərbaycan", "mühazirə", "mövzu", "nəticə", "təhlil", "nəzəriyyə", "tarix", "ədəbiyyat", "riyaziyyat", "biologiya", "coğrafiya", "iqtisadiyyat")
                    )
                }
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            val active = isLectureRecording || isTouristRecording || conversationActive
            statusView?.text = "Nitq xidməti başlaya bilmədi: ${e.javaClass.simpleName}. Mikrofon icazəsini və dil paketini yoxlayın."
            if (active) {
                try { recognizer?.destroy() } catch (_: Exception) {}
                recognizer = null
                handler.postDelayed({
                    if (isLectureRecording || isTouristRecording || conversationActive) startRecognizer(listeningCode)
                }, 1200)
            }
        }
    }

    private fun handleRecognized(spoken: String) {
        if (isLectureRecording) {
            val edit = lectureText
            if (edit != null) {
                val old = edit.text.toString().trim()
                edit.setText(if (old.isBlank()) spoken else "$old\n$spoken")
                edit.setSelection(edit.text.length)
            }
            statusView?.text = "Mətn tanındı. Yazı davam edir..."
            handler.postDelayed({ if (isLectureRecording) startRecognizer(lectureLanguageCode) }, 400)
            return
        }
        if (isTouristRecording || touristFinalizing) {
            touristFinalizing = false
            translateTouristVoice(spoken)
            return
        }
        if (conversationActive) {
            val from = listeningCode
            val to = if (from == sourceCode) targetCode else sourceCode
            appendConversation("${languageName(from)}: $spoken")
            translateLive(spoken, from, to)
        }
    }

    private fun translateLive(text: String, from: String, to: String) {
        isTranslating = true
        statusView?.text = "Tərcümə edilir: ${languageName(from)} → ${languageName(to)}"
        worker.execute {
            try {
                val translated = requestTranslation(text, from, to)
                runOnUiThread {
                    latestTranslation = translated
                    latestTranslationCode = to
                    appendConversation("${languageName(to)}: $translated")
                    isTranslating = false
                    speakWithLanguage(translated, to, "live_translation") {
                        if (conversationActive) {
                            listeningCode = to
                            statusView?.text = "İndi ${languageName(to)} danışa bilər."
                            startRecognizer(to)
                        }
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    isTranslating = false
                    statusView?.text = "Tərcümə alınmadı. İnternet bağlantısını yoxlayın."
                    if (conversationActive) {
                        listeningCode = to
                        handler.postDelayed({ if (conversationActive) startRecognizer(to) }, 500)
                    }
                }
            }
        }
    }

    private fun appendConversation(line: String) {
        val current = translatedView?.text?.toString().orEmpty()
        translatedView?.text = if (current.isBlank() || current == "Tərcümə burada görünəcək.") line else "$current\n\n$line"
        activeConversation?.optJSONArray("lines")?.put(line)
        persistActiveConversation()
    }

    private fun persistActiveConversation() {
        val active = activeConversation ?: return
        val prefs = getSharedPreferences("voicemate", MODE_PRIVATE)
        val records = try { JSONArray(prefs.getString("conversations", "[]")) } catch (_: Exception) { JSONArray() }
        val id = active.optLong("date")
        var found = false
        for (i in 0 until records.length()) {
            if (records.optJSONObject(i)?.optLong("date") == id) {
                records.put(i, active)
                found = true
                break
            }
        }
        if (!found) records.put(active)
        while (records.length() > 50) records.remove(0)
        prefs.edit().putString("conversations", records.toString()).apply()
    }

    private fun renderConversationHistory() {
        val box = conversationHistoryBox ?: return
        box.removeAllViews()
        val records = try { JSONArray(getSharedPreferences("voicemate", MODE_PRIVATE).getString("conversations", "[]")) } catch (_: Exception) { JSONArray() }
        if (records.length() == 0) {
            box.addView(label("Hələ ikitərəfli danışıq qeydi yoxdur.", 13f, muted))
            return
        }
        for (i in records.length() - 1 downTo 0) {
            val item = records.optJSONObject(i) ?: continue
            val lines = item.optJSONArray("lines") ?: JSONArray()
            val date = java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.getDefault()).format(java.util.Date(item.optLong("date")))
            val from = item.optString("from", "az")
            val to = item.optString("to", "en")
            val preview = (0 until lines.length()).joinToString(" · ") { lines.optString(it) }.take(100)
            val cardView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(11), dp(13), dp(11))
                background = rounded(card, Color.rgb(42, 64, 75), 12)
            }
            cardView.addView(label("$date  ·  ${languageName(from)} ⇄ ${languageName(to)}", 11f, blue, true))
            cardView.addView(label(preview.ifBlank { "Boş danışıq qeydi" }, 13f, white).apply { setPadding(0, dp(5), 0, 0) })
            cardView.addView(label(if (item.optBoolean("ended", false)) "Saxlanılıb" else "Davam edən qeyd", 10f, muted).apply { setPadding(0, dp(5), 0, 0) })
            cardView.setOnClickListener { showConversationDetail(i) }
            cardView.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            box.addView(cardView)
        }
    }

    private fun showConversationDetail(index: Int) {
        val records = try { JSONArray(getSharedPreferences("voicemate", MODE_PRIVATE).getString("conversations", "[]")) } catch (_: Exception) { JSONArray() }
        if (index !in 0 until records.length()) return
        val item = records.optJSONObject(index) ?: return
        val lines = item.optJSONArray("lines") ?: JSONArray()
        val transcript = (0 until lines.length()).joinToString("\n\n") { lines.optString(it) }
        val date = java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.getDefault()).format(java.util.Date(item.optLong("date")))
        val textView = label(transcript.ifBlank { "Bu söhbətdə tanınmış mətn yoxdur." }, 15f, white).apply { setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val scroll = ScrollView(this).apply { addView(textView) }
        AlertDialog.Builder(this).setTitle("Danışıq qeydi · $date").setView(scroll)
            .setPositiveButton("Bağla", null)
            .setNegativeButton("Sil") { _, _ ->
                records.remove(index)
                getSharedPreferences("voicemate", MODE_PRIVATE).edit().putString("conversations", records.toString()).apply()
                renderConversationHistory()
            }.show()
    }

    private fun translateManualText() {
        val text = touristInput?.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            statusView?.text = "Əvvəlcə mətn yazın."
            return
        }
        if (sourceCode == targetCode) {
            statusView?.text = "Mənbə və hədəf dilləri fərqli seçin."
            return
        }
        touristFromCode = sourceCode
        touristToCode = targetCode
        statusView?.text = "Tərcümə edilir..."
        worker.execute {
            try {
                val translated = requestTranslation(text, touristFromCode, touristToCode)
                runOnUiThread {
                    latestTranslation = translated
                    latestTranslationCode = targetCode
                    translatedView?.text = translated
                    statusView?.text = "Tərcümə hazırdır. Saxlamaq üçün aşağıdakı düyməyə toxunun."
                }
            } catch (_: Exception) {
                runOnUiThread { statusView?.text = "Tərcümə alınmadı. İnterneti yoxlayın." }
            }
        }
    }

    private fun requestTranslation(text: String, from: String, to: String): String {
        val q = URLEncoder.encode(text, "UTF-8")
        val pair = URLEncoder.encode("$from|$to", "UTF-8")
        val conn = URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        return try {
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val payload = JSONObject(json)
            val status = payload.optInt("responseStatus", 200)
            if (status !in 200..299) {
                val detail = payload.optString("responseDetails").ifBlank { "Tərcümə xidməti sorğunu qəbul etmədi." }
                throw IllegalStateException(detail)
            }
            val translated = payload.optJSONObject("responseData")?.optString("translatedText").orEmpty().trim()
            if (translated.isBlank()) throw IllegalStateException("Tərcümə boş cavab qaytardı.")
            translated
        } finally {
            conn.disconnect()
        }
    }

    private fun speakTranslated() {
        val text = latestTranslation.trim()
        if (text.isEmpty()) {
            statusView?.text = "Səsləndirmək üçün tərcümə yoxdur."
            return
        }
        speakWithLanguage(text, latestTranslationCode, "manual_translation") {
            statusView?.text = "Səsləndirmə tamamlandı."
        }
    }

    private fun speakWithLanguage(text: String, code: String, utteranceId: String, done: (() -> Unit)? = null) {
        if (text.isBlank()) {
            statusView?.text = "Səsləndirmək üçün mətn yoxdur."
            return
        }
        val requestedTag = when (code) {
            "az" -> "az-AZ"
            "en" -> "en-US"
            "tr" -> "tr-TR"
            "ru" -> "ru-RU"
            else -> code
        }
        var selectedLocale = Locale.forLanguageTag(requestedTag)
        var result = tts.setLanguage(selectedLocale)
        var fallbackUsed = false

        // Many Android TTS engines do not ship an Azerbaijani voice. Try Azerbaijani first,
        // then Turkish as the closest commonly available fallback instead of silently doing nothing.
        if ((result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) && code == "az") {
            selectedLocale = Locale.forLanguageTag("tr-TR")
            result = tts.setLanguage(selectedLocale)
            fallbackUsed = result >= TextToSpeech.LANG_AVAILABLE
        }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            statusView?.text = "${languageName(code)} üçün səs paketi telefonda yoxdur. Google Speech Services / Text-to-Speech ayarlarından səs məlumatlarını quraşdırın."
            done?.invoke()
            return
        }
        if (fallbackUsed) {
            statusView?.text = "Azərbaycan dili səsi tapılmadı; yaxın alternativ kimi türk dili səsi istifadə olunur."
        }
        if (done != null) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { runOnUiThread { done() } }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) { runOnUiThread { statusView?.text = "Səsləndirmə zamanı xəta baş verdi."; done() } }
            })
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    private fun correctLectureDraft() {
        val draft = lectureText?.text?.toString()?.trim().orEmpty()
        if (draft.isBlank()) { statusView?.text = "Səs tanınmadı. Yenidən cəhd edin."; return }
        statusView?.text = "Azərbaycan dilində orfoqrafiya yoxlanılır..."
        worker.execute {
            val corrected = correctSpelling(draft, "az")
            runOnUiThread {
                lectureText?.setText(corrected)
                lectureText?.setSelection(lectureText?.text?.length ?: 0)
                statusView?.text = "Mətn hazırdır. Yoxlayın, lazım olsa redaktə edin və «Yadda saxla» düyməsinə toxunun."
            }
        }
    }

    private fun saveCurrentTranslation() {
        val original = touristInput?.text?.toString()?.trim().orEmpty()
        val translated = latestTranslation.trim()
        if (original.isBlank() || translated.isBlank()) {
            statusView?.text = "Əvvəlcə mətni tərcümə edin."
            return
        }
        // Keep the completed pair in history, then clear the working area for the next conversation.
        saveTouristTranslation(original, translated, touristFromCode, latestTranslationCode)
        touristInput?.setText("")
        translatedView?.text = "Tərcümə burada görünəcək."
        latestTranslation = ""
        statusView?.text = "Tərcümə tarixçəyə saxlanıldı. Yuxarıdakı sahə yeni tərcümə üçün təmizləndi."
    }

    private fun correctSpelling(input: String, code: String): String {
        if (input.isBlank()) return input
        var conn: HttpURLConnection? = null
        return try {
            val language = when (code) {
                "az" -> "az-AZ"
                "en" -> "en-US"
                "tr" -> "tr"
                "ru" -> "ru-RU"
                "de" -> "de-DE"
                "fr" -> "fr"
                "es" -> "es"
                "ar" -> "ar"
                else -> code
            }
            val body = "text=" + URLEncoder.encode(input, "UTF-8") +
                "&language=" + URLEncoder.encode(language, "UTF-8")
            conn = (URL("https://api.languagetool.org/v2/check").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 7000
                readTimeout = 9000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val matches = JSONObject(response).optJSONArray("matches") ?: return input
            val edits = mutableListOf<Triple<Int, Int, String>>()
            for (i in 0 until matches.length()) {
                val match = matches.optJSONObject(i) ?: continue
                val replacements = match.optJSONArray("replacements") ?: continue
                if (replacements.length() == 0) continue
                val replacement = replacements.optJSONObject(0)?.optString("value").orEmpty()
                val offset = match.optInt("offset", -1)
                val length = match.optInt("length", 0)
                if (offset >= 0 && length > 0 && replacement.isNotBlank()) edits.add(Triple(offset, length, replacement))
            }
            var result = input
            edits.sortedByDescending { it.first }.forEach { (offset, length, replacement) ->
                if (offset + length <= result.length) result = result.substring(0, offset) + replacement + result.substring(offset + length)
            }
            result
        } catch (_: Exception) {
            input
        } finally {
            conn?.disconnect()
        }
    }

    private fun finishLectureRecognition() {
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (lectureAutoSaveOnFinish) {
            lectureAutoSaveOnFinish = false
            saveLectureNote()
        } else {
            statusView?.text = "Mətn hazırdır (${languageName(lectureLanguageCode)}). İstəsəniz Azərbaycan dilinə tərcümə edin."
        }
    }

    private fun translateLectureDraft() {
        val original = lectureText?.text?.toString()?.trim().orEmpty()
        if (original.isBlank()) { statusView?.text = "Əvvəlcə səs yazın və ya mətn daxil edin."; return }
        if (lectureLanguageCode == "az") {
            lectureTranslation = original
            lectureTranslatedView?.text = original
            statusView?.text = "Mətn artıq Azərbaycan dilindədir."
            return
        }
        statusView?.text = "Azərbaycan dilinə tərcümə olunur..."
        worker.execute {
            try {
                val translated = requestTranslation(original, lectureLanguageCode, "az")
                runOnUiThread {
                    lectureTranslation = translated
                    lectureTranslatedView?.text = translated
                    statusView?.text = "Tərcümə hazırdır. Orijinal və tərcümə birlikdə saxlanacaq."
                }
            } catch (_: Exception) {
                runOnUiThread { statusView?.text = "Tərcümə alınmadı. İnterneti yoxlayın." }
            }
        }
    }

    private fun saveLectureNote() {
        val text = lectureText?.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            statusView?.text = "Yadda saxlamaq üçün qeyd yoxdur."
            return
        }
        val prefs = getSharedPreferences("voicemate", MODE_PRIVATE)
        val records = try { JSONArray(prefs.getString("notes", "[]")) } catch (_: Exception) { JSONArray() }
        val item = JSONObject()
            .put("text", text)
            .put("language", lectureLanguageCode)
            .put("translatedAz", lectureTranslation)
            .put("date", System.currentTimeMillis())
        records.put(item)
        prefs.edit().putString("notes", records.toString()).apply()
        // After saving, clear the draft area so it is ready for the next note.
        lectureText?.setText("")
        lectureTranslation = ""
        lectureTranslatedView?.text = "Azərbaycan dilinə tərcümə burada görünəcək."
        statusView?.text = "Qeyd saxlanıldı. Orta sahə növbəti qeyd üçün təmizləndi."
        renderLectureNotes()
    }

    private fun showNoteHistory() {
        val prefs = getSharedPreferences("voicemate", MODE_PRIVATE)
        val records = try { JSONArray(prefs.getString("notes", "[]")) } catch (_: Exception) { JSONArray() }
        if (records.length() == 0) {
            AlertDialog.Builder(this).setTitle("Qeydlərim").setMessage("Hələ yadda saxlanmış qeyd yoxdur.")
                .setPositiveButton("Bağla", null).show()
            return
        }
        val entries = (0 until records.length()).map { i ->
            val obj = records.getJSONObject(i)
            val text = obj.optString("text")
            val date = java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.getDefault()).format(java.util.Date(obj.optLong("date")))
            "${date} — ${text.take(75).ifBlank { "Səs yazısı" }}"
        }.reversed().toTypedArray()
        AlertDialog.Builder(this).setTitle("Qeydlərim").setItems(entries) { _, which ->
            val index = records.length() - 1 - which
            val obj = records.getJSONObject(index)
            lectureText?.setText(obj.optString("text"))
            statusView?.text = "Qeyd yükləndi."
        }.setNegativeButton("Bağla", null).show()
    }

    private fun shareTranslated() {
        val text = latestTranslation
        if (text.isBlank()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Tərcüməni paylaş"))
    }

    private fun stopRecognizer() {
        try { recognizer?.cancel() } catch (_: Exception) {}
    }

    private fun languageName(code: String) = languages.firstOrNull { it.code == code }?.title ?: code

    private fun languageSpinner(): Spinner {
        val spinner = Spinner(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, languages.map { it.title })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        return spinner
    }

    private fun spinnerListener(onSelect: (Int) -> Unit) = object : AdapterView.OnItemSelectedListener {
        override fun onNothingSelected(parent: AdapterView<*>?) {}
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { onSelect(position) }
    }

    private fun header(title: String): View {
        val back = actionButton("‹  Əsas menyu", Color.rgb(43, 54, 67)) { stopLectureRecording(); stopConversation(); showHome() }
        val titleView = label(title, 26f, white, true).apply { setPadding(0, dp(13), 0, dp(12)) }
        return column(back, titleView)
    }

    private fun panel(view: View): View = LinearLayout(this).apply {
        setPadding(dp(13), dp(11), dp(13), dp(11))
        background = rounded(card, Color.rgb(42, 64, 75), 13)
        addView(view)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
    }

    private fun spinnerPanel(title: String, spinner: Spinner): View = column(
        label(title, 11f, muted, true),
        spinner
    ).apply {
        setPadding(dp(9), dp(7), dp(7), dp(5))
        background = rounded(card, Color.rgb(42, 64, 75), 12)
    }

    private fun chip(text: String, accent: Int): TextView = label(text, 12f, accent, true).apply {
        setPadding(dp(9), dp(9), dp(9), dp(9))
        background = rounded(Color.argb(45, Color.red(accent), Color.green(accent), Color.blue(accent)), accent, 10)
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) }
    }

    private fun actionButton(text: String, color: Int, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 13f
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(color, color, 13)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply {
                setMargins(dp(3), dp(5), dp(3), dp(5))
            }
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun row(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        views.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
    }

    private fun column(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach { addView(it) }
    }

    private fun rounded(color: Int, stroke: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            // Set a safe default only; the requested translation language is selected per utterance.
            tts.language = Locale.getDefault()
        }
    }

    override fun onDestroy() {
        isLectureRecording = false
        conversationActive = false
        stopRecognizer()
        recognizer?.destroy()
        tts.shutdown()
        worker.shutdown()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
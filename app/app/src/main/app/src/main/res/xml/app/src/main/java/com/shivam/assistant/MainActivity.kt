package com.shivam.assistant

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var chatContainer: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var inputEditText: EditText
    private lateinit var sendButton: Button
    private lateinit var micButton: Button
    private lateinit var attachButton: Button
    private lateinit var moreButton: Button
    private var tts: TextToSpeech? = null

    private val connectedApps = mutableMapOf(
        "Zomato" to false,
        "Blinkit" to false,
        "Rapido" to false,
        "Uber" to false
    )

    private var waitingForPaymentChoice = false
    private var pendingApp: String? = null
    private var pendingQuery: String? = null

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = data?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                inputEditText.setText(spokenText)
                inputEditText.setSelection(spokenText.length)
            }
        }
    }

    private val mediaLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            addMessage("आप: फोटो/वीडियो संलग्न किया गया", true)
            val reply = "फोटो/वीडियो प्राप्त हुआ। अब आप माइक या लिखकर पूछ सकते हैं कि इसमें क्या दिख रहा है या क्या लिखा है।"
            addMessage("असिस्टेंट: $reply", false)
            speak(reply)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.parseColor("#1A73E8"))
        }

        val titleView = TextView(this).apply {
            text = "TalkBack ऑर्डर सहायक"
            textSize = 20f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        moreButton = Button(this).apply {
            text = "मोर ऑप्शन"
            contentDescription = "मोर ऑप्शन"
            setOnClickListener { showMoreOptionsDialog() }
        }

        topBar.addView(titleView)
        topBar.addView(moreButton)
        root.addView(topBar)

        chatScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        chatContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        chatScroll.addView(chatContainer)
        root.addView(chatScroll)

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.parseColor("#F1F3F4"))
        }

        attachButton = Button(this).apply {
            text = "अटैच"
            contentDescription = "फोटो या वीडियो अटैच करें"
            setOnClickListener { mediaLauncher.launch("*/*") }
        }

        inputEditText = EditText(this).apply {
            hint = "यहाँ लिखें या बोलें..."
            contentDescription = "संदेश लिखने का बॉक्स"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        micButton = Button(this).apply {
            text = "माइक"
            contentDescription = "बोलने के लिए माइक्रोफोन"
            setOnClickListener { startVoiceInput() }
        }

        sendButton = Button(this).apply {
            text = "सेंड"
            contentDescription = "संदेश भेजें"
            isEnabled = false
            setOnClickListener {
                val text = inputEditText.text.toString().trim()
                if (text.isNotEmpty()) {
                    inputEditText.text.clear()
                    handleUserMessage(text)
                }
            }
        }

        inputEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                sendButton.isEnabled = !s.isNullOrBlank()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        bottomBar.addView(attachButton)
        bottomBar.addView(inputEditText)
        bottomBar.addView(micButton)
        bottomBar.addView(sendButton)
        root.addView(bottomBar)

        setContentView(root)

        val welcome = "नमस्ते! पहले ऊपर मोर ऑप्शन में जाकर कनेक्टर्स से अपना ऐप कनेक्ट करें, फिर माइक या लिखकर कमांड दें।"
        addMessage("असिस्टेंट: $welcome", false)
    }

    private fun showMoreOptionsDialog() {
        val options = arrayOf("कनेक्टर्स (Apps कनेक्ट करें)", "डेवलपर नेम: शिवम गुप्ता")
        AlertDialog.Builder(this)
            .setTitle("मोर ऑप्शन")
            .setItems(options) { _, which ->
                if (which == 0) {
                    showConnectorsDialog()
                }
            }
            .setNegativeButton("बंद करें", null)
            .show()
    }

    private fun showConnectorsDialog() {
        val appNames = connectedApps.keys.toTypedArray()
        val labels = appNames.map { name ->
            val status = if (connectedApps[name] == true) "कनेक्टेड" else "कनेक्ट करें"
            "$name - $status"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("कनेक्टर्स")
            .setItems(labels) { _, which ->
                val selected = appNames[which]
                val newState = !(connectedApps[selected] ?: false)
                connectedApps[selected] = newState
                val msg = if (newState) "$selected कनेक्ट हो गया है।" else "$selected डिस्कनेक्ट हो गया है।"
                addMessage("असिस्टेंट: $msg", false)
                speak(msg)
            }
            .setNegativeButton("बंद करें", null)
            .show()
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            speak("वॉइस इनपुट उपलब्ध नहीं है।")
        }
    }

    private fun handleUserMessage(text: String) {
        addMessage("आप: $text", true)
        val lower = text.lowercase(Locale.ROOT)

        if (waitingForPaymentChoice) {
            if (lower.contains("कैश") || lower.contains("cash") || lower.contains("cod")) {
                waitingForPaymentChoice = false
                val reply = "ठीक है, कैश ऑन डिलीवरी (COD) के लिए ऐप खोला जा रहा है।"
                addMessage("असिस्टेंट: $reply", false)
                speak(reply)
                OrderAccessibilityService.pendingAction = "ORDER_COD"
                pendingApp?.let { launchTargetApp(it) }
                return
            } else if (lower.contains("ऑनलाइन") || lower.contains("online") || lower.contains("upi")) {
                waitingForPaymentChoice = false
                val reply = "मैं ऑनलाइन पेमेंट नहीं कर सकता। कृपया कैश ऑन डिलीवरी चुनें।"
                addMessage("असिस्टेंट: $reply", false)
                speak(reply)
                return
            }
        }

        val targetApp = detectApp(lower)
        if (targetApp != null && connectedApps[targetApp] != true) {
            val reply = "डिस्कनेक्टेड ऐप। कृपया पहले मोर ऑप्शन में जाकर $targetApp को कनेक्ट करें।"
            addMessage("असिस्टेंट: $reply", false)
            speak(reply)
            return
        }

        if (lower.contains("ऑर्डर") || lower.contains("order") || lower.contains("बुक") || lower.contains("book") || lower.contains("buy")) {
            pendingApp = targetApp ?: connectedApps.entries.firstOrNull { it.value }?.key
            if (pendingApp == null) {
                val reply = "डिस्कनेक्टेड ऐप। कृपया पहले कोई ऐप कनेक्ट करें।"
                addMessage("असिस्टेंट: $reply", false)
                speak(reply)
                return
            }
            waitingForPaymentChoice = true
            pendingQuery = text
            val reply = "पेमेंट करने से पहले बताइए: कैश ऑन डिलीवरी करनी है या ऑनलाइन?"
            addMessage("असिस्टेंट: $reply", false)
            speak(reply)
            return
        }

        if (targetApp != null) {
            OrderAccessibilityService.pendingAction = "SEARCH"
            val reply = "$targetApp खोला जा रहा है। Accessibility Service चालू होने पर यह स्क्रीन पढ़कर मदद करेगी।"
            addMessage("असिस्टेंट: $reply", false)
            speak(reply)
            launchTargetApp(targetApp)
        } else {
            val reply = "कृपया किसी कनेक्टेड ऐप का नाम लेकर बोलें, जैसे: Zomato में शाही पनीर देखो या ऑर्डर करो।"
            addMessage("असिस्टेंट: $reply", false)
            speak(reply)
        }
    }

    private fun detectApp(lowerText: String): String? {
        return when {
            lowerText.contains("zomato") || lowerText.contains("जोमैटो") || lowerText.contains("ज़ोमैटो") -> "Zomato"
            lowerText.contains("blinkit") || lowerText.contains("ब्लिंकिट") -> "Blinkit"
            lowerText.contains("rapido") || lowerText.contains("रैपिडो") -> "Rapido"
            lowerText.contains("uber") || lowerText.contains("उबर") -> "Uber"
            else -> null
        }
    }

    private fun launchTargetApp(appName: String) {
        val packageName = when (appName) {
            "Zomato" -> "com.application.zomato"
            "Blinkit" -> "com.grofers.customerapp"
            "Rapido" -> "com.rapido.passenger"
            "Uber" -> "com.ubercab"
            else -> return
        }
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            startActivity(intent)
        } else {
            val msg = "$appName आपके फोन में इंस्टॉल नहीं है।"
            addMessage("असिस्टेंट: $msg", false)
            speak(msg)
        }
    }

    private fun addMessage(message: String, isUser: Boolean) {
        val msgBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 12, 16, 12)
        }

        val textView = TextView(this).apply {
            text = message
            textSize = 16f
            setTextColor(if (isUser) Color.parseColor("#0B57D0") else Color.BLACK)
        }
        msgBox.addView(textView)

        val listenBtn = Button(this).apply {
            text = "लिसन"
            contentDescription = "इस संदेश को सुनें: $message"
            setOnClickListener { speak(message) }
        }
        msgBox.addView(listenBtn)

        chatContainer.addView(msgBox)
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_id")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

class OrderAccessibilityService : AccessibilityService() {

    companion object {
        var pendingAction: String? = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val action = pendingAction ?: return
        val root = rootInActiveWindow ?: return

        val keywords = when (action) {
            "SEARCH" -> listOf("Search", "Search for", "खोजें")
            "ORDER_COD" -> listOf("Cash on Delivery", "COD", "Cash", "Order Now", "Place Order", "Order", "Buy Now", "Buy")
            else -> emptyList()
        }

        for (word in keywords) {
            val clicked = findAndClick(root, word)
            if (clicked) {
                if (action == "SEARCH") pendingAction = null
                break
            }
        }
    }

    private fun findAndClick(node: AccessibilityNodeInfo?, keyword: String): Boolean {
        if (node == null) return false
        val text = node.text?.toString() ?: ""
        val desc = node.contentDescription?.toString() ?: ""
        if ((text.contains(keyword, ignoreCase = true) || desc.contains(keyword, ignoreCase = true)) && node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return true
        }
        for (i in 0 until node.childCount) {
            if (findAndClick(node.getChild(i), keyword)) return true
        }
        return false
    }

    override fun onInterrupt() {}
}app/src/main/java/com/shivam/assistant/MainActivity.kte      app/src/main/java/com/shivam/assistant/MainActivity.kt        

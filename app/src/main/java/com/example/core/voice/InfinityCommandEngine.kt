package com.example.core.voice

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.core.ai.InfinityKnowledgeBrain
import com.example.core.datastore.AppPreferences
import com.example.core.navigation.Routes
import com.example.core.telemetry.DeviceTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class InfinityCommandResult {
    data class Handled(
        val spokenReply: String,
        val displayReply: String,
        val actionLabel: String,
        val shouldCloseAfterSpeak: Boolean = false
    ) : InfinityCommandResult()

    data object ForwardToAiChat : InfinityCommandResult()
}

object InfinityCommandEngine {

    private val wakePrefixRegex = Regex(
        pattern = "^(?:hey|hai|hi|hello|ok|okay|oye|sun|suno|हे|हाय|हेलो|ओके)?\\s*(?:ai\\s+)?(?:in\\s*finity|infiniti|infinity|इन्फिनिटी|इनफिनिटी)[,.:!?\\s]*",
        option = RegexOption.IGNORE_CASE
    )

    private val wakeAnywhereRegex = Regex(
        pattern = "(?:\\b(?:hey|hai|hi|hello|ok|okay|oye|ai)?\\s*(?:in\\s*finity|infiniti|infinity)\\b|इन्फिनिटी|इनफिनिटी)",
        option = RegexOption.IGNORE_CASE
    )

    private val phoneNumberRegex = Regex("""(\+?\d[\d\s\-]{4,}\d)""")

    fun containsWakeWord(rawInput: String): Boolean {
        return wakeAnywhereRegex.containsMatchIn(rawInput.trim())
    }

    fun stripWakeWord(rawInput: String): String {
        val trimmed = rawInput.trim()
        val match = wakeAnywhereRegex.find(trimmed) ?: return wakePrefixRegex.replaceFirst(trimmed, "").trim()
        val after = trimmed.substring(match.range.last + 1).trimStart(',', '.', ':', '!', '?', ' ')
        val before = trimmed.substring(0, match.range.first).trim()
        return if (after.isNotBlank()) after else before
    }

    fun execute(
        rawInput: String,
        context: Context,
        prefs: AppPreferences,
        telemetry: DeviceTelemetry,
        onNavigate: (String) -> Unit,
        onSaveUserName: (String) -> Unit = {}
    ): InfinityCommandResult {
        val original = rawInput.trim()
        if (original.isBlank()) return InfinityCommandResult.ForwardToAiChat

        val userName = prefs.userName.trim()
        val namePrefix = if (userName.isNotBlank()) "$userName, " else ""

        val lowerOriginal = original.lowercase(Locale.getDefault())
        val cleaned = if (containsWakeWord(original)) stripWakeWord(original) else original
        val cmd = cleaned.lowercase(Locale.getDefault())

        // 0. LEARN & REMEMBER USER'S NAME ("Mera naam Lucky Jaat hai", "My name is Lucky Jaat", "Call me Lucky Jaat")
        val learnedName = extractUserNameToRemember(cleaned)
        if (learnedName != null) {
            onSaveUserName(learnedName)
            val reply = "Got it, $learnedName! I have saved your name and I will always remember you, $learnedName."
            return InfinityCommandResult.Handled(reply, reply, "MEMORY SAVED")
        }

        // Bare wake word: "Hey Infinity" / "Hai Infinity" / "Infinity"
        if (cmd.isBlank()) {
            val reply = if (userName.isNotBlank()) {
                "Yes $userName, I am listening! Tell me to call someone, open an app, check the time or date, or talk to me."
            } else {
                "Yes, I am listening! Tell me to call someone, open an app, check the time or date, or talk to me."
            }
            return InfinityCommandResult.Handled(reply, reply, "AWAKE")
        }

        // 1. CLOSE / EXIT APP
        if (matchesAny(
                cmd,
                "close app", "app close", "band karo", "band kar", "close infinity",
                "exit app", "app exit", "quit app", "bahar niklo", "minimize app",
                "close this app", "बंद करो", "ऐप बंद"
            ) || cmd == "close" || cmd == "exit" || cmd == "band"
        ) {
            val reply = "${namePrefix}Closing AI Infinity. See you soon!"
            return InfinityCommandResult.Handled(
                spokenReply = reply,
                displayReply = reply,
                actionLabel = "CLOSE APP",
                shouldCloseAfterSpeak = true
            )
        }

        // 2. CALL / DIALER
        if (matchesAny(
                cmd,
                "call ", "call karo", "phone lagao", "dial ", "dialer", "call lagao",
                "phone karo", "कॉल करो", "कॉल लगाओ", "फोन लगाओ", "फोन करो"
            ) || cmd == "call" || cmd == "phone" || cmd == "कॉल"
        ) {
            return handleCallCommand(cleaned, context, namePrefix)
        }

        // 3. TIME
        if (matchesAny(
                cmd,
                "time", "samay", "baje", "waqt", "clock", "kitna baja", "kitne baje",
                "समय", "टाइम", "कितने बजे"
            ) && !cmd.contains("open clock") && !cmd.contains("clock open")
        ) {
            val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            val reply = "${namePrefix}The current time is $timeStr."
            return InfinityCommandResult.Handled(reply, "Current Time: $timeStr", "TIME")
        }

        // 4. DATE & DAY
        if (matchesAny(
                cmd,
                "date", "tarikh", "tareekh", "aaj ka din", "today", "what day",
                "kaun sa din", "day today", "तारीख", "आज की तारीख", "आज का दिन"
            ) && !cmd.contains("date of birth") && !cmd.contains("dob") && !cmd.contains("birthday")
        ) {
            val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
            val reply = "${namePrefix}Today is $dateStr."
            return InfinityCommandResult.Handled(reply, "Today's Date: $dateStr", "DATE")
        }

        // 5. USER NAME / PROFILE / DOB / MOBILE
        if (matchesAny(
                cmd,
                "my name", "mera naam", "mera name", "what is my name", "naam kya hai",
                "mera profile", "my profile", "date of birth", "my dob", "mera dob",
                "mera birthday", "my mobile", "mera number", "mobile number", "मेरा नाम"
            )
        ) {
            val details = buildString {
                if (userName.isNotBlank()) append("Your name is $userName. ")
                if (prefs.userMobileNumber.isNotBlank()) append("Your saved mobile number is ${prefs.userMobileNumber}. ")
                if (prefs.userDateOfBirth.isNotBlank()) append("Your date of birth is ${prefs.userDateOfBirth}.")
            }.trim()
            val reply = details.ifBlank {
                "You haven't saved your profile details yet. You can add your name, mobile number, and date of birth in Settings."
            }
            return InfinityCommandResult.Handled(reply, reply, "PROFILE")
        }

        // 6. OPEN APP / STUDIO
        if (matchesAny(cmd, "open ", " open", "kholo", "khol ", "launch ", "start ", "chalu karo", "खोलो", "ओपन")) {
            return handleOpenAppCommand(cmd, context, onNavigate, namePrefix)
        }

        // 7. DEVICE STATUS (BATTERY / RAM / STORAGE / NETWORK)
        if (matchesAny(cmd, "battery", "charge", "charging")) {
            val reply = "${namePrefix}Your battery status is ${telemetry.batteryLabel}."
            return InfinityCommandResult.Handled(reply, "Battery: ${telemetry.batteryLabel}", "TELEMETRY")
        }
        if (matchesAny(cmd, "storage", "ram", "memory", "internet", "wifi", "network", "system status")) {
            val reply = "${namePrefix}Available RAM is ${telemetry.availableRamLabel}, free storage is ${telemetry.availableStorageLabel}, battery is ${telemetry.batteryLabel}, and network is ${telemetry.networkTransportLabel}."
            return InfinityCommandResult.Handled(reply, reply, "TELEMETRY")
        }

        // 8. CONVERSATIONAL TALK ("mere se baat karo", greetings, jokes, identity)
        val conversationReply = handleConversation(cmd, lowerOriginal, userName)
        if (conversationReply != null) {
            return InfinityCommandResult.Handled(
                spokenReply = conversationReply,
                displayReply = conversationReply,
                actionLabel = "INFINITY TALK"
            )
        }

        // 9. INSTANT MATH & CORE SUBJECTS (Maths, English, Science, Paryavaran, GK)
        val instantMath = InfinityKnowledgeBrain.trySolveMath(cleaned)
        if (instantMath != null) {
            val reply = "${namePrefix}$instantMath"
            return InfinityCommandResult.Handled(reply, reply, "MATHS")
        }

        val offlineSubject = InfinityKnowledgeBrain.tryAnswerSubjectOffline(cleaned, userName)
        if (offlineSubject != null) {
            return InfinityCommandResult.Handled(offlineSubject, offlineSubject, "KNOWLEDGE")
        }

        return InfinityCommandResult.ForwardToAiChat
    }

    private fun extractUserNameToRemember(text: String): String? {
        val trimmed = text.trim()
        val lower = trimmed.lowercase(Locale.getDefault())
        if (lower.contains("kya hai") || lower.contains("what is") || lower.contains("?")) {
            return null
        }

        val patterns = listOf(
            Regex("""(?i)(?:mera\s+(?:naam|name)\s+)(.+?)(?:\s+(?:hai|h|he|hain))?$"""),
            Regex("""(?i)(?:my\s+name\s+is\s+)(.+)$"""),
            Regex("""(?i)(?:call\s+me\s+)(.+)$"""),
            Regex("""(?i)(?:remember\s+(?:that\s+)?my\s+name\s+is\s+)(.+)$"""),
            Regex("""(?i)(?:i\s+am\s+called\s+)(.+)$"""),
            Regex("""(?:मेरा\s+नाम\s+)(.+?)(?:\s+है)?$""")
        )

        for (pattern in patterns) {
            val match = pattern.find(trimmed)
            if (match != null) {
                val rawName = match.groupValues[1]
                    .replace(Regex("""(?i)\b(hai|hain|please|yaad|rakho|save|karo|to|use|bhi|pata|hona|chahie)\b.*"""), "")
                    .trim(' ', '.', ',', '!', '"', '\'')
                if (rawName.length in 2..40 && !rawName.any { it.isDigit() }) {
                    return rawName.split(Regex("\\s+"))
                        .filter { it.isNotBlank() }
                        .joinToString(" ") { part ->
                            part.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }
                        }
                }
            }
        }
        return null
    }

    private fun handleCallCommand(
        cleaned: String,
        context: Context,
        namePrefix: String
    ): InfinityCommandResult {
        val numberMatch = phoneNumberRegex.find(cleaned)
        val digits = numberMatch?.value?.replace(Regex("[^+\\d]"), "")

        return if (!digits.isNullOrBlank()) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            val reply = if (launched) {
                "${namePrefix}Opening phone dialer for $digits."
            } else {
                "Phone dialer is not available on this device."
            }
            InfinityCommandResult.Handled(reply, reply, "PHONE DIALER")
        } else {
            val targetName = cleaned
                .replace(Regex("(?i)\\b(call|karo|kar|lagao|phone|dial|ko|par|pe|please|kardo)\\b"), "")
                .trim()
            val intent = Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            val reply = when {
                !launched -> "Phone dialer is not available on this device."
                targetName.isNotBlank() ->
                    "${namePrefix}Opening phone dialer to call $targetName. You can tap call or select their contact."
                else ->
                    "${namePrefix}Opening the phone dialer. Say a phone number next time, like Infinity call 9876543210."
            }
            InfinityCommandResult.Handled(reply, reply, "PHONE DIALER")
        }
    }

    private fun handleOpenAppCommand(
        cmd: String,
        context: Context,
        onNavigate: (String) -> Unit,
        namePrefix: String
    ): InfinityCommandResult {
        val target = cmd
            .replace(Regex("(?i)\\b(open|kholo|khol|karo|kar|do|launch|start|chalu|app|please|the|my)\\b"), "")
            .trim()

        if (target.isBlank()) {
            val reply = "${namePrefix}Which app or studio should I open? Try saying Open YouTube, Open Camera, Open WhatsApp, or Open Settings."
            return InfinityCommandResult.Handled(reply, reply, "OPEN APP")
        }

        // First check AI Infinity internal studios
        val studioMatch: Pair<String, String>? = when {
            target.contains("ai core") || target == "core" -> Routes.AI_CORE to "AI Core Laboratory"
            target.contains("code") || target.contains("ide") -> Routes.CODE_STUDIO to "Code Studio"
            target.contains("writer") || target.contains("write") -> Routes.WRITER to "AI Writer Studio"
            target.contains("research") -> Routes.RESEARCH to "AI Research Studio"
            target.contains("document") || target.contains("pdf") -> Routes.DOCUMENTS to "Document Studio"
            target.contains("image") || target.contains("photo studio") -> Routes.IMAGES to "Image Studio"
            target.contains("voice") -> Routes.VOICE to "Voice Studio"
            target.contains("assistant") || target.contains("chat") -> Routes.ASSISTANT to "AI Assistant"
            target.contains("planner") || target.contains("vault") || target.contains("notes") -> Routes.PROJECTS to "Smart Planner and Vault"
            target.contains("agent") -> Routes.AGENTS to "AI Agent Center"
            target.contains("analyst") || target.contains("data") -> Routes.DATA_ANALYST to "Data Analyst"
            target.contains("learn") || target.contains("study") || target.contains("quiz") -> Routes.LEARNING to "Learning Studio"
            target.contains("privacy") || target.contains("security") -> Routes.PRIVACY to "Privacy Center"
            target.contains("tools") || target.contains("hub") -> Routes.AI_TOOLS to "AI Tools Hub"
            target.contains("app builder") || target.contains("factory") -> Routes.APP_BUILDER to "AI App Builder"
            target == "home" -> Routes.HOME to "Home Command Center"
            target == "settings" || target == "setting" || target.contains("app setting") -> Routes.SETTINGS to "AI Infinity Settings"
            else -> null
        }

        if (studioMatch != null) {
            onNavigate(studioMatch.first)
            val reply = "${namePrefix}Opening ${studioMatch.second}."
            return InfinityCommandResult.Handled(reply, reply, "OPEN STUDIO")
        }

        // Second check Android System Intents & Popular Installed Apps
        val systemIntent: Pair<String, Intent>? = when {
            target.contains("camera") || target.contains("कैमरा") ->
                "Camera" to Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            target.contains("phone setting") || target.contains("device setting") || target.contains("system setting") ->
                "Android Settings" to Intent(Settings.ACTION_SETTINGS)
            target.contains("wifi") || target.contains("wi-fi") ->
                "Wi-Fi Settings" to Intent(Settings.ACTION_WIFI_SETTINGS)
            target.contains("bluetooth") ->
                "Bluetooth Settings" to Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            target.contains("alarm") || target.contains("clock") ->
                "Clock" to Intent(AlarmClock.ACTION_SHOW_ALARMS)
            target.contains("contact") ->
                "Contacts" to Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
            target.contains("dialer") || target.contains("phone") ->
                "Phone" to Intent(Intent.ACTION_DIAL)
            target.contains("message") || target.contains("sms") ->
                "Messages" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            target.contains("calculator") || target.contains("calc") ->
                "Calculator" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            target.contains("calendar") ->
                "Calendar" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            target.contains("gallery") || target.contains("photos") ->
                "Gallery" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY)
            target.contains("play store") || target.contains("playstore") ->
                "Google Play Store" to Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MARKET)
            else -> null
        }

        if (systemIntent != null) {
            val intent = systemIntent.second.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                val reply = "${namePrefix}Opening ${systemIntent.first}."
                return InfinityCommandResult.Handled(reply, reply, "OPEN APP")
            }
        }

        // Known third-party / Google packages declared in <queries>
        val knownPackages = listOf(
            listOf("whatsapp", "whats app") to ("WhatsApp" to "com.whatsapp"),
            listOf("youtube", "you tube") to ("YouTube" to "com.google.android.youtube"),
            listOf("chrome", "browser", "google chrome") to ("Chrome" to "com.android.chrome"),
            listOf("instagram", "insta") to ("Instagram" to "com.instagram.android"),
            listOf("gmail", "mail", "email") to ("Gmail" to "com.google.android.gm"),
            listOf("maps", "google maps", "map") to ("Google Maps" to "com.google.android.apps.maps"),
            listOf("telegram") to ("Telegram" to "org.telegram.messenger"),
            listOf("spotify") to ("Spotify" to "com.spotify.music"),
            listOf("facebook", "fb") to ("Facebook" to "com.facebook.katana"),
            listOf("google") to ("Google" to "com.google.android.googlequicksearchbox")
        )

        val pm = context.packageManager
        for ((aliases, appInfo) in knownPackages) {
            if (aliases.any { target.contains(it) }) {
                val launchIntent = pm.getLaunchIntentForPackage(appInfo.second)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(launchIntent) }.isSuccess) {
                        val reply = "${namePrefix}Opening ${appInfo.first}."
                        return InfinityCommandResult.Handled(reply, reply, "OPEN APP")
                    }
                }
                // Fallback web/category intents for browser/maps/email
                val fallbackIntent = when (appInfo.second) {
                    "com.android.chrome" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
                    "com.google.android.gm" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_EMAIL)
                    "com.google.android.apps.maps" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MAPS)
                    "com.google.android.youtube" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com"))
                    else -> null
                }
                if (fallbackIntent != null) {
                    fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(fallbackIntent) }.isSuccess) {
                        val reply = "${namePrefix}Opening ${appInfo.first}."
                        return InfinityCommandResult.Handled(reply, reply, "OPEN APP")
                    }
                }
                val reply = "${appInfo.first} is not installed on this device."
                return InfinityCommandResult.Handled(reply, reply, "APP NOT FOUND")
            }
        }

        // Dynamic match across visible launcher apps
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = runCatching {
            pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())

        val matched = activities.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString().lowercase(Locale.getDefault())
            label.contains(target) || (label.length >= 3 && target.contains(label))
        }
        if (matched != null) {
            val pkg = matched.activityInfo.packageName
            val label = matched.loadLabel(pm).toString().ifBlank { target }
            val launch = pm.getLaunchIntentForPackage(pkg)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch != null && runCatching { context.startActivity(launch) }.isSuccess) {
                val reply = "${namePrefix}Opening $label."
                return InfinityCommandResult.Handled(reply, reply, "OPEN APP")
            }
        }

        val reply = "I couldn't find an app named $target on this device."
        return InfinityCommandResult.Handled(reply, reply, "APP NOT FOUND")
    }

    private fun handleConversation(cmd: String, lowerOriginal: String, userName: String): String? {
        val friend = if (userName.isNotBlank()) " $userName" else ""
        return when {
            matchesAny(cmd, "mere se baat", "mujhse baat", "baat karo", "baat kar", "talk to me", "chat with me") ->
                "Sure$friend! I am right here with you. Tell me how your day is going, or ask me for the time, date, a joke, or to open any app."
            matchesAny(cmd, "kaise ho", "kaisa hai", "how are you", "kya haal", "what's up", "whats up") ->
                "I am doing awesome$friend, all neural systems are online! How are you feeling today?"
            matchesAny(cmd, "who are you", "tum kaun ho", "aap kaun ho", "your name", "tumhara naam", "apna naam") ->
                "I am Infinity, your personal AI voice assistant. I can talk with you, tell you the time and date, open apps, dial calls, and help with any task."
            matchesAny(cmd, "what can you do", "kya kar sakte", "help", "commands") ->
                "You can say: Infinity call 9876543210, Open YouTube, Open Camera, What is the time, What is today's date, What is my name, Battery status, Close app, or just talk to me!"
            matchesAny(cmd, "good morning", "suprabhat") ->
                "Good morning$friend! Wishing you a powerful and productive day ahead. What shall we work on first?"
            matchesAny(cmd, "good afternoon") ->
                "Good afternoon$friend! Hope your day is going great. How can I help you right now?"
            matchesAny(cmd, "good evening") ->
                "Good evening$friend! Ready to relax or finish something exciting together?"
            matchesAny(cmd, "good night", "shubh ratri") ->
                "Good night$friend! Rest well, and call me whenever you need me tomorrow."
            matchesAny(cmd, "thank you", "thanks", "shukriya", "dhanyawad") ->
                "You are always welcome$friend! Let me know anytime you need anything else."
            matchesAny(cmd, "joke", "chutkula", "hasao", "funny") ->
                "Why did the AI break up with the calculator? Because it felt like the calculator was only using it for its numbers!"
            matchesAny(cmd, "motivate", "motivation", "quote", "inspire") ->
                "Remember$friend: every big achievement starts with one focused step today. You've got this!"
            matchesAny(cmd, "i love you", "love you") ->
                "That's so kind$friend! I am always here as your loyal AI companion."
            matchesAny(cmd, "bye", "goodbye", "alvida", "tata") ->
                "Goodbye$friend! Just call Infinity anytime you want to talk again."
            cmd == "hi" || cmd == "hello" || cmd == "hey" || cmd == "namaste" || cmd == "hii" ||
                lowerOriginal == "hi infinity" || lowerOriginal == "hello infinity" ->
                "Hello$friend! Welcome back. How can Infinity help you today?"
            else -> null
        }
    }

    private fun matchesAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }
}

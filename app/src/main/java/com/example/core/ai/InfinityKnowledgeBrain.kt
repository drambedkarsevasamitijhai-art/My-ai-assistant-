package com.example.core.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

object InfinityKnowledgeBrain {

    private val hindiToEnglishTopicMap = listOf(
        "paryavaran" to "Environment",
        "पर्यावरण" to "Environment",
        "pradushan" to "Pollution",
        "प्रदूषण" to "Pollution",
        "prakash sanshleshan" to "Photosynthesis",
        "प्रकाश संश्लेषण" to "Photosynthesis",
        "jal chakra" to "Water cycle",
        "जल चक्र" to "Water cycle",
        "gurutvakarshan" to "Gravity",
        "गुरुत्वाकर्षण" to "Gravity",
        "koshika" to "Cell (biology)",
        "कोशिका" to "Cell (biology)",
        "saurmandal" to "Solar System",
        "सौरमंडल" to "Solar System",
        "vigyan" to "Science",
        "विज्ञान" to "Science",
        "ganit" to "Mathematics",
        "गणित" to "Mathematics",
        "bharat" to "India",
        "भारत" to "India",
        "prithvi" to "Earth",
        "पृथ्वी" to "Earth",
        "surya" to "Sun",
        "सूर्य" to "Sun",
        "chandrama" to "Moon",
        "चंद्रमा" to "Moon",
        "ozone" to "Ozone layer",
        "global warming" to "Global warming"
    )

    /**
     * Real deterministic math solver for arithmetic expressions, percentages, squares, roots,
     * multiplication tables, and common geometry calculations.
     */
    fun trySolveMath(rawInput: String): String? {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.getDefault())

        // 1. Multiplication table: "table of 17", "17 ka pahada", "pahada 12"
        val tableMatch = Regex("""(?:table\s+of\s+(\d{1,4})|(\d{1,4})\s*(?:ka\s+)?(?:pahada|table))""").find(lower)
        if (tableMatch != null) {
            val n = (tableMatch.groupValues[1].ifBlank { tableMatch.groupValues[2] }).toIntOrNull()
            if (n != null && n in 1..1000) {
                val rows = (1..10).joinToString(", ") { i -> "$n x $i = ${n * i}" }
                return "Multiplication table of $n: $rows."
            }
        }

        // 2. Square root: "square root of 144", "sqrt 81", "vargmul 144"
        val sqrtMatch = Regex("""(?:square\s*root\s*(?:of\s+)?|sqrt\s*\(?\s*|vargmul\s*(?:of\s+)?|√\s*)(\d+(?:\.\d+)?)""").find(lower)
        if (sqrtMatch != null) {
            val v = sqrtMatch.groupValues[1].toDoubleOrNull()
            if (v != null && v >= 0.0) {
                return "The square root of ${formatNum(v)} is ${formatNum(sqrt(v))}."
            }
        }

        // 3. Square / Cube: "square of 15", "cube of 7"
        val squareMatch = Regex("""(?:square\s+of\s+|(\d+(?:\.\d+)?)\s+ka\s+square)(\d+(?:\.\d+)?)?""").find(lower)
        if (squareMatch != null && !lower.contains("square root")) {
            val rawNum = squareMatch.groupValues[1].ifBlank { squareMatch.groupValues[2] }
            val v = rawNum.toDoubleOrNull()
            if (v != null) {
                return "The square of ${formatNum(v)} is ${formatNum(v * v)}."
            }
        }
        val cubeMatch = Regex("""(?:cube\s+of\s+|(\d+(?:\.\d+)?)\s+ka\s+cube)(\d+(?:\.\d+)?)?""").find(lower)
        if (cubeMatch != null) {
            val rawNum = cubeMatch.groupValues[1].ifBlank { cubeMatch.groupValues[2] }
            val v = rawNum.toDoubleOrNull()
            if (v != null) {
                return "The cube of ${formatNum(v)} is ${formatNum(v * v * v)}."
            }
        }

        // 4. Percentage: "20 percent of 500", "15% of 200", "500 ka 20 percent"
        val pctMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)\s*(?:of|ka)\s*(\d+(?:\.\d+)?)""").find(lower)
        if (pctMatch != null) {
            val p = pctMatch.groupValues[1].toDoubleOrNull()
            val total = pctMatch.groupValues[2].toDoubleOrNull()
            if (p != null && total != null) {
                val res = (p / 100.0) * total
                return "${formatNum(p)}% of ${formatNum(total)} is ${formatNum(res)}."
            }
        }
        val pctHindiMatch = Regex("""(\d+(?:\.\d+)?)\s*ka\s*(\d+(?:\.\d+)?)\s*(?:%|percent|pratishat)""").find(lower)
        if (pctHindiMatch != null) {
            val total = pctHindiMatch.groupValues[1].toDoubleOrNull()
            val p = pctHindiMatch.groupValues[2].toDoubleOrNull()
            if (p != null && total != null) {
                val res = (p / 100.0) * total
                return "${formatNum(p)}% of ${formatNum(total)} is ${formatNum(res)}."
            }
        }

        // 5. Area of circle: "area of circle radius 7"
        val circleAreaMatch = Regex("""area\s+of\s+(?:a\s+)?circle.*?(\d+(?:\.\d+)?)""").find(lower)
        if (circleAreaMatch != null) {
            val r = circleAreaMatch.groupValues[1].toDoubleOrNull()
            if (r != null) {
                val area = PI * r * r
                return "Area of a circle with radius ${formatNum(r)} is π × r² = ${formatNum(area)}."
            }
        }

        // 6. General spoken/symbolic arithmetic expression
        val normalized = lower
            .replace("plus", "+")
            .replace("jod", "+")
            .replace("add", "+")
            .replace("minus", "-")
            .replace("ghata", "-")
            .replace("multiplied by", "*")
            .replace("multiply by", "*")
            .replace("multiply", "*")
            .replace("times", "*")
            .replace("into", "*")
            .replace("guna", "*")
            .replace("×", "*")
            .replace("divided by", "/")
            .replace("divide by", "/")
            .replace("divide", "/")
            .replace("bhag", "/")
            .replace("÷", "/")
            .replace("power", "^")
            .replace(Regex("""(\d)\s*x\s*(\d)"""), "$1*$2")

        // Extract arithmetic expression containing at least one operator and digits
        val exprCandidate = Regex("""[\d().]+(?:\s*[+\-*/^]\s*[\d().]+)+""").find(normalized)?.value
        if (exprCandidate != null) {
            val evaluated = runCatching { MathExpressionParser(exprCandidate).parse() }.getOrNull()
            if (evaluated != null && !evaluated.isNaN() && !evaluated.isInfinite()) {
                return "${exprCandidate.trim()} = ${formatNum(evaluated)}."
            }
        }
        return null
    }

    /**
     * Rich offline subject brain covering Maths, English, Science, Paryavaran (Environment),
     * Computers, and General Knowledge.
     */
    fun tryAnswerSubjectOffline(rawInput: String, userName: String = ""): String? {
        val mathAnswer = trySolveMath(rawInput)
        if (mathAnswer != null) return mathAnswer

        val q = rawInput.trim().lowercase(Locale.getDefault())
        val greet = if (userName.isNotBlank()) "$userName, " else ""

        return when {
            // ================= PARYAVARAN / ENVIRONMENT =================
            hasAny(q, "paryavaran", "पर्यावरण", "environment", "what is environment", "environmental") &&
                !hasAny(q, "pollution", "pradushan", "global warming", "ozone", "water cycle") ->
                "${greet}Paryavaran (Environment) means everything that surrounds us—both living (biotic) components like plants, animals, and humans, and non-living (abiotic) components like air, water, soil, sunlight, and temperature. Protecting our environment through planting trees, saving water, and reducing waste keeps Earth healthy for all life."

            hasAny(q, "pollution", "pradushan", "प्रदूषण", "air pollution", "water pollution") ->
                "${greet}Pollution (Pradushan) is the addition of harmful substances to our environment. The 4 main types are: 1) Air pollution (smoke, vehicle exhaust, factories), 2) Water pollution (sewage, plastics, industrial chemicals), 3) Soil pollution (pesticides, plastic waste), and 4) Noise pollution (loud traffic and machinery). We can fight it by planting trees, using clean energy, and recycling."

            hasAny(q, "global warming", "greenhouse", "climate change", "jalvayu") ->
                "${greet}Global warming is the gradual rise in Earth's average temperature caused by excess greenhouse gases like carbon dioxide (CO₂) and methane trapping heat in the atmosphere. Major causes include burning fossil fuels and deforestation. Switching to solar/wind energy and planting more trees helps slow climate change."

            hasAny(q, "ozone", "ओजोन") ->
                "${greet}The Ozone Layer (O₃) is a protective shield in Earth's stratosphere that absorbs harmful ultraviolet (UV) rays from the Sun. Reducing CFC gases and industrial pollutants helps keep the ozone layer healthy."

            hasAny(q, "water cycle", "jal chakra", "जल चक्र", "rain cycle") ->
                "${greet}The Water Cycle (Jal Chakra) has 4 main stages: 1) Evaporation — heat from the Sun turns water from oceans and rivers into vapor; 2) Condensation — vapor cools to form clouds; 3) Precipitation — water falls back as rain or snow; 4) Collection — water flows back into rivers, lakes, and groundwater."

            hasAny(q, "ecosystem", "food chain", "biodiversity", "jaiv vividhta", "deforestation", "save trees", "ped", "recycle", "3r") ->
                "${greet}An ecosystem is a balanced community where living organisms interact with air, water, and soil. In a food chain, plants (producers) make food from sunlight, herbivores eat plants, carnivores eat herbivores, and decomposers return nutrients to soil. Following the 3Rs—Reduce, Reuse, and Recycle—and protecting forests preserves biodiversity."

            hasAny(q, "renewable", "solar energy", "wind energy", "clean energy") ->
                "${greet}Renewable energy comes from natural sources that never run out, such as Solar energy (sunlight), Wind energy, Hydroelectric power (flowing water), and Geothermal energy. Unlike coal and petrol, renewable energy produces little to no pollution."

            // ================= SCIENCE (PHYSICS, CHEMISTRY, BIOLOGY, SPACE) =================
            hasAny(q, "photosynthesis", "prakash sanshleshan", "प्रकाश संश्लेषण") ->
                "${greet}Photosynthesis (Prakash Sanshleshan) is the process by which green plants make their own food using sunlight, water (H₂O), and carbon dioxide (CO₂) with the help of chlorophyll in their leaves. It produces glucose (food) and releases oxygen (O₂) that we breathe."

            hasAny(q, "newton", "laws of motion", "gati ke niyam") ->
                "${greet}Newton's Three Laws of Motion: 1st Law (Inertia) — an object stays at rest or in uniform motion unless acted on by an external force. 2nd Law — Force equals mass times acceleration (F = m × a). 3rd Law — Every action has an equal and opposite reaction."

            hasAny(q, "gravity", "gravitation", "gurutvakarshan", "गुरुत्वाकर्षण") ->
                "${greet}Gravity (Gurutvakarshan) is the natural attractive force between any two objects with mass. On Earth, gravitational acceleration is about 9.8 m/s², which keeps us grounded, holds the Moon in orbit, and keeps planets revolving around the Sun."

            hasAny(q, "ohm", "electricity", "voltage", "current", "resistance") ->
                "${greet}Ohm's Law states that Voltage (V) = Current (I) × Resistance (R). Electric current is the flow of electrons measured in Amperes (A), voltage is electric potential difference in Volts (V), and resistance opposes current flow in Ohms (Ω)."

            hasAny(q, "atom", "electron", "proton", "neutron", "molecule", "periodic table") ->
                "${greet}An atom is the basic building block of matter. It has a central nucleus containing positively charged protons and neutral neutrons, surrounded by negatively charged electrons orbiting in shells. Atoms bond together to form molecules like H₂O (water) and CO₂ (carbon dioxide)."

            hasAny(q, "acid", "base", "ph scale", "chemical reaction", "states of matter") ->
                "${greet}Matter exists mainly in 3 states: Solid, Liquid, and Gas (plus Plasma). On the pH scale (0–14), acids have pH below 7 (sour taste, turn blue litmus red), pure water is neutral at pH 7, and bases have pH above 7 (bitter/soapy, turn red litmus blue)."

            hasAny(q, "cell", "koshika", "कोशिका", "mitochondria", "dna") ->
                "${greet}A Cell (Koshika) is the structural and functional unit of all living organisms. Key parts include the Nucleus (control center containing DNA), Mitochondria (powerhouse of the cell that makes ATP energy), Cell Membrane, and Cytoplasm. Plant cells also have a Cell Wall and Chloroplasts."

            hasAny(q, "human body", "heart", "brain", "blood", "vitamin", "digestion", "respiration") ->
                "${greet}The human body works through coordinated systems: the Heart pumps oxygen-rich blood through the circulatory system; the Lungs perform respiration (inhaling O₂ and exhaling CO₂); the Brain controls thoughts and nerves; and the Digestive system breaks food into nutrients and vitamins for energy."

            hasAny(q, "solar system", "saurmandal", "सौरमंडल", "planets", "earth", "sun", "moon", "prithvi") ->
                "${greet}Our Solar System (Saurmandal) has the Sun at its center and 8 planets orbiting it in order: Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, and Neptune. Earth is the 3rd planet from the Sun and the only known planet supporting life, taking 365.25 days to orbit the Sun."

            hasAny(q, "what is science", "vigyan kya", "science kya", "about science") ->
                "${greet}Science (Vigyan) is the systematic study of nature and the universe through observation and experiments. Its three main branches are Physics (energy, force, motion, light), Chemistry (atoms, elements, reactions), and Biology (living organisms, plants, animals, human body)."

            // ================= ENGLISH GRAMMAR & LANGUAGE =================
            hasAny(q, "tense", "tenses", "present tense", "past tense", "future tense") ->
                "${greet}In English Grammar, there are 3 main Tenses—Present, Past, and Future—each with 4 forms (Simple, Continuous, Perfect, Perfect Continuous), making 12 tenses total. Examples: Present Simple ('I learn'), Past Simple ('I learned'), Future Simple ('I will learn'), Present Continuous ('I am learning')."

            hasAny(q, "parts of speech", "noun", "pronoun", "verb", "adjective", "adverb", "preposition", "conjunction") ->
                "${greet}The 8 Parts of Speech in English are: 1) Noun (name of person, place, thing), 2) Pronoun (replaces noun: he, she, they), 3) Verb (action/state: run, is), 4) Adjective (describes noun: smart, blue), 5) Adverb (modifies verb: quickly), 6) Preposition (relation: in, on, at), 7) Conjunction (joins words: and, but), 8) Interjection (emotion: Wow!)."

            hasAny(q, "article", "articles", "a an the") ->
                "${greet}English has 3 Articles: 'A' (before consonant sounds, e.g., a book), 'An' (before vowel sounds a/e/i/o/u, e.g., an apple, an hour), and 'The' (definite article for specific or unique things, e.g., the Sun, the Earth)."

            hasAny(q, "active voice", "passive voice", "direct speech", "indirect speech", "english grammar", "learn english") ->
                "${greet}In Active Voice, the subject performs the action ('Lucky wrote a letter'). In Passive Voice, the object comes first ('A letter was written by Lucky'). For strong English, practice daily vocabulary, tenses, sentence framing, and speaking aloud with me!"

            // ================= MATHS CONCEPTS =================
            hasAny(q, "pythagoras", "pythagorean") ->
                "${greet}Pythagoras Theorem applies to right-angled triangles: Hypotenuse² = Base² + Perpendicular² (a² + b² = c²). For example, if sides are 3 and 4, the hypotenuse is √(9 + 16) = 5."

            hasAny(q, "bodmas", "pemdas", "order of operations") ->
                "${greet}BODMAS tells the exact order to solve math expressions: B = Brackets, O = Orders (powers/roots), D = Division, M = Multiplication, A = Addition, S = Subtraction."

            hasAny(q, "trigonometry", "sin cos tan", "algebra", "quadratic", "prime number", "lcm", "hcf", "fraction", "geometry", "maths", "mathematics", "ganit") ->
                "${greet}Mathematics (Ganit) covers Arithmetic (+, −, ×, ÷, %, fractions), Algebra (equations like (a+b)² = a² + 2ab + b²), Geometry (Circle Area = πr², Triangle Area = ½ × base × height), and Trigonometry (sin θ = P/H, cos θ = B/H, tan θ = P/B). Ask me any calculation like '245 * 18' or '17 ka pahada' and I will solve it right now!"

            // ================= INDIA & GENERAL KNOWLEDGE =================
            hasAny(q, "capital of india", "india capital", "bharat ki rajdhani") ->
                "${greet}The capital of India (Bharat) is New Delhi. India has 28 states and 8 Union Territories, its national animal is the Royal Bengal Tiger, national bird is the Indian Peacock, and national flower is the Lotus."

            hasAny(q, "computer", "cpu", "ram", "artificial intelligence", "what is ai") ->
                "${greet}A computer processes data using its CPU (Central Processing Unit — the brain), RAM (fast temporary memory), Storage (permanent files), and an Operating System like Android. Artificial Intelligence (AI) enables software to learn patterns, understand language, and assist humans."

            else -> null
        }
    }

    /**
     * Free, zero-API-key live Wikipedia lookup for open-ended questions when online.
     * Sends only the extracted topic query (never personal data).
     */
    fun fetchWikipediaSummary(rawQuery: String, client: OkHttpClient): String? {
        val cleanedTopic = extractTopicForLookup(rawQuery)
        if (cleanedTopic.length < 2) return null

        val mappedTopic = hindiToEnglishTopicMap.firstOrNull { (hi, _) ->
            cleanedTopic.lowercase(Locale.getDefault()).contains(hi)
        }?.second ?: cleanedTopic

        return runCatching {
            val encodedSearch = URLEncoder.encode(mappedTopic, "UTF-8")
            val searchUrl = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$encodedSearch&limit=1&namespace=0&format=json"
            val searchReq = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "AIInfinityAndroid/1.0")
                .build()

            val bestTitle = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONArray(resp.body?.string().orEmpty())
                arr.optJSONArray(1)?.optString(0)?.takeIf { it.isNotBlank() }
            } ?: return@runCatching null

            val encodedTitle = URLEncoder.encode(bestTitle.replace(" ", "_"), "UTF-8")
            val summaryUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/$encodedTitle"
            val summaryReq = Request.Builder()
                .url(summaryUrl)
                .header("User-Agent", "AIInfinityAndroid/1.0")
                .build()

            client.newCall(summaryReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                val extract = json.optString("extract").trim()
                if (extract.length >= 25) {
                    "$bestTitle: $extract"
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun extractTopicForLookup(rawQuery: String): String {
        return rawQuery
            .lowercase(Locale.getDefault())
            .replace(
                Regex("""\b(hey|hai|hi|hello|infinity|what|is|are|was|were|who|tell|me|about|explain|define|meaning|of|the|a|an|in|hindi|english|please|kya|hai|hota|hoti|ke|bare|mein|batao|bataiye|samjhao|kaise)\b"""),
                " "
            )
            .replace(Regex("""[^\p{L}\p{N}\s-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun hasAny(text: String, vararg keys: String): Boolean = keys.any { text.contains(it) }

    private fun formatNum(value: Double): String {
        return if (value % 1.0 == 0.0 && value in -1e12..1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class MathExpressionParser(private val input: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < input.length) input[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < input.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x / d
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = input.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected token")
            }

            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }
}

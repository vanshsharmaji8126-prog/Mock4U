package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Parses full MockTest JSON matching web/app.js admin publisher,
 * plus standalone question JSON array imports.
 */
object BulkImportParser {

    fun parseMockTestJson(rawJson: String): Result<MockTest> = runCatching {
        val text = rawJson.trim()
        require(text.isNotEmpty()) { "Paste a valid Mock Test JSON object." }
        val obj = JSONObject(text)
        val title = obj.optString("title").trim()
        require(title.isNotEmpty()) { "Mock JSON needs a title." }

        val questionsJson = obj.optJSONArray("questions")
            ?: throw IllegalArgumentException("Mock JSON needs a questions array.")
        require(questionsJson.length() in 1..100) {
            "Questions count must be between 1 and 100."
        }

        val questions = parseQuestionsArray(questionsJson)
        val cutoffMarks = if (obj.has("cutoffMarks") && !obj.isNull("cutoffMarks")) {
            obj.optDouble("cutoffMarks").takeIf { !it.isNaN() }
        } else null

        MockTest(
            title = title.take(200),
            examCategory = obj.optString("examCategory", "SSC").trim().ifBlank { "SSC" }.take(40),
            examName = obj.optString("examName", "").trim().take(80),
            durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(1, 600),
            positiveMarks = obj.optDouble("positiveMarks", 2.0).takeIf { !it.isNaN() }?.coerceIn(0.0, 100.0) ?: 2.0,
            negativeMarks = obj.optDouble("negativeMarks", 0.5).takeIf { !it.isNaN() }?.coerceIn(0.0, 100.0) ?: 0.5,
            instructions = obj.optString("instructions", "").trim().take(5000),
            cutoffMarks = cutoffMarks,
            nearMargin = obj.optDouble("nearMargin", 0.0).takeIf { !it.isNaN() } ?: 0.0,
            published = if (obj.has("published")) obj.optBoolean("published", true) else true,
            questions = questions
        )
    }

    private fun parseQuestionsArray(arr: JSONArray): List<Question> {
        val list = mutableListOf<Question>()
        for (i in 0 until arr.length()) {
            val qNum = i + 1
            val q = arr.optJSONObject(i)
                ?: throw IllegalArgumentException("Question $qNum: invalid question object.")
            val id = firstNonBlank(q, "id")
                .ifBlank { "q_${qNum}_${UUID.randomUUID().toString().take(6)}" }

            val rawTextEn = firstNonBlank(q, "textEn", "question", "questionEn")
            val rawTextHi = firstNonBlank(q, "textHi", "questionHi", "question_hi")
            if (rawTextEn.isBlank() && rawTextHi.isBlank()) {
                throw IllegalArgumentException("Question $qNum: question text is required.")
            }
            val textEn = rawTextEn.ifBlank { rawTextHi }
            val textHi = rawTextHi.ifBlank { rawTextEn }

            val rawOptsEn = firstOptionsArray(q, "optionsEn", "options")
            val rawOptsHi = firstOptionsArray(q, "optionsHi", "options_hi")
            val validEn = hasFourNonBlank(rawOptsEn)
            val validHi = hasFourNonBlank(rawOptsHi)
            if (!validEn && !validHi) {
                throw IllegalArgumentException("Question $qNum: all 4 options are required.")
            }
            if (rawOptsEn.isNotEmpty() && !validEn) {
                throw IllegalArgumentException("Question $qNum: all 4 English options are required.")
            }
            if (rawOptsHi.isNotEmpty() && !validHi) {
                throw IllegalArgumentException("Question $qNum: all 4 Hindi options are required.")
            }
            val optsEn = if (validEn) rawOptsEn else rawOptsHi
            val optsHi = if (validHi) rawOptsHi else rawOptsEn

            val correctIdx = parseCorrectIndex(q, qNum)

            val rawExplEn = firstNonBlank(q, "explanationEn", "explanation")
            val rawExplHi = firstNonBlank(q, "explanationHi")
            val explEn = rawExplEn.ifBlank { rawExplHi }
            val explHi = rawExplHi.ifBlank { rawExplEn }

            list += Question(
                id = id,
                subject = firstNonBlank(q, "subject").ifBlank { "General" },
                topic = firstNonBlank(q, "topic"),
                textEn = textEn,
                textHi = textHi,
                optionsEn = optsEn,
                optionsHi = optsHi,
                correctOptionIndex = correctIdx,
                explanationEn = explEn,
                explanationHi = explHi
            )
        }
        return list
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val value = obj.optString(k, "").trim()
                if (value.isNotEmpty()) return value
            }
        }
        return ""
    }

    private fun firstOptionsArray(obj: JSONObject, vararg keys: String): List<String> {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val arr = obj.optJSONArray(k) ?: continue
                return jsonArrayToStrings(arr)
            }
        }
        return emptyList()
    }

    private fun hasFourNonBlank(opts: List<String>): Boolean =
        opts.size == 4 && opts.all { it.isNotBlank() }

    private fun parseCorrectIndex(obj: JSONObject, qNum: Int): Int {
        val raw = when {
            obj.has("correctOptionIndex") && !obj.isNull("correctOptionIndex") -> obj.opt("correctOptionIndex")
            obj.has("correctAnswer") && !obj.isNull("correctAnswer") -> obj.opt("correctAnswer")
            else -> return 0
        }
        val index = when (raw) {
            is Number -> raw.toInt()
            is String -> {
                val s = raw.trim().uppercase()
                when (s) {
                    "A" -> 0
                    "B" -> 1
                    "C" -> 2
                    "D" -> 3
                    else -> s.toIntOrNull()
                }
            }
            else -> null
        }
        if (index == null || index !in 0..3) {
            throw IllegalArgumentException("Question $qNum: correct answer must be 0-3 or A-D.")
        }
        return index
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = if (arr.isNull(i)) "" else arr.optString(i, "").trim()
                add(item)
            }
        }
    }
}

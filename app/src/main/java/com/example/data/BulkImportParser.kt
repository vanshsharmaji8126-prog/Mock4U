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
            val q = arr.getJSONObject(i)
            val id = q.optString("id").ifBlank { "q_${i + 1}_${UUID.randomUUID().toString().take(6)}" }
            val optsEn = jsonArrayToStrings(q.optJSONArray("optionsEn"))
                .let { if (it.size >= 4) it.take(4) else it + List(4 - it.size) { "" } }
            val optsHiRaw = jsonArrayToStrings(q.optJSONArray("optionsHi"))
            val optsHi = if (optsHiRaw.size == 4) optsHiRaw else emptyList()
            list += Question(
                id = id,
                subject = q.optString("subject", "General").trim().ifBlank { "General" },
                topic = q.optString("topic", "").trim(),
                textEn = q.optString("textEn", "").trim(),
                textHi = q.optString("textHi", "").trim(),
                optionsEn = optsEn,
                optionsHi = optsHi,
                correctOptionIndex = q.optInt("correctOptionIndex", 0).coerceIn(0, 3),
                explanationEn = q.optString("explanationEn", "").trim(),
                explanationHi = q.optString("explanationHi", "").trim()
            )
        }
        return list
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                add(arr.optString(i, "").trim())
            }
        }
    }
}

package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AnalysisMode
import com.example.data.SuggestionSource
import com.example.data.UnicodeSuggestion
import com.example.data.formatCodePoints
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GlyphAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GlyphAnalysisResult(
    val suggestions: List<UnicodeSuggestion>,
    val source: SuggestionSource,
    val fallbackNotice: String? = null
)

class GlyphAnalyzer {

    private val suggestionItemSchema = Schema.obj(
        properties = mapOf(
            "char" to Schema.string(description = "A single Unicode character or base+combining grapheme closely matching the drawn shape"),
            "codePoint" to Schema.string(description = "Unicode code point notation such as U+0398"),
            "nameAr" to Schema.string(description = "Concise Arabic name describing the symbol"),
            "reason" to Schema.string(description = "Very short Arabic note explaining why the shape matches"),
            "confidence" to Schema.integer(description = "Match confidence integer between 1 and 100")
        )
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = suggestionItemSchema,
                description = "Exactly 5 distinct Unicode characters ordered from closest match to least close"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@GlyphAnalyzer.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun analyze(bitmap: Bitmap, mode: AnalysisMode): GlyphAnalysisResult {
        if (mode == AnalysisMode.LOCAL_ONLY) {
            val local = withContext(Dispatchers.Default) {
                LocalGlyphMatcher.matchTop5(bitmap)
            }
            return GlyphAnalysisResult(
                suggestions = local,
                source = SuggestionSource.LOCAL_GEOMETRY,
                fallbackNotice = null
            )
        }

        // Hybrid mode: try Firebase AI Logic Vision first, transparently fall back to LocalGlyphMatcher
        return try {
            val aiSuggestions = analyzeWithGemini(bitmap)
            if (aiSuggestions.isNotEmpty()) {
                GlyphAnalysisResult(
                    suggestions = aiSuggestions.take(5),
                    source = SuggestionSource.AI_VISION,
                    fallbackNotice = null
                )
            } else {
                val local = withContext(Dispatchers.Default) {
                    LocalGlyphMatcher.matchTop5(bitmap)
                }
                GlyphAnalysisResult(
                    suggestions = local,
                    source = SuggestionSource.LOCAL_GEOMETRY,
                    fallbackNotice = "عاد التحليل السحابي بدون نتائج واضحة؛ تم عرض أقرب 5 رموز بالمطابقة المحلية."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI glyph recognition timed out; using local fallback", e)
            val local = withContext(Dispatchers.Default) {
                LocalGlyphMatcher.matchTop5(bitmap)
            }
            GlyphAnalysisResult(
                suggestions = local,
                source = SuggestionSource.LOCAL_GEOMETRY,
                fallbackNotice = "انتهت مهلة الاتصال بالذكاء الاصطناعي؛ تم استخدام البديل الهندسي المحلي."
            )
        } catch (e: Exception) {
            Log.e(TAG, "AI glyph recognition failed; using local fallback", e)
            val local = withContext(Dispatchers.Default) {
                LocalGlyphMatcher.matchTop5(bitmap)
            }
            val detail = e.localizedMessage?.take(90).orEmpty()
            val notice = if (detail.isNotBlank()) {
                "تعذر الاتصال بخدمة Gemini AI ($detail)؛ تم عرض النتائج من البديل المحلي."
            } else {
                "تعذر الاتصال بخدمة Gemini AI حالياً؛ تم عرض النتائج من البديل المحلي."
            }
            GlyphAnalysisResult(
                suggestions = local,
                source = SuggestionSource.LOCAL_GEOMETRY,
                fallbackNotice = notice
            )
        }
    }

    private suspend fun analyzeWithGemini(bitmap: Bitmap): List<UnicodeSuggestion> {
        val scaled = scaleForVision(bitmap, maxSide = 512)
        val prompt = content {
            image(scaled)
            text(
                "You are an expert Unicode paleographer and OCR assistant. " +
                    "Analyze the single black hand-drawn symbol on this white canvas. " +
                    "Return EXACTLY 5 distinct real Unicode characters (from ANY script: Latin, Extended Latin, " +
                    "Arabic, Syriac, Greek, Cyrillic, Tifinagh, CJK, Hangul, IPA, Math, Geometric Symbols) " +
                    "that most closely resemble the drawn shape visually. " +
                    "Write nameAr and reason in concise Arabic."
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (scaled !== bitmap) {
            scaled.recycle()
        }

        if (jsonText.isBlank()) return emptyList()
        return parseSuggestionsJson(jsonText)
    }

    private fun parseSuggestionsJson(rawJson: String): List<UnicodeSuggestion> {
        val root = JSONObject(rawJson)
        val array = root.optJSONArray("suggestions") ?: return emptyList()
        val results = mutableListOf<UnicodeSuggestion>()
        val seen = mutableSetOf<String>()

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val glyph = item.optString("char").trim()
            if (glyph.isEmpty() || !seen.add(glyph)) continue
            val codePoint = item.optString("codePoint").trim()
                .ifEmpty { formatCodePoints(glyph) }
            val nameAr = item.optString("nameAr").trim()
                .ifEmpty { "رمز Unicode" }
            val reason = item.optString("reason").trim()
                .ifEmpty { "تطابق بصري مع الرسم" }
            val confidence = item.optInt("confidence", 80 - i * 8).coerceIn(10, 99)
            results.add(
                UnicodeSuggestion(
                    char = glyph,
                    codePoint = codePoint,
                    nameAr = nameAr,
                    reason = reason,
                    confidence = confidence
                )
            )
        }
        return results
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun scaleForVision(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxSide) return source
        val ratio = maxSide.toFloat() / longest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}

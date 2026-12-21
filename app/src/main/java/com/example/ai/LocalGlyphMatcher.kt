package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.data.UnicodeSuggestion
import com.example.data.formatCodePoints
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure on-device geometric stroke matcher.
 * Renders a curated catalog of Unicode glyphs to grayscale bitmaps, extracts normalized
 * 16x16 density + quadrant + projection + aspect-ratio feature vectors, and compares
 * them against the user's hand-drawn bitmap.
 */
object LocalGlyphMatcher {

    private const val GRID = 16
    private const val RENDER_SIZE = 64

    private data class CatalogGlyph(
        val char: String,
        val nameAr: String
    )

    private data class GlyphTemplate(
        val glyph: CatalogGlyph,
        val vector: FloatArray,
        val aspect: Float,
        val fillRatio: Float,
        val hProj: FloatArray,
        val vProj: FloatArray
    )

    @Volatile
    private var cachedTemplates: List<GlyphTemplate>? = null

    private val catalog: List<CatalogGlyph> = listOf(
        // Atifiyah & signature symbols
        CatalogGlyph("ß", "إس حادة (Eszett)"),
        CatalogGlyph("田", "حقل / مربع مقسّم"),
        CatalogGlyph("Ө", "حرف أو المشطوب"),
        CatalogGlyph("ⴲ", "تيفيناغ ياب (ⴲ)"),
        CatalogGlyph("Ȯ", "حرف O بنقطة علوية"),
        CatalogGlyph("Θ", "ثيتا اليونانية"),
        CatalogGlyph("د", "دال عربية"),
        CatalogGlyph("ذ", "ذال عربية"),
        CatalogGlyph("ܡ", "ميم سريانية"),
        CatalogGlyph("ܡ̈", "ميم سريانية منقّطة"),
        CatalogGlyph("ş", "إس بذيل سفلي"),
        CatalogGlyph("ƒ", "حرف F معقوف"),
        CatalogGlyph("ł", "إل مشطوبة"),
        CatalogGlyph("乃", "رمز آسيوي (乃)"),
        CatalogGlyph("ñ", "إن بمدّة"),
        CatalogGlyph("ㅐ", "حرف كوري (ㅐ)"),
        CatalogGlyph("ω", "أوميغا صغيرة"),
        CatalogGlyph("ə", "شوا (Schwa)"),
        CatalogGlyph("З", "حرف سيريلي (Ze)"),
        CatalogGlyph("ɟ", "حرف J مقلوب مشطوب"),
        CatalogGlyph("Π̈", "باي يونانية بنقطتين"),

        // Latin Upper & Lower
        CatalogGlyph("A", "حرف A لاتيني"),
        CatalogGlyph("B", "حرف B لاتيني"),
        CatalogGlyph("C", "حرف C لاتيني"),
        CatalogGlyph("D", "حرف D لاتيني"),
        CatalogGlyph("E", "حرف E لاتيني"),
        CatalogGlyph("F", "حرف F لاتيني"),
        CatalogGlyph("G", "حرف G لاتيني"),
        CatalogGlyph("H", "حرف H لاتيني"),
        CatalogGlyph("I", "حرف I لاتيني"),
        CatalogGlyph("J", "حرف J لاتيني"),
        CatalogGlyph("K", "حرف K لاتيني"),
        CatalogGlyph("L", "حرف L لاتيني"),
        CatalogGlyph("M", "حرف M لاتيني"),
        CatalogGlyph("N", "حرف N لاتيني"),
        CatalogGlyph("O", "حرف O لاتيني"),
        CatalogGlyph("P", "حرف P لاتيني"),
        CatalogGlyph("Q", "حرف Q لاتيني"),
        CatalogGlyph("R", "حرف R لاتيني"),
        CatalogGlyph("S", "حرف S لاتيني"),
        CatalogGlyph("T", "حرف T لاتيني"),
        CatalogGlyph("U", "حرف U لاتيني"),
        CatalogGlyph("V", "حرف V لاتيني"),
        CatalogGlyph("W", "حرف W لاتيني"),
        CatalogGlyph("X", "حرف X لاتيني"),
        CatalogGlyph("Y", "حرف Y لاتيني"),
        CatalogGlyph("Z", "حرف Z لاتيني"),
        CatalogGlyph("a", "حرف a صغير"),
        CatalogGlyph("b", "حرف b صغير"),
        CatalogGlyph("c", "حرف c صغير"),
        CatalogGlyph("d", "حرف d صغير"),
        CatalogGlyph("e", "حرف e صغير"),
        CatalogGlyph("f", "حرف f صغير"),
        CatalogGlyph("g", "حرف g صغير"),
        CatalogGlyph("h", "حرف h صغير"),
        CatalogGlyph("i", "حرف i صغير"),
        CatalogGlyph("j", "حرف j صغير"),
        CatalogGlyph("k", "حرف k صغير"),
        CatalogGlyph("l", "حرف l صغير"),
        CatalogGlyph("m", "حرف m صغير"),
        CatalogGlyph("n", "حرف n صغير"),
        CatalogGlyph("o", "حرف o صغير"),
        CatalogGlyph("p", "حرف p صغير"),
        CatalogGlyph("q", "حرف q صغير"),
        CatalogGlyph("r", "حرف r صغير"),
        CatalogGlyph("s", "حرف s صغير"),
        CatalogGlyph("t", "حرف t صغير"),
        CatalogGlyph("u", "حرف u صغير"),
        CatalogGlyph("v", "حرف v صغير"),
        CatalogGlyph("w", "حرف w صغير"),
        CatalogGlyph("x", "حرف x صغير"),
        CatalogGlyph("y", "حرف y صغير"),
        CatalogGlyph("z", "حرف z صغير"),

        // Extended Latin & IPA
        CatalogGlyph("æ", "مدغم ae"),
        CatalogGlyph("œ", "مدغم oe"),
        CatalogGlyph("ø", "حرف o مشطوب"),
        CatalogGlyph("Ø", "حرف O مشطوب"),
        CatalogGlyph("ð", "إذ آيسلندية (Eth)"),
        CatalogGlyph("þ", "ثورن (Thorn)"),
        CatalogGlyph("ŋ", "إنج (Eng)"),
        CatalogGlyph("ʃ", "إيش (Esh)"),
        CatalogGlyph("ʒ", "إيج (Ezh)"),
        CatalogGlyph("ʔ", "همزة صوتية (Glottal)"),
        CatalogGlyph("ʕ", "عين صوتية"),
        CatalogGlyph("ç", "سي بذيل سفلي"),
        CatalogGlyph("ğ", "جي مع قوس علوي"),
        CatalogGlyph("ž", "زيد بحركة هاشيك"),
        CatalogGlyph("š", "إس بحركة هاشيك"),
        CatalogGlyph("č", "سي بحركة هاشيك"),
        CatalogGlyph("ā", "حرف a بمدّ"),
        CatalogGlyph("ē", "حرف e بمدّ"),
        CatalogGlyph("ō", "حرف o بمدّ"),
        CatalogGlyph("ū", "حرف u بمدّ"),
        CatalogGlyph("å", "حرف a بحلقة"),
        CatalogGlyph("ü", "حرف u بنقطتين"),
        CatalogGlyph("ö", "حرف o بنقطتين"),
        CatalogGlyph("ä", "حرف a بنقطتين"),
        CatalogGlyph("¿", "استفهام معكوس"),
        CatalogGlyph("¡", "تعجب معكوس"),
        CatalogGlyph("§", "رمز المقطع"),
        CatalogGlyph("¶", "رمز الفقرة"),
        CatalogGlyph("†", "خنجر طباعي"),

        // Digits
        CatalogGlyph("0", "رقم صفر"),
        CatalogGlyph("1", "رقم واحد"),
        CatalogGlyph("2", "رقم اثنان"),
        CatalogGlyph("3", "رقم ثلاثة"),
        CatalogGlyph("4", "رقم أربعة"),
        CatalogGlyph("5", "رقم خمسة"),
        CatalogGlyph("6", "رقم ستة"),
        CatalogGlyph("7", "رقم سبعة"),
        CatalogGlyph("8", "رقم ثمانية"),
        CatalogGlyph("9", "رقم تسعة"),

        // Greek
        CatalogGlyph("α", "ألفا صغيرة"),
        CatalogGlyph("β", "بيتا صغيرة"),
        CatalogGlyph("γ", "غاما صغيرة"),
        CatalogGlyph("δ", "دلتا صغيرة"),
        CatalogGlyph("ε", "إبسيلون صغيرة"),
        CatalogGlyph("ζ", "زيتا صغيرة"),
        CatalogGlyph("η", "إيتا صغيرة"),
        CatalogGlyph("θ", "ثيتا صغيرة"),
        CatalogGlyph("λ", "لامدا صغيرة"),
        CatalogGlyph("μ", "ميو صغيرة"),
        CatalogGlyph("π", "باي صغيرة"),
        CatalogGlyph("ρ", "رو صغيرة"),
        CatalogGlyph("σ", "سيغما صغيرة"),
        CatalogGlyph("τ", "تاو صغيرة"),
        CatalogGlyph("φ", "فاي صغيرة"),
        CatalogGlyph("ψ", "بساي صغيرة"),
        CatalogGlyph("Δ", "دلتا كبيرة"),
        CatalogGlyph("Λ", "لامدا كبيرة"),
        CatalogGlyph("Ξ", "كساي كبيرة"),
        CatalogGlyph("Π", "باي كبيرة"),
        CatalogGlyph("Σ", "سيغما كبيرة"),
        CatalogGlyph("Φ", "فاي كبيرة"),
        CatalogGlyph("Ψ", "بساي كبيرة"),
        CatalogGlyph("Ω", "أوميغا كبيرة"),

        // Cyrillic
        CatalogGlyph("Д", "دال سيريلية"),
        CatalogGlyph("Ж", "جي سيريلية"),
        CatalogGlyph("И", "إي سيريلية"),
        CatalogGlyph("Л", "لام سيريلية"),
        CatalogGlyph("П", "بي سيريلية"),
        CatalogGlyph("Ф", "إف سيريلية"),
        CatalogGlyph("Ц", "تسي سيريلية"),
        CatalogGlyph("Ч", "تشي سيريلية"),
        CatalogGlyph("Ш", "شا سيريلية"),
        CatalogGlyph("Щ", "شتشا سيريلية"),
        CatalogGlyph("Э", "إي معكوسة سيريلية"),
        CatalogGlyph("Ю", "يو سيريلية"),
        CatalogGlyph("Я", "يا سيريلية"),
        CatalogGlyph("ж", "جي سيريلية صغيرة"),
        CatalogGlyph("ф", "إف سيريلية صغيرة"),
        CatalogGlyph("д", "دال سيريلية صغيرة"),
        CatalogGlyph("я", "يا سيريلية صغيرة"),

        // Arabic letters
        CatalogGlyph("ا", "ألف عربية"),
        CatalogGlyph("ب", "باء عربية"),
        CatalogGlyph("ت", "تاء عربية"),
        CatalogGlyph("ث", "ثاء عربية"),
        CatalogGlyph("ج", "جيم عربية"),
        CatalogGlyph("ح", "حاء عربية"),
        CatalogGlyph("خ", "خاء عربية"),
        CatalogGlyph("ر", "راء عربية"),
        CatalogGlyph("ز", "زاي عربية"),
        CatalogGlyph("س", "سين عربية"),
        CatalogGlyph("ش", "شين عربية"),
        CatalogGlyph("ص", "صاد عربية"),
        CatalogGlyph("ض", "ضاد عربية"),
        CatalogGlyph("ط", "طاء عربية"),
        CatalogGlyph("ظ", "ظاء عربية"),
        CatalogGlyph("ع", "عين عربية"),
        CatalogGlyph("غ", "غين عربية"),
        CatalogGlyph("ف", "فاء عربية"),
        CatalogGlyph("ق", "قاف عربية"),
        CatalogGlyph("ك", "كاف عربية"),
        CatalogGlyph("ل", "لام عربية"),
        CatalogGlyph("م", "ميم عربية"),
        CatalogGlyph("ن", "نون عربية"),
        CatalogGlyph("ه", "هاء عربية"),
        CatalogGlyph("و", "واو عربية"),
        CatalogGlyph("ي", "ياء عربية"),
        CatalogGlyph("ء", "همزة مفردة"),
        CatalogGlyph("؟", "علامة استفهام عربية"),

        // Tifinagh & Syriac
        CatalogGlyph("ⴰ", "تيفيناغ يا"),
        CatalogGlyph("ⴱ", "تيفيناغ ياب"),
        CatalogGlyph("ⴳ", "تيفيناغ ياغ"),
        CatalogGlyph("ⴷ", "تيفيناغ ياد"),
        CatalogGlyph("ⵅ", "تيفيناغ ياخ"),
        CatalogGlyph("ⵙ", "تيفيناغ ياس"),
        CatalogGlyph("ⵛ", "تيفيناغ ياش"),
        CatalogGlyph("ⵜ", "تيفيناغ يات"),
        CatalogGlyph("ⵃ", "تيفيناغ ياح"),
        CatalogGlyph("ⵣ", "تيفيناغ ياز"),
        CatalogGlyph("ⵥ", "تيفيناغ ياز المفخمة"),
        CatalogGlyph("ⴰ", "تيفيناغ يا"),
        CatalogGlyph("ܐ", "ألف سريانية"),
        CatalogGlyph("ܒ", "بيت سريانية"),
        CatalogGlyph("ܓ", "جمل سريانية"),
        CatalogGlyph("ܕ", "دال سريانية"),
        CatalogGlyph("ܗ", "ها سريانية"),
        CatalogGlyph("ܘ", "واو سريانية"),
        CatalogGlyph("ܠ", "لام سريانية"),
        CatalogGlyph("ܢ", "نون سريانية"),
        CatalogGlyph("ܫ", "شين سريانية"),
        CatalogGlyph("ܬ", "تاو سريانية"),

        // Math, logic & symbols
        CatalogGlyph("+", "علامة جمع"),
        CatalogGlyph("−", "علامة طرح"),
        CatalogGlyph("×", "علامة ضرب"),
        CatalogGlyph("÷", "علامة قسمة"),
        CatalogGlyph("=", "علامة يساوي"),
        CatalogGlyph("≠", "لا يساوي"),
        CatalogGlyph("≈", "يساوي تقريباً"),
        CatalogGlyph("∞", "ما لا نهاية"),
        CatalogGlyph("√", "جذر تربيعي"),
        CatalogGlyph("∑", "مجموع رياضي"),
        CatalogGlyph("∫", "علامة تكامل"),
        CatalogGlyph("∂", "مشتقة جزئية"),
        CatalogGlyph("∆", "مثلث التغيير"),
        CatalogGlyph("∇", "نابلا"),
        CatalogGlyph("∈", "ينتمي إلى"),
        CatalogGlyph("∉", "لا ينتمي إلى"),
        CatalogGlyph("⊂", "مجموعة جزئية"),
        CatalogGlyph("∪", "اتحاد مجموعات"),
        CatalogGlyph("∩", "تقاطع مجموعات"),
        CatalogGlyph("∀", "لكل عنصر"),
        CatalogGlyph("∃", "يوجد عنصر"),
        CatalogGlyph("⊕", "دائرة بعلامة جمع"),
        CatalogGlyph("⊗", "دائرة بعلامة ضرب"),
        CatalogGlyph("⊥", "عمودي على"),
        CatalogGlyph("∠", "زاوية"),
        CatalogGlyph("±", "موجب أو سالب"),
        CatalogGlyph("°", "علامة الدرجة"),
        CatalogGlyph("%", "بالمئة"),
        CatalogGlyph("&", "علامة و"),
        CatalogGlyph("@", "علامة @"),
        CatalogGlyph("#", "مربع هاش"),
        CatalogGlyph("$", "دولار"),
        CatalogGlyph("€", "يورو"),
        CatalogGlyph("£", "جنيه إسترليني"),
        CatalogGlyph("¥", "ين ياباني"),
        CatalogGlyph("?", "علامة استفهام"),
        CatalogGlyph("!", "علامة تعجب"),
        CatalogGlyph("*", "نجمة"),
        CatalogGlyph("~", "موجة"),
        CatalogGlyph("^", "رأس سهم علوي"),
        CatalogGlyph("/", "شرطة مائلة"),
        CatalogGlyph("\\", "شرطة عكسية"),
        CatalogGlyph("|", "خط عمودي"),

        // Arrows & shapes
        CatalogGlyph("←", "سهم لليسار"),
        CatalogGlyph("→", "سهم لليمين"),
        CatalogGlyph("↑", "سهم للأعلى"),
        CatalogGlyph("↓", "سهم للأسفل"),
        CatalogGlyph("↔", "سهم باتجاهين"),
        CatalogGlyph("↗", "سهم قطري أعلى يمين"),
        CatalogGlyph("↙", "سهم قطري أسفل يسار"),
        CatalogGlyph("○", "دائرة مفرغة"),
        CatalogGlyph("●", "دائرة مصمتة"),
        CatalogGlyph("◎", "دائرة مزدوجة"),
        CatalogGlyph("□", "مربع مفرغ"),
        CatalogGlyph("■", "مربع مصمت"),
        CatalogGlyph("◇", "معيّن مفرغ"),
        CatalogGlyph("◆", "معيّن مصمت"),
        CatalogGlyph("△", "مثلث مفرغ"),
        CatalogGlyph("▲", "مثلث مصمت"),
        CatalogGlyph("▽", "مثلث مقلوب"),
        CatalogGlyph("☆", "نجمة مفرغة"),
        CatalogGlyph("★", "نجمة مصمتة"),
        CatalogGlyph("♡", "قلب مفرغ"),
        CatalogGlyph("♥", "قلب مصمت"),
        CatalogGlyph("♪", "نوتة موسيقية"),
        CatalogGlyph("♫", "نوتتان موسيقيتان"),
        CatalogGlyph("☀", "رمز شمس"),
        CatalogGlyph("☽", "رمز هلال"),
        CatalogGlyph("⚡", "رمز برق"),
        CatalogGlyph("✓", "علامة صح"),
        CatalogGlyph("✗", "علامة خطأ"),
        CatalogGlyph("⊞", "مربع بعلامة زائد"),
        CatalogGlyph("⌘", "رمز الأمر"),
        CatalogGlyph("※", "رمز مرجعي")
    ).distinctBy { it.char }

    fun matchTop5(drawnBitmap: Bitmap): List<UnicodeSuggestion> {
        val templates = ensureTemplates()
        val query = extractFeatures(drawnBitmap) ?: return templates.take(5).mapIndexed { idx, t ->
            UnicodeSuggestion(
                char = t.glyph.char,
                codePoint = formatCodePoints(t.glyph.char),
                nameAr = t.glyph.nameAr,
                reason = "مطابقة احتياطية مبدئية",
                confidence = (60 - idx * 5).coerceAtLeast(35)
            )
        }

        val scored = templates.map { tpl ->
            val cosine = cosineSimilarity(query.vector, tpl.vector)
            val hSim = cosineSimilarity(query.hProj, tpl.hProj)
            val vSim = cosineSimilarity(query.vProj, tpl.vProj)
            val aspectPenalty = abs(query.aspect - tpl.aspect).coerceAtMost(1.2f) * 0.16f
            val densityPenalty = abs(query.fillRatio - tpl.fillRatio).coerceAtMost(1.0f) * 0.08f
            val score = (cosine * 0.68f + hSim * 0.16f + vSim * 0.16f) - aspectPenalty - densityPenalty
            tpl to score
        }.sortedByDescending { it.second }.take(5)

        val bestScore = scored.firstOrNull()?.second?.coerceAtLeast(0.01f) ?: 1f

        return scored.map { (tpl, rawScore) ->
            val pct = ((rawScore / bestScore) * 92f)
                .coerceIn(32f, 96f)
                .toInt()
            UnicodeSuggestion(
                char = tpl.glyph.char,
                codePoint = formatCodePoints(tpl.glyph.char),
                nameAr = tpl.glyph.nameAr,
                reason = "تشابه هندسي في توزيع الخطوط والنسبة البصرية",
                confidence = pct
            )
        }
    }

    private fun ensureTemplates(): List<GlyphTemplate> {
        cachedTemplates?.let { return it }
        return synchronized(this) {
            cachedTemplates ?: buildTemplates().also { cachedTemplates = it }
        }
    }

    private fun buildTemplates(): List<GlyphTemplate> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT
            textSize = 46f
        }
        val bmp = Bitmap.createBitmap(RENDER_SIZE, RENDER_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bounds = Rect()

        val templates = mutableListOf<GlyphTemplate>()
        for (glyph in catalog) {
            canvas.drawColor(Color.WHITE)
            paint.getTextBounds(glyph.char, 0, glyph.char.length, bounds)
            val x = RENDER_SIZE / 2f
            val y = RENDER_SIZE / 2f - bounds.exactCenterY()
            canvas.drawText(glyph.char, x, y, paint)

            val features = extractFeatures(bmp)
            if (features != null) {
                templates.add(
                    GlyphTemplate(
                        glyph = glyph,
                        vector = features.vector,
                        aspect = features.aspect,
                        fillRatio = features.fillRatio,
                        hProj = features.hProj,
                        vProj = features.vProj
                    )
                )
            }
        }
        bmp.recycle()
        return templates
    }

    private data class Features(
        val vector: FloatArray,
        val aspect: Float,
        val fillRatio: Float,
        val hProj: FloatArray,
        val vProj: FloatArray
    )

    private fun extractFeatures(bitmap: Bitmap): Features? {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var darkCount = 0

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val ink = darkness(pixels[rowOffset + x])
                if (ink > 0.25f) {
                    darkCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (darkCount == 0 || maxX < minX || maxY < minY) return null

        val boxW = max(1, maxX - minX + 1)
        val boxH = max(1, maxY - minY + 1)
        val aspect = (boxW.toFloat() / boxH.toFloat()).coerceIn(0.25f, 4f)
        val normalizedAspect = (aspect / 2f).coerceIn(0f, 1.5f)

        // Preserve aspect ratio by centering bounding box inside a square canvas
        val side = max(boxW, boxH)
        val offsetX = (side - boxW) / 2f
        val offsetY = (side - boxH) / 2f

        val vector = FloatArray(GRID * GRID)
        val counts = FloatArray(GRID * GRID)
        val hProj = FloatArray(GRID)
        val vProj = FloatArray(GRID)

        for (y in minY..maxY) {
            val rowOffset = y * w
            for (x in minX..maxX) {
                val ink = darkness(pixels[rowOffset + x])
                if (ink <= 0.1f) continue
                val nx = ((x - minX + offsetX) / side.toFloat()).coerceIn(0f, 0.9999f)
                val ny = ((y - minY + offsetY) / side.toFloat()).coerceIn(0f, 0.9999f)
                val gx = min(GRID - 1, (nx * GRID).toInt())
                val gy = min(GRID - 1, (ny * GRID).toInt())
                val idx = gy * GRID + gx
                vector[idx] += ink
                counts[idx] += 1f
                hProj[gy] += ink
                vProj[gx] += ink
            }
        }

        // Smooth & normalize vector
        val smoothed = FloatArray(GRID * GRID)
        var maxVal = 0.0001f
        for (gy in 0 until GRID) {
            for (gx in 0 until GRID) {
                var sum = 0f
                var weight = 0f
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val nx = gx + dx
                        val ny = gy + dy
                        if (nx in 0 until GRID && ny in 0 until GRID) {
                            val wt = if (dx == 0 && dy == 0) 2.2f else 0.7f
                            sum += vector[ny * GRID + nx] * wt
                            weight += wt
                        }
                    }
                }
                val v = sum / weight
                smoothed[gy * GRID + gx] = v
                if (v > maxVal) maxVal = v
            }
        }
        for (i in smoothed.indices) smoothed[i] /= maxVal

        val fillRatio = (darkCount.toFloat() / (boxW * boxH).toFloat()).coerceIn(0f, 1f)
        return Features(smoothed, normalizedAspect, fillRatio, hProj, vProj)
    }

    private fun darkness(color: Int): Float {
        val a = (color ushr 24) and 0xFF
        if (a < 20) return 0f
        val r = (color ushr 16) and 0xFF
        val g = (color ushr 8) and 0xFF
        val b = color and 0xFF
        val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        return (1f - luminance) * (a / 255f)
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom > 0.00001f) (dot / denom) else 0f
    }
}

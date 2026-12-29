package com.angleshootmedia.pemisahfoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

data class CollageTemplate(
    val name: String,
    val count: Int,
    val slots: List<RectF> // normalized 0f..1f
)

data class GridSplitOptions(
    val cols: Int = 2,
    val rows: Int = 1,
    val tileAspect: Float = 0.8f,
    val gradientMode: Int = 1,       // 0=None, 1=Soft Blend, 2=Sinematik Gelap, 3=Emas Hangat, 4=Putih Editorial, 5=Kabut Pastel
    val gradientStrength: Int = 55,  // 0..100
    val templateIdx: Int = 0,        // 0=Clean, 1=Gradasi Menyatu, 2=Editorial Magazine, 3=Polaroid Split, 4=Film 35mm, 5=Minimal Border
    val showBanner: Boolean = false,
    val bannerText: String = "ANGLE SHOOT MEDIA",
    val bannerPos: Int = 0,          // 0=Atas, 1=Tengah, 2=Bawah
    val panX: Float = 0f,            // -1f..1f
    val panY: Float = 0f,            // -1f..1f
    val zoom: Float = 1f             // 1f..3f
)

data class CollageStyleOptions(
    val spacingPx: Int = 12,
    val cornerRadiusPx: Float = 14f,
    val bgColor: Int = Color.WHITE,
    val autoBgFromPhoto: Boolean = false,
    val gradientMode: Int = 0,       // 0=Polos, 1=Blend Antar Foto, 2=Gradasi Gelap, 3=Gradasi Emas, 4=Gradasi Pastel, 5=Kabut Putih
    val gradientStrength: Int = 55,  // 0..1000
    val styleTemplateIdx: Int = 0,   // 0=Clean, 1=Gradasi Menyatu, 2=Sinematik Dark, 3=Editorial Magazine, 4=Polaroid, 5=Film 35mm, 6=Golden Luxury, 7=Soft Pastel
    val showBanner: Boolean = false,
    val bannerText: String = "ANGLE SHOOT MEDIA",
    val slotPanX: FloatArray = FloatArray(10),
    val slotPanY: FloatArray = FloatArray(10),
    val slotZoom: FloatArray = FloatArray(10) { 1f },
    val activeSlotIdx: Int = -1
)

object CollageEngine {

    val SPLIT_GRADIENT_NAMES = arrayOf(
        "Tanpa Gradasi",
        "Menyatu Halus",
        "Sinematik Gelap",
        "Emas Hangat",
        "Putih Editorial",
        "Kabut Pastel"
    )

    val SPLIT_TEMPLATE_NAMES = arrayOf(
        "Clean Seamless",
        "Gradasi Menyatu",
        "Editorial Mag",
        "Polaroid Split",
        "Film 35mm",
        "Minimal Border"
    )

    val COLLAGE_GRADIENT_NAMES = arrayOf(
        "Polos",
        "Blend Antar Foto",
        "Gradasi Gelap",
        "Gradasi Emas",
        "Gradasi Pastel",
        "Kabut Putih"
    )

    val COLLAGE_STYLE_NAMES = arrayOf(
        "Clean Minimal",
        "Gradasi Menyatu",
        "Sinematik Dark",
        "Editorial Mag",
        "Polaroid Estetik",
        "Film 35mm",
        "Golden Luxury",
        "Soft Pastel IG"
    )

    private fun r(l: Float, t: Float, ri: Float, b: Float) = RectF(l, t, ri, b)

    private fun grid(cols: Int, rows: Int): List<RectF> {
        val out = mutableListOf<RectF>()
        val cw = 1f / cols; val ch = 1f / rows
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                out.add(r(col * cw, row * ch, (col + 1) * cw, (row + 1) * ch))
            }
        }
        return out
    }

    private fun rowCounts(vararg counts: Int): List<RectF> {
        val out = mutableListOf<RectF>()
        val rows = counts.size
        val rh = 1f / rows
        for (row in 0 until rows) {
            val c = counts[row]
            val cw = 1f / c
            for (col in 0 until c) {
                out.add(r(col * cw, row * rh, (col + 1) * cw, (row + 1) * rh))
            }
        }
        return out
    }

    fun templatesForCount(count: Int): List<CollageTemplate> = when (count) {
        2 -> listOf(
            CollageTemplate("Split Vertikal", 2, listOf(r(0f, 0f, 0.5f, 1f), r(0.5f, 0f, 1f, 1f))),
            CollageTemplate("Split Horizontal", 2, listOf(r(0f, 0f, 1f, 0.5f), r(0f, 0.5f, 1f, 1f))),
            CollageTemplate("Editorial 70/30", 2, listOf(r(0f, 0f, 0.68f, 1f), r(0.68f, 0f, 1f, 1f))),
            CollageTemplate("Editorial 30/70", 2, listOf(r(0f, 0f, 0.32f, 1f), r(0.32f, 0f, 1f, 1f))),
            CollageTemplate("Hero Atas 65/35", 2, listOf(r(0f, 0f, 1f, 0.65f), r(0f, 0.65f, 1f, 1f))),
            CollageTemplate("PIP Estetik", 2, listOf(r(0f, 0f, 1f, 1f), r(0.56f, 0.56f, 0.94f, 0.94f)))
        )
        3 -> listOf(
            CollageTemplate("Hero Kiri + 2", 3, listOf(r(0f, 0f, 0.6f, 1f), r(0.6f, 0f, 1f, 0.5f), r(0.6f, 0.5f, 1f, 1f))),
            CollageTemplate("2 Kiri + Hero", 3, listOf(r(0f, 0f, 0.4f, 0.5f), r(0f, 0.5f, 0.4f, 1f), r(0.4f, 0f, 1f, 1f))),
            CollageTemplate("Hero Atas + 2", 3, listOf(r(0f, 0f, 1f, 0.58f), r(0f, 0.58f, 0.5f, 1f), r(0.5f, 0.58f, 1f, 1f))),
            CollageTemplate("2 Atas + Hero", 3, listOf(r(0f, 0f, 0.5f, 0.42f), r(0.5f, 0f, 1f, 0.42f), r(0f, 0.42f, 1f, 1f))),
            CollageTemplate("3 Strip Vertikal", 3, grid(3, 1)),
            CollageTemplate("3 Baris Sinematik", 3, grid(1, 3))
        )
        4 -> listOf(
            CollageTemplate("Grid 2×2 Klasik", 4, grid(2, 2)),
            CollageTemplate("Hero Atas + 3", 4, listOf(r(0f, 0f, 1f, 0.62f), r(0f, 0.62f, 0.333f, 1f), r(0.333f, 0.62f, 0.666f, 1f), r(0.666f, 0.62f, 1f, 1f))),
            CollageTemplate("Hero Kiri + 3", 4, listOf(r(0f, 0f, 0.62f, 1f), r(0.62f, 0f, 1f, 0.333f), r(0.62f, 0.333f, 1f, 0.666f), r(0.62f, 0.666f, 1f, 1f))),
            CollageTemplate("Magazine Asimetris", 4, listOf(r(0f, 0f, 0.6f, 0.55f), r(0.6f, 0f, 1f, 0.4f), r(0f, 0.55f, 0.45f, 1f), r(0.45f, 0.4f, 1f, 1f))),
            CollageTemplate("4 Strip Film", 4, grid(4, 1)),
            CollageTemplate("Bento 1+3 Bawah", 4, listOf(r(0f, 0f, 0.333f, 0.38f), r(0.333f, 0f, 0.666f, 0.38f), r(0.666f, 0f, 1f, 0.38f), r(0f, 0.38f, 1f, 1f)))
        )
        5 -> listOf(
            CollageTemplate("2 Atas + 3 Bawah", 5, rowCounts(2, 3)),
            CollageTemplate("3 Atas + 2 Bawah", 5, rowCounts(3, 2)),
            CollageTemplate("Hero Kiri + 2×2", 5, listOf(r(0f, 0f, 0.52f, 1f), r(0.52f, 0f, 0.76f, 0.5f), r(0.76f, 0f, 1f, 0.5f), r(0.52f, 0.5f, 0.76f, 1f), r(0.76f, 0.5f, 1f, 1f))),
            CollageTemplate("Hero Atas + 4", 5, listOf(r(0f, 0f, 1f, 0.55f), r(0f, 0.55f, 0.25f, 1f), r(0.25f, 0.55f, 0.5f, 1f), r(0.5f, 0.55f, 0.75f, 1f), r(0.75f, 0.55f, 1f, 1f))),
            CollageTemplate("Editorial 1+2+2", 5, listOf(r(0f, 0f, 1f, 0.42f), r(0f, 0.42f, 0.62f, 0.71f), r(0.62f, 0.42f, 1f, 0.71f), r(0f, 0.71f, 0.38f, 1f), r(0.38f, 0.71f, 1f, 1f)))
        )
        6 -> listOf(
            CollageTemplate("Grid 2×3 Portrait", 6, grid(2, 3)),
            CollageTemplate("Grid 3×2 Feed", 6, grid(3, 2)),
            CollageTemplate("Hero + 5 Bingkai", 6, listOf(r(0f, 0f, 0.666f, 0.666f), r(0.666f, 0f, 1f, 0.333f), r(0.666f, 0.333f, 1f, 0.666f), r(0f, 0.666f, 0.333f, 1f), r(0.333f, 0.666f, 0.666f, 1f), r(0.666f, 0.666f, 1f, 1f))),
            CollageTemplate("2 Besar + 4 Mini", 6, listOf(r(0f, 0f, 0.5f, 0.62f), r(0.5f, 0f, 1f, 0.62f), r(0f, 0.62f, 0.25f, 1f), r(0.25f, 0.62f, 0.5f, 1f), r(0.5f, 0.62f, 0.75f, 1f), r(0.75f, 0.62f, 1f, 1f))),
            CollageTemplate("1 + 2 + 3 Tangga", 6, rowCounts(1, 2, 3))
        )
        7 -> listOf(
            CollageTemplate("Hero Atas + 2×3", 7, listOf(r(0f, 0f, 1f, 0.44f), r(0f, 0.44f, 0.333f, 0.72f), r(0.333f, 0.44f, 0.666f, 0.72f), r(0.666f, 0.44f, 1f, 0.72f), r(0f, 0.72f, 0.333f, 1f), r(0.333f, 0.72f, 0.666f, 1f), r(0.666f, 0.72f, 1f, 1f))),
            CollageTemplate("Simetris 2-3-2", 7, rowCounts(2, 3, 2)),
            CollageTemplate("Hero Kiri + 6", 7, listOf(r(0f, 0f, 0.5f, 1f), r(0.5f, 0f, 0.75f, 0.333f), r(0.75f, 0f, 1f, 0.333f), r(0.5f, 0.333f, 0.75f, 0.666f), r(0.75f, 0.333f, 1f, 0.666f), r(0.5f, 0.666f, 0.75f, 1f), r(0.75f, 0.666f, 1f, 1f))),
            CollageTemplate("Editorial 1-2-4", 7, rowCounts(1, 2, 4))
        )
        8 -> listOf(
            CollageTemplate("Grid 2×4 Portrait", 8, grid(2, 4)),
            CollageTemplate("Grid 4×2 Landscape", 8, grid(4, 2)),
            CollageTemplate("Editorial 2-3-3", 8, rowCounts(2, 3, 3)),
            CollageTemplate("Bento 2 Besar + 6", 8, listOf(r(0f, 0f, 0.5f, 0.48f), r(0.5f, 0f, 1f, 0.48f), r(0f, 0.48f, 0.333f, 0.74f), r(0.333f, 0.48f, 0.666f, 0.74f), r(0.666f, 0.48f, 1f, 0.74f), r(0f, 0.74f, 0.333f, 1f), r(0.333f, 0.74f, 0.666f, 1f), r(0.666f, 0.74f, 1f, 1f)))
        )
        9 -> listOf(
            CollageTemplate("Grid 3×3 IG Klasik", 9, grid(3, 3)),
            CollageTemplate("Hero Besar + 8", 9, listOf(r(0f, 0f, 0.666f, 0.5f), r(0.666f, 0f, 1f, 0.25f), r(0.666f, 0.25f, 1f, 0.5f), r(0f, 0.5f, 0.333f, 0.75f), r(0.333f, 0.5f, 0.666f, 0.75f), r(0.666f, 0.5f, 1f, 0.75f), r(0f, 0.75f, 0.333f, 1f), r(0.333f, 0.75f, 0.666f, 1f), r(0.666f, 0.75f, 1f, 1f))),
            CollageTemplate("Tangga 2-3-4", 9, rowCounts(2, 3, 4)),
            CollageTemplate("Simetris 3-2-4", 9, rowCounts(3, 2, 4))
        )
        else -> listOf(
            CollageTemplate("Grid 2×5 Portrait", 10, grid(2, 5)),
            CollageTemplate("Grid 5×2 Strip", 10, grid(5, 2)),
            CollageTemplate("Editorial 2-3-2-3", 10, rowCounts(2, 3, 2, 3)),
            CollageTemplate("2 Besar + 8 Mini", 10, listOf(r(0f, 0f, 0.5f, 0.44f), r(0.5f, 0f, 1f, 0.44f), r(0f, 0.44f, 0.25f, 0.72f), r(0.25f, 0.44f, 0.5f, 0.72f), r(0.5f, 0.44f, 0.75f, 0.72f), r(0.75f, 0.44f, 1f, 0.72f), r(0f, 0.72f, 0.25f, 1f), r(0.25f, 0.72f, 0.5f, 1f), r(0.5f, 0.72f, 0.75f, 1f), r(0.75f, 0.72f, 1f, 1f)))
        )
    }

    private fun centerCropRect(bw: Int, bh: Int, targetAspect: Float, panX: Float = 0f, panY: Float = 0f, zoom: Float = 1f): Rect {
        val z = zoom.coerceIn(1f, 3.5f)
        val curAspect = bw.toFloat() / bh.coerceAtLeast(1)
        val baseW: Float
        val baseH: Float
        if (curAspect > targetAspect) {
            baseH = bh.toFloat()
            baseW = (bh * targetAspect).coerceIn(1f, bw.toFloat())
        } else {
            baseW = bw.toFloat()
            baseH = (bw / targetAspect).coerceIn(1f, bh.toFloat())
        }
        val cropW = (baseW / z).toInt().coerceIn(1, bw)
        val cropH = (baseH / z).toInt().coerceIn(1, bh)
        val maxOffX = max(0, bw - cropW)
        val maxOffY = max(0, bh - cropH)
        val cx = (maxOffX * 0.5f - panX.coerceIn(-1f, 1f) * maxOffX * 0.5f).toInt().coerceIn(0, maxOffX)
        val cy = (maxOffY * 0.5f - panY.coerceIn(-1f, 1f) * maxOffY * 0.5f).toInt().coerceIn(0, maxOffY)
        return Rect(cx, cy, cx + cropW, cy + cropH)
    }

    fun extractPhotoPalette(bitmaps: List<Bitmap>): Pair<Int, Int> {
        if (bitmaps.isEmpty()) return Color.parseColor("#181920") to Color.parseColor("#2A2D3A")
        var rTop = 0L; var gTop = 0L; var bTop = 0L; var cTop = 0L
        var rBot = 0L; var gBot = 0L; var bBot = 0L; var cBot = 0L
        for (bmp in bitmaps.take(4)) {
            val w = bmp.width; val h = bmp.height
            if (w < 4 || h < 4) continue
            val sx = max(1, w / 16); val sy = max(1, h / 16)
            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val p = bmp.getPixel(x, y)
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    if (y < h / 2) { rTop += r; gTop += g; bTop += b; cTop++ }
                    else { rBot += r; gBot += g; bBot += b; cBot++ }
                    x += sx
                }
                y += sy
            }
        }
        val col1 = if (cTop > 0) Color.rgb((rTop / cTop).toInt(), (gTop / cTop).toInt(), (bTop / cTop).toInt()) else Color.parseColor("#1C1D24")
        val col2 = if (cBot > 0) Color.rgb((rBot / cBot).toInt(), (gBot / cBot).toInt(), (bBot / cBot).toInt()) else col1
        return col1 to col2
    }

    private fun drawFilmSprockets(c: Canvas, w: Float, h: Float, barH: Float) {
        val pBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0B0F") }
        c.drawRect(0f, 0f, w, barH, pBar)
        c.drawRect(0f, h - barH, w, h, pBar)
        val pHole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2C36") }
        val holeW = max(10f, barH * 0.48f)
        val holeH = max(8f, barH * 0.52f)
        val step = holeW * 1.95f
        val topY = (barH - holeH) * 0.5f
        val botY = h - barH + (barH - holeH) * 0.5f
        var x = step * 0.35f
        while (x + holeW < w) {
            c.drawRoundRect(RectF(x, topY, x + holeW, topY + holeH), holeW * 0.2f, holeW * 0.2f, pHole)
            c.drawRoundRect(RectF(x, botY, x + holeW, botY + holeH), holeW * 0.2f, holeW * 0.2f, pHole)
            x += step
        }
    }

    private fun drawContinuousBanner(c: Canvas, w: Float, h: Float, text: String, pos: Int, lightTheme: Boolean) {
        val label = text.trim()
        if (label.isEmpty()) return
        val bandH = max(44f, min(w, h) * 0.115f)
        val top = when (pos) {
            0 -> h * 0.03f
            1 -> (h - bandH) * 0.5f
            else -> h - bandH - h * 0.03f
        }
        val bgGrad = LinearGradient(
            0f, top, w, top,
            if (lightTheme) intArrayOf(Color.argb(185, 255, 255, 255), Color.argb(225, 248, 244, 236), Color.argb(185, 255, 255, 255))
            else intArrayOf(Color.argb(175, 10, 10, 14), Color.argb(225, 18, 18, 24), Color.argb(175, 10, 10, 14)),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        val pBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = bgGrad }
        c.drawRect(0f, top, w, top + bandH, pBg)

        val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 212, 167, 44)
            strokeWidth = max(2f, bandH * 0.045f)
        }
        c.drawLine(w * 0.06f, top, w * 0.94f, top, pLine)
        c.drawLine(w * 0.06f, top + bandH, w * 0.94f, top + bandH, pLine)

        val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lightTheme) Color.parseColor("#18181E") else Color.parseColor("#F5E6C4")
            textSize = max(18f, bandH * 0.44f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val fm = pTxt.fontMetrics
        val baseline = top + bandH * 0.5f - (fm.ascent + fm.descent) * 0.5f
        c.drawText(label.uppercase(), w * 0.5f, baseline, pTxt)
    }

    // ==================== POTONG GRID (1 FOTO -> 2..12 FRAME + GRADASI SAMBUNGAN + TEMPLATE + BANNER) ====================

    private fun composeGridCanvas(src: Bitmap, opt: GridSplitOptions): Bitmap {
        val targetTotalAspect = (opt.cols.toFloat() * opt.tileAspect) / opt.rows.coerceAtLeast(1)
        val crop = centerCropRect(src.width, src.height, targetTotalAspect, opt.panX, opt.panY, opt.zoom)
        val cropped = Bitmap.createBitmap(src, crop.left, crop.top, crop.width(), crop.height())
        val out = cropped.copy(Bitmap.Config.ARGB_8888, true)
        if (cropped != src) cropped.recycle()

        val c = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()

        // 1. Template base framing (Polaroid / Editorial / Film / Minimal)
        when (opt.templateIdx) {
            2 -> { // Editorial Mag
                val pad = min(w, h) * 0.032f
                val pFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4EFE6") }
                c.drawRect(0f, 0f, w, pad, pFrame)
                c.drawRect(0f, h - pad, w, h, pFrame)
                c.drawRect(0f, 0f, pad * 0.7f, h, pFrame)
                c.drawRect(w - pad * 0.7f, 0f, w, h, pFrame)
                val pGold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#C99E32"); style = Paint.Style.STROKE; strokeWidth = max(2f, pad * 0.12f)
                }
                c.drawRect(pad * 0.7f, pad, w - pad * 0.7f, h - pad, pGold)
            }
            3 -> { // Polaroid Split
                val topP = min(w, h) * 0.035f
                val botP = min(w, h) * 0.12f
                val sideP = min(w, h) * 0.025f
                val pPol = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FAF8F4") }
                c.drawRect(0f, 0f, w, topP, pPol)
                c.drawRect(0f, h - botP, w, h, pPol)
                c.drawRect(0f, 0f, sideP, h, pPol)
                c.drawRect(w - sideP, 0f, w, h, pPol)
            }
            4 -> { // Film 35mm
                drawFilmSprockets(c, w, h, min(w, h) * 0.075f)
            }
            5 -> { // Minimal Border
                val bw = min(w, h) * 0.024f
                val pBrd = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = bw * 2f }
                c.drawRect(0f, 0f, w, h, pBrd)
            }
        }

        // 2. Efek Gradasi Sambungan antar Frame (Seamless Gradient Blend across frame seams!)
        val effGradMode = if (opt.templateIdx == 1 && opt.gradientMode == 0) 1 else opt.gradientMode
        val strength = (opt.gradientStrength.coerceIn(0, 100) / 100f)
        if (effGradMode != 0 && strength > 0.01f) {
            val baseCol = when (effGradMode) {
                1 -> Color.rgb(244, 240, 232)  // Menyatu Halus (warm soft blend)
                2 -> Color.rgb(12, 12, 18)     // Sinematik Gelap
                3 -> Color.rgb(218, 168, 56)   // Emas Hangat
                4 -> Color.rgb(255, 255, 255)  // Putih Editorial
                else -> Color.rgb(240, 224, 212) // Kabut Pastel
            }
            val peakAlpha = (when (effGradMode) {
                1 -> 155f
                2 -> 200f
                3 -> 145f
                4 -> 185f
                else -> 165f
            } * strength).toInt().coerceIn(0, 235)
            val midAlpha = (peakAlpha * 0.42f).toInt()
            val seamColPeak = Color.argb(peakAlpha, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            val seamColMid = Color.argb(midAlpha, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            val transparent = Color.argb(0, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))

            val pSeam = Paint(Paint.ANTI_ALIAS_FLAG)
            // Vertical seams (Frame 1 <-> Frame 2 <-> ...)
            val cellW = w / opt.cols
            val bandW = cellW * (0.18f + 0.24f * strength)
            for (col in 1 until opt.cols) {
                val sx = w * col / opt.cols
                pSeam.shader = LinearGradient(
                    sx - bandW, 0f, sx + bandW, 0f,
                    intArrayOf(transparent, seamColMid, seamColPeak, seamColMid, transparent),
                    floatArrayOf(0f, 0.28f, 0.5f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(sx - bandW, 0f, sx + bandW, h, pSeam)
            }
            // Horizontal seams (for 1x2, 3x2, 3x3, 3x4)
            val cellH = h / opt.rows
            val bandH = cellH * (0.18f + 0.24f * strength)
            for (row in 1 until opt.rows) {
                val sy = h * row / opt.rows
                pSeam.shader = LinearGradient(
                    0f, sy - bandH, 0f, sy + bandH,
                    intArrayOf(transparent, seamColMid, seamColPeak, seamColMid, transparent),
                    floatArrayOf(0f, 0.28f, 0.5f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(0f, sy - bandH, w, sy + bandH, pSeam)
            }
            // Subtle outer cinematic/editorial top-bottom gradient for unified tone
            val edgeH = h * (0.14f * strength)
            val edgeCol = Color.argb((peakAlpha * 0.55f).toInt(), Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            pSeam.shader = LinearGradient(0f, 0f, 0f, edgeH, edgeCol, transparent, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, edgeH, pSeam)
            pSeam.shader = LinearGradient(0f, h - edgeH, 0f, h, transparent, edgeCol, Shader.TileMode.CLAMP)
            c.drawRect(0f, h - edgeH, w, h, pSeam)
        }

        // 3. Optional continuous Banner spanning across frames
        if (opt.showBanner && opt.bannerText.isNotBlank()) {
            val light = (opt.templateIdx == 2 || opt.templateIdx == 3 || effGradMode == 4 || effGradMode == 5)
            drawContinuousBanner(c, w, h, opt.bannerText, opt.bannerPos, light)
        }

        return out
    }

    fun splitGridTiles(src: Bitmap, opt: GridSplitOptions): List<Bitmap> {
        val composed = composeGridCanvas(src, opt)
        val tw = (composed.width / opt.cols).coerceAtLeast(1)
        val th = (composed.height / opt.rows).coerceAtLeast(1)
        val tiles = mutableListOf<Bitmap>()
        for (r in 0 until opt.rows) {
            for (c in 0 until opt.cols) {
                val x = (c * tw).coerceIn(0, max(0, composed.width - tw))
                val y = (r * th).coerceIn(0, max(0, composed.height - th))
                val w = min(tw, composed.width - x).coerceAtLeast(1)
                val h = min(th, composed.height - y).coerceAtLeast(1)
                tiles.add(Bitmap.createBitmap(composed, x, y, w, h))
            }
        }
        composed.recycle()
        return tiles
    }

    fun renderGridCutPreview(src: Bitmap, opt: GridSplitOptions): Bitmap {
        val out = composeGridCanvas(src, opt)
        val c = Canvas(out)
        val w = out.width.toFloat(); val h = out.height.toFloat()
        val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 212, 167, 44)
            strokeWidth = max(3f, min(w, h) * 0.0055f)
            style = Paint.Style.STROKE
        }
        val pBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 16, 16, 22) }
        val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = max(22f, min(w / opt.cols, h / opt.rows) * 0.19f)
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        for (col in 1 until opt.cols) {
            val x = w * col / opt.cols
            c.drawLine(x, 0f, x, h, pLine)
        }
        for (row in 1 until opt.rows) {
            val y = h * row / opt.rows
            c.drawLine(0f, y, w, y, pLine)
        }
        var num = 1
        val cw = w / opt.cols; val ch = h / opt.rows
        for (row in 0 until opt.rows) {
            for (col in 0 until opt.cols) {
                val cx = col * cw + cw * 0.5f
                val cy = row * ch + ch * 0.5f
                val rad = pTxt.textSize * 0.72f
                c.drawCircle(cx, cy, rad, pBg)
                c.drawText("$num", cx, cy + pTxt.textSize * 0.35f, pTxt)
                num++
            }
        }
        return out
    }

    // ==================== KOLASE 2–10 + EFEK GRADASI + TEMPLATE ====================

    fun renderCollage(
        bitmaps: List<Bitmap>,
        template: CollageTemplate,
        outW: Int,
        outH: Int,
        opt: CollageStyleOptions
    ): Bitmap {
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val wF = outW.toFloat(); val hF = outH.toFloat()

        // 1. Background (Auto-adapt from photo palette, Solid, or Gradient)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (opt.autoBgFromPhoto && bitmaps.isNotEmpty()) {
            val (c1, c2) = extractPhotoPalette(bitmaps)
            bgPaint.shader = LinearGradient(0f, 0f, wF, hF, c1, c2, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, wF, hF, bgPaint)
        } else {
            when (opt.gradientMode) {
                2 -> {
                    bgPaint.shader = LinearGradient(0f, 0f, wF, hF, Color.parseColor("#0B0C12"), Color.parseColor("#232536"), Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, wF, hF, bgPaint)
                }
                3 -> {
                    bgPaint.shader = LinearGradient(0f, 0f, wF, hF, Color.parseColor("#1A140B"), Color.parseColor("#6B4E16"), Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, wF, hF, bgPaint)
                }
                4 -> {
                    bgPaint.shader = LinearGradient(0f, 0f, wF, hF, Color.parseColor("#F9EFE6"), Color.parseColor("#EAD2C4"), Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, wF, hF, bgPaint)
                }
                5 -> {
                    bgPaint.shader = LinearGradient(0f, 0f, 0f, hF, Color.WHITE, Color.parseColor("#EAECEF"), Shader.TileMode.CLAMP)
                    canvas.drawRect(0f, 0f, wF, hF, bgPaint)
                }
                else -> canvas.drawColor(opt.bgColor)
            }
        }

        val effSpacing = if (opt.gradientMode == 1) 0 else opt.spacingPx
        val halfGap = effSpacing * 0.5f
        val padOuter = if (opt.styleTemplateIdx == 4) max(effSpacing.toFloat(), wF * 0.035f)
            else if (opt.styleTemplateIdx == 5) max(effSpacing.toFloat(), wF * 0.015f)
            else effSpacing.toFloat()
        val topExtra = if (opt.styleTemplateIdx == 5) hF * 0.068f else 0f
        val botExtra = when (opt.styleTemplateIdx) {
            4 -> hF * 0.095f
            5 -> hF * 0.068f
            else -> 0f
        }
        val innerW = (outW - padOuter * 2f).coerceAtLeast(10f)
        val innerH = (outH - padOuter * 2f - topExtra - botExtra).coerceAtLeast(10f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#242630") }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8D9A")
            textSize = max(18f, outW * 0.032f)
            textAlign = Paint.Align.CENTER
        }

        val rawPct = opt.gradientStrength.coerceIn(0, 1000)
        // Smooth nonlinear curve: 0..1000% maps to deep seamless blend (up to 48% overlap & 56% feather!)
        val blendNorm = (rawPct / 1000f).coerceIn(0f, 1f)
        val strength = (rawPct / 100f).coerceIn(0f, 1f)
        val isBlendMode = (opt.gradientMode == 1 && rawPct > 0)

        for ((i, slot) in template.slots.withIndex()) {
            val dst = RectF(
                padOuter + slot.left * innerW + halfGap,
                padOuter + topExtra + slot.top * innerH + halfGap,
                padOuter + slot.right * innerW - halfGap,
                padOuter + topExtra + slot.bottom * innerH - halfGap
            )
            if (dst.width() <= 2f || dst.height() <= 2f) continue

            val sPanX = if (i < opt.slotPanX.size) opt.slotPanX[i] else 0f
            val sPanY = if (i < opt.slotPanY.size) opt.slotPanY[i] else 0f
            val sZoom = if (i < opt.slotZoom.size) opt.slotZoom[i] else 1f
            val bmp = if (i < bitmaps.size) bitmaps[i] else null
            if (isBlendMode && bmp != null) {
                // Deep seamless cross-fade overlap & multi-stop feather (0..1000%)
                val overlapFrac = 0.06f + 0.42f * kotlin.math.sqrt(blendNorm.toDouble()).toFloat()
                val overlapW = dst.width() * overlapFrac
                val overlapH = dst.height() * overlapFrac
                val ext = RectF(
                    max(padOuter, dst.left - if (slot.left > 0.01f) overlapW else 0f),
                    max(padOuter + topExtra, dst.top - if (slot.top > 0.01f) overlapH else 0f),
                    min(outW - padOuter, dst.right + if (slot.right < 0.99f) overlapW else 0f),
                    min(outH - padOuter - botExtra, dst.bottom + if (slot.bottom < 0.99f) overlapH else 0f)
                )
                val layer = canvas.saveLayer(ext, null)
                val srcRect = centerCropRect(bmp.width, bmp.height, ext.width() / ext.height(), sPanX, sPanY, sZoom)
                canvas.drawBitmap(bmp, srcRect, ext, paint)

                val pFade = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
                val featherFrac = 0.14f + 0.44f * kotlin.math.sqrt(blendNorm.toDouble()).toFloat()
                val featherW = ext.width() * featherFrac
                val featherH = ext.height() * featherFrac
                val midAlphaCol = Color.argb(150, 0, 0, 0)
                if (slot.left > 0.01f) {
                    pFade.shader = LinearGradient(ext.left, 0f, ext.left + featherW, 0f, intArrayOf(Color.TRANSPARENT, midAlphaCol, Color.BLACK), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawRect(ext.left, ext.top, ext.left + featherW, ext.bottom, pFade)
                }
                if (slot.right < 0.99f) {
                    pFade.shader = LinearGradient(ext.right - featherW, 0f, ext.right, 0f, intArrayOf(Color.BLACK, midAlphaCol, Color.TRANSPARENT), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawRect(ext.right - featherW, ext.top, ext.right, ext.bottom, pFade)
                }
                if (slot.top > 0.01f) {
                    pFade.shader = LinearGradient(0f, ext.top, 0f, ext.top + featherH, intArrayOf(Color.TRANSPARENT, midAlphaCol, Color.BLACK), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawRect(ext.left, ext.top, ext.right, ext.top + featherH, pFade)
                }
                if (slot.bottom < 0.99f) {
                    pFade.shader = LinearGradient(0f, ext.bottom - featherH, 0f, ext.bottom, intArrayOf(Color.BLACK, midAlphaCol, Color.TRANSPARENT), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                    canvas.drawRect(ext.left, ext.bottom - featherH, ext.right, ext.bottom, pFade)
                }
                canvas.restoreToCount(layer)
            } else {
                val save = canvas.save()
                if (opt.cornerRadiusPx > 0.5f) {
                    val clip = Path().apply { addRoundRect(dst, opt.cornerRadiusPx, opt.cornerRadiusPx, Path.Direction.CW) }
                    canvas.clipPath(clip)
                } else {
                    canvas.clipRect(dst)
                }
                if (bmp != null) {
                    val srcRect = centerCropRect(bmp.width, bmp.height, dst.width() / dst.height(), sPanX, sPanY, sZoom)
                    canvas.drawBitmap(bmp, srcRect, dst, paint)
                } else {
                    canvas.drawRect(dst, emptyPaint)
                    canvas.drawText("${i + 1}", dst.centerX(), dst.centerY() + txtPaint.textSize * 0.35f, txtPaint)
                }
                canvas.restoreToCount(save)

                // Gold hairline accent for Sinematik Dark / Golden Luxury
                if (opt.styleTemplateIdx == 2 || opt.styleTemplateIdx == 6) {
                    val pStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(145, 212, 167, 44)
                        style = Paint.Style.STROKE
                        strokeWidth = max(1.5f, outW * 0.0025f)
                    }
                    if (opt.cornerRadiusPx > 0.5f) canvas.drawRoundRect(dst, opt.cornerRadiusPx, opt.cornerRadiusPx, pStroke)
                    else canvas.drawRect(dst, pStroke)
                }
            }

            // Active slot preview highlight (never shown during HD export when activeSlotIdx == -1)
            if (opt.activeSlotIdx == i) {
                val pAct = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#D4A72C")
                    style = Paint.Style.STROKE
                    strokeWidth = max(4f, outW * 0.006f)
                }
                canvas.drawRect(dst.left + 2f, dst.top + 2f, dst.right - 2f, dst.bottom - 2f, pAct)
            }
        }

        // 2. Atmospheric Gradient Overlay across collage (modes 2, 3, 4, 5)
        if (opt.gradientMode in 2..5 && strength > 0.01f) {
            val ovCol = when (opt.gradientMode) {
                2 -> Color.rgb(10, 10, 16)
                3 -> Color.rgb(212, 167, 44)
                4 -> Color.rgb(245, 218, 200)
                else -> Color.rgb(255, 255, 255)
            }
            val aEdge = (145f * (0.35f + 0.65f * blendNorm) * if (rawPct > 0) 1f else 0f).toInt().coerceIn(0, 235)
            val pOv = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    wF * 0.5f, hF * 0.5f, max(wF, hF) * 0.72f,
                    intArrayOf(Color.argb(0, Color.red(ovCol), Color.green(ovCol), Color.blue(ovCol)),
                        Color.argb((aEdge * 0.35f).toInt(), Color.red(ovCol), Color.green(ovCol), Color.blue(ovCol)),
                        Color.argb(aEdge, Color.red(ovCol), Color.green(ovCol), Color.blue(ovCol))),
                    floatArrayOf(0.45f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, wF, hF, pOv)
        }

        // 3. Film 35mm sprockets overlay
        if (opt.styleTemplateIdx == 5) {
            drawFilmSprockets(canvas, wF, hF, hF * 0.068f)
        }

        // 4. Optional Banner overlay
        if (opt.showBanner && opt.bannerText.isNotBlank()) {
            val light = (opt.bgColor == Color.WHITE || opt.styleTemplateIdx == 3 || opt.styleTemplateIdx == 4 || opt.styleTemplateIdx == 7 || opt.gradientMode == 4 || opt.gradientMode == 5)
            val bPos = if (opt.styleTemplateIdx == 4) 2 else 0
            drawContinuousBanner(canvas, wF, hF, opt.bannerText, bPos, light)
        }

        return out
    }
}

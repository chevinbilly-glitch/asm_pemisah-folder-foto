package com.angleshootmedia.pemisahfoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class EditParams(
    var exposure: Int = 0,
    var contrast: Int = 0,
    var highlights: Int = 0,
    var shadows: Int = 0,
    var whites: Int = 0,
    var blacks: Int = 0,
    var temp: Int = 0,
    var tint: Int = 0,
    var vibrance: Int = 0,
    var saturation: Int = 0,
    var vignette: Int = 0,
    var grain: Int = 0,
    var sharpness: Int = 0,
    var bwMode: Boolean = false,
    var curvePoints: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f)),
    var curveRefineSat: Int = 100,
    var cgMidHue: Float = 0f,
    var cgMidSat: Int = 0,
    var cgShdHue: Float = 0f,
    var cgShdSat: Int = 0,
    var cgHiHue: Float = 0f,
    var cgHiSat: Int = 0,
    var rotationDeg: Float = 0f,
    var watermarkText: String = ""
) {
    fun reset() {
        exposure = 0; contrast = 0; highlights = 0; shadows = 0
        whites = 0; blacks = 0; temp = 0; tint = 0
        vibrance = 0; saturation = 0; vignette = 0; grain = 0
        sharpness = 0; bwMode = false
        curvePoints = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        curveRefineSat = 100
        cgMidHue = 0f; cgMidSat = 0; cgShdHue = 0f; cgShdSat = 0; cgHiHue = 0f; cgHiSat = 0
        rotationDeg = 0f
    }
}

object PresetCatalog {
    val NAMES: List<String> = listOf(
        "Sport Action Pro",
        "FotoYu Event Bright",
        "Portrait Skin Natural",
        "Outdoor Shade Fix",
        "Night Run Clean",
        "Clean Bright Daylight",
        "Teal & Orange Cinematic",
        "Warm Golden Hour",
        "Moody Dark Editorial",
        "Korean Pastel Soft",
        "Fuji Film Classic",
        "Vintage Brown Espresso",
        "Vibrant Outdoor Travel",
        "Classic B&W Dramatic",
        "Fuji Classic Chrome",
        "Fuji Classic Negative",
        "Fuji Provia Standard",
        "Fuji Velvia Vivid",
        "Fuji Astia Soft",
        "Fuji Eterna Cinema",
        "Fuji Nostalgic Neg",
        "Fuji Vintage Brown",
        "Bright Airy Clean",
        "Creamy Tones Soft",
        "Soft Minimalist Feed",
        "Brownie Warm Cocoa",
        "Hazel Earthy Tone",
        "Butterbear Honey",
        "Stone Glow Neutral",
        "Portra 400 Film",
        "Kodak Gold 200",
        "35mm Indie Analog",
        "Japan Soft Film",
        "Street Photo Grit",
        "Running Pro Clean",
        "Padel & Court Bright",
        "Charcoal Urban Dark",
        "Black Elegant Mood"
    )

    fun applyPreset(index: Int, isJpgMode: Boolean, p: EditParams) {
        val sc = if (isJpgMode) 0.56f else 1.0f
        fun r(v: Int): Int = (v * sc).roundToInt()
        val prevWm = p.watermarkText
        val prevRot = p.rotationDeg
        p.reset()
        p.watermarkText = prevWm
        p.rotationDeg = prevRot

        when (index) {
            0 -> { p.exposure = r(6); p.contrast = r(18); p.highlights = r(-20); p.shadows = r(26); p.whites = r(12); p.blacks = r(-10); p.temp = r(4); p.vibrance = r(16); p.saturation = r(2); p.vignette = r(-8); p.sharpness = if (isJpgMode) 10 else 28 }
            1 -> { p.exposure = r(14); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(34); p.whites = r(16); p.blacks = r(4); p.temp = r(2); p.vibrance = r(12); p.sharpness = if (isJpgMode) 8 else 22 }
            2 -> { p.exposure = r(10); p.contrast = r(6); p.highlights = r(-22); p.shadows = r(28); p.whites = r(10); p.blacks = r(6); p.temp = r(3); p.tint = r(2); p.vibrance = r(8); p.saturation = r(-4) }
            3 -> { p.exposure = r(18); p.contrast = r(12); p.highlights = r(-34); p.shadows = r(48); p.whites = r(14); p.blacks = r(-6); p.temp = r(5); p.vibrance = r(14) }
            4 -> { p.exposure = r(16); p.contrast = r(14); p.highlights = r(-32); p.shadows = r(42); p.whites = r(8); p.blacks = r(-8); p.temp = r(-4); p.vibrance = r(12); p.sharpness = if (isJpgMode) 8 else 20 }
            5 -> { p.exposure = r(16); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(34); p.whites = r(12); p.blacks = r(6); p.temp = r(4); p.tint = r(-2); p.vibrance = r(10) }
            6 -> { p.exposure = r(4); p.contrast = r(18); p.highlights = r(-18); p.shadows = r(18); p.whites = r(8); p.blacks = r(-10); p.temp = r(12); p.tint = r(-4); p.vibrance = r(12); p.saturation = r(-6); p.vignette = r(-16); p.cgShdHue = 198f; p.cgShdSat = if (isJpgMode) 12 else 24; p.cgHiHue = 34f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            7 -> { p.exposure = r(10); p.contrast = r(10); p.highlights = r(-20); p.shadows = r(24); p.whites = r(12); p.blacks = r(-4); p.temp = r(26); p.tint = r(6); p.vibrance = r(14); p.saturation = r(4); p.vignette = r(-8); p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            8 -> { p.exposure = r(-14); p.contrast = r(24); p.highlights = r(-30); p.shadows = r(14); p.whites = r(-8); p.blacks = r(-18); p.temp = r(-4); p.vibrance = r(-10); p.saturation = r(-14); p.vignette = r(-22); p.grain = if (isJpgMode) 6 else 14 }
            9 -> { p.exposure = r(20); p.contrast = r(-12); p.highlights = r(-32); p.shadows = r(38); p.whites = r(10); p.blacks = r(14); p.temp = r(-4); p.tint = r(8); p.vibrance = r(-6); p.saturation = r(-12) }
            10 -> { p.exposure = r(6); p.contrast = r(14); p.highlights = r(-16); p.shadows = r(20); p.blacks = r(10); p.temp = r(-6); p.tint = r(-10); p.vibrance = r(8); p.saturation = r(-6); p.grain = if (isJpgMode) 8 else 18 }
            11 -> { p.exposure = r(-6); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(16); p.blacks = r(8); p.temp = r(22); p.tint = r(8); p.vibrance = r(-14); p.saturation = r(-18); p.vignette = r(-16); p.grain = if (isJpgMode) 8 else 16 }
            12 -> { p.exposure = r(8); p.contrast = r(16); p.highlights = r(-20); p.shadows = r(26); p.whites = r(10); p.blacks = r(-8); p.temp = r(4); p.vibrance = r(26); p.saturation = r(4) }
            13 -> { p.bwMode = true; p.exposure = r(4); p.contrast = r(36); p.highlights = r(-18); p.shadows = r(16); p.whites = r(18); p.blacks = r(-20); p.saturation = -100; p.vignette = r(-18); p.grain = if (isJpgMode) 6 else 12 }
            14 -> { p.exposure = r(4); p.contrast = r(16); p.highlights = r(-20); p.shadows = r(16); p.whites = r(-4); p.blacks = r(8); p.temp = r(-4); p.tint = r(-4); p.vibrance = r(-8); p.saturation = r(-14); p.grain = if (isJpgMode) 7 else 16; p.cgShdHue = 205f; p.cgShdSat = if (isJpgMode) 6 else 12; p.cgHiHue = 44f; p.cgHiSat = if (isJpgMode) 5 else 10; p.sharpness = if (isJpgMode) 6 else 18 }
            15 -> { p.exposure = r(2); p.contrast = r(24); p.highlights = r(-24); p.shadows = r(18); p.whites = r(4); p.blacks = r(-12); p.temp = r(6); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-8); p.grain = if (isJpgMode) 9 else 20; p.cgShdHue = 178f; p.cgShdSat = if (isJpgMode) 10 else 20; p.cgHiHue = 34f; p.cgHiSat = if (isJpgMode) 8 else 16; p.sharpness = if (isJpgMode) 8 else 20 }
            16 -> { p.exposure = r(6); p.contrast = r(14); p.highlights = r(-18); p.shadows = r(22); p.whites = r(10); p.blacks = r(-6); p.tint = r(-2); p.vibrance = r(14); p.saturation = r(4); p.grain = if (isJpgMode) 4 else 8; p.sharpness = if (isJpgMode) 10 else 24 }
            17 -> { p.exposure = r(4); p.contrast = r(26); p.highlights = r(-16); p.shadows = r(14); p.whites = r(14); p.blacks = r(-18); p.temp = r(4); p.tint = r(2); p.vibrance = r(28); p.saturation = r(10); p.sharpness = if (isJpgMode) 10 else 26 }
            18 -> { p.exposure = r(12); p.contrast = r(4); p.highlights = r(-28); p.shadows = r(32); p.whites = r(8); p.blacks = r(8); p.temp = r(4); p.tint = r(4); p.vibrance = r(10); p.saturation = r(-4); p.grain = if (isJpgMode) 4 else 10; p.cgHiHue = 32f; p.cgHiSat = if (isJpgMode) 6 else 12 }
            19 -> { p.exposure = r(6); p.contrast = r(-12); p.highlights = r(-34); p.shadows = r(36); p.whites = r(-6); p.blacks = r(16); p.temp = r(-2); p.tint = r(-6); p.vibrance = r(-12); p.saturation = r(-18); p.grain = if (isJpgMode) 8 else 18; p.cgShdHue = 192f; p.cgShdSat = if (isJpgMode) 10 else 18; p.cgHiHue = 42f; p.cgHiSat = if (isJpgMode) 8 else 14 }
            20 -> { p.exposure = r(4); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(20); p.whites = r(-4); p.blacks = r(10); p.temp = r(18); p.tint = r(4); p.vibrance = r(-6); p.saturation = r(-12); p.vignette = r(-12); p.grain = if (isJpgMode) 9 else 19; p.cgShdHue = 28f; p.cgShdSat = if (isJpgMode) 12 else 22; p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 10 else 18 }
            21 -> { p.exposure = 0; p.contrast = r(10); p.highlights = r(-26); p.shadows = r(24); p.whites = r(-8); p.blacks = r(16); p.temp = r(28); p.tint = r(8); p.vibrance = r(-16); p.saturation = r(-22); p.vignette = r(-16); p.grain = if (isJpgMode) 11 else 22; p.cgMidHue = 32f; p.cgMidSat = if (isJpgMode) 8 else 16; p.cgShdHue = 26f; p.cgShdSat = if (isJpgMode) 14 else 26; p.cgHiHue = 40f; p.cgHiSat = if (isJpgMode) 8 else 16 }
            22 -> { p.exposure = r(18); p.contrast = r(2); p.highlights = r(-28); p.shadows = r(40); p.whites = r(18); p.blacks = r(8); p.temp = r(2); p.tint = r(-2); p.vibrance = r(6); p.saturation = r(-6) }
            23 -> { p.exposure = r(14); p.contrast = r(-6); p.highlights = r(-30); p.shadows = r(34); p.whites = r(6); p.blacks = r(12); p.temp = r(12); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-10); p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 8 else 16 }
            24 -> { p.exposure = r(10); p.contrast = r(6); p.highlights = r(-24); p.shadows = r(28); p.whites = r(10); p.blacks = r(6); p.temp = r(-2); p.vibrance = r(-10); p.saturation = r(-16) }
            25 -> { p.exposure = 0; p.contrast = r(14); p.highlights = r(-26); p.shadows = r(22); p.whites = r(-6); p.blacks = r(12); p.temp = r(22); p.tint = r(6); p.vibrance = r(-12); p.saturation = r(-18); p.vignette = r(-12); p.cgShdHue = 28f; p.cgShdSat = if (isJpgMode) 12 else 24; p.cgMidHue = 34f; p.cgMidSat = if (isJpgMode) 7 else 14 }
            26 -> { p.exposure = r(4); p.contrast = r(12); p.highlights = r(-24); p.shadows = r(24); p.whites = r(-2); p.blacks = r(8); p.temp = r(16); p.tint = r(-4); p.vibrance = r(-8); p.saturation = r(-14); p.cgShdHue = 40f; p.cgShdSat = if (isJpgMode) 8 else 16 }
            27 -> { p.exposure = r(12); p.contrast = r(4); p.highlights = r(-24); p.shadows = r(30); p.whites = r(6); p.blacks = r(10); p.temp = r(24); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-6); p.cgHiHue = 42f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            28 -> { p.exposure = r(8); p.contrast = r(10); p.highlights = r(-26); p.shadows = r(26); p.whites = r(8); p.blacks = r(4); p.temp = r(8); p.tint = r(2); p.vibrance = r(-12); p.saturation = r(-18); p.cgShdHue = 32f; p.cgShdSat = if (isJpgMode) 6 else 12 }
            29 -> { p.exposure = r(10); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(30); p.whites = r(6); p.blacks = r(10); p.temp = r(10); p.tint = r(4); p.vibrance = r(2); p.saturation = r(-8); p.grain = if (isJpgMode) 7 else 15; p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 7 else 14 }
            30 -> { p.exposure = r(6); p.contrast = r(16); p.highlights = r(-22); p.shadows = r(20); p.whites = r(6); p.blacks = r(4); p.temp = r(20); p.tint = r(2); p.vibrance = r(8); p.saturation = r(2); p.grain = if (isJpgMode) 9 else 20; p.cgShdHue = 36f; p.cgShdSat = if (isJpgMode) 8 else 16; p.cgHiHue = 44f; p.cgHiSat = if (isJpgMode) 10 else 18 }
            31 -> { p.exposure = r(4); p.contrast = r(8); p.highlights = r(-24); p.shadows = r(28); p.whites = r(-6); p.blacks = r(18); p.temp = r(-2); p.tint = r(-6); p.vibrance = r(-8); p.saturation = r(-14); p.grain = if (isJpgMode) 12 else 24; p.cgShdHue = 186f; p.cgShdSat = if (isJpgMode) 10 else 18; p.cgHiHue = 40f; p.cgHiSat = if (isJpgMode) 7 else 14 }
            32 -> { p.exposure = r(14); p.contrast = r(-4); p.highlights = r(-30); p.shadows = r(36); p.whites = r(8); p.blacks = r(10); p.temp = r(-8); p.tint = r(-6); p.vibrance = r(-2); p.saturation = r(-12); p.grain = if (isJpgMode) 6 else 14; p.cgShdHue = 196f; p.cgShdSat = if (isJpgMode) 8 else 14 }
            33 -> { p.exposure = r(-2); p.contrast = r(24); p.highlights = r(-22); p.shadows = r(18); p.whites = r(8); p.blacks = r(-16); p.temp = r(-2); p.vibrance = r(-8); p.saturation = r(-12); p.vignette = r(-16); p.grain = if (isJpgMode) 9 else 18; p.sharpness = if (isJpgMode) 12 else 28 }
            34 -> { p.exposure = r(10); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(30); p.whites = r(14); p.blacks = r(-8); p.temp = r(2); p.vibrance = r(14); p.sharpness = if (isJpgMode) 12 else 26 }
            35 -> { p.exposure = r(12); p.contrast = r(14); p.highlights = r(-22); p.shadows = r(28); p.whites = r(16); p.blacks = r(-4); p.temp = r(2); p.vibrance = r(18); p.sharpness = if (isJpgMode) 10 else 24 }
            36 -> { p.exposure = r(-12); p.contrast = r(22); p.highlights = r(-30); p.shadows = r(14); p.whites = r(-6); p.blacks = r(-16); p.temp = r(-8); p.vibrance = r(-16); p.saturation = r(-24); p.vignette = r(-20); p.cgShdHue = 212f; p.cgShdSat = if (isJpgMode) 8 else 16 }
            37 -> { p.exposure = r(-10); p.contrast = r(26); p.highlights = r(-22); p.shadows = r(10); p.whites = r(10); p.blacks = r(-24); p.temp = r(4); p.vibrance = r(-14); p.saturation = r(-20); p.vignette = r(-22); p.sharpness = if (isJpgMode) 10 else 22 }
        }
    }
}

object PhotoEngine {
    private fun clamp255(v: Float): Int = max(0, min(255, v.roundToInt()))

    private fun buildCurveLut(points: List<PointF>): IntArray {
        val lut = IntArray(256)
        val sorted = points.sortedBy { it.x }.ifEmpty { listOf(PointF(0f, 0f), PointF(1f, 1f)) }
        for (i in 0..255) {
            val x = i / 255f
            if (x <= sorted.first().x) {
                lut[i] = clamp255(sorted.first().y * 255f)
            } else if (x >= sorted.last().x) {
                lut[i] = clamp255(sorted.last().y * 255f)
            } else {
                var idx = 0
                while (idx < sorted.size - 2 && x > sorted[idx + 1].x) idx++
                val p1 = sorted[idx]
                val p2 = sorted[idx + 1]
                val t = if (p2.x - p1.x > 0.0001f) (x - p1.x) / (p2.x - p1.x) else 0f
                val p0 = if (idx > 0) sorted[idx - 1] else p1
                val p3 = if (idx + 2 < sorted.size) sorted[idx + 2] else p2
                // Catmull-Rom spline interpolation
                val t2 = t * t
                val t3 = t2 * t
                val y = 0.5f * (
                    (2f * p1.y) +
                        (-p0.y + p2.y) * t +
                        (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 +
                        (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3
                    )
                lut[i] = clamp255(y * 255f)
            }
        }
        return lut
    }

    private fun hueToRgb(deg: Float): FloatArray {
        val rad = Math.toRadians(deg.toDouble())
        return floatArrayOf(
            cos(rad).toFloat() * 0.5f + 0.5f,
            cos(rad - 2.0943951).toFloat() * 0.5f + 0.5f,
            cos(rad - 4.1887902).toFloat() * 0.5f + 0.5f
        )
    }

    fun applyEdits(source: Bitmap, p: EditParams): Bitmap {
        val base = if (p.rotationDeg % 360f != 0f) {
            val m = Matrix().apply { postRotate(p.rotationDeg) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val w = base.width
        val h = base.height
        val px = IntArray(w * h)
        base.getPixels(px, 0, w, 0, 0, w, h)

        val expMul = 2.0.pow(p.exposure / 65.0).toFloat()
        val conFac = 1f + (p.contrast / 135f)
        val tempShift = p.temp * 0.9f
        val tintShift = p.tint * 0.7f
        val satMul = if (p.bwMode) 0f else (1f + p.saturation / 100f)
        val vibAmt = p.vibrance / 100f
        val hiAmt = p.highlights / 100f
        val shAmt = p.shadows / 100f
        val whAmt = p.whites / 100f
        val blAmt = p.blacks / 100f
        val vigAmt = -p.vignette / 100f
        val grainAmt = p.grain * 0.65f
        val refSat = p.curveRefineSat / 100f

        val lut = buildCurveLut(p.curvePoints)
        val hasCurve = p.curvePoints.size > 2 ||
            abs(p.curvePoints.first().y - 0f) > 0.01f ||
            abs(p.curvePoints.last().y - 1f) > 0.01f

        val shRgb = hueToRgb(p.cgShdHue)
        val mdRgb = hueToRgb(p.cgMidHue)
        val hiRgb = hueToRgb(p.cgHiHue)
        val shS = p.cgShdSat / 180f
        val mdS = p.cgMidSat / 180f
        val hiS = p.cgHiSat / 180f

        val cx = w * 0.5f
        val cy = h * 0.5f
        val maxD = sqrt(cx * cx + cy * cy).coerceAtLeast(1f)
        val rng = Random(42)

        for (y in 0 until h) {
            val dy = (y - cy) / maxD
            val rowOff = y * w
            for (x in 0 until w) {
                val c = px[rowOff + x]
                var r = ((c shr 16) and 0xFF) * expMul
                var g = ((c shr 8) and 0xFF) * expMul
                var b = (c and 0xFF) * expMul

                // White balance
                r += tempShift + tintShift * 0.3f
                g -= tintShift * 0.5f
                b -= tempShift - tintShift * 0.3f

                // Contrast around mid-gray
                r = (r - 128f) * conFac + 128f
                g = (g - 128f) * conFac + 128f
                b = (b - 128f) * conFac + 128f

                // Tone recovery
                val lum = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f
                val shMask = (1f - lum) * (1f - lum)
                val hiMask = lum * lum
                val toneDelta = (shAmt * 42f * shMask) + (hiAmt * 42f * hiMask) + (whAmt * 24f * hiMask * lum) + (blAmt * 28f * shMask * (1f - lum))
                r += toneDelta; g += toneDelta; b += toneDelta

                // Point curve + Refine Saturation
                if (hasCurve) {
                    val cr = lut[clamp255(r)].toFloat()
                    val cg = lut[clamp255(g)].toFloat()
                    val cb = lut[clamp255(b)].toFloat()
                    val cLum = 0.299f * cr + 0.587f * cg + 0.114f * cb
                    r = cLum + (cr - cLum) * refSat
                    g = cLum + (cg - cLum) * refSat
                    b = cLum + (cb - cLum) * refSat
                }

                // 3-Way Color Grading
                if (shS > 0.001f || mdS > 0.001f || hiS > 0.001f) {
                    val l = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f
                    val ws = (1f - l).coerceIn(0f, 1f) * shS * 48f
                    val wm = (1f - abs(l - 0.5f) * 2f).coerceIn(0f, 1f) * mdS * 42f
                    val wh = l.coerceIn(0f, 1f) * hiS * 48f
                    r += (shRgb[0] - 0.5f) * ws + (mdRgb[0] - 0.5f) * wm + (hiRgb[0] - 0.5f) * wh
                    g += (shRgb[1] - 0.5f) * ws + (mdRgb[1] - 0.5f) * wm + (hiRgb[1] - 0.5f) * wh
                    b += (shRgb[2] - 0.5f) * ws + (mdRgb[2] - 0.5f) * wm + (hiRgb[2] - 0.5f) * wh
                }

                // Saturation & Vibrance
                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                val mx = max(r, max(g, b))
                val mn = min(r, min(g, b))
                val curSat = if (mx > 1f) (mx - mn) / mx else 0f
                val effSat = (satMul + vibAmt * (1f - curSat)).coerceAtLeast(0f)
                r = gray + (r - gray) * effSat
                g = gray + (g - gray) * effSat
                b = gray + (b - gray) * effSat

                // Vignette
                if (abs(vigAmt) > 0.01f) {
                    val dx = (x - cx) / maxD
                    val d2 = (dx * dx + dy * dy).coerceIn(0f, 1.5f)
                    val vf = (1f - vigAmt * d2 * 0.65f).coerceIn(0.2f, 1.5f)
                    r *= vf; g *= vf; b *= vf
                }

                // Grain
                if (grainAmt > 0.5f) {
                    val n = (rng.nextFloat() - 0.5f) * grainAmt
                    r += n; g += n; b += n
                }

                px[rowOff + x] = (0xFF shl 24) or (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b)
            }
        }

        // Light unsharp-like sharpening pass
        if (p.sharpness > 2) {
            val sAmt = (p.sharpness / 100f) * 0.65f
            val copy = px.copyOf()
            for (y in 1 until h - 1) {
                val off = y * w
                for (x in 1 until w - 1) {
                    val idx = off + x
                    val c = copy[idx]
                    val cr = (c shr 16) and 0xFF
                    val cg = (c shr 8) and 0xFF
                    val cb = c and 0xFF
                    val l = copy[idx - 1]; val ri = copy[idx + 1]
                    val u = copy[idx - w]; val d = copy[idx + w]
                    val avgR = (((l shr 16) and 0xFF) + ((ri shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) * 0.25f
                    val avgG = (((l shr 8) and 0xFF) + ((ri shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) * 0.25f
                    val avgB = ((l and 0xFF) + (ri and 0xFF) + (u and 0xFF) + (d and 0xFF)) * 0.25f
                    val nr = clamp255(cr + (cr - avgR) * sAmt)
                    val ng = clamp255(cg + (cg - avgG) * sAmt)
                    val nb = clamp255(cb + (cb - avgB) * sAmt)
                    px[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }

        base.setPixels(px, 0, w, 0, 0, w, h)

        if (p.watermarkText.trim().isNotEmpty()) {
            val canvas = Canvas(base)
            val txtSize = max(18f, base.width * 0.032f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(175, 255, 255, 255)
                textSize = txtSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(6f, 2f, 2f, Color.argb(180, 0, 0, 0))
            }
            val tw = paint.measureText(p.watermarkText.trim())
            canvas.drawText(p.watermarkText.trim(), base.width - tw - txtSize * 0.8f, base.height - txtSize * 0.8f, paint)
        }
        return base
    }

    fun computeBlurScore(bmp: Bitmap): Double {
        val sw = min(220, bmp.width)
        val sh = max(1, (bmp.height * (sw.toFloat() / bmp.width)).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp, sw, sh, true)
        val px = IntArray(sw * sh)
        small.getPixels(px, 0, sw, 0, 0, sw, sh)
        val lum = DoubleArray(sw * sh) { i ->
            val c = px[i]
            0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
        }
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until sh - 1) {
            val off = y * sw
            for (x in 1 until sw - 1) {
                val lap = 4.0 * lum[off + x] - lum[off + x - 1] - lum[off + x + 1] - lum[off + x - sw] - lum[off + x + sw]
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (small != bmp) small.recycle()
        if (count == 0) return 0.0
        val mean = sum / count
        return max(0.0, (sumSq / count) - mean * mean)
    }
}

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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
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
    var clarity: Int = 0,
    var dehaze: Int = 0,
    var vignette: Int = 0,
    var grain: Int = 0,
    var sharpness: Int = 0,
    var nrLuma: Int = 0,
    var nrColor: Int = 0,
    var bwMode: Boolean = false,
    var hslHue: IntArray = IntArray(8),
    var hslSat: IntArray = IntArray(8),
    var hslLum: IntArray = IntArray(8),
    var curvePoints: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f)),
    var curveR: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f)),
    var curveG: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f)),
    var curveB: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f)),
    var curveRefineSat: Int = 100,
    var cgMidHue: Float = 0f,
    var cgMidSat: Int = 0,
    var cgMidLum: Int = 0,
    var cgShdHue: Float = 0f,
    var cgShdSat: Int = 0,
    var cgShdLum: Int = 0,
    var cgHiHue: Float = 0f,
    var cgHiSat: Int = 0,
    var cgHiLum: Int = 0,
    var cgBlending: Int = 50,
    var cgBalance: Int = 0,
    var rotationDeg: Float = 0f,
    var aspectRatioIdx: Int = 0, // 0=Asli, 1=1:1, 2=4:5, 3=9:16, 4=16:9, 5=3:2, 6=4:3
    var straightenDeg: Float = 0f,
    var flipH: Boolean = false,
    var flipV: Boolean = false,
    var geoVert: Int = 0,
    var geoHoriz: Int = 0,
    var geoScale: Int = 100,
    var geoDistort: Int = 0,
    var watermarkText: String = ""
) {
    fun reset() {
        exposure = 0; contrast = 0; highlights = 0; shadows = 0
        whites = 0; blacks = 0; temp = 0; tint = 0
        vibrance = 0; saturation = 0; clarity = 0; dehaze = 0
        vignette = 0; grain = 0; sharpness = 0; nrLuma = 0; nrColor = 0
        bwMode = false
        for (i in 0..7) { hslHue[i] = 0; hslSat[i] = 0; hslLum[i] = 0 }
        curvePoints = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        curveR = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        curveG = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        curveB = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        curveRefineSat = 100
        cgMidHue = 0f; cgMidSat = 0; cgMidLum = 0
        cgShdHue = 0f; cgShdSat = 0; cgShdLum = 0
        cgHiHue = 0f; cgHiSat = 0; cgHiLum = 0
        cgBlending = 50; cgBalance = 0
        rotationDeg = 0f; aspectRatioIdx = 0; straightenDeg = 0f; flipH = false; flipV = false
        geoVert = 0; geoHoriz = 0; geoScale = 100; geoDistort = 0
    }

    fun deepCopy(): EditParams = EditParams(
        exposure = exposure, contrast = contrast, highlights = highlights, shadows = shadows,
        whites = whites, blacks = blacks, temp = temp, tint = tint,
        vibrance = vibrance, saturation = saturation, clarity = clarity, dehaze = dehaze,
        vignette = vignette, grain = grain, sharpness = sharpness, nrLuma = nrLuma, nrColor = nrColor,
        bwMode = bwMode,
        hslHue = hslHue.copyOf(), hslSat = hslSat.copyOf(), hslLum = hslLum.copyOf(),
        curvePoints = curvePoints.map { PointF(it.x, it.y) }.toMutableList(),
        curveR = curveR.map { PointF(it.x, it.y) }.toMutableList(),
        curveG = curveG.map { PointF(it.x, it.y) }.toMutableList(),
        curveB = curveB.map { PointF(it.x, it.y) }.toMutableList(),
        curveRefineSat = curveRefineSat,
        cgMidHue = cgMidHue, cgMidSat = cgMidSat, cgMidLum = cgMidLum,
        cgShdHue = cgShdHue, cgShdSat = cgShdSat, cgShdLum = cgShdLum,
        cgHiHue = cgHiHue, cgHiSat = cgHiSat, cgHiLum = cgHiLum,
        cgBlending = cgBlending, cgBalance = cgBalance,
        rotationDeg = rotationDeg, aspectRatioIdx = aspectRatioIdx, straightenDeg = straightenDeg,
        flipH = flipH, flipV = flipV, geoVert = geoVert, geoHoriz = geoHoriz,
        geoScale = geoScale, geoDistort = geoDistort, watermarkText = watermarkText
    )
}

object PresetCatalog {
    val HSL_NAMES = arrayOf("Merah", "Oranye", "Kuning", "Hijau", "Aqua", "Biru", "Ungu", "Magenta")
    val HSL_CENTERS = floatArrayOf(0f, 30f, 60f, 120f, 180f, 230f, 280f, 325f)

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
            0 -> { p.exposure = r(6); p.contrast = r(18); p.highlights = r(-20); p.shadows = r(26); p.whites = r(12); p.blacks = r(-10); p.temp = r(4); p.vibrance = r(16); p.saturation = r(2); p.clarity = r(16); p.dehaze = r(8); p.vignette = r(-8); p.hslSat[0] = r(6); p.hslSat[5] = r(12); p.hslLum[1] = r(10); p.sharpness = if (isJpgMode) 10 else 28 }
            1 -> { p.exposure = r(14); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(34); p.whites = r(16); p.blacks = r(4); p.temp = r(2); p.vibrance = r(12); p.clarity = r(8); p.hslLum[1] = r(12); p.hslSat[3] = r(-8); p.sharpness = if (isJpgMode) 8 else 22 }
            2 -> { p.exposure = r(10); p.contrast = r(6); p.highlights = r(-22); p.shadows = r(28); p.whites = r(10); p.blacks = r(6); p.temp = r(3); p.tint = r(2); p.vibrance = r(8); p.saturation = r(-4); p.clarity = r(-6); p.hslHue[1] = r(4); p.hslSat[1] = r(-6); p.hslLum[1] = r(14) }
            3 -> { p.exposure = r(18); p.contrast = r(12); p.highlights = r(-34); p.shadows = r(48); p.whites = r(14); p.blacks = r(-6); p.temp = r(5); p.vibrance = r(14); p.dehaze = r(10); p.hslLum[1] = r(10); p.hslSat[3] = r(-6); p.nrLuma = if (isJpgMode) 10 else 18 }
            4 -> { p.exposure = r(16); p.contrast = r(14); p.highlights = r(-32); p.shadows = r(42); p.whites = r(8); p.blacks = r(-8); p.temp = r(-4); p.vibrance = r(12); p.nrLuma = if (isJpgMode) 24 else 36; p.nrColor = if (isJpgMode) 28 else 42; p.sharpness = if (isJpgMode) 8 else 20 }
            5 -> { p.exposure = r(16); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(34); p.whites = r(12); p.blacks = r(6); p.temp = r(4); p.tint = r(-2); p.vibrance = r(10); p.clarity = r(8); p.hslLum[1] = r(12); p.hslSat[3] = r(-10) }
            6 -> { p.exposure = r(4); p.contrast = r(18); p.highlights = r(-18); p.shadows = r(18); p.whites = r(8); p.blacks = r(-10); p.temp = r(12); p.tint = r(-4); p.vibrance = r(12); p.saturation = r(-6); p.clarity = r(12); p.vignette = r(-16); p.hslHue[1] = r(-6); p.hslSat[1] = r(16); p.hslHue[4] = r(-12); p.hslSat[4] = r(16); p.hslSat[3] = r(-24); p.cgShdHue = 198f; p.cgShdSat = if (isJpgMode) 12 else 24; p.cgHiHue = 34f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            7 -> { p.exposure = r(10); p.contrast = r(10); p.highlights = r(-20); p.shadows = r(24); p.whites = r(12); p.blacks = r(-4); p.temp = r(26); p.tint = r(6); p.vibrance = r(14); p.saturation = r(4); p.vignette = r(-8); p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            8 -> { p.exposure = r(-14); p.contrast = r(24); p.highlights = r(-30); p.shadows = r(14); p.whites = r(-8); p.blacks = r(-18); p.temp = r(-4); p.vibrance = r(-10); p.saturation = r(-14); p.clarity = r(16); p.vignette = r(-22); p.grain = if (isJpgMode) 6 else 14; p.hslSat[3] = r(-36); p.hslLum[3] = r(-16) }
            9 -> { p.exposure = r(20); p.contrast = r(-12); p.highlights = r(-32); p.shadows = r(38); p.whites = r(10); p.blacks = r(14); p.temp = r(-4); p.tint = r(8); p.vibrance = r(-6); p.saturation = r(-12); p.clarity = r(-10); p.hslLum[0] = r(10); p.hslLum[1] = r(16); p.hslSat[3] = r(-24) }
            10 -> { p.exposure = r(6); p.contrast = r(14); p.highlights = r(-16); p.shadows = r(20); p.blacks = r(10); p.temp = r(-6); p.tint = r(-10); p.vibrance = r(8); p.saturation = r(-6); p.grain = if (isJpgMode) 8 else 18; p.hslHue[3] = r(10); p.hslSat[3] = r(-16) }
            11 -> { p.exposure = r(-6); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(16); p.blacks = r(8); p.temp = r(22); p.tint = r(8); p.vibrance = r(-14); p.saturation = r(-18); p.vignette = r(-16); p.grain = if (isJpgMode) 8 else 16; p.hslSat[5] = r(-30); p.hslSat[3] = r(-34) }
            12 -> { p.exposure = r(8); p.contrast = r(16); p.highlights = r(-20); p.shadows = r(26); p.whites = r(10); p.blacks = r(-8); p.temp = r(4); p.vibrance = r(26); p.saturation = r(4); p.clarity = r(14); p.dehaze = r(12); p.hslSat[5] = r(20); p.hslLum[5] = r(-8); p.hslSat[3] = r(12) }
            13 -> { p.bwMode = true; p.exposure = r(4); p.contrast = r(36); p.highlights = r(-18); p.shadows = r(16); p.whites = r(18); p.blacks = r(-20); p.saturation = -100; p.clarity = r(24); p.dehaze = r(10); p.vignette = r(-18); p.grain = if (isJpgMode) 6 else 12 }
            14 -> { p.exposure = r(4); p.contrast = r(16); p.highlights = r(-20); p.shadows = r(16); p.whites = r(-4); p.blacks = r(8); p.temp = r(-4); p.tint = r(-4); p.vibrance = r(-8); p.saturation = r(-14); p.clarity = r(10); p.grain = if (isJpgMode) 7 else 16; p.hslHue[3] = r(14); p.hslSat[3] = r(-28); p.hslHue[5] = r(-14); p.hslSat[5] = r(-26); p.hslLum[5] = r(-10); p.hslSat[1] = r(-8); p.cgShdHue = 205f; p.cgShdSat = if (isJpgMode) 6 else 12; p.cgHiHue = 44f; p.cgHiSat = if (isJpgMode) 5 else 10; p.sharpness = if (isJpgMode) 6 else 18 }
            15 -> { p.exposure = r(2); p.contrast = r(24); p.highlights = r(-24); p.shadows = r(18); p.whites = r(4); p.blacks = r(-12); p.temp = r(6); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-8); p.clarity = r(12); p.grain = if (isJpgMode) 9 else 20; p.hslHue[0] = r(10); p.hslSat[0] = r(14); p.hslHue[3] = r(16); p.hslSat[3] = r(-20); p.hslHue[5] = r(-10); p.hslSat[5] = r(-22); p.cgShdHue = 178f; p.cgShdSat = if (isJpgMode) 10 else 20; p.cgHiHue = 34f; p.cgHiSat = if (isJpgMode) 8 else 16; p.sharpness = if (isJpgMode) 8 else 20 }
            16 -> { p.exposure = r(6); p.contrast = r(14); p.highlights = r(-18); p.shadows = r(22); p.whites = r(10); p.blacks = r(-6); p.tint = r(-2); p.vibrance = r(14); p.saturation = r(4); p.clarity = r(10); p.grain = if (isJpgMode) 4 else 8; p.hslSat[3] = r(6); p.hslSat[5] = r(10); p.hslLum[1] = r(8); p.sharpness = if (isJpgMode) 10 else 24 }
            17 -> { p.exposure = r(4); p.contrast = r(26); p.highlights = r(-16); p.shadows = r(14); p.whites = r(14); p.blacks = r(-18); p.temp = r(4); p.tint = r(2); p.vibrance = r(28); p.saturation = r(10); p.clarity = r(16); p.dehaze = r(10); p.hslSat[3] = r(18); p.hslLum[3] = r(-10); p.hslSat[5] = r(24); p.hslLum[5] = r(-12); p.hslSat[0] = r(10); p.sharpness = if (isJpgMode) 10 else 26 }
            18 -> { p.exposure = r(12); p.contrast = r(4); p.highlights = r(-28); p.shadows = r(32); p.whites = r(8); p.blacks = r(8); p.temp = r(4); p.tint = r(4); p.vibrance = r(10); p.saturation = r(-4); p.clarity = r(-4); p.grain = if (isJpgMode) 4 else 10; p.hslHue[1] = r(2); p.hslSat[1] = r(-6); p.hslLum[1] = r(14); p.hslSat[3] = r(-8); p.cgHiHue = 32f; p.cgHiSat = if (isJpgMode) 6 else 12 }
            19 -> { p.exposure = r(6); p.contrast = r(-12); p.highlights = r(-34); p.shadows = r(36); p.whites = r(-6); p.blacks = r(16); p.temp = r(-2); p.tint = r(-6); p.vibrance = r(-12); p.saturation = r(-18); p.clarity = r(-6); p.grain = if (isJpgMode) 8 else 18; p.hslSat[3] = r(-20); p.hslSat[5] = r(-18); p.cgShdHue = 192f; p.cgShdSat = if (isJpgMode) 10 else 18; p.cgHiHue = 42f; p.cgHiSat = if (isJpgMode) 8 else 14 }
            20 -> { p.exposure = r(4); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(20); p.whites = r(-4); p.blacks = r(10); p.temp = r(18); p.tint = r(4); p.vibrance = r(-6); p.saturation = r(-12); p.clarity = r(6); p.vignette = r(-12); p.grain = if (isJpgMode) 9 else 19; p.hslHue[0] = r(8); p.hslSat[0] = r(8); p.hslHue[2] = r(-12); p.hslSat[2] = r(-14); p.hslHue[3] = r(-22); p.hslSat[3] = r(-34); p.hslSat[5] = r(-30); p.cgShdHue = 28f; p.cgShdSat = if (isJpgMode) 12 else 22; p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 10 else 18 }
            21 -> { p.exposure = 0; p.contrast = r(10); p.highlights = r(-26); p.shadows = r(24); p.whites = r(-8); p.blacks = r(16); p.temp = r(28); p.tint = r(8); p.vibrance = r(-16); p.saturation = r(-22); p.clarity = r(-4); p.vignette = r(-16); p.grain = if (isJpgMode) 11 else 22; p.hslHue[3] = r(-28); p.hslSat[3] = r(-42); p.hslSat[5] = r(-38); p.hslLum[1] = r(6); p.cgMidHue = 32f; p.cgMidSat = if (isJpgMode) 8 else 16; p.cgShdHue = 26f; p.cgShdSat = if (isJpgMode) 14 else 26; p.cgHiHue = 40f; p.cgHiSat = if (isJpgMode) 8 else 16 }
            22 -> { p.exposure = r(18); p.contrast = r(2); p.highlights = r(-28); p.shadows = r(40); p.whites = r(18); p.blacks = r(8); p.temp = r(2); p.tint = r(-2); p.vibrance = r(6); p.saturation = r(-6); p.clarity = r(-4); p.hslLum[1] = r(16); p.hslSat[1] = r(-6); p.hslSat[3] = r(-16); p.hslSat[5] = r(-8) }
            23 -> { p.exposure = r(14); p.contrast = r(-6); p.highlights = r(-30); p.shadows = r(34); p.whites = r(6); p.blacks = r(12); p.temp = r(12); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-10); p.clarity = r(-8); p.hslLum[1] = r(14); p.hslSat[1] = r(-8); p.hslSat[3] = r(-22); p.hslSat[5] = r(-18); p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 8 else 16 }
            24 -> { p.exposure = r(10); p.contrast = r(6); p.highlights = r(-24); p.shadows = r(28); p.whites = r(10); p.blacks = r(6); p.temp = r(-2); p.vibrance = r(-10); p.saturation = r(-16); p.clarity = r(4); p.hslSat[3] = r(-26); p.hslSat[5] = r(-20); p.hslLum[1] = r(10) }
            25 -> { p.exposure = 0; p.contrast = r(14); p.highlights = r(-26); p.shadows = r(22); p.whites = r(-6); p.blacks = r(12); p.temp = r(22); p.tint = r(6); p.vibrance = r(-12); p.saturation = r(-18); p.vignette = r(-12); p.hslHue[3] = r(-20); p.hslSat[3] = r(-38); p.hslSat[5] = r(-34); p.hslLum[1] = r(6); p.cgShdHue = 28f; p.cgShdSat = if (isJpgMode) 12 else 24; p.cgMidHue = 34f; p.cgMidSat = if (isJpgMode) 7 else 14 }
            26 -> { p.exposure = r(4); p.contrast = r(12); p.highlights = r(-24); p.shadows = r(24); p.whites = r(-2); p.blacks = r(8); p.temp = r(16); p.tint = r(-4); p.vibrance = r(-8); p.saturation = r(-14); p.hslHue[2] = r(-14); p.hslSat[2] = r(-18); p.hslHue[3] = r(-26); p.hslSat[3] = r(-32); p.hslLum[3] = r(-12); p.hslSat[5] = r(-28); p.cgShdHue = 40f; p.cgShdSat = if (isJpgMode) 8 else 16 }
            27 -> { p.exposure = r(12); p.contrast = r(4); p.highlights = r(-24); p.shadows = r(30); p.whites = r(6); p.blacks = r(10); p.temp = r(24); p.tint = r(4); p.vibrance = r(4); p.saturation = r(-6); p.clarity = r(-6); p.hslHue[1] = r(-4); p.hslLum[1] = r(12); p.hslSat[3] = r(-20); p.hslSat[5] = r(-24); p.cgHiHue = 42f; p.cgHiSat = if (isJpgMode) 10 else 20 }
            28 -> { p.exposure = r(8); p.contrast = r(10); p.highlights = r(-26); p.shadows = r(26); p.whites = r(8); p.blacks = r(4); p.temp = r(8); p.tint = r(2); p.vibrance = r(-12); p.saturation = r(-18); p.clarity = r(6); p.hslSat[1] = r(-4); p.hslLum[1] = r(14); p.hslSat[3] = r(-40); p.hslSat[5] = r(-34); p.cgShdHue = 32f; p.cgShdSat = if (isJpgMode) 6 else 12 }
            29 -> { p.exposure = r(10); p.contrast = r(8); p.highlights = r(-26); p.shadows = r(30); p.whites = r(6); p.blacks = r(10); p.temp = r(10); p.tint = r(4); p.vibrance = r(2); p.saturation = r(-8); p.grain = if (isJpgMode) 7 else 15; p.hslHue[1] = r(2); p.hslLum[1] = r(12); p.hslHue[3] = r(12); p.hslSat[3] = r(-18); p.hslSat[5] = r(-14); p.cgHiHue = 38f; p.cgHiSat = if (isJpgMode) 7 else 14 }
            30 -> { p.exposure = r(6); p.contrast = r(16); p.highlights = r(-22); p.shadows = r(20); p.whites = r(6); p.blacks = r(4); p.temp = r(20); p.tint = r(2); p.vibrance = r(8); p.saturation = r(2); p.grain = if (isJpgMode) 9 else 20; p.hslHue[0] = r(6); p.hslSat[0] = r(12); p.hslHue[2] = r(-6); p.hslSat[2] = r(10); p.hslSat[5] = r(-18); p.cgShdHue = 36f; p.cgShdSat = if (isJpgMode) 8 else 16; p.cgHiHue = 44f; p.cgHiSat = if (isJpgMode) 10 else 18 }
            31 -> { p.exposure = r(4); p.contrast = r(8); p.highlights = r(-24); p.shadows = r(28); p.whites = r(-6); p.blacks = r(18); p.temp = r(-2); p.tint = r(-6); p.vibrance = r(-8); p.saturation = r(-14); p.grain = if (isJpgMode) 12 else 24; p.hslHue[3] = r(16); p.hslSat[3] = r(-24); p.hslSat[5] = r(-22); p.cgShdHue = 186f; p.cgShdSat = if (isJpgMode) 10 else 18; p.cgHiHue = 40f; p.cgHiSat = if (isJpgMode) 7 else 14 }
            32 -> { p.exposure = r(14); p.contrast = r(-4); p.highlights = r(-30); p.shadows = r(36); p.whites = r(8); p.blacks = r(10); p.temp = r(-8); p.tint = r(-6); p.vibrance = r(-2); p.saturation = r(-12); p.grain = if (isJpgMode) 6 else 14; p.hslHue[3] = r(18); p.hslSat[3] = r(-22); p.hslHue[5] = r(-12); p.hslSat[5] = r(-12); p.hslLum[1] = r(14); p.cgShdHue = 196f; p.cgShdSat = if (isJpgMode) 8 else 14 }
            33 -> { p.exposure = r(-2); p.contrast = r(24); p.highlights = r(-22); p.shadows = r(18); p.whites = r(8); p.blacks = r(-16); p.temp = r(-2); p.vibrance = r(-8); p.saturation = r(-12); p.clarity = r(20); p.dehaze = r(10); p.vignette = r(-16); p.grain = if (isJpgMode) 9 else 18; p.hslSat[3] = r(-34); p.hslSat[5] = r(-18); p.sharpness = if (isJpgMode) 12 else 28 }
            34 -> { p.exposure = r(10); p.contrast = r(16); p.highlights = r(-24); p.shadows = r(30); p.whites = r(14); p.blacks = r(-8); p.temp = r(2); p.vibrance = r(14); p.clarity = r(12); p.dehaze = r(6); p.hslLum[1] = r(12); p.hslSat[1] = r(-4); p.hslSat[3] = r(-10); p.hslSat[5] = r(10); p.sharpness = if (isJpgMode) 12 else 26 }
            35 -> { p.exposure = r(12); p.contrast = r(14); p.highlights = r(-22); p.shadows = r(28); p.whites = r(16); p.blacks = r(-4); p.temp = r(2); p.vibrance = r(18); p.clarity = r(10); p.hslSat[5] = r(18); p.hslSat[3] = r(8); p.hslLum[1] = r(10); p.sharpness = if (isJpgMode) 10 else 24 }
            36 -> { p.exposure = r(-12); p.contrast = r(22); p.highlights = r(-30); p.shadows = r(14); p.whites = r(-6); p.blacks = r(-16); p.temp = r(-8); p.vibrance = r(-16); p.saturation = r(-24); p.clarity = r(18); p.vignette = r(-20); p.hslSat[3] = r(-42); p.hslSat[5] = r(-26); p.cgShdHue = 212f; p.cgShdSat = if (isJpgMode) 8 else 16 }
            37 -> { p.exposure = r(-10); p.contrast = r(26); p.highlights = r(-22); p.shadows = r(10); p.whites = r(10); p.blacks = r(-24); p.temp = r(4); p.vibrance = r(-14); p.saturation = r(-20); p.clarity = r(14); p.vignette = r(-22); p.hslSat[1] = r(-4); p.hslLum[1] = r(10); p.hslSat[3] = r(-46); p.hslSat[5] = r(-38); p.sharpness = if (isJpgMode) 10 else 22 }
        }
    }
}

object PhotoEngine {
    private fun clamp255(v: Float): Int = max(0, min(255, v.roundToInt()))

    private fun isCurveActive(pts: List<PointF>): Boolean {
        return pts.size > 2 || abs(pts.first().y - 0f) > 0.01f || abs(pts.last().y - 1f) > 0.01f
    }

    private fun buildCurveLut(points: List<PointF>): IntArray {
        val lut = IntArray(256)
        val sorted = points.sortedBy { it.x }.ifEmpty { listOf(PointF(0f, 0f), PointF(1f, 1f)) }
        for (i in 0..255) {
            val x = i / 255f
            if (x <= sorted.first().x) lut[i] = clamp255(sorted.first().y * 255f)
            else if (x >= sorted.last().x) lut[i] = clamp255(sorted.last().y * 255f)
            else {
                var idx = 0
                while (idx < sorted.size - 2 && x > sorted[idx + 1].x) idx++
                val p1 = sorted[idx]; val p2 = sorted[idx + 1]
                val t = if (p2.x - p1.x > 0.0001f) (x - p1.x) / (p2.x - p1.x) else 0f
                val p0 = if (idx > 0) sorted[idx - 1] else p1
                val p3 = if (idx + 2 < sorted.size) sorted[idx + 2] else p2
                val t2 = t * t; val t3 = t2 * t
                val y = 0.5f * ((2f * p1.y) + (-p0.y + p2.y) * t + (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 + (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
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

    private val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
    private val pool = Executors.newFixedThreadPool(workerCount)

    private fun applyGeometryAndCrop(source: Bitmap, p: EditParams): Bitmap {
        var cur = if (p.rotationDeg % 360f != 0f || p.flipH || p.flipV) {
            val m = Matrix()
            if (p.rotationDeg % 360f != 0f) m.postRotate(p.rotationDeg)
            if (p.flipH || p.flipV) m.postScale(if (p.flipH) -1f else 1f, if (p.flipV) -1f else 1f)
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        } else source

        val hasGeo = abs(p.straightenDeg) > 0.05f || p.geoVert != 0 || p.geoHoriz != 0 || p.geoScale != 100 || p.geoDistort != 0
        if (hasGeo) {
            val w = cur.width.toFloat()
            val h = cur.height.toFloat()
            val out = Bitmap.createBitmap(cur.width, cur.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.BLACK)
            val m = Matrix()
            if (p.geoVert != 0 || p.geoHoriz != 0 || p.geoDistort != 0) {
                val dv = (p.geoVert / 100f) * w * 0.22f
                val dh = (p.geoHoriz / 100f) * h * 0.22f
                val dd = (p.geoDistort / 100f) * min(w, h) * 0.12f
                val srcPts = floatArrayOf(0f, 0f, w, 0f, 0f, h, w, h)
                val dstPts = floatArrayOf(
                    max(0f, dv) - dd, max(0f, dh) - dd,
                    w - max(0f, dv) + dd, max(0f, -dh) - dd,
                    max(0f, -dv) - dd, h - max(0f, dh) + dd,
                    w - max(0f, -dv) + dd, h - max(0f, -dh) + dd
                )
                m.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
            }
            val angRad = Math.toRadians(abs(p.straightenDeg).toDouble())
            val autoScale = if (abs(p.straightenDeg) > 0.05f) (cos(angRad) + sin(angRad) * max(w / h, h / w)).toFloat() else 1f
            val totalScale = autoScale * (p.geoScale / 100f)
            if (abs(p.straightenDeg) > 0.05f) m.postRotate(p.straightenDeg, w * 0.5f, h * 0.5f)
            if (abs(totalScale - 1f) > 0.002f) m.postScale(totalScale, totalScale, w * 0.5f, h * 0.5f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(cur, m, paint)
            if (cur != source) cur.recycle()
            cur = out
        }

        val targetRatio = when (p.aspectRatioIdx) {
            1 -> 1f
            2 -> 4f / 5f
            3 -> 9f / 16f
            4 -> 16f / 9f
            5 -> 3f / 2f
            6 -> 4f / 3f
            else -> 0f
        }
        if (targetRatio > 0f) {
            val w = cur.width
            val h = cur.height
            val curRatio = w.toFloat() / h.toFloat()
            val (cw, ch) = if (curRatio > targetRatio) {
                (h * targetRatio).roundToInt().coerceIn(1, w) to h
            } else {
                w to (w / targetRatio).roundToInt().coerceIn(1, h)
            }
            val ox = (w - cw) / 2
            val oy = (h - ch) / 2
            val cropped = Bitmap.createBitmap(cur, ox, oy, cw, ch)
            if (cur != source) cur.recycle()
            cur = cropped
        }

        return if (cur == source) source.copy(Bitmap.Config.ARGB_8888, true)
        else if (!cur.isMutable) cur.copy(Bitmap.Config.ARGB_8888, true).also { cur.recycle() }
        else cur
    }

    fun applyEdits(source: Bitmap, p: EditParams, fastMode: Boolean = false, isCancelled: () -> Boolean = { false }): Bitmap {
        val base = applyGeometryAndCrop(source, p)

        val w = base.width; val h = base.height
        val expMul = 2.0.pow(p.exposure / 65.0).toFloat()
        val conFac = 1f + (p.contrast / 135f) + (p.dehaze / 320f)
        val dehazeOff = -p.dehaze * 0.22f
        val clarAmt = p.clarity / 100f
        val tempShift = p.temp * 0.9f
        val tintShift = p.tint * 0.7f
        val satMul = if (p.bwMode) 0f else (1f + p.saturation / 100f)
        val vibAmt = p.vibrance / 100f
        val hiAmt = p.highlights / 100f; val shAmt = p.shadows / 100f
        val whAmt = p.whites / 100f; val blAmt = p.blacks / 100f
        val vigAmt = -p.vignette / 100f
        val grainAmt = p.grain * 0.65f
        val refSat = p.curveRefineSat / 100f

        val hasRgbCurve = isCurveActive(p.curvePoints)
        val hasRCurve = isCurveActive(p.curveR)
        val hasGCurve = isCurveActive(p.curveG)
        val hasBCurve = isCurveActive(p.curveB)
        val lutRgb = if (hasRgbCurve) buildCurveLut(p.curvePoints) else null
        val lutR = if (hasRCurve) buildCurveLut(p.curveR) else null
        val lutG = if (hasGCurve) buildCurveLut(p.curveG) else null
        val lutB = if (hasBCurve) buildCurveLut(p.curveB) else null

        var hasHsl = false
        for (i in 0..7) {
            if (p.hslHue[i] != 0 || p.hslSat[i] != 0 || p.hslLum[i] != 0) { hasHsl = true; break }
        }
        val hslDH = if (hasHsl && !p.bwMode) FloatArray(360) else null
        val hslDS = if (hasHsl && !p.bwMode) FloatArray(360) else null
        val hslDL = if (hasHsl && !p.bwMode) FloatArray(360) else null
        if (hslDH != null && hslDS != null && hslDL != null) {
            for (deg in 0 until 360) {
                var dh = 0f; var ds = 0f; var dl = 0f
                val hF = deg.toFloat()
                for (ci in 0..7) {
                    var dist = abs(hF - PresetCatalog.HSL_CENTERS[ci])
                    if (dist > 180f) dist = 360f - dist
                    if (dist < 42f) {
                        val wt = 1f - dist / 42f
                        dh += p.hslHue[ci] * 0.35f * wt
                        ds += (p.hslSat[ci] / 100f) * wt
                        dl += (p.hslLum[ci] / 100f) * 0.32f * wt
                    }
                }
                hslDH[deg] = dh; hslDS[deg] = ds; hslDL[deg] = dl
            }
        }
        val hasTone = p.highlights != 0 || p.shadows != 0 || p.whites != 0 || p.blacks != 0
        val hasClar = abs(clarAmt) > 0.01f
        val hasCurves = lutRgb != null || lutR != null || lutG != null || lutB != null
        val shRgb = hueToRgb(p.cgShdHue); val mdRgb = hueToRgb(p.cgMidHue); val hiRgb = hueToRgb(p.cgHiHue)
        val shS = p.cgShdSat / 180f; val mdS = p.cgMidSat / 180f; val hiS = p.cgHiSat / 180f
        val hasCg = shS > 0.001f || mdS > 0.001f || hiS > 0.001f || p.cgShdLum != 0 || p.cgMidLum != 0 || p.cgHiLum != 0
        val hasSatVib = p.bwMode || p.saturation != 0 || p.vibrance != 0
        val hasVig = abs(vigAmt) > 0.01f
        val hasGrain = grainAmt > 0.5f
        val hasPixelWork = p.exposure != 0 || p.contrast != 0 || p.dehaze != 0 || p.temp != 0 || p.tint != 0 ||
            hasTone || hasClar || hasCurves || hasHsl || hasCg || hasSatVib || hasVig || hasGrain ||
            p.nrLuma > 3 || p.nrColor > 3 || p.sharpness > 2

        if (!hasPixelWork) {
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

        val px = IntArray(w * h)
        base.getPixels(px, 0, w, 0, 0, w, h)
        val balShift = p.cgBalance / 200f
        val cx = w * 0.5f; val cy = h * 0.5f
        val maxD = sqrt(cx * cx + cy * cy).coerceAtLeast(1f)

        val chunks = if (h >= 120) workerCount else 1
        val latch = CountDownLatch(chunks)
        val rowsPerChunk = (h + chunks - 1) / chunks
        for (cIdx in 0 until chunks) {
            val yStart = cIdx * rowsPerChunk
            val yEnd = min(h, yStart + rowsPerChunk)
            pool.execute {
                val rng = Random(42 + cIdx * 997)
                for (y in yStart until yEnd) {
                    if ((y and 15) == 0 && isCancelled()) break
                    val dy = (y - cy) / maxD
                    val rowOff = y * w
                    for (x in 0 until w) {
                        val c = px[rowOff + x]
                        var r = ((c shr 16) and 0xFF) * expMul
                        var g = ((c shr 8) and 0xFF) * expMul
                        var b = (c and 0xFF) * expMul

                        r += tempShift + tintShift * 0.3f + dehazeOff
                        g -= tintShift * 0.5f - dehazeOff
                        b -= tempShift - tintShift * 0.3f - dehazeOff
                        if (conFac != 1f) {
                            r = (r - 128f) * conFac + 128f
                            g = (g - 128f) * conFac + 128f
                            b = (b - 128f) * conFac + 128f
                        }

                        if (hasTone || hasClar) {
                            val lum = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f
                            if (hasTone) {
                                val shMask = (1f - lum) * (1f - lum)
                                val hiMask = lum * lum
                                val toneDelta = (shAmt * 42f * shMask) + (hiAmt * 42f * hiMask) + (whAmt * 24f * hiMask * lum) + (blAmt * 28f * shMask * (1f - lum))
                                r += toneDelta; g += toneDelta; b += toneDelta
                            }
                            if (hasClar) {
                                val midW = (1f - abs(lum - 0.5f) * 2f).coerceIn(0f, 1f)
                                val cf = 1f + clarAmt * 0.28f * midW
                                r = (r - 128f) * cf + 128f
                                g = (g - 128f) * cf + 128f
                                b = (b - 128f) * cf + 128f
                            }
                        }

                        if (hasCurves) {
                            var cr = if (lutRgb != null) lutRgb[clamp255(r)].toFloat() else r
                            var cg = if (lutRgb != null) lutRgb[clamp255(g)].toFloat() else g
                            var cb = if (lutRgb != null) lutRgb[clamp255(b)].toFloat() else b
                            if (lutR != null) cr = lutR[clamp255(cr)].toFloat()
                            if (lutG != null) cg = lutG[clamp255(cg)].toFloat()
                            if (lutB != null) cb = lutB[clamp255(cb)].toFloat()
                            val cLum = 0.299f * cr + 0.587f * cg + 0.114f * cb
                            r = cLum + (cr - cLum) * refSat
                            g = cLum + (cg - cLum) * refSat
                            b = cLum + (cb - cLum) * refSat
                        }

                        if (hslDH != null && hslDS != null && hslDL != null) {
                            val rn = r.coerceIn(0f, 255f) * 0.003921569f
                            val gn = g.coerceIn(0f, 255f) * 0.003921569f
                            val bn = b.coerceIn(0f, 255f) * 0.003921569f
                            val cMax = max(rn, max(gn, bn))
                            val cMin = min(rn, min(gn, bn))
                            val delta = cMax - cMin
                            if (delta > 0.0005f) {
                                var hDeg = when (cMax) {
                                    rn -> 60f * (((gn - bn) / delta) % 6f)
                                    gn -> 60f * (((bn - rn) / delta) + 2f)
                                    else -> 60f * (((rn - gn) / delta) + 4f)
                                }
                                if (hDeg < 0f) hDeg += 360f
                                val hIdx = hDeg.toInt().coerceIn(0, 359)
                                val dH = hslDH[hIdx]; val dS = hslDS[hIdx]; val dL = hslDL[hIdx]
                                if (dH != 0f || dS != 0f || dL != 0f) {
                                    hDeg = (hDeg + dH + 360f) % 360f
                                    val sVal = ((delta / cMax) * (1f + dS)).coerceIn(0f, 1f)
                                    val vVal = (cMax + dL).coerceIn(0f, 1f)
                                    val cC = vVal * sVal
                                    val xC = cC * (1f - abs((hDeg / 60f) % 2f - 1f))
                                    val mC = vVal - cC
                                    val rr: Float; val gg: Float; val bb: Float
                                    when ((hDeg / 60f).toInt() % 6) {
                                        0 -> { rr = cC; gg = xC; bb = 0f }
                                        1 -> { rr = xC; gg = cC; bb = 0f }
                                        2 -> { rr = 0f; gg = cC; bb = xC }
                                        3 -> { rr = 0f; gg = xC; bb = cC }
                                        4 -> { rr = xC; gg = 0f; bb = cC }
                                        else -> { rr = cC; gg = 0f; bb = xC }
                                    }
                                    r = (rr + mC) * 255f
                                    g = (gg + mC) * 255f
                                    b = (bb + mC) * 255f
                                }
                            }
                        }

                        if (hasCg) {
                            val l = ((0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f - balShift).coerceIn(0f, 1f)
                            val ws = (1f - l).coerceIn(0f, 1f)
                            val wm = (1f - abs(l - 0.5f) * 2f).coerceIn(0f, 1f)
                            val wh = l.coerceIn(0f, 1f)
                            val lumAdj = (p.cgShdLum * ws + p.cgMidLum * wm + p.cgHiLum * wh) * 0.35f
                            r += lumAdj + (shRgb[0] - 0.5f) * ws * shS * 48f + (mdRgb[0] - 0.5f) * wm * mdS * 42f + (hiRgb[0] - 0.5f) * wh * hiS * 48f
                            g += lumAdj + (shRgb[1] - 0.5f) * ws * shS * 48f + (mdRgb[1] - 0.5f) * wm * mdS * 42f + (hiRgb[1] - 0.5f) * wh * hiS * 48f
                            b += lumAdj + (shRgb[2] - 0.5f) * ws * shS * 48f + (mdRgb[2] - 0.5f) * wm * mdS * 42f + (hiRgb[2] - 0.5f) * wh * hiS * 48f
                        }

                        if (hasSatVib) {
                            val gray = 0.299f * r + 0.587f * g + 0.114f * b
                            val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
                            val curSat = if (mx > 1f) (mx - mn) / mx else 0f
                            val effSat = (satMul + vibAmt * (1f - curSat)).coerceAtLeast(0f)
                            r = gray + (r - gray) * effSat
                            g = gray + (g - gray) * effSat
                            b = gray + (b - gray) * effSat
                        }

                        if (hasVig) {
                            val dx = (x - cx) / maxD
                            val vf = (1f - vigAmt * (dx * dx + dy * dy).coerceIn(0f, 1.5f) * 0.65f).coerceIn(0.2f, 1.5f)
                            r *= vf; g *= vf; b *= vf
                        }
                        if (hasGrain) {
                            val n = (rng.nextFloat() - 0.5f) * grainAmt
                            r += n; g += n; b += n
                        }

                        px[rowOff + x] = (0xFF shl 24) or (clamp255(r) shl 16) or (clamp255(g) shl 8) or clamp255(b)
                    }
                }
                latch.countDown()
            }
        }
        latch.await()

        // Fast NR Luma / Color smoothing pass (skipped on fast drag pass)
        if (!fastMode && !isCancelled() && (p.nrLuma > 3 || p.nrColor > 3)) {
            val lStr = (p.nrLuma / 100f) * 0.35f
            val cStr = (p.nrColor / 100f) * 0.45f
            val copy = px.copyOf()
            for (y in 1 until h - 1) {
                val off = y * w
                for (x in 1 until w - 1) {
                    val idx = off + x
                    val c = copy[idx]
                    val cr = (c shr 16) and 0xFF; val cg = (c shr 8) and 0xFF; val cb = c and 0xFF
                    val l = copy[idx - 1]; val ri = copy[idx + 1]; val u = copy[idx - w]; val d = copy[idx + w]
                    val ar = (((l shr 16) and 0xFF) + ((ri shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) * 0.25f
                    val ag = (((l shr 8) and 0xFF) + ((ri shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) * 0.25f
                    val ab = ((l and 0xFF) + (ri and 0xFF) + (u and 0xFF) + (d and 0xFF)) * 0.25f
                    val lumC = 0.299f * cr + 0.587f * cg + 0.114f * cb
                    val lumA = 0.299f * ar + 0.587f * ag + 0.114f * ab
                    val outLum = lumC + (lumA - lumC) * lStr
                    val dr = (cr - lumC) + ((ar - lumA) - (cr - lumC)) * cStr
                    val dg = (cg - lumC) + ((ag - lumA) - (cg - lumC)) * cStr
                    val db = (cb - lumC) + ((ab - lumA) - (cb - lumC)) * cStr
                    px[idx] = (0xFF shl 24) or (clamp255(outLum + dr) shl 16) or (clamp255(outLum + dg) shl 8) or clamp255(outLum + db)
                }
            }
        }

        // Sharpness pass (skipped on fast drag pass)
        if (!fastMode && !isCancelled() && p.sharpness > 2) {
            val sAmt = (p.sharpness / 100f) * 0.65f
            val copy = px.copyOf()
            for (y in 1 until h - 1) {
                val off = y * w
                for (x in 1 until w - 1) {
                    val idx = off + x
                    val c = copy[idx]
                    val cr = (c shr 16) and 0xFF; val cg = (c shr 8) and 0xFF; val cb = c and 0xFF
                    val l = copy[idx - 1]; val ri = copy[idx + 1]; val u = copy[idx - w]; val d = copy[idx + w]
                    val ar = (((l shr 16) and 0xFF) + ((ri shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) * 0.25f
                    val ag = (((l shr 8) and 0xFF) + ((ri shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) * 0.25f
                    val ab = ((l and 0xFF) + (ri and 0xFF) + (u and 0xFF) + (d and 0xFF)) * 0.25f
                    px[idx] = (0xFF shl 24) or (clamp255(cr + (cr - ar) * sAmt) shl 16) or (clamp255(cg + (cg - ag) * sAmt) shl 8) or clamp255(cb + (cb - ab) * sAmt)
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
        val sw = min(320, bmp.width)
        val sh = max(1, (bmp.height * (sw.toFloat() / bmp.width)).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp, sw, sh, true)
        val px = IntArray(sw * sh)
        small.getPixels(px, 0, sw, 0, 0, sw, sh)
        if (small != bmp) small.recycle()
        val lum = DoubleArray(sw * sh) { i ->
            val c = px[i]
            0.299 * ((c shr 16) and 0xFF) + 0.587 * ((c shr 8) and 0xFF) + 0.114 * (c and 0xFF)
        }
        fun regionVar(x0: Int, y0: Int, x1: Int, y1: Int): Double {
            val sx0 = max(1, x0); val sy0 = max(1, y0)
            val sx1 = min(sw - 1, x1); val sy1 = min(sh - 1, y1)
            if (sx1 <= sx0 || sy1 <= sy0) return 0.0
            var s = 0.0; var sq = 0.0; var n = 0
            for (y in sy0 until sy1) {
                val off = y * sw
                for (x in sx0 until sx1) {
                    val lap = 4.0 * lum[off + x] - lum[off + x - 1] - lum[off + x + 1] - lum[off + x - sw] - lum[off + x + sw]
                    s += lap; sq += lap * lap; n++
                }
            }
            if (n == 0) return 0.0
            val m = s / n
            return max(0.0, (sq / n) - m * m)
        }
        // Center-weighted subject focus + 3x3 top-region check (prevents sharp bokeh portraits from being flagged as blur)
        val centerScore = regionVar((sw * 0.22).toInt(), (sh * 0.20).toInt(), (sw * 0.78).toInt(), (sh * 0.80).toInt())
        val tiles = DoubleArray(9)
        var tIdx = 0
        for (ry in 0..2) {
            for (rx in 0..2) {
                tiles[tIdx++] = regionVar(rx * sw / 3, ry * sh / 3, (rx + 1) * sw / 3, (ry + 1) * sh / 3)
            }
        }
        tiles.sortDescending()
        val top3Avg = (tiles[0] + tiles[1] + tiles[2]) / 3.0
        return max(centerScore, top3Avg * 0.85)
    }
}

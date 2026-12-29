package com.angleshootmedia.pemisahfoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

object EditorStore {
    private const val STATE_FILE = "ed_state.json"

    fun libraryDir(context: Context): File {
        val d = File(context.filesDir, "ed_library")
        if (!d.exists()) d.mkdirs()
        return d
    }

    /**
     * Copies imported photo into persistent app-private storage so photos NEVER disappear
     * after closing or restarting the app (temporary content:// picker URIs expire).
     */
    fun importToPersistentUri(context: Context, src: Uri): Uri? {
        return try {
            val outFile = File(libraryDir(context), "ed_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(src)?.use { inp ->
                outFile.outputStream().use { out -> inp.copyTo(out) }
            } ?: return null
            Uri.fromFile(outFile)
        } catch (_: Exception) {
            null
        }
    }

    fun paramsToJson(p: EditParams): JSONObject = JSONObject().apply {
        put("exposure", p.exposure); put("contrast", p.contrast)
        put("highlights", p.highlights); put("shadows", p.shadows)
        put("whites", p.whites); put("blacks", p.blacks)
        put("temp", p.temp); put("tint", p.tint)
        put("vibrance", p.vibrance); put("saturation", p.saturation)
        put("clarity", p.clarity); put("dehaze", p.dehaze)
        put("vignette", p.vignette); put("grain", p.grain)
        put("sharpness", p.sharpness); put("nrLuma", p.nrLuma); put("nrColor", p.nrColor)
        put("bwMode", p.bwMode)
        put("hslHue", JSONArray(p.hslHue.toList()))
        put("hslSat", JSONArray(p.hslSat.toList()))
        put("hslLum", JSONArray(p.hslLum.toList()))
        put("curveRgb", pointsToJson(p.curvePoints))
        put("curveR", pointsToJson(p.curveR))
        put("curveG", pointsToJson(p.curveG))
        put("curveB", pointsToJson(p.curveB))
        put("curveRefineSat", p.curveRefineSat)
        put("cgMidHue", p.cgMidHue.toDouble()); put("cgMidSat", p.cgMidSat); put("cgMidLum", p.cgMidLum)
        put("cgShdHue", p.cgShdHue.toDouble()); put("cgShdSat", p.cgShdSat); put("cgShdLum", p.cgShdLum)
        put("cgHiHue", p.cgHiHue.toDouble()); put("cgHiSat", p.cgHiSat); put("cgHiLum", p.cgHiLum)
        put("cgBlending", p.cgBlending); put("cgBalance", p.cgBalance)
        put("rotationDeg", p.rotationDeg.toDouble()); put("aspectRatioIdx", p.aspectRatioIdx)
        put("straightenDeg", p.straightenDeg.toDouble()); put("flipH", p.flipH); put("flipV", p.flipV)
        put("geoVert", p.geoVert); put("geoHoriz", p.geoHoriz); put("geoScale", p.geoScale); put("geoDistort", p.geoDistort)
        put("watermarkText", p.watermarkText)
    }

    fun paramsFromJson(o: JSONObject): EditParams {
        val p = EditParams()
        p.exposure = o.optInt("exposure"); p.contrast = o.optInt("contrast")
        p.highlights = o.optInt("highlights"); p.shadows = o.optInt("shadows")
        p.whites = o.optInt("whites"); p.blacks = o.optInt("blacks")
        p.temp = o.optInt("temp"); p.tint = o.optInt("tint")
        p.vibrance = o.optInt("vibrance"); p.saturation = o.optInt("saturation")
        p.clarity = o.optInt("clarity"); p.dehaze = o.optInt("dehaze")
        p.vignette = o.optInt("vignette"); p.grain = o.optInt("grain")
        p.sharpness = o.optInt("sharpness"); p.nrLuma = o.optInt("nrLuma"); p.nrColor = o.optInt("nrColor")
        p.bwMode = o.optBoolean("bwMode", false)
        readIntArr(o.optJSONArray("hslHue"), p.hslHue)
        readIntArr(o.optJSONArray("hslSat"), p.hslSat)
        readIntArr(o.optJSONArray("hslLum"), p.hslLum)
        p.curvePoints = jsonToPoints(o.optJSONArray("curveRgb"))
        p.curveR = jsonToPoints(o.optJSONArray("curveR"))
        p.curveG = jsonToPoints(o.optJSONArray("curveG"))
        p.curveB = jsonToPoints(o.optJSONArray("curveB"))
        p.curveRefineSat = o.optInt("curveRefineSat", 100)
        p.cgMidHue = o.optDouble("cgMidHue", 0.0).toFloat(); p.cgMidSat = o.optInt("cgMidSat"); p.cgMidLum = o.optInt("cgMidLum")
        p.cgShdHue = o.optDouble("cgShdHue", 0.0).toFloat(); p.cgShdSat = o.optInt("cgShdSat"); p.cgShdLum = o.optInt("cgShdLum")
        p.cgHiHue = o.optDouble("cgHiHue", 0.0).toFloat(); p.cgHiSat = o.optInt("cgHiSat"); p.cgHiLum = o.optInt("cgHiLum")
        p.cgBlending = o.optInt("cgBlending", 50); p.cgBalance = o.optInt("cgBalance", 0)
        p.rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat()
        p.aspectRatioIdx = o.optInt("aspectRatioIdx", 0)
        p.straightenDeg = o.optDouble("straightenDeg", 0.0).toFloat()
        p.flipH = o.optBoolean("flipH", false); p.flipV = o.optBoolean("flipV", false)
        p.geoVert = o.optInt("geoVert", 0); p.geoHoriz = o.optInt("geoHoriz", 0)
        p.geoScale = o.optInt("geoScale", 100); p.geoDistort = o.optInt("geoDistort", 0)
        p.watermarkText = o.optString("watermarkText", "")
        return p
    }

    private fun pointsToJson(pts: List<PointF>): JSONArray = JSONArray().apply {
        for (pt in pts) put(JSONObject().put("x", pt.x.toDouble()).put("y", pt.y.toDouble()))
    }

    private fun jsonToPoints(arr: JSONArray?): MutableList<PointF> {
        if (arr == null || arr.length() < 2) return mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
        val out = mutableListOf<PointF>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(PointF(o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat()))
        }
        return if (out.size >= 2) out else mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
    }

    private fun readIntArr(arr: JSONArray?, target: IntArray) {
        if (arr == null) return
        for (i in 0 until min(arr.length(), target.size)) target[i] = arr.optInt(i, 0)
    }

    fun saveState(
        context: Context,
        library: List<Uri>,
        edited: Set<Uri>,
        deleted: Set<Uri>,
        blurScores: Map<Uri, Double>,
        paramsMap: Map<Uri, EditParams>
    ) {
        try {
            val root = JSONObject()
            root.put("library", JSONArray(library.map { it.toString() }))
            root.put("edited", JSONArray(edited.map { it.toString() }))
            root.put("deleted", JSONArray(deleted.map { it.toString() }))
            val blurs = JSONObject()
            for ((u, sc) in blurScores) blurs.put(u.toString(), sc)
            root.put("blurScores", blurs)
            val pm = JSONObject()
            for ((u, p) in paramsMap) pm.put(u.toString(), paramsToJson(p))
            root.put("params", pm)
            File(context.filesDir, STATE_FILE).writeText(root.toString(), Charsets.UTF_8)
        } catch (_: Exception) {}
    }

    data class LoadedState(
        val library: List<Uri>,
        val edited: Set<Uri>,
        val deleted: Set<Uri>,
        val blurScores: Map<Uri, Double>,
        val paramsMap: Map<Uri, EditParams>
    )

    fun loadState(context: Context): LoadedState {
        val f = File(context.filesDir, STATE_FILE)
        if (!f.exists()) return LoadedState(emptyList(), emptySet(), emptySet(), emptyMap(), emptyMap())
        return try {
            val root = JSONObject(f.readText(Charsets.UTF_8))
            val lib = mutableListOf<Uri>()
            val arrL = root.optJSONArray("library") ?: JSONArray()
            for (i in 0 until arrL.length()) {
                val u = Uri.parse(arrL.optString(i))
                // Only keep file:// entries that still exist on disk
                if (u.scheme == "file" && u.path?.let { File(it).exists() } == true) lib.add(u)
            }
            val validSet = lib.toSet()
            val edited = mutableSetOf<Uri>()
            val arrE = root.optJSONArray("edited") ?: JSONArray()
            for (i in 0 until arrE.length()) {
                val u = Uri.parse(arrE.optString(i))
                if (validSet.contains(u)) edited.add(u)
            }
            val deleted = mutableSetOf<Uri>()
            val arrD = root.optJSONArray("deleted") ?: JSONArray()
            for (i in 0 until arrD.length()) {
                val u = Uri.parse(arrD.optString(i))
                if (validSet.contains(u)) deleted.add(u)
            }
            val blurs = mutableMapOf<Uri, Double>()
            val oB = root.optJSONObject("blurScores")
            if (oB != null) {
                val it = oB.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val u = Uri.parse(k)
                    if (validSet.contains(u)) blurs[u] = oB.optDouble(k, 999.0)
                }
            }
            val pMap = mutableMapOf<Uri, EditParams>()
            val oP = root.optJSONObject("params")
            if (oP != null) {
                val it = oP.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val u = Uri.parse(k)
                    val po = oP.optJSONObject(k)
                    if (validSet.contains(u) && po != null) pMap[u] = paramsFromJson(po)
                }
            }
            LoadedState(lib, edited, deleted, blurs, pMap)
        } catch (_: Exception) {
            LoadedState(emptyList(), emptySet(), emptySet(), emptyMap(), emptyMap())
        }
    }

    /**
     * Fast offline local object/spot removal (multi-pass boundary diffusion inpainting).
     * Works 100% offline with zero API key required.
     */
    fun localInpaint(src: Bitmap, mask: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val scaledMask = if (mask.width != w || mask.height != h) Bitmap.createScaledBitmap(mask, w, h, true) else mask
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(w * h)
        val mpx = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        scaledMask.getPixels(mpx, 0, w, 0, 0, w, h)

        val isMasked = BooleanArray(w * h) { i -> ((mpx[i] ushr 24) and 0xFF) > 60 }
        val rBuf = FloatArray(w * h) { ((px[it] shr 16) and 0xFF).toFloat() }
        val gBuf = FloatArray(w * h) { ((px[it] shr 8) and 0xFF).toFloat() }
        val bBuf = FloatArray(w * h) { (px[it] and 0xFF).toFloat() }

        // Multi-pass harmonic diffusion from unmasked neighbors inward
        for (pass in 0 until 24) {
            var changed = false
            for (y in 1 until h - 1) {
                val off = y * w
                for (x in 1 until w - 1) {
                    val idx = off + x
                    if (!isMasked[idx]) continue
                    var sr = 0f; var sg = 0f; var sb = 0f; var cnt = 0
                    val nb = intArrayOf(idx - 1, idx + 1, idx - w, idx + w, idx - w - 1, idx - w + 1, idx + w - 1, idx + w + 1)
                    for (n in nb) {
                        if (!isMasked[n] || pass > 0) {
                            val wt = if (!isMasked[n]) 2f else 1f
                            sr += rBuf[n] * wt; sg += gBuf[n] * wt; sb += bBuf[n] * wt; cnt += wt.toInt()
                        }
                    }
                    if (cnt > 0) {
                        rBuf[idx] = sr / cnt; gBuf[idx] = sg / cnt; bBuf[idx] = sb / cnt
                        changed = true
                    }
                }
            }
            if (!changed) break
        }

        for (i in px.indices) {
            if (isMasked[i]) {
                val r = max(0, min(255, rBuf[i].toInt()))
                val g = max(0, min(255, gBuf[i].toInt()))
                val b = max(0, min(255, bBuf[i].toInt()))
                px[i] = Color.rgb(r, g, b)
            }
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        if (scaledMask != mask) scaledMask.recycle()
        return out
    }

    /**
     * Applies selective Mask adjustment (exposure & warmth) strictly inside painted mask strokes.
     */
    fun applySelectiveMask(src: Bitmap, mask: Bitmap, expAdj: Int, warmAdj: Int): Bitmap {
        val w = src.width; val h = src.height
        val scaledMask = if (mask.width != w || mask.height != h) Bitmap.createScaledBitmap(mask, w, h, true) else mask
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(w * h); val mpx = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        scaledMask.getPixels(mpx, 0, w, 0, 0, w, h)
        val expDelta = expAdj * 1.15f
        val wDelta = warmAdj * 0.75f
        for (i in px.indices) {
            val a = ((mpx[i] ushr 24) and 0xFF) / 255f
            if (a < 0.05f) continue
            val c = px[i]
            val r = max(0, min(255, (((c shr 16) and 0xFF) + (expDelta + wDelta) * a).toInt()))
            val g = max(0, min(255, (((c shr 8) and 0xFF) + expDelta * a).toInt()))
            val b = max(0, min(255, ((c and 0xFF) + (expDelta - wDelta) * a).toInt()))
            px[i] = Color.rgb(r, g, b)
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        if (scaledMask != mask) scaledMask.recycle()
        return out
    }

    /**
     * Calls Clipdrop Cleanup API (BYOK) using the user's saved API key.
     */
    fun callClipdropCleanup(src: Bitmap, maskBw: Bitmap, apiKey: String): Bitmap? {
        val imgBytes = ByteArrayOutputStream().apply { src.compress(Bitmap.CompressFormat.JPEG, 92, this) }.toByteArray()
        val mBytes = ByteArrayOutputStream().apply { maskBw.compress(Bitmap.CompressFormat.PNG, 100, this) }.toByteArray()
        val boundary = "----ASMediaBoundary${System.currentTimeMillis()}"
        val conn = (URL("https://clipdrop-api.co/cleanup/v1").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20000
            readTimeout = 45000
            setRequestProperty("x-api-key", apiKey)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        conn.outputStream.use { out ->
            fun writePart(name: String, filename: String, mime: String, data: ByteArray) {
                out.write("--$boundary\r\n".toByteArray())
                out.write("Content-Disposition: form-data; name=\"$name\"; filename=\"$filename\"\r\n".toByteArray())
                out.write("Content-Type: $mime\r\n\r\n".toByteArray())
                out.write(data)
                out.write("\r\n".toByteArray())
            }
            writePart("image_file", "image.jpg", "image/jpeg", imgBytes)
            writePart("mask_file", "mask.png", "image/png", mBytes)
            out.write("--$boundary--\r\n".toByteArray())
            out.flush()
        }
        return if (conn.responseCode in 200..299) {
            val res = conn.inputStream.use { it.readBytes() }
            android.graphics.BitmapFactory.decodeByteArray(res, 0, res.size)
        } else null
    }
}

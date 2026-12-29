package com.angleshootmedia.pemisahfoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.sin
import kotlin.math.pow
import kotlin.math.cos
import kotlin.math.abs

data class MaskAdjust(
    var exposure: Int = 0,
    var contrast: Int = 0,
    var highlights: Int = 0,
    var shadows: Int = 0,
    var temp: Int = 0,
    var tint: Int = 0,
    var saturation: Int = 0
) {
    fun isActive(): Boolean = exposure != 0 || contrast != 0 || highlights != 0 || shadows != 0 || temp != 0 || tint != 0 || saturation != 0
    fun reset() { exposure = 0; contrast = 0; highlights = 0; shadows = 0; temp = 0; tint = 0; saturation = 0 }
    fun copyState() = MaskAdjust(exposure, contrast, highlights, shadows, temp, tint, saturation)
}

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
    fun queryUriDisplayName(context: Context, src: Uri): String {
        if (src.scheme == "file") {
            val raw = src.path?.let { File(it).name } ?: ""
            if (raw.isNotBlank()) return raw
        }
        try {
            context.contentResolver.query(src, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val n = c.getString(idx)
                        if (!n.isNullOrBlank()) return n
                    }
                }
            }
        } catch (_: Exception) {}
        val seg = src.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: ""
        return seg.ifBlank { "IMG_${System.currentTimeMillis()}.jpg" }
    }

    fun extractOriginalFileName(context: Context, uri: Uri): String {
        val raw = queryUriDisplayName(context, uri)
        val sep = raw.indexOf("__")
        return if (sep in 1..20 && sep + 2 < raw.length) raw.substring(sep + 2) else raw
    }

    fun importToPersistentUri(context: Context, src: Uri): Uri? {
        return try {
            val rawName = queryUriDisplayName(context, src)
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "IMG_${System.currentTimeMillis()}.jpg" }
            val shortId = UUID.randomUUID().toString().substring(0, 8)
            val finalName = if (rawName.contains('.')) "${shortId}__${rawName}" else "${shortId}__${rawName}.jpg"
            val outFile = File(libraryDir(context), finalName)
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
     * Professional offline object/spot removal engine:
     * mode 0 = Hapus (Exemplar Patch-Match Texture Synthesis + Seamless Boundary Blend)
     * mode 1 = Healing (High-Frequency Texture Transfer + Seamless Illumination Match)
     * mode 2 = Kloning (Smart Adjacent Clean-Patch Clone with Feathered Edge)
     */
    fun localInpaint(src: Bitmap, mask: Bitmap): Bitmap = proInpaint(src, mask, 0)

    fun proInpaint(src: Bitmap, mask: Bitmap, mode: Int): Bitmap {
        val w = src.width; val h = src.height
        val scaledMask = if (mask.width != w || mask.height != h) Bitmap.createScaledBitmap(mask, w, h, true) else mask
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(w * h)
        val mpx = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        scaledMask.getPixels(mpx, 0, w, 0, 0, w, h)
        if (scaledMask != mask) scaledMask.recycle()

        // Build binary mask & find bounding box
        val rawMask = BooleanArray(w * h)
        var minX = w; var maxX = -1; var minY = h; var maxY = -1
        for (y in 0 until h) {
            val off = y * w
            for (x in 0 until w) {
                val a = (mpx[off + x] ushr 24) and 0xFF
                if (a > 36) {
                    rawMask[off + x] = true
                    if (x < minX) minX = x; if (x > maxX) maxX = x
                    if (y < minY) minY = y; if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return out

        // Dilate mask by 3px so object edge halo is completely covered
        val origMask = BooleanArray(w * h)
        val padD = 3
        val dMinX = max(1, minX - padD); val dMaxX = min(w - 2, maxX + padD)
        val dMinY = max(1, minY - padD); val dMaxY = min(h - 2, maxY + padD)
        for (y in dMinY..dMaxY) {
            val off = y * w
            for (x in dMinX..dMaxX) {
                var hit = false
                var dy = -padD
                while (dy <= padD && !hit) {
                    val yy = y + dy
                    if (yy in 0 until h) {
                        val o2 = yy * w
                        var dx = -padD
                        while (dx <= padD) {
                            val xx = x + dx
                            if (xx in 0 until w && rawMask[o2 + xx]) { hit = true; break }
                            dx++
                        }
                    }
                    dy++
                }
                origMask[off + x] = hit
            }
        }

        val bw = dMaxX - dMinX + 1
        val bh = dMaxY - dMinY + 1

        if (mode == 2) {
            // Mode 2: Kloning — find cleanest adjacent unmasked region with closest border color
            val origPx = px.copyOf()
            var borderR = 0L; var borderG = 0L; var borderB = 0L; var bCnt = 0L
            for (y in dMinY..dMaxY) {
                for (x in dMinX..dMaxX) {
                    val idx = y * w + x
                    if (!origMask[idx]) continue
                    for (nb in intArrayOf(idx - 1, idx + 1, idx - w, idx + w)) {
                        if (nb in 0 until w * h && !origMask[nb]) {
                            val c = origPx[nb]
                            borderR += (c shr 16) and 0xFF; borderG += (c shr 8) and 0xFF; borderB += c and 0xFF
                            bCnt++
                        }
                    }
                }
            }
            val avgR = if (bCnt > 0) (borderR / bCnt).toInt() else 128
            val avgG = if (bCnt > 0) (borderG / bCnt).toInt() else 128
            val avgB = if (bCnt > 0) (borderB / bCnt).toInt() else 128

            val candidates = arrayOf(
                Pair(-(bw + 6), 0), Pair(bw + 6, 0),
                Pair(0, -(bh + 6)), Pair(0, bh + 6),
                Pair(-(bw + 6), -(bh + 6)), Pair(bw + 6, -(bh + 6)),
                Pair(-(bw + 6), bh + 6), Pair(bw + 6, bh + 6)
            )
            var bestOx = bw + 6; var bestOy = 0; var bestScore = Long.MAX_VALUE
            for ((ox, oy) in candidates) {
                val sx0 = dMinX + ox; val sy0 = dMinY + oy
                if (sx0 < 2 || sy0 < 2 || sx0 + bw >= w - 2 || sy0 + bh >= h - 2) continue
                var diff = 0L; var cnt = 0L
                var y = dMinY
                while (y <= dMaxY) {
                    var x = dMinX
                    while (x <= dMaxX) {
                        val sIdx = (y + oy) * w + (x + ox)
                        if (!origMask[sIdx]) {
                            val c = origPx[sIdx]
                            diff += abs(((c shr 16) and 0xFF) - avgR) + abs(((c shr 8) and 0xFF) - avgG) + abs((c and 0xFF) - avgB)
                            cnt++
                        }
                        x += 3
                    }
                    y += 3
                }
                if (cnt > 0) {
                    val sc = diff / cnt
                    if (sc < bestScore) { bestScore = sc; bestOx = ox; bestOy = oy }
                }
            }
            for (y in dMinY..dMaxY) {
                val off = y * w
                for (x in dMinX..dMaxX) {
                    val idx = off + x
                    if (!origMask[idx]) continue
                    val sx = (x + bestOx).coerceIn(0, w - 1)
                    val sy = (y + bestOy).coerceIn(0, h - 1)
                    px[idx] = origPx[sy * w + sx]
                }
            }
            featherSeam(px, origPx, origMask, w, h, dMinX, dMaxX, dMinY, dMaxY)
            out.setPixels(px, 0, w, 0, 0, w, h)
            return out
        }

        // Mode 0 (Hapus) & Mode 1 (Healing): Exemplar Patch-Based Texture Synthesis (onion-peel inward)
        val origPx = px.copyOf()
        val unknown = origMask.copyOf()
        val patchR = max(3, min(7, min(bw, bh) / 8 + 3)) // 3..7 => 7x7 up to 15x15 patches
        val searchR = max(48, min(140, max(bw, bh) + 28))

        // Precompute spiral/ring search offsets for fast candidate sampling
        val offsetsX = IntArray(72)
        val offsetsY = IntArray(72)
        var offCount = 0
        val radii = intArrayOf(
            max(patchR * 2 + 2, 12),
            max(patchR * 3 + 4, 22),
            max(patchR * 5, 36),
            min(searchR, max(bw, bh) / 2 + 18),
            min(searchR, max(bw, bh) + 12)
        )
        for (rad in radii) {
            val steps = 14
            for (k in 0 until steps) {
                if (offCount >= offsetsX.size) break
                val ang = (k.toDouble() / steps) * 2.0 * Math.PI
                offsetsX[offCount] = (cos(ang) * rad).toInt()
                offsetsY[offCount] = (sin(ang) * rad).toInt()
                offCount++
            }
        }

        // Onion-peel loop: fill boundary pixels first using best-matching sharp unmasked patches
        val stride = max(2, patchR / 2)
        var safety = 0
        while (safety < 120) {
            safety++
            // Collect current boundary centers on the active front
            val frontX = IntArray(4096)
            val frontY = IntArray(4096)
            var fCount = 0
            var y = dMinY
            while (y <= dMaxY && fCount < frontX.size) {
                val off = y * w
                var x = dMinX
                while (x <= dMaxX && fCount < frontX.size) {
                    val idx = off + x
                    if (unknown[idx]) {
                        val touchesKnown = !unknown[idx - 1] || !unknown[idx + 1] || !unknown[idx - w] || !unknown[idx + w]
                        if (touchesKnown) {
                            frontX[fCount] = x; frontY[fCount] = y; fCount++
                        }
                    }
                    x += stride
                }
                y += stride
            }
            if (fCount == 0) {
                // Fine-grain sweep for any leftover single pixels
                var leftAny = false
                for (yy in dMinY..dMaxY) {
                    val off = yy * w
                    for (xx in dMinX..dMaxX) {
                        val idx = off + xx
                        if (unknown[idx]) {
                            var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                            for (nb in intArrayOf(idx - 1, idx + 1, idx - w, idx + w)) {
                                if (!unknown[nb]) {
                                    val c = px[nb]
                                    sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF; cnt++
                                }
                            }
                            if (cnt > 0) {
                                px[idx] = (0xFF shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                                unknown[idx] = false
                                leftAny = true
                            }
                        }
                    }
                }
                if (!leftAny) break
                continue
            }

            // Fill each front point with its best-matching clean source patch
            for (fi in 0 until fCount) {
                val cx = frontX[fi]; val cy = frontY[fi]
                if (!unknown[cy * w + cx]) continue

                var bestSx = -1; var bestSy = -1; var bestErr = Long.MAX_VALUE
                for (oi in 0 until offCount) {
                    val sx = cx + offsetsX[oi]
                    val sy = cy + offsetsY[oi]
                    if (sx - patchR < 1 || sx + patchR >= w - 1 || sy - patchR < 1 || sy + patchR >= h - 1) continue
                    // Candidate source patch MUST be completely outside the original mask!
                    if (origMask[sy * w + sx] ||
                        origMask[(sy - patchR) * w + (sx - patchR)] ||
                        origMask[(sy - patchR) * w + (sx + patchR)] ||
                        origMask[(sy + patchR) * w + (sx - patchR)] ||
                        origMask[(sy + patchR) * w + (sx + patchR)]) continue

                    // Compute SSD on known pixels in the patch window (step 2 for speed)
                    var err = 0L; var kCnt = 0
                    var dy = -patchR
                    while (dy <= patchR) {
                        val ty = cy + dy; val qy = sy + dy
                        if (ty in 0 until h) {
                            val tOff = ty * w; val qOff = qy * w
                            var dx = -patchR
                            while (dx <= patchR) {
                                val tx = cx + dx
                                if (tx in 0 until w) {
                                    val tIdx = tOff + tx
                                    if (!unknown[tIdx]) {
                                        val tc = px[tIdx]; val qc = origPx[qOff + (sx + dx)]
                                        val dr = ((tc shr 16) and 0xFF) - ((qc shr 16) and 0xFF)
                                        val dg = ((tc shr 8) and 0xFF) - ((qc shr 8) and 0xFF)
                                        val db = (tc and 0xFF) - (qc and 0xFF)
                                        err += (dr * dr + dg * dg + db * db).toLong()
                                        kCnt++
                                    }
                                }
                                dx += 2
                            }
                        }
                        dy += 2
                    }
                    if (kCnt > 0) {
                        val avgErr = err / kCnt
                        if (avgErr < bestErr) {
                            bestErr = avgErr; bestSx = sx; bestSy = sy
                            if (avgErr < 35L) break
                        }
                    }
                }

                if (bestSx >= 0) {
                    // Compute gentle illumination offset between target known pixels & source patch
                    var offR = 0; var offG = 0; var offB = 0; var kCnt = 0
                    for (dy in -patchR..patchR step 2) {
                        val ty = cy + dy; if (ty !in 0 until h) continue
                        val tOff = ty * w; val qOff = (bestSy + dy) * w
                        for (dx in -patchR..patchR step 2) {
                            val tx = cx + dx; if (tx !in 0 until w) continue
                            val tIdx = tOff + tx
                            if (!unknown[tIdx]) {
                                val tc = px[tIdx]; val qc = origPx[qOff + (bestSx + dx)]
                                offR += ((tc shr 16) and 0xFF) - ((qc shr 16) and 0xFF)
                                offG += ((tc shr 8) and 0xFF) - ((qc shr 8) and 0xFF)
                                offB += (tc and 0xFF) - (qc and 0xFF)
                                kCnt++
                            }
                        }
                    }
                    val adjWeight = if (mode == 1) 0.72f else 0.35f
                    val dR = if (kCnt > 0) ((offR / kCnt) * adjWeight).toInt().coerceIn(-36, 36) else 0
                    val dG = if (kCnt > 0) ((offG / kCnt) * adjWeight).toInt().coerceIn(-36, 36) else 0
                    val dB = if (kCnt > 0) ((offB / kCnt) * adjWeight).toInt().coerceIn(-36, 36) else 0

                    for (dy in -patchR..patchR) {
                        val ty = cy + dy; if (ty !in 0 until h) continue
                        val qy = (bestSy + dy).coerceIn(0, h - 1)
                        val tOff = ty * w; val qOff = qy * w
                        for (dx in -patchR..patchR) {
                            val tx = cx + dx; if (tx !in 0 until w) continue
                            val tIdx = tOff + tx
                            if (unknown[tIdx]) {
                                val qx = (bestSx + dx).coerceIn(0, w - 1)
                                val qc = origPx[qOff + qx]
                                val rr = (((qc shr 16) and 0xFF) + dR).coerceIn(0, 255)
                                val gg = (((qc shr 8) and 0xFF) + dG).coerceIn(0, 255)
                                val bb = ((qc and 0xFF) + dB).coerceIn(0, 255)
                                px[tIdx] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
                                unknown[tIdx] = false
                            }
                        }
                    }
                }
            }
        }

        // Soft 2px seam blend ONLY along the mask border so interior texture stays 100% sharp!
        featherSeam(px, origPx, origMask, w, h, dMinX, dMaxX, dMinY, dMaxY)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    private fun featherSeam(
        px: IntArray,
        origPx: IntArray,
        origMask: BooleanArray,
        w: Int,
        h: Int,
        minX: Int,
        maxX: Int,
        minY: Int,
        maxY: Int
    ) {
        val copy = px.copyOf()
        for (y in max(1, minY)..min(h - 2, maxY)) {
            val off = y * w
            for (x in max(1, minX)..min(w - 2, maxX)) {
                val idx = off + x
                if (!origMask[idx]) continue
                // Only gently blend pixels within 2px of the unmasked boundary
                val nearEdge = !origMask[idx - 1] || !origMask[idx + 1] || !origMask[idx - w] || !origMask[idx + w] ||
                    (x > 2 && !origMask[idx - 2]) || (x < w - 3 && !origMask[idx + 2]) ||
                    (y > 2 && !origMask[idx - 2 * w]) || (y < h - 3 && !origMask[idx + 2 * w])
                if (!nearEdge) continue
                val c = copy[idx]; val l = copy[idx - 1]; val ri = copy[idx + 1]; val u = copy[idx - w]; val d = copy[idx + w]
                val rr = (((c shr 16) and 0xFF) * 2 + ((l shr 16) and 0xFF) + ((ri shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) / 6
                val gg = (((c shr 8) and 0xFF) * 2 + ((l shr 8) and 0xFF) + ((ri shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) / 6
                val bb = ((c and 0xFF) * 2 + (l and 0xFF) + (ri and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 6
                px[idx] = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
            }
        }
    }

    /**
     * Professional Lightroom-grade selective Mask adjustment (Exposure, Contrast, Highlights, Shadows, Temp, Tint, Saturation)
     * smoothly blended by feathered mask alpha.
     */
    fun applySelectiveMask(src: Bitmap, mask: Bitmap, expAdj: Int, warmAdj: Int): Bitmap =
        applySelectiveMaskPro(src, mask, MaskAdjust(exposure = expAdj, temp = warmAdj))

    fun applySelectiveMaskPro(src: Bitmap, mask: Bitmap, adj: MaskAdjust): Bitmap {
        if (!adj.isActive()) return src.copy(Bitmap.Config.ARGB_8888, true)
        val w = src.width; val h = src.height
        val scaledMask = if (mask.width != w || mask.height != h) Bitmap.createScaledBitmap(mask, w, h, true) else mask
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val px = IntArray(w * h); val mpx = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        scaledMask.getPixels(mpx, 0, w, 0, 0, w, h)
        if (scaledMask != mask) scaledMask.recycle()

        val expMul = 2.0.pow(adj.exposure / 55.0).toFloat()
        val conFac = 1f + (adj.contrast / 115f)
        val hiAmt = adj.highlights / 100f
        val shAmt = adj.shadows / 100f
        val tempShift = adj.temp * 1.1f
        val tintShift = adj.tint * 0.85f
        val satMul = 1f + (adj.saturation / 100f)
        val hasTone = adj.highlights != 0 || adj.shadows != 0

        for (i in px.indices) {
            val a = ((mpx[i] ushr 24) and 0xFF) / 255f
            if (a < 0.01f) continue
            val c = px[i]
            val r0 = ((c shr 16) and 0xFF).toFloat()
            val g0 = ((c shr 8) and 0xFF).toFloat()
            val b0 = (c and 0xFF).toFloat()

            var r = r0 * expMul
            var g = g0 * expMul
            var b = b0 * expMul

            r += tempShift + tintShift * 0.35f
            g -= tintShift * 0.55f
            b -= tempShift - tintShift * 0.35f

            if (conFac != 1f) {
                r = (r - 128f) * conFac + 128f
                g = (g - 128f) * conFac + 128f
                b = (b - 128f) * conFac + 128f
            }
            if (hasTone) {
                val lum = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f) / 255f
                val shMask = (1f - lum) * (1f - lum)
                val hiMask = lum * lum
                val dT = (shAmt * 52f * shMask) + (hiAmt * 52f * hiMask)
                r += dT; g += dT; b += dT
            }
            if (adj.saturation != 0) {
                val gray = 0.299f * r + 0.587f * g + 0.114f * b
                r = gray + (r - gray) * satMul
                g = gray + (g - gray) * satMul
                b = gray + (b - gray) * satMul
            }

            val outR = (r0 + (r - r0) * a).toInt().coerceIn(0, 255)
            val outG = (g0 + (g - g0) * a).toInt().coerceIn(0, 255)
            val outB = (b0 + (b - b0) * a).toInt().coerceIn(0, 255)
            px[i] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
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

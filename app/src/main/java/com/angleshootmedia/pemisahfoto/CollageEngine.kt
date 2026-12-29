package com.angleshootmedia.pemisahfoto

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

data class CollageTemplate(
    val name: String,
    val count: Int,
    val slots: List<RectF> // normalized 0f..1f
)

object CollageEngine {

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

    fun renderCollage(
        bitmaps: List<Bitmap>,
        template: CollageTemplate,
        outW: Int,
        outH: Int,
        spacingPx: Int,
        cornerRadiusPx: Float,
        bgColor: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgColor)
        val halfGap = spacingPx * 0.5f
        val padOuter = spacingPx.toFloat()
        val innerW = (outW - padOuter * 2f).coerceAtLeast(10f)
        val innerH = (outH - padOuter * 2f).coerceAtLeast(10f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#242630") }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8D9A")
            textSize = max(18f, outW * 0.032f)
            textAlign = Paint.Align.CENTER
        }

        for ((i, slot) in template.slots.withIndex()) {
            val dst = RectF(
                padOuter + slot.left * innerW + halfGap,
                padOuter + slot.top * innerH + halfGap,
                padOuter + slot.right * innerW - halfGap,
                padOuter + slot.bottom * innerH - halfGap
            )
            if (dst.width() <= 2f || dst.height() <= 2f) continue
            val save = canvas.save()
            if (cornerRadiusPx > 0.5f) {
                val clip = Path().apply { addRoundRect(dst, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW) }
                canvas.clipPath(clip)
            } else {
                canvas.clipRect(dst)
            }
            val bmp = if (i < bitmaps.size) bitmaps[i] else null
            if (bmp != null) {
                val srcRect = centerCropRect(bmp.width, bmp.height, dst.width() / dst.height())
                canvas.drawBitmap(bmp, srcRect, dst, paint)
            } else {
                canvas.drawRect(dst, emptyPaint)
                canvas.drawText("${i + 1}", dst.centerX(), dst.centerY() + txtPaint.textSize * 0.35f, txtPaint)
            }
            canvas.restoreToCount(save)
        }
        return out
    }

    private fun centerCropRect(bw: Int, bh: Int, targetAspect: Float): Rect {
        val curAspect = bw.toFloat() / bh.coerceAtLeast(1)
        return if (curAspect > targetAspect) {
            val newW = (bh * targetAspect).toInt().coerceIn(1, bw)
            val ox = (bw - newW) / 2
            Rect(ox, 0, ox + newW, bh)
        } else {
            val newH = (bw / targetAspect).toInt().coerceIn(1, bh)
            val oy = (bh - newH) / 2
            Rect(0, oy, bw, oy + newH)
        }
    }

    fun splitGridTiles(src: Bitmap, cols: Int, rows: Int, tileAspect: Float = 1f): List<Bitmap> {
        val targetTotalAspect = (cols.toFloat() * tileAspect) / rows.coerceAtLeast(1)
        val crop = centerCropRect(src.width, src.height, targetTotalAspect)
        val tw = (crop.width() / cols).coerceAtLeast(1)
        val th = (crop.height() / rows).coerceAtLeast(1)
        val tiles = mutableListOf<Bitmap>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x = (crop.left + c * tw).coerceIn(0, max(0, src.width - tw))
                val y = (crop.top + r * th).coerceIn(0, max(0, src.height - th))
                val w = min(tw, src.width - x).coerceAtLeast(1)
                val h = min(th, src.height - y).coerceAtLeast(1)
                tiles.add(Bitmap.createBitmap(src, x, y, w, h))
            }
        }
        return tiles
    }

    fun renderGridCutPreview(src: Bitmap, cols: Int, rows: Int, tileAspect: Float = 1f): Bitmap {
        val targetTotalAspect = (cols.toFloat() * tileAspect) / rows.coerceAtLeast(1)
        val crop = centerCropRect(src.width, src.height, targetTotalAspect)
        val cropped = Bitmap.createBitmap(src, crop.left, crop.top, crop.width(), crop.height())
        val out = cropped.copy(Bitmap.Config.ARGB_8888, true)
        if (cropped != src) cropped.recycle()
        val c = Canvas(out)
        val w = out.width.toFloat(); val h = out.height.toFloat()
        val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4A72C")
            strokeWidth = max(3f, min(w, h) * 0.006f)
            style = Paint.Style.STROKE
        }
        val pBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 16, 16, 22) }
        val pTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = max(24f, min(w / cols, h / rows) * 0.22f)
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        for (col in 1 until cols) {
            val x = w * col / cols
            c.drawLine(x, 0f, x, h, pLine)
        }
        for (row in 1 until rows) {
            val y = h * row / rows
            c.drawLine(0f, y, w, y, pLine)
        }
        var num = 1
        val cw = w / cols; val ch = h / rows
        for (row in 0 until rows) {
            for (col in 0 until cols) {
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
}

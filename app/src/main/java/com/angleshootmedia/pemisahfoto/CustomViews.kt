package com.angleshootmedia.pemisahfoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuffXfermode
import android.graphics.PorterDuff
import android.graphics.BlurMaskFilter
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

class BookingCalendarView(context: Context) : View(context) {
    var year: Int = Calendar.getInstance().get(Calendar.YEAR)
    var month: Int = Calendar.getInstance().get(Calendar.MONTH)
    var selectedDayKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    var bookings: List<BookingItem> = emptyList()
    var onDateSelected: ((Calendar) -> Unit)? = null

    private val dayCells = Array(42) { Calendar.getInstance() }
    private val cellRects = Array(42) { RectF() }
    private val pBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#14141A") }
    private val pSel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4A72C") }
    private val pToday = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4A72C"); style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val pHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#888C9E"); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val pNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val pDot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sdfKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRoundRect(RectF(0f, 0f, w, h), 20f, 20f, pBg)

        val hdrH = h * 0.12f
        val cw = w / 7f
        val ch = (h - hdrH - 8f) / 6f
        val labels = arrayOf("MIN", "SEN", "SEL", "RAB", "KAM", "JUM", "SAB")
        pHdr.textSize = (cw * 0.24f).coerceIn(18f, 32f)
        for (d in 0..6) {
            pHdr.color = if (d == 0) Color.parseColor("#EF6C6C") else Color.parseColor("#888C9E")
            canvas.drawText(labels[d], d * cw + cw * 0.5f, hdrH * 0.72f, pHdr)
        }

        val cal = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
        }
        val startOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
        cal.add(Calendar.DAY_OF_MONTH, -startOffset)
        val todayKey = sdfKey.format(Date())

        val statusByDay = mutableMapOf<String, MutableList<Int>>()
        for (b in bookings) {
            val k = b.formattedDayKey()
            val c = when (b.status) {
                "BATAL" -> Color.parseColor("#EF4444")
                "LUNAS", "SELESAI" -> Color.parseColor("#34D399")
                else -> Color.parseColor("#D4A72C")
            }
            statusByDay.getOrPut(k) { mutableListOf() }.add(c)
        }

        pNum.textSize = (cw * 0.34f).coerceIn(24f, 44f)
        for (i in 0 until 42) {
            val row = i / 7
            val col = i % 7
            val rc = RectF(col * cw + 4f, hdrH + row * ch + 4f, (col + 1) * cw - 4f, hdrH + (row + 1) * ch - 4f)
            cellRects[i] = rc
            dayCells[i] = cal.clone() as Calendar
            val key = sdfKey.format(cal.time)
            val inMonth = cal.get(Calendar.MONTH) == month
            val isSel = key == selectedDayKey
            val isToday = key == todayKey

            if (isSel) canvas.drawRoundRect(rc, 14f, 14f, pSel)
            else if (isToday) canvas.drawRoundRect(rc, 14f, 14f, pToday)

            pNum.color = when {
                isSel -> Color.parseColor("#0E0E12")
                !inMonth -> Color.parseColor("#50525E")
                col == 0 -> Color.parseColor("#F58282")
                else -> Color.parseColor("#ECEEF4")
            }
            canvas.drawText(cal.get(Calendar.DAY_OF_MONTH).toString(), rc.centerX(), rc.centerY() + pNum.textSize * 0.25f, pNum)

            val dots = statusByDay[key]
            if (!dots.isNullOrEmpty()) {
                val show = min(3, dots.size)
                val r = 5.5f
                val gap = 14f
                val sx = rc.centerX() - (show - 1) * gap * 0.5f
                val sy = rc.bottom - 10f
                for (di in 0 until show) {
                    pDot.color = if (isSel) Color.parseColor("#121218") else dots[di]
                    canvas.drawCircle(sx + di * gap, sy, r, pDot)
                }
            }
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            for (i in 0 until 42) {
                if (cellRects[i].contains(event.x, event.y)) {
                    val chosen = dayCells[i].clone() as Calendar
                    selectedDayKey = sdfKey.format(chosen.time)
                    if (chosen.get(Calendar.MONTH) != month || chosen.get(Calendar.YEAR) != year) {
                        year = chosen.get(Calendar.YEAR)
                        month = chosen.get(Calendar.MONTH)
                    }
                    invalidate()
                    onDateSelected?.invoke(chosen)
                    return true
                }
            }
        }
        return true
    }
}

class PointCurveView(context: Context) : View(context) {
    var points: MutableList<PointF> = mutableListOf(PointF(0f, 0f), PointF(1f, 1f))
    var onCurveChanged: (() -> Unit)? = null
    private var dragIdx = -1
    private val pGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2A34"); strokeWidth = 2f }
    private val pDiag = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#444454"); strokeWidth = 2f }
    private val pLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; strokeWidth = 4.5f; style = Paint.Style.STROKE
    }
    private val pPt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D4A72C"); style = Paint.Style.FILL }
    private val pPtStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }

    private val pad = 18f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val iw = (width - pad * 2f).coerceAtLeast(1f)
        val ih = (height - pad * 2f).coerceAtLeast(1f)
        canvas.drawColor(Color.parseColor("#181820"))
        for (i in 0..4) {
            canvas.drawLine(pad + iw * i / 4f, pad, pad + iw * i / 4f, pad + ih, pGrid)
            canvas.drawLine(pad, pad + ih * i / 4f, pad + iw, pad + ih * i / 4f, pGrid)
        }
        canvas.drawLine(pad, pad + ih, pad + iw, pad, pDiag)
        val sorted = points.sortedBy { it.x }
        val path = Path()
        for (i in sorted.indices) {
            val sx = pad + sorted[i].x * iw
            val sy = pad + (1f - sorted[i].y) * ih
            if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        canvas.drawPath(path, pLine)
        for (pt in sorted) {
            val sx = pad + pt.x * iw
            val sy = pad + (1f - pt.y) * ih
            canvas.drawCircle(sx, sy, 11f, pPt)
            canvas.drawCircle(sx, sy, 11f, pPtStroke)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val iw = (width - pad * 2f).coerceAtLeast(1f)
        val ih = (height - pad * 2f).coerceAtLeast(1f)
        val nx = ((event.x - pad) / iw).coerceIn(0f, 1f)
        val ny = (1f - (event.y - pad) / ih).coerceIn(0f, 1f)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                var best = -1
                var bestD = 0.12f
                for (i in points.indices) {
                    val d = hypot(points[i].x - nx, points[i].y - ny)
                    if (d < bestD) { bestD = d; best = i }
                }
                if (best == -1 && points.size < 12) {
                    points.add(PointF(nx, ny))
                    dragIdx = points.lastIndex
                } else dragIdx = best
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragIdx in points.indices) {
                    val px = if (dragIdx == 0 && points.size >= 2 && points[0].x == 0f) 0f
                    else if (points[dragIdx].x == 1f && dragIdx == points.lastIndex) 1f
                    else nx.coerceIn(0.02f, 0.98f)
                    points[dragIdx] = PointF(px, ny)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragIdx = -1
                points.sortBy { it.x }
                onCurveChanged?.invoke()
            }
        }
        return true
    }
}

class ColorWheelView(context: Context) : View(context) {
    var hueDeg: Float = 0f
    var satPct: Int = 0
    var onWheelChanged: ((Float, Int) -> Unit)? = null
    private val pWheel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E3E4E"); style = Paint.Style.STROKE; strokeWidth = 3f
    }
    private val pDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 4f }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val cx = w * 0.5f; val cy = h * 0.5f
        val cols = intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED)
        pWheel.shader = SweepGradient(cx, cy, cols, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f; val cy = height * 0.5f
        val r = min(cx, cy) - 10f
        canvas.drawCircle(cx, cy, r, pWheel)
        canvas.drawCircle(cx, cy, r, pRing)
        val rad = Math.toRadians(hueDeg.toDouble())
        val dist = r * (satPct / 100f)
        canvas.drawCircle(cx + (cos(rad) * dist).toFloat(), cy + (sin(rad) * dist).toFloat(), 11f, pDot)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cx = width * 0.5f; val cy = height * 0.5f
        val r = (min(cx, cy) - 10f).coerceAtLeast(1f)
        val dx = event.x - cx; val dy = event.y - cy
        hueDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
        satPct = ((hypot(dx, dy) / r) * 100f).toInt().coerceIn(0, 100)
        invalidate()
        if (event.action == MotionEvent.ACTION_UP) {
            onWheelChanged?.invoke(hueDeg, satPct)
        }
        return true
    }
}

class ZoomImageView(context: Context) : ImageView(context) {
    var onHoldCompareChanged: ((Boolean) -> Unit)? = null
    var onSingleTap: (() -> Unit)? = null
    var onSwipeHorizontal: ((Int) -> Unit)? = null

    private val drawMatrix = Matrix()
    private val matVals = FloatArray(9)
    private var baseScale = 1f
    private var minZoom = 1f
    private var maxZoom = 14f

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false
    private var isHoldingCompare = false
    private var hasInitializedBounds = false
    private var lastBmpW = 0
    private var lastBmpH = 0
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    private val holdRunnable = Runnable {
        if (!isDragging && !scaleDetector.isInProgress) {
            isHoldingCompare = true
            onHoldCompareChanged?.invoke(true)
        }
    }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            cancelHoldCompare()
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val curZoom = currentZoom()
            val targetZoom = (curZoom * detector.scaleFactor).coerceIn(minZoom, maxZoom)
            val deltaFactor = targetZoom / curZoom
            if (deltaFactor != 1f) {
                drawMatrix.postScale(deltaFactor, deltaFactor, detector.focusX, detector.focusY)
                clampMatrix()
                imageMatrix = drawMatrix
            }
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (!isHoldingCompare) onSingleTap?.invoke()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            cancelHoldCompare()
            val cur = currentZoom()
            if (cur > 1.35f) {
                fitToView()
            } else {
                val factor = 3.0f / cur
                drawMatrix.postScale(factor, factor, e.x, e.y)
                clampMatrix()
                imageMatrix = drawMatrix
            }
            return true
        }
    })

    init {
        scaleType = ScaleType.MATRIX
        isClickable = true
    }

    fun resetZoom() {
        hasInitializedBounds = false
        fitToView()
    }

    fun getDisplayImageRect(): RectF? {
        val d = drawable ?: return null
        val rect = RectF(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
        drawMatrix.mapRect(rect)
        return rect
    }

    override fun setImageBitmap(bm: Bitmap?) {
        val prevW = lastBmpW
        val prevH = lastBmpH
        super.setImageBitmap(bm)
        if (bm == null) {
            lastBmpW = 0; lastBmpH = 0; hasInitializedBounds = false
            return
        }
        val aspectChanged = prevW == 0 || prevH == 0 ||
            kotlin.math.abs((bm.width.toFloat() / bm.height) - (prevW.toFloat() / prevH)) > 0.03f
        val scaleRatio = if (prevW > 0 && !aspectChanged) prevW.toFloat() / bm.width.toFloat() else 1f
        lastBmpW = bm.width
        lastBmpH = bm.height
        if (!hasInitializedBounds || aspectChanged) {
            fitToView()
        } else if (scaleRatio != 1f) {
            // Preserve exact zoom & pan viewport when switching between 720px drag and 1600px final bitmap
            drawMatrix.preScale(scaleRatio, scaleRatio)
            baseScale *= scaleRatio
            clampMatrix()
            imageMatrix = drawMatrix
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) fitToView()
    }

    private fun fitToView() {
        val d = drawable ?: return
        val vw = width.toFloat()
        val vh = height.toFloat()
        val dw = d.intrinsicWidth.toFloat()
        val dh = d.intrinsicHeight.toFloat()
        if (vw <= 0f || vh <= 0f || dw <= 0f || dh <= 0f) return
        val s = min(vw / dw, vh / dh)
        baseScale = s
        val dx = (vw - dw * s) * 0.5f
        val dy = (vh - dh * s) * 0.5f
        drawMatrix.reset()
        drawMatrix.postScale(s, s)
        drawMatrix.postTranslate(dx, dy)
        imageMatrix = drawMatrix
        hasInitializedBounds = true
    }

    private fun currentScale(): Float {
        drawMatrix.getValues(matVals)
        return matVals[Matrix.MSCALE_X].coerceAtLeast(0.0001f)
    }

    private fun currentZoom(): Float = (currentScale() / baseScale.coerceAtLeast(0.0001f)).coerceAtLeast(1f)

    private fun clampMatrix() {
        val d = drawable ?: return
        val vw = width.toFloat()
        val vh = height.toFloat()
        val rect = RectF(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
        drawMatrix.mapRect(rect)
        var dx = 0f
        var dy = 0f
        if (rect.width() <= vw) {
            dx = (vw - rect.width()) * 0.5f - rect.left
        } else {
            if (rect.left > 0f) dx = -rect.left
            else if (rect.right < vw) dx = vw - rect.right
        }
        if (rect.height() <= vh) {
            dy = (vh - rect.height()) * 0.5f - rect.top
        } else {
            if (rect.top > 0f) dy = -rect.top
            else if (rect.bottom < vh) dy = vh - rect.bottom
        }
        if (dx != 0f || dy != 0f) drawMatrix.postTranslate(dx, dy)
    }

    private fun cancelHoldCompare() {
        removeCallbacks(holdRunnable)
        if (isHoldingCompare) {
            isHoldingCompare = false
            onHoldCompareChanged?.invoke(false)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
                downX = event.x
                downY = event.y
                isDragging = false
                removeCallbacks(holdRunnable)
                postDelayed(holdRunnable, 180L)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                cancelHoldCompare()
                isDragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val pIdx = event.findPointerIndex(activePointerId)
                if (pIdx >= 0) {
                    val x = event.getX(pIdx)
                    val y = event.getY(pIdx)
                    if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                        val moved = hypot(x - downX, y - downY)
                        if (moved > touchSlop) {
                            isDragging = true
                            cancelHoldCompare()
                        }
                        if (currentZoom() > 1.01f && !isHoldingCompare) {
                            drawMatrix.postTranslate(x - lastTouchX, y - lastTouchY)
                            clampMatrix()
                            imageMatrix = drawMatrix
                        }
                    }
                    lastTouchX = x
                    lastTouchY = y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val upIdx = event.actionIndex
                val upId = event.getPointerId(upIdx)
                if (upId == activePointerId) {
                    val newIdx = if (upIdx == 0) 1 else 0
                    if (newIdx < event.pointerCount) {
                        activePointerId = event.getPointerId(newIdx)
                        lastTouchX = event.getX(newIdx)
                        lastTouchY = event.getY(newIdx)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasHolding = isHoldingCompare
                if (event.actionMasked == MotionEvent.ACTION_UP && !wasHolding && !scaleDetector.isInProgress && currentZoom() <= 1.05f) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    val minSwipe = 64f * resources.displayMetrics.density
                    if (kotlin.math.abs(dx) > minSwipe && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.35f) {
                        onSwipeHorizontal?.invoke(if (dx < 0f) 1 else -1)
                    }
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                isDragging = false
                cancelHoldCompare()
            }
        }
        return true
    }
}


class MaskPaintView(context: Context) : View(context) {
    private data class Stroke(val path: Path, val widthPx: Float, val featherPct: Int, val isErase: Boolean)
    private val strokes = mutableListOf<Stroke>()
    private var curPath: Path? = null
    private val dens = resources.displayMetrics.density

    var brushSizePx: Float = 56f
    var featherPct: Int = 65
    var eraseMode: Boolean = false
    var showOverlay: Boolean = true
    var hideRedWhileAdjusting: Boolean = false
    var invertMask: Boolean = false
    // 0=Brush, 1=LinearGrad, 2=RadialGrad, 3=Subject, 4=Sky, 5=Background
    var maskMode: Int = 0

    // Coordinates normalized 0..1 relative to displayed image rect
    var gradStartY: Float = 0.45f
    var gradEndY: Float = 0.85f
    var radCx: Float = 0.5f
    var radCy: Float = 0.5f
    var radR: Float = 0.34f

    var overlayColor: Int = Color.argb(128, 236, 48, 86)
    var imageRectProvider: (() -> RectF?)? = null
    var onLiveMaskChanged: (() -> Unit)? = null
    var onStrokeDone: (() -> Unit)? = null

    private var dragHandle: Int = 0 // Linear: 1=top, 2=mid(move all), 3=bot | Radial: 1=center, 2=resize
    private var lastTouchNormY: Float = 0f
    private var lastLiveFireMs: Long = 0L

    private val pDraw = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pErase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val pGuide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 255, 255, 255)
        strokeWidth = 1.6f * dens
        style = Paint.Style.STROKE
    }
    private val pGuideShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 0, 0, 0)
        strokeWidth = 3.2f * dens
        style = Paint.Style.STROKE
    }
    private val pDotBlue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2589FF")
        style = Paint.Style.FILL
    }
    private val pDotWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val pGrad = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    private fun activeRect(): RectF {
        val r = imageRectProvider?.invoke()
        return if (r != null && r.width() > 20f && r.height() > 20f) r else RectF(0f, 0f, width.toFloat(), height.toFloat())
    }

    fun hasStrokes(): Boolean = strokes.isNotEmpty() || maskMode != 0
    fun undo() {
        if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
            invalidate()
            onStrokeDone?.invoke()
        }
    }
    fun clearAll() {
        strokes.clear()
        curPath = null
        maskMode = 0
        invertMask = false
        hideRedWhileAdjusting = false
        invalidate()
    }

    fun setAutoMaskMode(mode: Int) {
        maskMode = mode
        strokes.clear()
        curPath = null
        hideRedWhileAdjusting = false
        when (mode) {
            1 -> { gradStartY = 0.42f; gradEndY = 0.84f; invertMask = false }
            2 -> { radCx = 0.5f; radCy = 0.5f; radR = 0.34f; invertMask = false }
            3 -> { radCx = 0.5f; radCy = 0.46f; radR = 0.30f; invertMask = false }
            4 -> { gradStartY = 0.42f; gradEndY = 0.05f; invertMask = false }
            5 -> { radCx = 0.5f; radCy = 0.46f; radR = 0.30f; invertMask = true }
        }
        invalidate()
        onStrokeDone?.invoke()
    }

    private fun applyBrushBlur(paint: Paint, strokeW: Float, feather: Int) {
        val blurR = (strokeW * 0.48f * (feather.coerceIn(0, 100) / 100f))
        paint.maskFilter = if (blurR >= 1.5f) BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL) else null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val rect = activeRect()
        val drawRed = showOverlay && !hideRedWhileAdjusting

        when (maskMode) {
            1, 4 -> {
                val y0 = rect.top + gradStartY * rect.height()
                val y1 = rect.top + gradEndY * rect.height()
                val yMid = (y0 + y1) * 0.5f
                if (drawRed) {
                    val c0 = if (invertMask) overlayColor else Color.TRANSPARENT
                    val c1 = if (invertMask) Color.TRANSPARENT else overlayColor
                    pGrad.shader = LinearGradient(0f, y0, 0f, y1, c0, c1, Shader.TileMode.CLAMP)
                    canvas.drawRect(rect, pGrad)
                    pGrad.shader = null
                }
                // Crisp Lightroom 3 guide lines (always visible even when red overlay auto-hides)
                val xL = rect.left; val xR = rect.right; val xMid = rect.centerX()
                for (yy in floatArrayOf(y0, yMid, y1)) {
                    canvas.drawLine(xL, yy, xR, yy, pGuideShadow)
                    canvas.drawLine(xL, yy, xR, yy, pGuide)
                }
                // Top & bottom small white handles
                val smR = 6.5f * dens
                canvas.drawCircle(xMid, y0, smR, pDotWhite)
                canvas.drawCircle(xMid, y0, smR, pGuideShadow)
                canvas.drawCircle(xMid, y1, smR, pDotWhite)
                canvas.drawCircle(xMid, y1, smR, pGuideShadow)
                // Center blue square/pill handle like Lightroom
                val midR = 10.5f * dens
                val box = RectF(xMid - midR, yMid - midR, xMid + midR, yMid + midR)
                canvas.drawRoundRect(box, 4f * dens, 4f * dens, pDotBlue)
                canvas.drawRoundRect(box, 4f * dens, 4f * dens, pGuide)
            }
            2, 3, 5 -> {
                val cx = rect.left + radCx * rect.width()
                val cy = rect.top + radCy * rect.height()
                val r = (radR * min(rect.width(), rect.height())).coerceAtLeast(28f * dens)
                if (drawRed) {
                    val cIn = if (invertMask) Color.TRANSPARENT else overlayColor
                    val cOut = if (invertMask) overlayColor else Color.TRANSPARENT
                    pGrad.shader = RadialGradient(cx, cy, r, cIn, cOut, Shader.TileMode.CLAMP)
                    canvas.drawRect(rect, pGrad)
                    pGrad.shader = null
                }
                canvas.drawCircle(cx, cy, r, pGuideShadow)
                canvas.drawCircle(cx, cy, r, pGuide)
                // Center move handle
                canvas.drawCircle(cx, cy, 9.5f * dens, pDotBlue)
                canvas.drawCircle(cx, cy, 9.5f * dens, pGuide)
                // Right edge resize handle
                canvas.drawCircle(cx + r, cy, 7f * dens, pDotWhite)
                canvas.drawCircle(cx + r, cy, 7f * dens, pGuideShadow)
            }
            else -> {
                if (!drawRed) return
                val saveCount = canvas.saveLayer(rect, null)
                for (st in strokes) {
                    val pt = if (st.isErase) pErase else pDraw.apply { color = overlayColor }
                    pt.strokeWidth = st.widthPx
                    applyBrushBlur(pt, st.widthPx, st.featherPct)
                    canvas.drawPath(st.path, pt)
                }
                curPath?.let { cp ->
                    val pt = if (eraseMode) pErase else pDraw.apply { color = overlayColor }
                    pt.strokeWidth = brushSizePx
                    applyBrushBlur(pt, brushSizePx, featherPct)
                    canvas.drawPath(cp, pt)
                }
                canvas.restoreToCount(saveCount)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        val rect = activeRect()
        val rh = rect.height().coerceAtLeast(1f)
        val rw = rect.width().coerceAtLeast(1f)

        if (maskMode == 1 || maskMode == 4) {
            val y0 = rect.top + gradStartY * rh
            val y1 = rect.top + gradEndY * rh
            val yMid = (y0 + y1) * 0.5f
            val ny = (event.y - rect.top) / rh
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    hideRedWhileAdjusting = false
                    lastTouchNormY = ny
                    val dMid = kotlin.math.abs(event.y - yMid)
                    val dTop = kotlin.math.abs(event.y - y0)
                    val dBot = kotlin.math.abs(event.y - y1)
                    val tol = 32f * dens
                    dragHandle = when {
                        dMid <= tol && dMid <= dTop && dMid <= dBot -> 2
                        dTop <= tol && dTop <= dBot -> 1
                        dBot <= tol -> 3
                        else -> 2
                    }
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ny - lastTouchNormY
                    lastTouchNormY = ny
                    when (dragHandle) {
                        1 -> gradStartY = ny.coerceIn(-0.15f, 1.15f)
                        3 -> gradEndY = ny.coerceIn(-0.15f, 1.15f)
                        else -> {
                            gradStartY = (gradStartY + dy).coerceIn(-0.15f, 1.15f)
                            gradEndY = (gradEndY + dy).coerceIn(-0.15f, 1.15f)
                        }
                    }
                    invalidate()
                    val now = System.currentTimeMillis()
                    if (now - lastLiveFireMs > 55L) {
                        lastLiveFireMs = now
                        onLiveMaskChanged?.invoke()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragHandle = 0
                    invalidate()
                    onStrokeDone?.invoke()
                }
            }
            return true
        }

        if (maskMode == 2 || maskMode == 3 || maskMode == 5) {
            val cx = rect.left + radCx * rw
            val cy = rect.top + radCy * rh
            val r = (radR * min(rw, rh)).coerceAtLeast(28f * dens)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    hideRedWhileAdjusting = false
                    val distEdge = hypot(event.x - (cx + r), event.y - cy)
                    val distRing = kotlin.math.abs(hypot(event.x - cx, event.y - cy) - r)
                    dragHandle = if (distEdge < 34f * dens || distRing < 24f * dens) 2 else 1
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragHandle == 2) {
                        val nr = hypot(event.x - cx, event.y - cy) / min(rw, rh).coerceAtLeast(1f)
                        radR = nr.coerceIn(0.08f, 0.95f)
                    } else {
                        radCx = ((event.x - rect.left) / rw).coerceIn(0.02f, 0.98f)
                        radCy = ((event.y - rect.top) / rh).coerceIn(0.02f, 0.98f)
                    }
                    invalidate()
                    val now = System.currentTimeMillis()
                    if (now - lastLiveFireMs > 55L) {
                        lastLiveFireMs = now
                        onLiveMaskChanged?.invoke()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragHandle = 0
                    invalidate()
                    onStrokeDone?.invoke()
                }
            }
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hideRedWhileAdjusting = false
                curPath = Path().apply { moveTo(event.x, event.y) }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                curPath?.lineTo(event.x, event.y)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                curPath?.let { strokes.add(Stroke(it, brushSizePx, featherPct, eraseMode)) }
                curPath = null
                invalidate()
                onStrokeDone?.invoke()
            }
        }
        return true
    }

    fun renderMaskBitmap(targetW: Int, targetH: Int, blackWhiteForApi: Boolean = false): Bitmap {
        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (blackWhiteForApi) c.drawColor(Color.BLACK) else c.drawColor(Color.TRANSPARENT)
        val fg = Color.WHITE
        val bg = if (blackWhiteForApi) Color.BLACK else Color.TRANSPARENT

        when (maskMode) {
            1, 4 -> {
                val y0 = gradStartY * targetH; val y1 = gradEndY * targetH
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = LinearGradient(0f, y0, 0f, y1, if (invertMask) fg else bg, if (invertMask) bg else fg, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), p)
            }
            2, 3, 5 -> {
                val cx = radCx * targetW; val cy = radCy * targetH
                val r = (radR * min(targetW, targetH)).coerceAtLeast(24f)
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = RadialGradient(cx, cy, r, if (invertMask) bg else fg, if (invertMask) fg else bg, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), p)
            }
            else -> {
                val rect = activeRect()
                val rw = rect.width().coerceAtLeast(1f)
                val rh = rect.height().coerceAtLeast(1f)
                val sx = targetW.toFloat() / rw
                val sy = targetH.toFloat() / rh
                c.save()
                c.scale(sx, sy)
                c.translate(-rect.left, -rect.top)
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                for (st in strokes) {
                    if (st.isErase) {
                        if (blackWhiteForApi) {
                            p.xfermode = null
                            p.color = Color.BLACK
                        } else {
                            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                            p.color = Color.TRANSPARENT
                        }
                    } else {
                        p.xfermode = null
                        p.color = fg
                    }
                    p.strokeWidth = st.widthPx
                    applyBrushBlur(p, st.widthPx, st.featherPct)
                    c.drawPath(st.path, p)
                }
                c.restore()
            }
        }
        return bmp
    }
}

class LightroomSliderView(context: Context) : View(context) {
    var label: String = ""
    var minVal: Int = -100
    var maxVal: Int = 100
    var defaultVal: Int = 0
    var isExposureFormat: Boolean = false
    var isDegreeFormat: Boolean = false
    var trackGradientColors: IntArray? = null
        set(v) {
            field = v
            invalidate()
        }
    var value: Int = 0
        set(v) {
            field = v.coerceIn(minVal, maxVal)
            invalidate()
        }
    var onValueChanged: ((Int) -> Unit)? = null
    var onValueCommitted: ((Int) -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4D6DE")
        textSize = 13f * d
    }
    private val pVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6E8F0")
        textSize = 13f * d
        textAlign = Paint.Align.RIGHT
    }
    private val pUnderline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2589FF")
        strokeWidth = 2f * d
    }
    private val pTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4C4E58")
        strokeWidth = 2.2f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val pActive = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6E8F0")
        strokeWidth = 2.6f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val pThumbFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#18181E")
        style = Paint.Style.FILL
    }
    private val pThumbRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * d
    }
    private val dblTapDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            value = defaultVal
            onValueChanged?.invoke(value)
            onValueCommitted?.invoke(value)
            return true
        }
    })
    private var dragging = false
    private var startX = 0f
    private var startY = 0f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (58f * d).toInt())
    }

    private fun formattedValue(): String {
        return when {
            isExposureFormat -> {
                val ev = value / 25.0
                val sign = if (ev > 0.005) "+ " else if (ev < -0.005) "- " else ""
                sign + String.format(Locale("id", "ID"), "%.2f", kotlin.math.abs(ev))
            }
            isDegreeFormat -> {
                val deg = value.toDouble()
                val sign = if (deg > 0.0) "+ " else if (deg < 0.0) "- " else ""
                sign + String.format(Locale("id", "ID"), "%.2f°", kotlin.math.abs(deg))
            }
            else -> when {
                value > 0 -> "+ $value"
                value < 0 -> "- ${-value}"
                else -> "0"
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val padX = 14f * d
        val w = width.toFloat()
        val labelY = 18f * d
        canvas.drawText(label, padX, labelY, pLabel)

        val vText = formattedValue()
        val rightX = w - padX
        canvas.drawText(vText, rightX, labelY, pVal)
        val tw = pVal.measureText(vText).coerceAtLeast(22f * d)
        val uY = labelY + 5f * d
        pUnderline.color = if (value != defaultVal) Color.parseColor("#2589FF") else Color.parseColor("#3B82F6")
        canvas.drawLine(rightX - tw, uY, rightX, uY, pUnderline)

        val trackY = 40f * d
        val leftX = padX
        val span = (rightX - leftX).coerceAtLeast(1f)
        val normVal = (value - minVal).toFloat() / (maxVal - minVal).coerceAtLeast(1).toFloat()
        val thumbX = leftX + normVal * span
        val normZero = (defaultVal - minVal).toFloat() / (maxVal - minVal).coerceAtLeast(1).toFloat()
        val zeroX = leftX + normZero * span

        val grad = trackGradientColors
        if (grad != null && grad.size >= 2) {
            pTrack.shader = LinearGradient(leftX, trackY, rightX, trackY, grad, null, Shader.TileMode.CLAMP)
            pTrack.strokeWidth = 4.5f * d
            canvas.drawLine(leftX, trackY, rightX, trackY, pTrack)
            pTrack.shader = null
            pTrack.strokeWidth = 2.2f * d
            canvas.drawLine(zeroX, trackY - 5f * d, zeroX, trackY + 5f * d, pActive)
        } else {
            canvas.drawLine(leftX, trackY, rightX, trackY, pTrack)
            canvas.drawLine(zeroX, trackY - 4f * d, zeroX, trackY + 4f * d, pTrack)
            canvas.drawLine(zeroX, trackY, thumbX, trackY, pActive)
        }
        // Hollow white Lightroom thumb ring
        val r = 10.5f * d
        canvas.drawCircle(thumbX, trackY, r, pThumbFill)
        canvas.drawCircle(thumbX, trackY, r, pThumbRing)
    }

    private fun updateFromX(x: Float) {
        val padX = 14f * d
        val span = (width - padX * 2f).coerceAtLeast(1f)
        val frac = ((x - padX) / span).coerceIn(0f, 1f)
        val nv = (minVal + kotlin.math.round(frac * (maxVal - minVal))).toInt().coerceIn(minVal, maxVal)
        if (nv != value) {
            value = nv
            onValueChanged?.invoke(nv)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        dblTapDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x; startY = event.y
                dragging = false
                // Tap on top-right value area resets to default
                if (event.y < 26f * d && event.x > width - 80f * d) {
                    value = defaultVal
                    onValueChanged?.invoke(value)
                    onValueCommitted?.invoke(value)
                    return true
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && kotlin.math.abs(event.x - startX) > 6f * d && kotlin.math.abs(event.x - startX) >= kotlin.math.abs(event.y - startY)) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) updateFromX(event.x)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    dragging = false
                    onValueCommitted?.invoke(value)
                } else if (event.actionMasked == MotionEvent.ACTION_UP && event.y >= 26f * d) {
                    val padX = 14f * d
                    val span = (width - padX * 2f).coerceAtLeast(1f)
                    val normVal = (value - minVal).toFloat() / (maxVal - minVal).coerceAtLeast(1).toFloat()
                    val thumbX = padX + normVal * span
                    val step = if (event.x < thumbX - 10f * d) -1 else if (event.x > thumbX + 10f * d) 1 else 0
                    if (step != 0) {
                        val nv = (value + step).coerceIn(minVal, maxVal)
                        if (nv != value) {
                            value = nv
                            onValueChanged?.invoke(nv)
                            onValueCommitted?.invoke(nv)
                        }
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}


class WatermarkPreviewView(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    var photoBitmap: Bitmap? = null
        set(value) { field = value; invalidate() }
    var logoBitmap: Bitmap? = null
        set(value) { field = value; invalidate() }
    var isGraphicMode: Boolean = false
        set(value) { field = value; invalidate() }
    var wmText: String = "© Angle Shoot Media"
        set(value) { field = value; invalidate() }
    var anchorIdx: Int = 7 // 0..8 (3x3 grid; 7 = bottom-center like Lightroom)
        set(value) { field = value.coerceIn(0, 8); invalidate() }
    var sizePct: Int = 15 // 5..60
        set(value) { field = value.coerceIn(5, 60); invalidate() }
    var opacityPct: Int = 80 // 10..100
        set(value) { field = value.coerceIn(10, 100); invalidate() }
    var offsetH: Int = 3 // 0..100
        set(value) { field = value.coerceIn(0, 100); invalidate() }
    var offsetV: Int = 3 // 0..100
        set(value) { field = value.coerceIn(0, 100); invalidate() }
    var rotationDeg: Int = 0 // 0, 90, 180, 270
        set(value) { field = ((value % 360) + 360) % 360; invalidate() }
    var onAnchorPicked: ((Int) -> Unit)? = null

    private val pImg = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pDotBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(145, 220, 224, 232); style = Paint.Style.FILL }
    private val pDotActive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    private val pDotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 40, 42, 50); style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
    private val pDotActiveRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2589FF"); style = Paint.Style.STROKE; strokeWidth = 2.4f * d }
    private val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun photoRect(): RectF {
        val vw = width.toFloat(); val vh = height.toFloat()
        val bmp = photoBitmap ?: return RectF(vw * 0.15f, 8f * d, vw * 0.85f, vh - 8f * d)
        val s = min(vw / bmp.width.coerceAtLeast(1), vh / bmp.height.coerceAtLeast(1))
        val dw = bmp.width * s; val dh = bmp.height * s
        val l = (vw - dw) * 0.5f; val t = (vh - dh) * 0.5f
        return RectF(l, t, l + dw, t + dh)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#08080C"))
        val pr = photoRect()
        photoBitmap?.let { bmp ->
            canvas.drawBitmap(bmp, null, pr, pImg)
        }

        // Draw live watermark at exact anchor + offset + size + opacity + rotation
        val alphaInt = ((opacityPct / 100f) * 255f).toInt().coerceIn(20, 255)
        val col = anchorIdx % 3
        val row = anchorIdx / 3
        val padH = pr.width() * (0.015f + offsetH * 0.0045f)
        val padV = pr.height() * (0.015f + offsetV * 0.0045f)

        if (isGraphicMode && logoBitmap != null) {
            val lb = logoBitmap!!
            val targetW = (pr.width() * (sizePct / 100f)).coerceAtLeast(16f)
            val aspect = lb.height.toFloat() / lb.width.coerceAtLeast(1)
            val targetH = targetW * aspect
            val cx = when (col) {
                0 -> pr.left + padH + targetW * 0.5f
                2 -> pr.right - padH - targetW * 0.5f
                else -> pr.centerX() + (offsetH - 3) * pr.width() * 0.003f
            }
            val cy = when (row) {
                0 -> pr.top + padV + targetH * 0.5f
                2 -> pr.bottom - padV - targetH * 0.5f
                else -> pr.centerY() + (offsetV - 3) * pr.height() * 0.003f
            }
            val lp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }
            canvas.save()
            canvas.rotate(rotationDeg.toFloat(), cx, cy)
            canvas.drawBitmap(lb, null, RectF(cx - targetW * 0.5f, cy - targetH * 0.5f, cx + targetW * 0.5f, cy + targetH * 0.5f), lp)
            canvas.restore()
        } else if (wmText.isNotBlank()) {
            pText.textSize = (pr.width() * (sizePct / 260f)).coerceIn(9f * d, 42f * d)
            pText.color = Color.argb(alphaInt, 255, 255, 255)
            pText.setShadowLayer(4f, 1.5f, 1.5f, Color.argb((alphaInt * 0.7f).toInt(), 0, 0, 0))
            val tw = pText.measureText(wmText)
            val th = pText.textSize
            val cx = when (col) {
                0 -> pr.left + padH + tw * 0.5f
                2 -> pr.right - padH - tw * 0.5f
                else -> pr.centerX() + (offsetH - 3) * pr.width() * 0.003f
            }
            val cy = when (row) {
                0 -> pr.top + padV + th * 0.5f
                2 -> pr.bottom - padV - th * 0.5f
                else -> pr.centerY() + (offsetV - 3) * pr.height() * 0.003f
            }
            canvas.save()
            canvas.rotate(rotationDeg.toFloat(), cx, cy)
            canvas.drawText(wmText, cx - tw * 0.5f, cy + th * 0.35f, pText)
            canvas.restore()
        }

        // Draw 9 Lightroom anchor dots on top of photo
        val mx = pr.width() * 0.10f
        val my = pr.height() * 0.08f
        val xs = floatArrayOf(pr.left + mx, pr.centerX(), pr.right - mx)
        val ys = floatArrayOf(pr.top + my, pr.centerY(), pr.bottom - my)
        for (r in 0..2) {
            for (c in 0..2) {
                val idx = r * 3 + c
                val active = (idx == anchorIdx)
                val rad = if (active) 7.5f * d else 6.2f * d
                canvas.drawCircle(xs[c], ys[r], rad, if (active) pDotActive else pDotBg)
                canvas.drawCircle(xs[c], ys[r], rad, if (active) pDotActiveRing else pDotRing)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP) {
            val pr = photoRect()
            val mx = pr.width() * 0.10f
            val my = pr.height() * 0.08f
            val xs = floatArrayOf(pr.left + mx, pr.centerX(), pr.right - mx)
            val ys = floatArrayOf(pr.top + my, pr.centerY(), pr.bottom - my)
            var bestIdx = anchorIdx; var bestDist = Float.MAX_VALUE
            for (r in 0..2) {
                for (c in 0..2) {
                    val dist = hypot(event.x - xs[c], event.y - ys[r])
                    if (dist < bestDist) { bestDist = dist; bestIdx = r * 3 + c }
                }
            }
            if (bestDist < 54f * d && bestIdx != anchorIdx) {
                anchorIdx = bestIdx
                onAnchorPicked?.invoke(bestIdx)
            }
            return true
        }
        return super.onTouchEvent(event)
    }
}

class CollageThumbView(context: Context, private val slots: List<RectF>, var isActiveSlot: Boolean = false) : View(context) {
    private val d = resources.displayMetrics.density
    private val pBg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pCell = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val pad = 4f * d
        pBg.color = if (isActiveSlot) Color.parseColor("#2A2312") else Color.parseColor("#181922")
        canvas.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), 8f * d, 8f * d, pBg)
        pBorder.color = if (isActiveSlot) Color.parseColor("#D4A72C") else Color.parseColor("#353846")
        canvas.drawRoundRect(RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), 8f * d, 8f * d, pBorder)

        val iw = (w - pad * 2f).coerceAtLeast(4f)
        val ih = (h - pad * 2f).coerceAtLeast(4f)
        pCell.color = if (isActiveSlot) Color.parseColor("#D4A72C") else Color.parseColor("#6B7082")
        val gap = 1.4f * d
        for (s in slots) {
            val r = RectF(
                pad + s.left * iw + gap,
                pad + s.top * ih + gap,
                pad + s.right * iw - gap,
                pad + s.bottom * ih - gap
            )
            if (r.width() > 1f && r.height() > 1f) {
                canvas.drawRoundRect(r, 2f * d, 2f * d, pCell)
            }
        }
    }
}

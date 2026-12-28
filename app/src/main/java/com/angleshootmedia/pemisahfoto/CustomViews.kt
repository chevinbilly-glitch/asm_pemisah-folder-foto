package com.angleshootmedia.pemisahfoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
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
    private var zoomScale = 1f
    private var posX = 0f
    private var posY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1f, 10f)
            applyTransform()
            return true
        }
    })
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            zoomScale = if (zoomScale > 1.5f) 1f else 3f
            posX = 0f; posY = 0f
            applyTransform()
            return true
        }
    })

    init { scaleType = ScaleType.FIT_CENTER }

    private fun applyTransform() {
        scaleX = zoomScale; scaleY = zoomScale
        translationX = posX; translationY = posY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = event.rawX; lastY = event.rawY }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && zoomScale > 1.05f) {
                    posX += event.rawX - lastX
                    posY += event.rawY - lastY
                    val limX = width * (zoomScale - 1f) * 0.5f
                    val limY = height * (zoomScale - 1f) * 0.5f
                    posX = posX.coerceIn(-limX, limX)
                    posY = posY.coerceIn(-limY, limY)
                    applyTransform()
                }
                lastX = event.rawX; lastY = event.rawY
            }
        }
        return true
    }
}


class MaskPaintView(context: Context) : View(context) {
    private data class Stroke(val path: Path, val widthPx: Float, val isErase: Boolean)
    private val strokes = mutableListOf<Stroke>()
    private var curPath: Path? = null
    var brushSizePx: Float = 56f
    var eraseMode: Boolean = false
    var overlayColor: Int = Color.argb(115, 239, 68, 68)
    var onStrokeDone: (() -> Unit)? = null

    private val pDraw = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pErase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.argb(160, 20, 20, 26)
    }

    fun hasStrokes(): Boolean = strokes.isNotEmpty()
    fun undo() { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.lastIndex); invalidate() } }
    fun clearAll() { strokes.clear(); curPath = null; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (st in strokes) {
            val pt = if (st.isErase) pErase else pDraw.apply { color = overlayColor }
            pt.strokeWidth = st.widthPx
            canvas.drawPath(st.path, pt)
        }
        curPath?.let { cp ->
            val pt = if (eraseMode) pErase else pDraw.apply { color = overlayColor }
            pt.strokeWidth = brushSizePx
            canvas.drawPath(cp, pt)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                curPath = Path().apply { moveTo(event.x, event.y) }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                curPath?.lineTo(event.x, event.y)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                curPath?.let { strokes.add(Stroke(it, brushSizePx, eraseMode)) }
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
        if (blackWhiteForApi) c.drawColor(Color.BLACK)
        val sx = targetW.toFloat() / width.coerceAtLeast(1)
        val sy = targetH.toFloat() / height.coerceAtLeast(1)
        val avgS = (sx + sy) * 0.5f
        val pOn = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            color = Color.WHITE
        }
        val pOff = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            color = if (blackWhiteForApi) Color.BLACK else Color.TRANSPARENT
            if (!blackWhiteForApi) xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        c.save()
        c.scale(sx, sy)
        for (st in strokes) {
            val pt = if (st.isErase) pOff else pOn
            pt.strokeWidth = st.widthPx * (avgS / avgS.coerceAtLeast(0.01f))
            c.drawPath(st.path, pt)
        }
        c.restore()
        return bmp
    }
}

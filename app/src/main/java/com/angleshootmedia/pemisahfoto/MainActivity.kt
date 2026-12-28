package com.angleshootmedia.pemisahfoto

import android.Manifest
import android.app.ActivityManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private val bgDark = Color.parseColor("#0F0F14")
    private val cardBg = Color.parseColor("#181822")
    private val gold = Color.parseColor("#D4A72C")
    private val textPri = Color.parseColor("#F1F2F6")
    private val textMuted = Color.parseColor("#9498A8")
    private val emerald = Color.parseColor("#34D399")
    private val danger = Color.parseColor("#F87171")

    private val uiScope = CoroutineScope(Dispatchers.Main + Job())
    private val prefs by lazy { getSharedPreferences("as_media_prefs", Context.MODE_PRIVATE) }

    private lateinit var pageContainer: FrameLayout
    private val pages = Array<View?>(5) { null }
    private val navBtns = Array<TextView?>(5) { null }
    private var activeTab = 0

    // --- 01 PISAH STATE ---
    private var splitSrcUri: Uri? = null
    private var splitOutUri: Uri? = null
    private var tvSplitSrc: TextView? = null
    private var tvSplitOut: TextView? = null
    private var tvSplitLog: TextView? = null
    private var pbSplit: ProgressBar? = null
    private var etSplitSize: EditText? = null
    private var etSplitPrefix: EditText? = null
    private var sbSplitQuality: SeekBar? = null
    private var cbSplitBlur: CheckBox? = null

    // --- 02 JADWAL STATE ---
    private var bookings: MutableList<BookingItem> = mutableListOf()
    private var calView: BookingCalendarView? = null
    private var tvCalHeader: TextView? = null
    private var tvNextEvent: TextView? = null
    private var tvKpiUpcoming: TextView? = null
    private var tvKpiMonth: TextView? = null
    private var tvKpiPending: TextView? = null
    private var tvKpiRev: TextView? = null
    private var bookingListWrap: LinearLayout? = null
    private var bookingFilterIdx = 0

    // --- 03 GRID IG STATE ---
    private val gridUris = mutableListOf<Uri>()
    private var igGridLayout: GridLayout? = null
    private var igSelectedIdx = -1

    // --- 04 EDITOR STATE ---
    private var edUri: Uri? = null
    private var edOrigPreview: Bitmap? = null
    private var edEditPreview: Bitmap? = null
    private var edShowBefore = false
    private val edParams = EditParams()
    private var edIsJpgMode = true
    private var ivEdPreview: ZoomImageView? = null
    private var tvEdExifBrief: TextView? = null
    private var curveView: PointCurveView? = null
    private var cgMidWheel: ColorWheelView? = null
    private var cgShdWheel: ColorWheelView? = null
    private var cgHiWheel: ColorWheelView? = null
    private var edRenderJob: Job? = null
    private val edSliders = mutableMapOf<String, SeekBar>()

    // --- 05 SETTINGS STATE ---
    private var tvPerfInfo: TextView? = null

    // Pickers
    private val pickSplitSrc = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            splitSrcUri = uri
            tvSplitSrc?.text = "Sumber: ${DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment}"
        }
    }
    private val pickSplitOut = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            splitOutUri = uri
            tvSplitOut?.text = "Tujuan: ${DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment}"
        }
    }
    private val pickIgPhotos = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            gridUris.addAll(0, uris)
            refreshIgGrid()
        }
    }
    private val pickEditorPhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) loadEditorPhoto(uri)
    }
    private val reqNotifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            reqNotifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        BookingAlarmReceiver.ensureChannel(this)
        bookings = BookingStore.load(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgDark)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Header bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#13131A"))
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val titleTv = TextView(this).apply {
            text = "AS_MEDIA"
            setTextColor(gold)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badgeTv = TextView(this).apply {
            text = "MOBILE PRO • ${getRecommendedThreads()}T"
            setTextColor(textMuted)
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
        }
        header.addView(titleTv)
        header.addView(badgeTv)
        root.addView(header)

        // Page container
        pageContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        pages[0] = buildSplitPage()
        pages[1] = buildBookingPage()
        pages[2] = buildIgGridPage()
        pages[3] = buildEditorPage()
        pages[4] = buildSettingsPage()
        for (i in 0..4) {
            pages[i]?.visibility = if (i == 0) View.VISIBLE else View.GONE
            pageContainer.addView(pages[i])
        }
        root.addView(pageContainer)

        // Bottom 5-tab navigation bar
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#13131A"))
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }
        val labels = arrayOf("01\nPISAH", "02\nJADWAL", "03\nGRID IG", "04\nEDITOR", "05\nSETELAN")
        for (i in 0..4) {
            val idx = i
            val btn = TextView(this).apply {
                text = labels[i]
                gravity = Gravity.CENTER
                textSize = 10f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(6), 0, dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { switchTab(idx) }
            }
            navBtns[i] = btn
            nav.addView(btn)
        }
        root.addView(nav)
        setContentView(root)

        WindowCompat.getInsetsController(window, root)?.apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            header.setPadding(dp(14), dp(10) + bars.top, dp(14), dp(10))
            nav.setPadding(dp(4), dp(6), dp(4), dp(8) + bars.bottom)
            v.setPadding(bars.left, 0, bars.right, 0)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        val openTab = intent?.getIntExtra("open_tab", 0) ?: 0
        switchTab(openTab)
    }

    private fun switchTab(idx: Int) {
        activeTab = idx
        for (i in 0..4) {
            pages[i]?.visibility = if (i == idx) View.VISIBLE else View.GONE
            val active = (i == idx)
            navBtns[i]?.setTextColor(if (active) gold else textMuted)
            navBtns[i]?.background = if (active) roundBg(Color.parseColor("#2A2312"), 10f, gold, 1) else null
        }
        if (idx == 1) refreshBookingUi()
        if (idx == 4) refreshPerfInfo()
    }

    // ==================== 01 PISAH & KOMPRES ====================
    private fun buildSplitPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(16))
        }
        val card = makeCard()
        card.addView(sectionTitle("PEMISAH FOLDER, KOMPRES & SCAN BLUR"))
        tvSplitSrc = makeInfoLine("Sumber: Belum dipilih")
        tvSplitOut = makeInfoLine("Tujuan: Belum dipilih")
        card.addView(tvSplitSrc)
        card.addView(tvSplitOut)

        val rowPick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val bSrc = makeBtn("PILIH SUMBER", false) { pickSplitSrc.launch(null) }
        val bOut = makeBtn("PILIH TUJUAN", false) { pickSplitOut.launch(null) }
        rowPick.addView(bSrc, LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(4) })
        rowPick.addView(bOut, LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(4) })
        card.addView(rowPick)

        card.addView(fieldLabel("Jumlah foto per folder"))
        etSplitSize = makeInput("200", InputType.TYPE_CLASS_NUMBER)
        card.addView(etSplitSize)

        card.addView(fieldLabel("Prefix rename (kosongkan jika tetap asli)"))
        etSplitPrefix = makeInput("ASM_", InputType.TYPE_CLASS_TEXT)
        card.addView(etSplitPrefix)

        val qLabel = fieldLabel("Kualitas JPG: 90%")
        sbSplitQuality = SeekBar(this).apply {
            max = 100; progress = 90
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    qLabel.text = "Kualitas JPG: ${max(30, p)}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        card.addView(qLabel)
        card.addView(sbSplitQuality)

        cbSplitBlur = CheckBox(this).apply {
            text = "Pisahkan foto blur otomatis (Skor < 45)"
            setTextColor(textPri)
            textSize = 12f
        }
        card.addView(cbSplitBlur)

        val btnRun = makeBtn("MULAI PROSES TURBO", true) { startSplitBatch() }
        card.addView(btnRun, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(8) })

        pbSplit = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)).apply { topMargin = dp(10) }
        }
        tvSplitLog = makeInfoLine("Siap memproses. Kecepatan otomatis menyesuaikan spek HP.")
        card.addView(pbSplit)
        card.addView(tvSplitLog)

        col.addView(card)
        sv.addView(col)
        return sv
    }

    private fun startSplitBatch() {
        val src = splitSrcUri ?: run { toast("Pilih folder sumber dulu."); return }
        val out = splitOutUri ?: run { toast("Pilih folder tujuan dulu."); return }
        val perFolder = max(1, etSplitSize?.text?.toString()?.toIntOrNull() ?: 200)
        val prefix = etSplitPrefix?.text?.toString()?.trim() ?: ""
        val quality = max(30, sbSplitQuality?.progress ?: 90)
        val checkBlur = cbSplitBlur?.isChecked == true
        val threads = getRecommendedThreads()

        tvSplitLog?.text = "Memindai file... (Mode $threads thread)"
        pbSplit?.progress = 0

        uiScope.launch {
            val t0 = System.currentTimeMillis()
            val files = withContext(Dispatchers.IO) {
                DocumentFile.fromTreeUri(this@MainActivity, src)
                    ?.listFiles()
                    ?.filter { it.isFile && (it.type?.startsWith("image/") == true || it.name?.lowercase()?.endsWith(".jpg") == true || it.name?.lowercase()?.endsWith(".jpeg") == true) }
                    ?.sortedBy { it.name ?: "" }
                    ?: emptyList()
            }
            if (files.isEmpty()) {
                tvSplitLog?.text = "Tidak ada file gambar ditemukan di folder sumber."
                return@launch
            }
            val outRoot = DocumentFile.fromTreeUri(this@MainActivity, out) ?: return@launch
            val done = AtomicInteger(0)
            val blurCnt = AtomicInteger(0)
            val sem = Semaphore(threads)
            val blurDir = if (checkBlur) (outRoot.findFile("BLUR") ?: outRoot.createDirectory("BLUR")) else null

            withContext(Dispatchers.IO) {
                val folderCache = mutableMapOf<Int, DocumentFile?>()
                files.mapIndexed { idx, doc ->
                    async {
                        sem.withPermit {
                            try {
                                val bytes = contentResolver.openInputStream(doc.uri)?.use { it.readBytes() } ?: return@withPermit
                                val isBlur = if (checkBlur) {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                                    val score = if (bmp != null) PhotoEngine.computeBlurScore(bmp) else 999.0
                                    bmp?.recycle()
                                    score < 45.0
                                } else false

                                val targetDir = if (isBlur && blurDir != null) {
                                    blurCnt.incrementAndGet()
                                    blurDir
                                } else {
                                    val fIdx = (idx / perFolder) + 1
                                    synchronized(folderCache) {
                                        folderCache.getOrPut(fIdx) {
                                            val name = "Batch_${String.format("%02d", fIdx)}"
                                            outRoot.findFile(name) ?: outRoot.createDirectory(name)
                                        }
                                    } ?: outRoot
                                }

                                val outName = if (prefix.isNotEmpty()) "${prefix}${String.format("%04d", idx + 1)}.jpg" else (doc.name ?: "foto_${idx + 1}.jpg")
                                val outBytes = if (quality < 98) {
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    if (bmp != null) {
                                        val baos = ByteArrayOutputStream()
                                        bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                                        bmp.recycle()
                                        baos.toByteArray()
                                    } else bytes
                                } else bytes

                                val newFile = targetDir.createFile("image/jpeg", outName)
                                if (newFile != null) {
                                    contentResolver.openOutputStream(newFile.uri)?.use { it.write(outBytes) }
                                }
                            } catch (_: Exception) {}
                            val d = done.incrementAndGet()
                            if (d % 5 == 0 || d == files.size) {
                                val elapsed = max(0.1, (System.currentTimeMillis() - t0) / 1000.0)
                                val fps = d / elapsed
                                withContext(Dispatchers.Main) {
                                    pbSplit?.progress = (d * 100) / files.size
                                    tvSplitLog?.text = "Selesai $d / ${files.size} • Blur: ${blurCnt.get()} • ${String.format("%.1f", fps)} foto/dtk"
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
            val sec = (System.currentTimeMillis() - t0) / 1000.0
            tvSplitLog?.text = "SELESAI! ${done.get()} foto dalam ${String.format("%.1f", sec)} dtk (Blur dipisah: ${blurCnt.get()})."
            toast("Proses batch selesai!")
        }
    }

    // ==================== 02 JADWAL & BOOKING ====================
    private fun buildBookingPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(16))
        }

        // 4 KPI row
        val kpiRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tvKpiUpcoming = TextView(this); tvKpiMonth = TextView(this); tvKpiPending = TextView(this); tvKpiRev = TextView(this)
        kpiRow.addView(makeKpiChip("MENDATANG", tvKpiUpcoming!!, gold))
        kpiRow.addView(makeKpiChip("BULAN INI", tvKpiMonth!!, emerald))
        kpiRow.addView(makeKpiChip("PENDING DP", tvKpiPending!!, Color.parseColor("#F59E0B")))
        kpiRow.addView(makeKpiChip("OMZET BLN", tvKpiRev!!, textPri))
        col.addView(kpiRow)

        // Calendar card
        val calCard = makeCard()
        val calHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val bPrev = makeSmallBtn("<") {
            calView?.let {
                val c = Calendar.getInstance().apply { set(it.year, it.month, 1); add(Calendar.MONTH, -1) }
                it.year = c.get(Calendar.YEAR); it.month = c.get(Calendar.MONTH); it.invalidate()
                refreshBookingUi()
            }
        }
        tvCalHeader = TextView(this).apply {
            gravity = Gravity.CENTER; setTextColor(gold); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val bNext = makeSmallBtn(">") {
            calView?.let {
                val c = Calendar.getInstance().apply { set(it.year, it.month, 1); add(Calendar.MONTH, 1) }
                it.year = c.get(Calendar.YEAR); it.month = c.get(Calendar.MONTH); it.invalidate()
                refreshBookingUi()
            }
        }
        calHdr.addView(bPrev); calHdr.addView(tvCalHeader); calHdr.addView(bNext)
        calCard.addView(calHdr)

        calView = BookingCalendarView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)).apply { topMargin = dp(6) }
            onDateSelected = {
                bookingFilterIdx = 2
                refreshBookingUi()
            }
        }
        calCard.addView(calView)
        tvNextEvent = makeInfoLine("Jadwal terdekat: Belum ada")
        tvNextEvent?.setTextColor(gold)
        calCard.addView(tvNextEvent)
        col.addView(calCard)

        // Action row
        val actRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(6))
        }
        val bNew = makeBtn("+ BOOKING BARU", true) { showBookingDialog(null) }
        val bAll = makeBtn("SEMUA", false) { bookingFilterIdx = 0; refreshBookingUi() }
        val bCsv = makeBtn("CSV", false) { shareBookingsCsv() }
        actRow.addView(bNew, LinearLayout.LayoutParams(0, dp(40), 2f).apply { rightMargin = dp(4) })
        actRow.addView(bAll, LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(4) })
        actRow.addView(bCsv, LinearLayout.LayoutParams(0, dp(40), 1f))
        col.addView(actRow)

        bookingListWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(bookingListWrap)

        sv.addView(col)
        return sv
    }

    private fun refreshBookingUi() {
        val cv = calView ?: return
        cv.bookings = bookings
        cv.invalidate()
        val bln = arrayOf("JANUARI", "FEBRUARI", "MARET", "APRIL", "MEI", "JUNI", "JULI", "AGUSTUS", "SEPTEMBER", "OKTOBER", "NOVEMBER", "DESEMBER")
        tvCalHeader?.text = "${bln[cv.month]} ${cv.year}"

        val now = System.currentTimeMillis()
        var upcoming = 0; var monthCnt = 0; var pending = 0; var rev = 0L
        var nearest: BookingItem? = null
        val cal = Calendar.getInstance()
        for (b in bookings) {
            cal.timeInMillis = b.eventTimeMillis
            val active = b.status != "BATAL" && b.status != "SELESAI"
            if (active && b.eventTimeMillis >= now - 7_200_000L) {
                upcoming++
                if (nearest == null || b.eventTimeMillis < nearest.eventTimeMillis) nearest = b
            }
            if (cal.get(Calendar.YEAR) == cv.year && cal.get(Calendar.MONTH) == cv.month && b.status != "BATAL") {
                monthCnt++; rev += b.totalFee
            }
            if (b.status == "BOOKED" || b.status == "DP") pending++
        }
        tvKpiUpcoming?.text = upcoming.toString()
        tvKpiMonth?.text = monthCnt.toString()
        tvKpiPending?.text = pending.toString()
        tvKpiRev?.text = formatShortRp(rev)

        tvNextEvent?.text = if (nearest != null) {
            val hrs = ((nearest.eventTimeMillis - now) / 3_600_000L).coerceAtLeast(0)
            "Terdekat: ${nearest.eventName} • ${nearest.formattedDateTime()} (${hrs}j lagi)"
        } else "Belum ada jadwal mendatang."

        val wrap = bookingListWrap ?: return
        wrap.removeAllViews()
        val filtered = bookings.filter {
            if (bookingFilterIdx == 2) it.formattedDayKey() == cv.selectedDayKey else true
        }.sortedBy { it.eventTimeMillis }

        if (filtered.isEmpty()) {
            wrap.addView(makeInfoLine("Tidak ada jadwal pada filter ini."))
            return
        }
        for (b in filtered) {
            val c = makeCard()
            val t = TextView(this).apply {
                text = "${b.eventName} [${b.status}]"
                setTextColor(textPri); textSize = 14f; typeface = Typeface.DEFAULT_BOLD
            }
            val sub = makeInfoLine("${b.formattedDateTime()} • ${b.category}\nClient: ${b.clientName} • ${b.location}\nTotal: Rp ${nf(b.totalFee)} | DP: Rp ${nf(b.dpPaid)} | Sisa: Rp ${nf(b.remainingFee())}")
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val bEdit = makeSmallBtn("EDIT") { showBookingDialog(b) }
            val bWa = makeSmallBtn("WA") { openWhatsApp(b) }
            val bDone = makeSmallBtn("OK") {
                b.status = "SELESAI"
                BookingAlarmReceiver.cancel(this, b.id)
                BookingStore.save(this, bookings)
                refreshBookingUi()
            }
            val bDel = makeSmallBtn("HAPUS") {
                BookingAlarmReceiver.cancel(this, b.id)
                bookings.remove(b)
                BookingStore.save(this, bookings)
                refreshBookingUi()
            }
            row.addView(bEdit, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
            row.addView(bWa, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
            row.addView(bDone, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
            row.addView(bDel, LinearLayout.LayoutParams(0, dp(36), 1f))
            c.addView(t); c.addView(sub); c.addView(row)
            wrap.addView(c)
        }
    }

    private fun showBookingDialog(existing: BookingItem?) {
        val isNew = existing == null
        val item = existing ?: BookingItem()
        val cal = Calendar.getInstance().apply { timeInMillis = item.eventTimeMillis }

        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(cardBg)
        }
        val etName = makeInput("Nama Event", InputType.TYPE_CLASS_TEXT).apply { setText(item.eventName) }
        val etClient = makeInput("Nama Client", InputType.TYPE_CLASS_TEXT).apply { setText(item.clientName) }
        val etPhone = makeInput("No. WA (08...)", InputType.TYPE_CLASS_PHONE).apply { setText(item.phone) }
        val etLoc = makeInput("Lokasi", InputType.TYPE_CLASS_TEXT).apply { setText(item.location) }
        val etFee = makeInput("Harga Total (Rp)", InputType.TYPE_CLASS_NUMBER).apply { setText(item.totalFee.toString()) }
        val etDp = makeInput("DP Masuk (Rp)", InputType.TYPE_CLASS_NUMBER).apply { setText(item.dpPaid.toString()) }
        val etNotes = makeInput("Catatan", InputType.TYPE_CLASS_TEXT).apply { setText(item.notes) }

        val tvDt = makeInfoLine(SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(cal.time))
        val bDt = makeBtn("UBAH TANGGAL & JAM", false) {
            DatePickerDialog(this, { _, y, m, d ->
                cal.set(y, m, d)
                TimePickerDialog(this, { _, h, mn ->
                    cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, mn)
                    tvDt.text = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(cal.time)
                }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        val cats = arrayOf("Running Event", "Wedding", "Prewedding", "Portrait", "Product / UMKM", "Lainnya")
        val spCat = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cats); setSelection(cats.indexOf(item.category).coerceAtLeast(0)) }
        val sts = arrayOf("BOOKED", "DP", "LUNAS", "SELESAI", "BATAL")
        val spSt = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, sts); setSelection(sts.indexOf(item.status).coerceAtLeast(0)) }
        val alLabels = arrayOf("Alarm Off", "Tepat Waktu", "15 mnt sebelum", "1 jam sebelum", "3 jam sebelum", "H-1")
        val alVals = intArrayOf(-1, 0, 15, 60, 180, 1440)
        val spAl = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, alLabels); setSelection(alVals.indexOf(item.alarmMinutes).coerceAtLeast(3)) }

        wrap.addView(etName); wrap.addView(etClient); wrap.addView(etPhone)
        wrap.addView(tvDt); wrap.addView(bDt)
        wrap.addView(fieldLabel("Kategori")); wrap.addView(spCat)
        wrap.addView(etLoc); wrap.addView(etFee); wrap.addView(etDp)
        wrap.addView(fieldLabel("Status")); wrap.addView(spSt)
        wrap.addView(fieldLabel("Alarm Pengingat")); wrap.addView(spAl)
        wrap.addView(etNotes)

        val sv = ScrollView(this).apply { addView(wrap) }
        AlertDialog.Builder(this)
            .setTitle(if (isNew) "Booking Baru" else "Edit Booking")
            .setView(sv)
            .setPositiveButton("SIMPAN") { _, _ ->
                if (etName.text.isNullOrBlank()) { toast("Nama event wajib diisi."); return@setPositiveButton }
                item.eventName = etName.text.toString().trim()
                item.clientName = etClient.text.toString().trim()
                item.phone = etPhone.text.toString().trim()
                item.eventTimeMillis = cal.timeInMillis
                item.category = cats[spCat.selectedItemPosition]
                item.location = etLoc.text.toString().trim()
                item.totalFee = etFee.text.toString().toLongOrNull() ?: 0L
                item.dpPaid = etDp.text.toString().toLongOrNull() ?: 0L
                item.status = sts[spSt.selectedItemPosition]
                item.alarmMinutes = alVals[spAl.selectedItemPosition]
                item.notes = etNotes.text.toString().trim()
                if (isNew) bookings.add(item)
                BookingStore.save(this, bookings)
                BookingAlarmReceiver.schedule(this, item)
                refreshBookingUi()
                toast("Jadwal tersimpan & alarm diatur!")
            }
            .setNegativeButton("BATAL", null)
            .show()
    }

    private fun openWhatsApp(b: BookingItem) {
        var d = b.phone.filter { it.isDigit() }
        if (d.startsWith("0")) d = "62" + d.substring(1)
        if (d.length < 8) { toast("Nomor WA belum lengkap."); return }
        val sisa = if (b.remainingFee() > 0) " (Sisa Rp ${nf(b.remainingFee())})" else ""
        val msg = "Halo Kak ${b.clientName}, mengingatkan jadwal foto *${b.eventName}* pada *${b.formattedDateTime()}* di *${b.location}*. Status: ${b.status}$sisa. Terima kasih - Angle Shoot Media"
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$d?text=${Uri.encode(msg)}")))
    }

    private fun shareBookingsCsv() {
        val csv = BookingStore.toCsv(bookings)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Jadwal Booking AS_Media")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        startActivity(Intent.createChooser(intent, "Bagikan / Simpan CSV Jadwal"))
    }

    // ==================== 03 STUDIO GRID IG ====================
    private fun buildIgGridPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(16))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(makeBtn("+ TAMBAH FOTO", true) { pickIgPhotos.launch("image/*") }, LinearLayout.LayoutParams(0, dp(42), 2f).apply { rightMargin = dp(4) })
        row.addView(makeBtn("BERSIHKAN", false) { gridUris.clear(); igSelectedIdx = -1; refreshIgGrid() }, LinearLayout.LayoutParams(0, dp(42), 1f))
        col.addView(row)
        col.addView(makeInfoLine("Ketuk 2 foto untuk menukar posisi urutan feed IG."))

        igGridLayout = GridLayout(this).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        col.addView(igGridLayout)
        sv.addView(col)
        return sv
    }

    private fun refreshIgGrid() {
        val grid = igGridLayout ?: return
        grid.removeAllViews()
        val cellSize = (resources.displayMetrics.widthPixels - dp(36)) / 3
        for (i in gridUris.indices) {
            val idx = i
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageURI(gridUris[i])
                setBackgroundColor(if (idx == igSelectedIdx) gold else cardBg)
                setPadding(if (idx == igSelectedIdx) dp(3) else dp(1), if (idx == igSelectedIdx) dp(3) else dp(1), if (idx == igSelectedIdx) dp(3) else dp(1), if (idx == igSelectedIdx) dp(3) else dp(1))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellSize; height = cellSize
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                setOnClickListener {
                    if (igSelectedIdx == -1) {
                        igSelectedIdx = idx
                    } else if (igSelectedIdx == idx) {
                        igSelectedIdx = -1
                    } else {
                        val tmp = gridUris[igSelectedIdx]
                        gridUris[igSelectedIdx] = gridUris[idx]
                        gridUris[idx] = tmp
                        igSelectedIdx = -1
                    }
                    refreshIgGrid()
                }
            }
            grid.addView(iv)
        }
    }

    // ==================== 04 EDITOR FOTO ====================
    private fun buildEditorPage(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bgDark) }

        // Top preview area
        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), dp(6), dp(8), dp(4)) }
        topBar.addView(makeSmallBtn("PILIH FOTO") { pickEditorPhoto.launch("image/*") }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { rightMargin = dp(4) })
        topBar.addView(makeSmallBtn("ASLI/EDIT") {
            edShowBefore = !edShowBefore
            ivEdPreview?.setImageBitmap(if (edShowBefore) edOrigPreview else edEditPreview)
        }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { rightMargin = dp(4) })
        topBar.addView(makeSmallBtn("INFO EXIF") { showEditorExifDialog() }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { rightMargin = dp(4) })
        topBar.addView(makeSmallBtn("SIMPAN") { saveEditedFullRes() }, LinearLayout.LayoutParams(0, dp(34), 1f))
        root.addView(topBar)

        ivEdPreview = ZoomImageView(this).apply {
            setBackgroundColor(Color.parseColor("#0A0A0E"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260))
        }
        root.addView(ivEdPreview)
        tvEdExifBrief = makeInfoLine("Pilih foto untuk mulai edit (cubit layar untuk zoom hingga 10x)").apply {
            setPadding(dp(12), dp(2), dp(12), dp(2))
        }
        root.addView(tvEdExifBrief)

        // Controls scroll
        val sv = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), dp(16)) }

        // Preset Mode + 38 Presets
        val pCard = makeCard()
        pCard.addView(sectionTitle("PRESET LR PRO (38 PRESET — JPG & RAW)"))
        val spMode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, arrayOf("Mode: JPG (Halus & Natural)", "Mode: RAW (Full Latitude)"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { edIsJpgMode = (pos == 0) }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        val spPreset = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, PresetCatalog.NAMES)
        }
        val bApply = makeBtn("TERAPKAN PRESET", true) {
            PresetCatalog.applyPreset(spPreset.selectedItemPosition, edIsJpgMode, edParams)
            syncSlidersFromParams()
            scheduleEditorPreview()
        }
        pCard.addView(spMode); pCard.addView(spPreset)
        pCard.addView(bApply, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)).apply { topMargin = dp(6) })
        col.addView(pCard)

        // Sliders card
        val sCard = makeCard()
        sCard.addView(sectionTitle("CAHAYA, WARNA & DETAIL"))
        sCard.addView(makeEdSlider("Exposure", "exp", -100, 100) { edParams.exposure = it })
        sCard.addView(makeEdSlider("Contrast", "con", -100, 100) { edParams.contrast = it })
        sCard.addView(makeEdSlider("Highlights", "hi", -100, 100) { edParams.highlights = it })
        sCard.addView(makeEdSlider("Shadows", "sh", -100, 100) { edParams.shadows = it })
        sCard.addView(makeEdSlider("Whites", "wh", -100, 100) { edParams.whites = it })
        sCard.addView(makeEdSlider("Blacks", "bl", -100, 100) { edParams.blacks = it })
        sCard.addView(makeEdSlider("Temperature", "tmp", -100, 100) { edParams.temp = it })
        sCard.addView(makeEdSlider("Tint", "tnt", -100, 100) { edParams.tint = it })
        sCard.addView(makeEdSlider("Vibrance", "vib", -100, 100) { edParams.vibrance = it })
        sCard.addView(makeEdSlider("Saturation", "sat", -100, 100) { edParams.saturation = it })
        sCard.addView(makeEdSlider("Vignette", "vig", -100, 100) { edParams.vignette = it })
        sCard.addView(makeEdSlider("Grain", "grn", 0, 100) { edParams.grain = it })
        sCard.addView(makeEdSlider("Sharpness", "shp", 0, 100) { edParams.sharpness = it })
        col.addView(sCard)

        // Point Curve Card
        val cCard = makeCard()
        cCard.addView(sectionTitle("POINT CURVE & REFINE SATURATION"))
        curveView = PointCurveView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160))
            onCurveChanged = {
                edParams.curvePoints = points.toMutableList()
                scheduleEditorPreview()
            }
        }
        cCard.addView(curveView)
        cCard.addView(makeEdSlider("Refine Saturation", "rsat", 0, 100) { edParams.curveRefineSat = it }.also {
            edSliders["rsat"]?.progress = 100
        })
        cCard.addView(makeSmallBtn("RESET CURVE") {
            edParams.curvePoints = mutableListOf(android.graphics.PointF(0f, 0f), android.graphics.PointF(1f, 1f))
            curveView?.points = edParams.curvePoints.toMutableList()
            curveView?.invalidate()
            scheduleEditorPreview()
        })
        col.addView(cCard)

        // Color Grading Card
        val cgCard = makeCard()
        cgCard.addView(sectionTitle("COLOR GRADING (3-WAY WHEELS)"))
        val cgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        cgMidWheel = ColorWheelView(this).apply {
            onWheelChanged = { h, s -> edParams.cgMidHue = h; edParams.cgMidSat = s; scheduleEditorPreview() }
        }
        cgShdWheel = ColorWheelView(this).apply {
            onWheelChanged = { h, s -> edParams.cgShdHue = h; edParams.cgShdSat = s; scheduleEditorPreview() }
        }
        cgHiWheel = ColorWheelView(this).apply {
            onWheelChanged = { h, s -> edParams.cgHiHue = h; edParams.cgHiSat = s; scheduleEditorPreview() }
        }
        cgRow.addView(cgMidWheel, LinearLayout.LayoutParams(0, dp(96), 1f))
        cgRow.addView(cgShdWheel, LinearLayout.LayoutParams(0, dp(96), 1f))
        cgRow.addView(cgHiWheel, LinearLayout.LayoutParams(0, dp(96), 1f))
        cgCard.addView(cgRow)
        cgCard.addView(makeInfoLine("Midtones  •  Shadows  •  Highlights"))
        col.addView(cgCard)

        // Watermark & Rotate
        val wmCard = makeCard()
        wmCard.addView(sectionTitle("WATERMARK & PUTAR"))
        val etWm = makeInput("Teks watermark (contoh: @angleshoot.media)", InputType.TYPE_CLASS_TEXT)
        wmCard.addView(etWm)
        val wmRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        wmRow.addView(makeSmallBtn("TERAPKAN WM") { edParams.watermarkText = etWm.text.toString(); scheduleEditorPreview() }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        wmRow.addView(makeSmallBtn("PUTAR 90°") { edParams.rotationDeg = (edParams.rotationDeg + 90f) % 360f; scheduleEditorPreview() }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        wmRow.addView(makeSmallBtn("RESET ALL") { edParams.reset(); syncSlidersFromParams(); scheduleEditorPreview() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        wmCard.addView(wmRow)
        col.addView(wmCard)

        sv.addView(col)
        root.addView(sv)
        return root
    }

    private fun makeEdSlider(label: String, key: String, minV: Int, maxV: Int, onChange: (Int) -> Unit): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val tv = TextView(this).apply { text = "$label: 0"; setTextColor(textMuted); textSize = 11f }
        val sb = SeekBar(this).apply {
            max = maxV - minV
            progress = -minV
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = p + minV
                    tv.text = "$label: $v"
                    if (fromUser) { onChange(v); scheduleEditorPreview() }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        edSliders[key] = sb
        box.addView(tv); box.addView(sb)
        return box
    }

    private fun syncSlidersFromParams() {
        edSliders["exp"]?.progress = edParams.exposure + 100
        edSliders["con"]?.progress = edParams.contrast + 100
        edSliders["hi"]?.progress = edParams.highlights + 100
        edSliders["sh"]?.progress = edParams.shadows + 100
        edSliders["wh"]?.progress = edParams.whites + 100
        edSliders["bl"]?.progress = edParams.blacks + 100
        edSliders["tmp"]?.progress = edParams.temp + 100
        edSliders["tnt"]?.progress = edParams.tint + 100
        edSliders["vib"]?.progress = edParams.vibrance + 100
        edSliders["sat"]?.progress = edParams.saturation + 100
        edSliders["vig"]?.progress = edParams.vignette + 100
        edSliders["grn"]?.progress = edParams.grain
        edSliders["shp"]?.progress = edParams.sharpness
        edSliders["rsat"]?.progress = edParams.curveRefineSat
        curveView?.points = edParams.curvePoints.toMutableList(); curveView?.invalidate()
        cgMidWheel?.apply { hueDeg = edParams.cgMidHue; satPct = edParams.cgMidSat; invalidate() }
        cgShdWheel?.apply { hueDeg = edParams.cgShdHue; satPct = edParams.cgShdSat; invalidate() }
        cgHiWheel?.apply { hueDeg = edParams.cgHiHue; satPct = edParams.cgHiSat; invalidate() }
    }

    private fun loadEditorPhoto(uri: Uri) {
        edUri = uri
        uiScope.launch {
            val bmp = withContext(Dispatchers.IO) { decodeScaled(uri, 1080) }
            if (bmp == null) { toast("Gagal membaca foto."); return@launch }
            edOrigPreview = bmp
            edEditPreview = bmp
            edShowBefore = false
            ivEdPreview?.setImageBitmap(bmp)
            tvEdExifBrief?.text = "Foto dimuat (${bmp.width}x${bmp.height} preview) — siap edit."
            scheduleEditorPreview()
        }
    }

    private fun scheduleEditorPreview() {
        val src = edOrigPreview ?: return
        edRenderJob?.cancel()
        edRenderJob = uiScope.launch {
            val edited = withContext(Dispatchers.Default) { PhotoEngine.applyEdits(src, edParams) }
            edEditPreview = edited
            if (!edShowBefore) ivEdPreview?.setImageBitmap(edited)
        }
    }

    private fun showEditorExifDialog() {
        val uri = edUri ?: run { toast("Pilih foto dulu."); return }
        val info = try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val ex = ExifInterface(stream)
                buildString {
                    appendLine("Kamera: ${ex.getAttribute(ExifInterface.TAG_MODEL) ?: "-"}")
                    appendLine("Lensa: ${ex.getAttribute(ExifInterface.TAG_LENS_MODEL) ?: "-"}")
                    appendLine("Shutter: ${ex.getAttribute(ExifInterface.TAG_EXPOSURE_TIME) ?: "-"} s")
                    appendLine("Aperture: f/${ex.getAttribute(ExifInterface.TAG_F_NUMBER) ?: "-"}")
                    appendLine("ISO: ${ex.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY) ?: "-"}")
                    appendLine("Focal Length: ${ex.getAttribute(ExifInterface.TAG_FOCAL_LENGTH) ?: "-"}")
                    appendLine("Tanggal: ${ex.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: "-"}")
                    appendLine("Resolusi: ${ex.getAttribute(ExifInterface.TAG_IMAGE_WIDTH) ?: "-"} x ${ex.getAttribute(ExifInterface.TAG_IMAGE_LENGTH) ?: "-"}")
                }
            } ?: "Tidak ada data EXIF."
        } catch (e: Exception) { "Gagal membaca EXIF: ${e.message}" }
        AlertDialog.Builder(this).setTitle("Info & Detail EXIF").setMessage(info).setPositiveButton("TUTUP", null).show()
    }

    private fun saveEditedFullRes() {
        val uri = edUri ?: run { toast("Pilih foto dulu."); return }
        toast("Menyimpan resolusi tinggi ke Pictures/AS_Media...")
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val full = decodeScaled(uri, 4096) ?: return@withContext false
                    val outBmp = PhotoEngine.applyEdits(full, edParams)
                    val cv = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "AS_Media_${System.currentTimeMillis()}.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AS_Media")
                        }
                    }
                    val target = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return@withContext false
                    contentResolver.openOutputStream(target)?.use { outBmp.compress(Bitmap.CompressFormat.JPEG, 94, it) }
                    full.recycle(); outBmp.recycle()
                    true
                } catch (_: Exception) { false }
            }
            toast(if (ok) "Berhasil disimpan ke Galeri (Pictures/AS_Media)!" else "Gagal menyimpan foto.")
        }
    }

    // ==================== 05 SETELAN ====================
    private fun buildSettingsPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(16)) }

        val perfCard = makeCard()
        perfCard.addView(sectionTitle("PERFORMA OTOMATIS (AUTO-SCALE SPEK HP)"))
        tvPerfInfo = makeInfoLine("")
        perfCard.addView(tvPerfInfo)
        val modes = arrayOf("Auto (Sesuai Spek HP)", "Hemat RAM (1 Thread)", "Turbo (Multi-Core)")
        val spPerf = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, modes)
            setSelection(prefs.getInt("perf_mode", 0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    prefs.edit().putInt("perf_mode", pos).apply()
                    refreshPerfInfo()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        perfCard.addView(spPerf)
        col.addView(perfCard)

        val aiCard = makeCard()
        aiCard.addView(sectionTitle("HAPUS OBJEK AI (BYOK API & LAMA OFFLINE)"))
        val spAi = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, arrayOf("Clipdrop Cleanup API (BYOK)", "Stability Erase API (BYOK)"))
            setSelection(prefs.getInt("ai_provider", 0))
        }
        val etKey = makeInput("Masukkan API Key pribadi (opsional)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD).apply {
            setText(prefs.getString("ai_api_key", "") ?: "")
        }
        val bSaveAi = makeBtn("SIMPAN PENGATURAN AI", true) {
            prefs.edit()
                .putInt("ai_provider", spAi.selectedItemPosition)
                .putString("ai_api_key", etKey.text.toString().trim())
                .apply()
            toast("Pengaturan AI tersimpan!")
        }
        aiCard.addView(spAi); aiCard.addView(etKey)
        aiCard.addView(bSaveAi, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(6) })
        aiCard.addView(makeInfoLine("Info LaMa Offline (~208 MB): Direkomendasikan untuk HP RAM 6 GB+. API Key pribadi disimpan lokal di perangkat ini."))
        col.addView(aiCard)

        sv.addView(col)
        return sv
    }

    private fun refreshPerfInfo() {
        val cores = Runtime.getRuntime().availableProcessors()
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        val ramGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        tvPerfInfo?.text = "Terdeteksi: $cores core CPU • ${String.format("%.1f", ramGb)} GB RAM\nThread aktif batch saat ini: ${getRecommendedThreads()} thread."
    }

    private fun getRecommendedThreads(): Int {
        val mode = prefs.getInt("perf_mode", 0)
        val cores = Runtime.getRuntime().availableProcessors()
        val mi = ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        val ramGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        return when (mode) {
            1 -> 1
            2 -> max(2, min(6, cores))
            else -> if (ramGb < 4.5) 1 else if (ramGb < 7.0) 2 else max(2, min(4, cores / 2))
        }
    }

    // ==================== HELPERS ====================
    private fun decodeScaled(uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun makeCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(cardBg, 14f, Color.parseColor("#2E2E3A"), 1)
        setPadding(dp(12), dp(10), dp(12), dp(12))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
    }

    private fun makeKpiChip(title: String, valTv: TextView, color: Int): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundBg(cardBg, 10f, Color.parseColor("#2E2E3A"), 1)
            setPadding(dp(4), dp(8), dp(4), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4); bottomMargin = dp(8) }
        }
        val t = TextView(this).apply { text = title; setTextColor(textMuted); textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD }
        valTv.apply { text = "0"; setTextColor(color); textSize = 13f; typeface = Typeface.DEFAULT_BOLD }
        box.addView(t); box.addView(valTv)
        return box
    }

    private fun sectionTitle(txt: String): TextView = TextView(this).apply {
        text = txt; setTextColor(gold); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
        setPadding(0, 0, 0, dp(6))
    }

    private fun fieldLabel(txt: String): TextView = TextView(this).apply {
        text = txt; setTextColor(textMuted); textSize = 11f
        setPadding(0, dp(6), 0, dp(2))
    }

    private fun makeInfoLine(txt: String): TextView = TextView(this).apply {
        text = txt; setTextColor(textMuted); textSize = 11.5f
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun makeInput(hintText: String, type: Int): EditText = EditText(this).apply {
        hint = hintText
        inputType = type
        setHintTextColor(Color.parseColor("#6E7284"))
        setTextColor(textPri)
        textSize = 13f
        background = roundBg(Color.parseColor("#22222E"), 8f, Color.parseColor("#38384A"), 1)
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
    }

    private fun makeBtn(txt: String, isGold: Boolean, onClick: () -> Unit): Button = Button(this).apply {
        text = txt
        textSize = 11.5f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (isGold) Color.parseColor("#101014") else textPri)
        background = roundBg(if (isGold) gold else Color.parseColor("#262634"), 9f, if (isGold) gold else Color.parseColor("#424256"), 1)
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun makeSmallBtn(txt: String, onClick: () -> Unit): Button = Button(this).apply {
        text = txt
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(textPri)
        background = roundBg(Color.parseColor("#262634"), 8f, Color.parseColor("#424256"), 1)
        isAllCaps = false
        setPadding(dp(6), 0, dp(6), 0)
        setOnClickListener { onClick() }
    }

    private fun roundBg(fill: Int, radDp: Float, stroke: Int, strokeW: Int): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radDp.toInt()).toFloat()
        setStroke(dp(strokeW), stroke)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()
    private fun nf(v: Long): String = NumberFormat.getNumberInstance(Locale("id", "ID")).format(v)
    private fun formatShortRp(v: Long): String = when {
        v >= 1_000_000L -> String.format(Locale.US, "%.1fJt", v / 1_000_000.0)
        v >= 1_000L -> "${v / 1_000L}K"
        else -> v.toString()
    }
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

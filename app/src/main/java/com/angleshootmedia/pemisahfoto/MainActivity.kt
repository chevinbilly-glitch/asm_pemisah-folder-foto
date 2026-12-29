package com.angleshootmedia.pemisahfoto

import android.view.MotionEvent
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager

import android.Manifest
import android.app.ActivityManager
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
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
import kotlinx.coroutines.delay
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
    private var mainHeaderView: View? = null
    private var mainNavBarView: View? = null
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
    private var igStudioMode = 1 // 0=Potong Grid, 1=Kolase 2-10, 2=Feed IG
    private var igSplitPresetIdx = 0 // 0=2x1, 1=Car2, 2=1x2, 3=3x1, 4=3x2, 5=3x3, 6=3x4, 7=Car3, 8=Car4
    private var igSplitGradMode = 1 // 0=None, 1=Menyatu Halus, 2=Sinematik Gelap, 3=Emas, 4=Putih, 5=Pastel
    private var igSplitGradStrength = 55
    private var igSplitTemplateIdx = 0
    private var igSplitShowBanner = false
    private var igSplitBannerText = "ANGLE SHOOT MEDIA"
    private var igSplitBannerPos = 0 // 0=Atas, 1=Tengah, 2=Bawah
    private var igSplitPanX = 0f
    private var igSplitPanY = 0f
    private var igSplitZoom = 1f
    private var ivIgSplitPreview: ImageView? = null
    private var slIgSplitZoomRef: LightroomSliderView? = null
    private var igCollageCount = 2 // 2..10
    private var igCollageTplIdx = 0
    private var igCollageRatioIdx = 1 // 0=1:1, 1=4:5, 2=9:16, 3=3:4
    private var igCollageSpacing = 12
    private var igCollageRadius = 14
    private var igCollageBgColor = Color.parseColor("#FFFFFF")
    private var igCollageAutoBg = false
    private var igCollageGradMode = 0
    private var igCollageGradStrength = 180
    private var igCollageStyleIdx = 0
    private var igCollageShowBanner = false
    private var igCollageBannerText = "ANGLE SHOOT MEDIA"
    private var igCollageActiveSlot = 0
    private val igSlotPanX = FloatArray(10)
    private val igSlotPanY = FloatArray(10)
    private val igSlotZoom = FloatArray(10) { 1f }
    private var slIgSlotZoomRef: LightroomSliderView? = null
    private var tvIgSlotCtrlRef: TextView? = null
    private var ivIgCollagePreview: ImageView? = null
    private var igCollageTplRow: LinearLayout? = null
    private var igCollageStripRow: LinearLayout? = null
    private var tvIgCollageHint: TextView? = null
    private var igSwapSlot = -1
    private var igSplitRenderJob: Job? = null
    private var igCollageRenderJob: Job? = null
    private var igExportQualityIdx = 2 // 0=Standar 90%, 1=HD 96%, 2=Tertinggi Ultra HD 100%
    private val igEditBmpCache = android.util.LruCache<String, Bitmap>(24)
    private val igSplitRenderGen = AtomicInteger(0)
    private val igCollageRenderGen = AtomicInteger(0)
    private var splitTargetKbIdx = 0 // 0=Otomatis, 1=150KB, 2=300KB, 3=500KB, 4=1000KB, 5=2000KB, 6=Custom
    private var etSplitTargetKb: EditText? = null

    // --- 04 EDITOR (LIGHTROOM MOBILE STYLE) STATE ---
    private val edLibrary = mutableListOf<Uri>()
    private val edEditedSet = mutableSetOf<Uri>()
    private val edDeletedSet = mutableSetOf<Uri>()
    private var edAlbumFilter = 0 // 0=Semua, 1=Editan, 2=BlmEdit, 3=Dihapus, 4=SangatBlur, 5=Standar, 6=Ketat
    private val edBlurScores = mutableMapOf<Uri, Double>()
    private val edPhotoParams = mutableMapOf<Uri, EditParams>()
    private var edHslActive = 0
    private var edCurveChannel = 0 // 0=RGB, 1=R, 2=G, 3=B
    private var edSideBySide = false
    private var ivEdBeforeSide: ImageView? = null
    private var edSideWrap: LinearLayout? = null
    private val edCustomPresets = mutableListOf<Pair<String, EditParams>>()
    private var edInDetailMode = false
    private var edCleanMode = false
    private var edActiveMain = -1 // -1=hidden, 0=Tindakan, 1=Preset, 2=Pangkas, 3=Edit, 4=Masking, 5=Hapus
    private var edEditSub = 1     // 0=Otomatis, 1=Cahaya, 2=Warna, 3=Efek, 4=Detail
    private var edGalleryWrap: View? = null
    private var edDetailWrap: View? = null
    private var edMultiSelectMode = false
    private val edSelectedSet = linkedSetOf<Uri>()
    private val edThumbCache = android.util.LruCache<String, Bitmap>(120)
    private val edGalleryCells = mutableMapOf<Uri, Pair<FrameLayout, TextView>>()
    private var edGalleryLoadJob: Job? = null
    private var edSaveStateJob: Job? = null
    private var edMultiBar: LinearLayout? = null
    private var tvEdMultiCount: TextView? = null
    private var fabEdImportRef: View? = null
    private var lastBackPressMs: Long = 0L
    private var edTopBarRef: View? = null
    private var edBottomChromeRef: View? = null
    private var edSubBarWrap: View? = null
    private var edGridLayout: GridLayout? = null
    private var tvEdAlbumBtn: TextView? = null
    private var tvEdAlbumCount: TextView? = null
    private var edToolDrawer: ScrollView? = null
    // Panels: 0=Tindakan/Auto, 1=Preset, 2=Pangkas/WM, 3=Cahaya, 4=Warna, 5=Efek, 6=Detail, 7=Masking, 8=Hapus
    private val edPanels = Array<View?>(9) { null }
    private val edMainBoxes = Array<LinearLayout?>(6) { null }
    private val edMainDots = Array<View?>(6) { null }
    private val edMainIcons = Array<TextView?>(6) { null }
    private val edSubBoxes = Array<LinearLayout?>(5) { null }
    private val edSubDots = Array<View?>(5) { null }
    private val edSubLabels = Array<TextView?>(5) { null }
    private var edUri: Uri? = null
    private var edOrigPreview: Bitmap? = null
    private var edDragPreview: Bitmap? = null
    private var edEditPreview: Bitmap? = null
    private var edMaskView: MaskPaintView? = null
    private val edMaskAdj = MaskAdjust()
    private val edMaskSliders = mutableListOf<LightroomSliderView>()
    private var edBrushSize = 56f
    private var edShowBefore = false
    private val edParams = EditParams()
    private var edIsJpgMode = true
    private var ivEdPreview: ZoomImageView? = null
    private var tvHoldBadge: TextView? = null
    private var curveView: PointCurveView? = null
    private var cgMidWheel: ColorWheelView? = null
    private var cgShdWheel: ColorWheelView? = null
    private var cgHiWheel: ColorWheelView? = null
    private var edRenderJob: Job? = null
    private val edRenderGen = AtomicInteger(0)
    private var edCopiedSettings: EditParams? = null
    private var edPresetNamesRef: MutableList<String>? = null
    private var edPresetAdapterRef: ArrayAdapter<String>? = null
    private var edPresetSpinnerRef: Spinner? = null
    private var edMaskDock: LinearLayout? = null
    private var edRemoveModeIdx = 0 // 0=Hapus, 1=Healing, 2=Kloning
    private var edRemoveAiGen = false
    private var edRemoveDetectObj = false
    private val edSliders = mutableMapOf<String, LightroomSliderView>()
    private data class EdHistoryEntry(
        val label: String,
        val params: EditParams,
        val maskAdj: MaskAdjust = MaskAdjust(),
        val imageSnapPath: String? = null
    )
    private val edHistory = mutableListOf<EdHistoryEntry>()
    private var edHistoryIdx = -1
    private var edCurSnapPath: String? = null
    private var edHistSnapSeq = 0
    private val edRecentPresets = mutableListOf<Int>()
    private var edRecentRow: LinearLayout? = null
    private var onWatermarkFilePicked: ((String) -> Unit)? = null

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
    private val pickEditorPhoto = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            toast("Mengimpor ${uris.size} foto secara permanen...")
            uiScope.launch {
                val imported = withContext(Dispatchers.IO) {
                    val out = mutableListOf<Uri>()
                    for (u in uris) {
                        val saved = EditorStore.importToPersistentUri(this@MainActivity, u)
                        if (saved != null) out.add(saved)
                    }
                    out
                }
                if (imported.isEmpty()) {
                    toast("Gagal mengimpor foto.")
                    return@launch
                }
                for (u in imported) {
                    if (!edLibrary.contains(u)) edLibrary.add(0, u)
                    edDeletedSet.remove(u)
                }
                saveEdState()
                refreshEdGallery()
                toast("${imported.size} foto tersimpan permanen di AS_Media!")
                if (edLibrary.size == imported.size && imported.size == 1) openEdDetail(imported[0])
            }
        }
    }
    private val pickWatermarkLogo = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            uiScope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    try {
                        val outFile = java.io.File(filesDir, "as_media_watermark_logo.png")
                        contentResolver.openInputStream(uri)?.use { inp ->
                            outFile.outputStream().use { out -> inp.copyTo(out) }
                        }
                        if (outFile.exists() && outFile.length() > 0) outFile.absolutePath else null
                    } catch (_: Exception) { null }
                }
                if (savedPath != null) {
                    prefs.edit().putString("exp_wm_logo_path", savedPath).apply()
                    onWatermarkFilePicked?.invoke(savedPath)
                    toast("Logo watermark tersimpan!")
                } else {
                    toast("Gagal memuat file logo watermark.")
                }
            }
        }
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
        val loadedEd = EditorStore.loadState(this)
        edLibrary.clear(); edLibrary.addAll(loadedEd.library)
        edEditedSet.clear(); edEditedSet.addAll(loadedEd.edited)
        edDeletedSet.clear(); edDeletedSet.addAll(loadedEd.deleted)
        edBlurScores.clear(); edBlurScores.putAll(loadedEd.blurScores)
        edPhotoParams.clear(); edPhotoParams.putAll(loadedEd.paramsMap)
        loadCustomPresetsFromPrefs()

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
        mainHeaderView = header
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

        // Bottom 4-tab navigation bar: Logo + Name (no numbers), order: Kompres Foto | Editor | Grid IG | Pengaturan
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#13131A"))
            setPadding(dp(6), dp(6), dp(6), dp(8))
        }
        val navOrder = intArrayOf(0, 3, 2, 4)
        val navLabels = arrayOf("🗜\nKompres Foto", "🎨\nEditor", "⊞\nGrid IG", "⚙\nPengaturan")
        for (slot in navOrder.indices) {
            val targetPage = navOrder[slot]
            val btn = TextView(this).apply {
                text = navLabels[slot]
                gravity = Gravity.CENTER
                textSize = 10.5f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dp(6), 0, dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { switchTab(targetPage) }
            }
            navBtns[targetPage] = btn
            nav.addView(btn)
        }
        mainNavBarView = nav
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
            edDetailWrap?.setPadding(0, bars.top, 0, bars.bottom)
            v.setPadding(bars.left, 0, bars.right, 0)
            insets
        }
        ViewCompat.requestApplyInsets(root)

        val openTab = intent?.getIntExtra("open_tab", 0) ?: 0
        switchTab(openTab)
        if (LicenseManager.shouldBlockApp(this)) {
            showLicenseGateDialog()
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (edInDetailMode && edCleanMode) {
                    toggleEdCleanMode()
                    return
                }
                if (edInDetailMode && edActiveMain >= 0) {
                    toggleMainEdTool(edActiveMain)
                    return
                }
                if (edInDetailMode) {
                    closeEdDetail()
                    return
                }
                if (edMultiSelectMode) {
                    exitEdMultiSelect()
                    return
                }
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    finish()
                } else {
                    lastBackPressMs = now
                    toast("Tekan kembali sekali lagi untuk keluar")
                }
            }
        })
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
        if (idx != 3) {
            mainHeaderView?.visibility = View.VISIBLE
            mainNavBarView?.visibility = View.VISIBLE
        } else if (edInDetailMode) {
            mainHeaderView?.visibility = View.GONE
            mainNavBarView?.visibility = View.GONE
        }
        if (idx == 4) refreshPerfInfo()
    }

    // ==================== KOMPRES & PISAH FOTO ====================
    private fun buildSplitPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(16))
        }
        val card = makeCard()
        card.addView(sectionTitle("KOMPRES FOTO, PISAH FOLDER & SCAN BLUR"))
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

        // Target Ukuran File Akurat (KB / MB)
        card.addView(fieldLabel("Target Ukuran File (Akurat walaupun foto asli HD)"))
        val targetNames = arrayOf("Otomatis (Ikuti Kualitas)", "150 KB", "300 KB", "500 KB", "1 MB (1000 KB)", "2 MB (2000 KB)", "Custom KB...")
        val targetScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, dp(2), 0, dp(6)) }
        val targetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val targetBtns = Array<TextView?>(targetNames.size) { null }
        val customKbWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(0, 0, 0, dp(6)) }
        etSplitTargetKb = makeInput("Masukkan target KB (mis. 450)", InputType.TYPE_CLASS_NUMBER).apply { setText("500") }
        customKbWrap.addView(etSplitTargetKb)
        fun styleTargetBtns() {
            for (i in targetBtns.indices) {
                val a = (i == splitTargetKbIdx)
                targetBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                targetBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 14f, if (a) gold else Color.parseColor("#353746"), 1)
            }
            customKbWrap.visibility = if (splitTargetKbIdx == 6) View.VISIBLE else View.GONE
        }
        for (i in targetNames.indices) {
            val idx = i
            val b = TextView(this).apply {
                text = targetNames[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { splitTargetKbIdx = idx; styleTargetBtns() }
            }
            targetBtns[i] = b; targetRow.addView(b)
        }
        styleTargetBtns()
        targetScroll.addView(targetRow)
        card.addView(targetScroll)
        card.addView(customKbWrap)

        val qLabel = fieldLabel("Kualitas JPG (jika Target Ukuran = Otomatis): 90%")
        sbSplitQuality = SeekBar(this).apply {
            max = 100; progress = 90
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    qLabel.text = "Kualitas JPG (jika Target Ukuran = Otomatis): ${max(30, p)}%"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        card.addView(qLabel)
        card.addView(sbSplitQuality)

        cbSplitBlur = CheckBox(this).apply {
            text = "Pisahkan foto blur otomatis (Deteksi Fokus Pintar)"
            setTextColor(textPri)
            textSize = 12f
        }
        card.addView(cbSplitBlur)
        card.addView(TextView(this).apply {
            text = "⚠ Catatan: Jika Pisah Blur Otomatis diaktifkan, setiap foto akan dianalisis ketajamannya sehingga proses menyalin menjadi lebih lambat."
            setTextColor(Color.parseColor("#F59E0B"))
            textSize = 11f
            setPadding(dp(4), dp(2), dp(4), dp(6))
        })

        val btnRun = makeBtn("MULAI PROSES TURBO", true) { startSplitBatch() }
        card.addView(btnRun, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(4) })

        pbSplit = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)).apply { topMargin = dp(10) }
        }
        tvSplitLog = makeInfoLine("Siap memproses. Mode salin paralel berkecepatan tinggi aktif.")
        card.addView(pbSplit)
        card.addView(tvSplitLog)

        col.addView(card)
        sv.addView(col)
        return sv
    }

    private fun compressToTargetBytes(rawBytes: ByteArray, targetBytes: Int): ByteArray {
        if (rawBytes.size <= targetBytes) return rawBytes
        var curBmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
        try {
            val baos = ByteArrayOutputStream(min(rawBytes.size, targetBytes + 32768))
            var bestBytes: ByteArray? = null
            for (scalePass in 0..3) {
                // Binary search JPEG quality 14..98 (6 iterations)
                var lo = 14
                var hi = 98
                var passBest: ByteArray? = null
                while (lo <= hi) {
                    val mid = (lo + hi) ushr 1
                    baos.reset()
                    curBmp.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                    val sz = baos.size()
                    if (sz <= targetBytes) {
                        passBest = baos.toByteArray()
                        lo = mid + 1
                    } else {
                        hi = mid - 1
                    }
                }
                if (passBest != null) {
                    bestBytes = passBest
                    break
                }
                // Still larger than target even at quality 14 -> proportionally downscale high-res photo!
                baos.reset()
                curBmp.compress(Bitmap.CompressFormat.JPEG, 28, baos)
                val curSz = baos.size().coerceAtLeast(targetBytes + 1)
                val ratio = kotlin.math.sqrt(targetBytes.toDouble() / curSz.toDouble()).toFloat().coerceIn(0.42f, 0.85f) * 0.92f
                val nw = max(320, (curBmp.width * ratio).roundToInt())
                val nh = max(320, (curBmp.height * ratio).roundToInt())
                val scaled = Bitmap.createScaledBitmap(curBmp, nw, nh, true)
                curBmp.recycle()
                curBmp = scaled
                if (scalePass == 3) {
                    baos.reset()
                    curBmp.compress(Bitmap.CompressFormat.JPEG, 40, baos)
                    bestBytes = baos.toByteArray()
                }
            }
            return bestBytes ?: rawBytes
        } finally {
            if (!curBmp.isRecycled) curBmp.recycle()
        }
    }

    private fun startSplitBatch() {
        val src = splitSrcUri ?: run { toast("Pilih folder sumber dulu."); return }
        val out = splitOutUri ?: run { toast("Pilih folder tujuan dulu."); return }
        val perFolder = max(1, etSplitSize?.text?.toString()?.toIntOrNull() ?: 200)
        val prefix = etSplitPrefix?.text?.toString()?.trim() ?: ""
        val quality = max(30, sbSplitQuality?.progress ?: 90)
        val checkBlur = cbSplitBlur?.isChecked == true
        val targetKb = when (splitTargetKbIdx) {
            1 -> 150
            2 -> 300
            3 -> 500
            4 -> 1000
            5 -> 2000
            6 -> (etSplitTargetKb?.text?.toString()?.toIntOrNull() ?: 500).coerceIn(30, 20000)
            else -> 0
        }
        val targetBytes = targetKb * 1024
        val threads = max(4, min(8, getRecommendedThreads() * 2))

        val modeLabel = if (targetKb > 0) "Target ${targetKb} KB" else if (quality < 98) "Kualitas ${quality}%" else "Salin Turbo Langsung"
        tvSplitLog?.text = "Memindai file... ($modeLabel • $threads thread)"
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

            withContext(Dispatchers.IO) {
                // Pre-create all batch directories upfront to eliminate lock contention during parallel copy!
                val totalBatches = (files.size + perFolder - 1) / perFolder
                val existingDirs = outRoot.listFiles().filter { it.isDirectory }.associateBy { it.name ?: "" }
                val batchDirs = Array<DocumentFile>(totalBatches) { b ->
                    val name = "Batch_${String.format("%02d", b + 1)}"
                    existingDirs[name] ?: outRoot.createDirectory(name) ?: outRoot
                }
                val blurDir = if (checkBlur) (existingDirs["BLUR"] ?: outRoot.createDirectory("BLUR")) else null
                val directCopyFast = (targetBytes == 0 && quality >= 98 && !checkBlur)

                files.mapIndexed { idx, doc ->
                    async {
                        sem.withPermit {
                            try {
                                val outName = if (prefix.isNotEmpty()) "${prefix}${String.format("%04d", idx + 1)}.jpg" else (doc.name ?: "foto_${idx + 1}.jpg")
                                if (directCopyFast) {
                                    // Ultra-fast 128 KB streaming copy with zero RAM bitmap decode
                                    val targetDir = batchDirs[(idx / perFolder).coerceIn(0, batchDirs.lastIndex)]
                                    val newFile = targetDir.createFile("image/jpeg", outName)
                                    if (newFile != null) {
                                        contentResolver.openInputStream(doc.uri)?.use { inp ->
                                            contentResolver.openOutputStream(newFile.uri)?.use { outS ->
                                                inp.copyTo(outS, 131072)
                                            }
                                        }
                                    }
                                } else {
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
                                        batchDirs[(idx / perFolder).coerceIn(0, batchDirs.lastIndex)]
                                    }

                                    val outBytes = when {
                                        targetBytes > 0 -> compressToTargetBytes(bytes, targetBytes)
                                        quality < 98 -> {
                                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                            if (bmp != null) {
                                                val baos = ByteArrayOutputStream(bytes.size / 2)
                                                bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                                                bmp.recycle()
                                                baos.toByteArray()
                                            } else bytes
                                        }
                                        else -> bytes
                                    }

                                    val newFile = targetDir.createFile("image/jpeg", outName)
                                    if (newFile != null) {
                                        contentResolver.openOutputStream(newFile.uri)?.use { it.write(outBytes) }
                                    }
                                }
                            } catch (_: Exception) {}
                            val d = done.incrementAndGet()
                            if (d % 4 == 0 || d == files.size) {
                                val elapsed = max(0.1, (System.currentTimeMillis() - t0) / 1000.0)
                                val fps = d / elapsed
                                withContext(Dispatchers.Main) {
                                    pbSplit?.progress = (d * 100) / files.size
                                    tvSplitLog?.text = "Selesai $d / ${files.size} ($modeLabel) • Blur: ${blurCnt.get()} • ${String.format("%.1f", fps)} foto/dtk"
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
            val sec = (System.currentTimeMillis() - t0) / 1000.0
            tvSplitLog?.text = "SELESAI! ${done.get()} foto dalam ${String.format("%.1f", sec)} dtk ($modeLabel, Blur: ${blurCnt.get()})."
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

    // ==================== 03 STUDIO GRID IG (POTONG GRID + KOLASE 2–10 + FEED IG) ====================
    private fun buildIgGridPage(): View {
        val sv = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(22))
        }

        // Top mode selector strip: POTONG GRID | KOLASE 2–10 | FEED IG
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        val modeBtns = Array<TextView?>(3) { null }
        val wrapSplit = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val wrapCollage = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.VISIBLE }
        val wrapFeed = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        fun setIgMode(m: Int) {
            igStudioMode = m
            wrapSplit.visibility = if (m == 0) View.VISIBLE else View.GONE
            wrapCollage.visibility = if (m == 1) View.VISIBLE else View.GONE
            wrapFeed.visibility = if (m == 2) View.VISIBLE else View.GONE
            for (i in 0..2) {
                val active = (i == m)
                modeBtns[i]?.setTextColor(if (active) Color.parseColor("#101014") else textPri)
                modeBtns[i]?.background = roundBg(if (active) gold else Color.parseColor("#1B1C26"), 10f, if (active) gold else Color.parseColor("#343644"), 1)
            }
            refreshIgGrid()
        }
        val mTitles = arrayOf("POTONG GRID", "KOLASE 2–10", "FEED IG")
        for (i in 0..2) {
            val idx = i
            val b = TextView(this).apply {
                text = mTitles[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) rightMargin = dp(5) }
                setOnClickListener { setIgMode(idx) }
            }
            modeBtns[i] = b; modeRow.addView(b)
        }
        col.addView(modeRow)

        // Common photo import bar
        val topAct = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(8)) }
        topAct.addView(makeBtn("+ TAMBAH FOTO", true) { pickIgPhotos.launch("image/*") }, LinearLayout.LayoutParams(0, dp(38), 1.8f).apply { rightMargin = dp(5) })
        topAct.addView(makeSmallBtn("BERSIHKAN") { gridUris.clear(); igSelectedIdx = -1; igSwapSlot = -1; refreshIgGrid() }, LinearLayout.LayoutParams(0, dp(38), 1f))
        col.addView(topAct)

        // ---------- MODE 0: POTONG GRID (1 FOTO -> 2 FRAME, 3..12 FRAME + GRADASI SAMBUNGAN + TEMPLATE + BANNER) ----------
        val splitSpecs = arrayOf(
            "2×1 Feed (2 Frame)",
            "Carousel 2 Slide 4:5",
            "1×2 Vertikal (2 Frame)",
            "3×1 Banner (3)",
            "3×2 Feed (6)",
            "3×3 Full Grid (9)",
            "3×4 Tall (12)",
            "Carousel 3 Slide 4:5",
            "Carousel 4 Slide 4:5"
        )
        val spSplitScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        val spSplitRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val splitChipBtns = Array<TextView?>(splitSpecs.size) { null }
        fun styleSplitChips() {
            for (i in splitSpecs.indices) {
                val a = (i == igSplitPresetIdx)
                splitChipBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                splitChipBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 14f, if (a) gold else Color.parseColor("#353746"), 1)
            }
        }
        for (i in splitSpecs.indices) {
            val idx = i
            val ch = TextView(this).apply {
                text = splitSpecs[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(12), dp(7), dp(12), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { igSplitPresetIdx = idx; styleSplitChips(); renderIgSplitPreview() }
            }
            splitChipBtns[i] = ch; spSplitRow.addView(ch)
        }
        styleSplitChips()
        spSplitScroll.addView(spSplitRow)
        wrapSplit.addView(spSplitScroll)

        var spLastX = 0f; var spLastY = 0f; var spLastDist = 0f; var spDragging = false
        ivIgSplitPreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#111118"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(290)).apply { bottomMargin = dp(4) }
            setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        spLastX = ev.x; spLastY = ev.y; spDragging = true; spLastDist = 0f
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (ev.pointerCount >= 2) {
                            val dx = ev.getX(0) - ev.getX(1); val dy = ev.getY(0) - ev.getY(1)
                            spLastDist = kotlin.math.sqrt(dx * dx + dy * dy)
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (ev.pointerCount >= 2) {
                            val dx = ev.getX(0) - ev.getX(1); val dy = ev.getY(0) - ev.getY(1)
                            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                            if (spLastDist > 10f) {
                                igSplitZoom = (igSplitZoom * (dist / spLastDist)).coerceIn(1f, 3f)
                                slIgSplitZoomRef?.value = (igSplitZoom * 100f).roundToInt()
                                renderIgSplitPreview(fastDraft = true)
                            }
                            spLastDist = dist
                        } else if (spDragging) {
                            val dx = ev.x - spLastX; val dy = ev.y - spLastY
                            if (kotlin.math.abs(dx) > 2f || kotlin.math.abs(dy) > 2f) {
                                val sens = 2.4f / max(200f, v.width.toFloat())
                                igSplitPanX = (igSplitPanX + dx * sens).coerceIn(-1f, 1f)
                                igSplitPanY = (igSplitPanY + dy * sens).coerceIn(-1f, 1f)
                                spLastX = ev.x; spLastY = ev.y
                                renderIgSplitPreview(fastDraft = true)
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        spDragging = false; spLastDist = 0f
                        renderIgSplitPreview(fastDraft = false)
                    }
                }
                true
            }
        }
        wrapSplit.addView(ivIgSplitPreview)
        val spCropRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(4)) }
        slIgSplitZoomRef = LightroomSliderView(this).apply {
            label = "Zoom / Crop Foto"; minVal = 100; maxVal = 300; defaultVal = 100; value = (igSplitZoom * 100f).roundToInt()
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
            onValueChanged = { igSplitZoom = it / 100f; renderIgSplitPreview(fastDraft = true) }
            onValueCommitted = { igSplitZoom = it / 100f; renderIgSplitPreview() }
        }
        spCropRow.addView(slIgSplitZoomRef)
        spCropRow.addView(makeSmallBtn("RESET") {
            igSplitPanX = 0f; igSplitPanY = 0f; igSplitZoom = 1f
            slIgSplitZoomRef?.value = 100
            renderIgSplitPreview()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)))
        wrapSplit.addView(spCropRow)
        wrapSplit.addView(makeInfoLine("Geser / cubit langsung foto di atas untuk crop. Gradasi sambungan bikin Frame 1 & Frame 2 menyatu mulus."))

        // Template Potong Grid chips
        wrapSplit.addView(TextView(this).apply { text = "Template Potong Grid"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(4), 0, dp(4)) })
        val spTplScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        val spTplRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val spTplBtns = Array<TextView?>(CollageEngine.SPLIT_TEMPLATE_NAMES.size) { null }
        fun styleSpTplBtns() {
            for (i in spTplBtns.indices) {
                val a = (i == igSplitTemplateIdx)
                spTplBtns[i]?.setTextColor(if (a) Color.WHITE else textMuted)
                spTplBtns[i]?.background = roundBg(if (a) Color.parseColor("#1A73E8") else Color.parseColor("#181922"), 14f, if (a) Color.parseColor("#1A73E8") else Color.parseColor("#343644"), 1)
            }
        }
        // Efek Gradasi Sambungan chips
        val spGradBtns = Array<TextView?>(CollageEngine.SPLIT_GRADIENT_NAMES.size) { null }
        fun styleSpGradBtns() {
            for (i in spGradBtns.indices) {
                val a = (i == igSplitGradMode)
                spGradBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                spGradBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 14f, if (a) gold else Color.parseColor("#343644"), 1)
            }
        }
        for (i in CollageEngine.SPLIT_TEMPLATE_NAMES.indices) {
            val idx = i
            val b = TextView(this).apply {
                text = CollageEngine.SPLIT_TEMPLATE_NAMES[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    igSplitTemplateIdx = idx
                    if (idx == 1 && igSplitGradMode == 0) igSplitGradMode = 1
                    styleSpTplBtns(); styleSpGradBtns(); renderIgSplitPreview()
                }
            }
            spTplBtns[i] = b; spTplRow.addView(b)
        }
        styleSpTplBtns()
        spTplScroll.addView(spTplRow)
        wrapSplit.addView(spTplScroll)

        wrapSplit.addView(TextView(this).apply { text = "Efek Gradasi Sambungan Antar Frame"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(2), 0, dp(4)) })
        val spGradScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(4)) }
        val spGradRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in CollageEngine.SPLIT_GRADIENT_NAMES.indices) {
            val idx = i
            val b = TextView(this).apply {
                text = CollageEngine.SPLIT_GRADIENT_NAMES[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { igSplitGradMode = idx; styleSpGradBtns(); renderIgSplitPreview() }
            }
            spGradBtns[i] = b; spGradRow.addView(b)
        }
        styleSpGradBtns()
        spGradScroll.addView(spGradRow)
        wrapSplit.addView(spGradScroll)

        wrapSplit.addView(LightroomSliderView(this).apply {
            label = "Intensitas Gradasi"; minVal = 0; maxVal = 100; defaultVal = 55; value = igSplitGradStrength
            onValueChanged = { igSplitGradStrength = it }
            onValueCommitted = { igSplitGradStrength = it; renderIgSplitPreview() }
        })

        // Banner Toggle + Text + Position
        val spBanCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Color.parseColor("#161720"), 12f, Color.parseColor("#2B2D3A"), 1)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(6) }
        }
        val cbSplitBanner = CheckBox(this).apply {
            text = "Tampilkan Banner Menyambung"; setTextColor(textPri); textSize = 12f; isChecked = igSplitShowBanner
            setOnCheckedChangeListener { _, chk -> igSplitShowBanner = chk; renderIgSplitPreview() }
        }
        spBanCard.addView(cbSplitBanner)
        val banInputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val etSplitBan = makeInput("Teks banner (mis. ANGLE SHOOT MEDIA)", InputType.TYPE_CLASS_TEXT).apply {
            setText(igSplitBannerText)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(6) }
        }
        banInputRow.addView(etSplitBan)
        banInputRow.addView(makeSmallBtn("TERAPKAN") {
            igSplitBannerText = etSplitBan.text.toString().trim()
            igSplitShowBanner = true
            cbSplitBanner.isChecked = true
            renderIgSplitPreview()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)))
        spBanCard.addView(banInputRow)

        val banPosRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
        val posLabels = arrayOf("Banner Atas", "Banner Tengah", "Banner Bawah")
        val posBtns = Array<TextView?>(3) { null }
        fun styleBanPos() {
            for (i in 0..2) {
                val a = (i == igSplitBannerPos)
                posBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textMuted)
                posBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1E202B"), 8f, if (a) gold else Color.parseColor("#353746"), 1)
            }
        }
        for (i in 0..2) {
            val idx = i
            val pb = TextView(this).apply {
                text = posLabels[i]; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(4), dp(6), dp(4), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) rightMargin = dp(4) }
                setOnClickListener { igSplitBannerPos = idx; styleBanPos(); renderIgSplitPreview() }
            }
            posBtns[i] = pb; banPosRow.addView(pb)
        }
        styleBanPos()
        spBanCard.addView(banPosRow)
        wrapSplit.addView(spBanCard)

        val igQNames = arrayOf("Standar (90%)", "HD (96%)", "Tertinggi 100% Ultra HD")
        wrapSplit.addView(TextView(this).apply { text = "Kualitas Simpan Grid"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(2), 0, dp(4)) })
        val spQRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(6)) }
        val spQBtns = Array<TextView?>(3) { null }
        val colQBtns = Array<TextView?>(3) { null }
        fun styleIgQualityBtns() {
            for (i in 0..2) {
                val a = (i == igExportQualityIdx)
                for (arr in arrayOf(spQBtns, colQBtns)) {
                    arr[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                    arr[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 8f, if (a) gold else Color.parseColor("#353746"), 1)
                }
            }
        }
        for (i in 0..2) {
            val idx = i
            val b = TextView(this).apply {
                text = igQNames[i]; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(4), dp(7), dp(4), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) rightMargin = dp(4) }
                setOnClickListener { igExportQualityIdx = idx; styleIgQualityBtns() }
            }
            spQBtns[i] = b; spQRow.addView(b)
        }
        wrapSplit.addView(spQRow)
        wrapSplit.addView(makeBtn("SIMPAN SEMUA POTONGAN KE GALERI", true) { saveIgSplitTiles() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(2) })
        col.addView(wrapSplit)

        // ---------- MODE 1: KOLASE IG HITS (2–10 FOTO TERKATEGORI + GRADASI + TEMPLATE) ----------
        val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val catBtns = Array<TextView?>(9) { null } // 2..10
        fun styleCatBtns() {
            for (i in 0..8) {
                val cnt = i + 2
                val a = (cnt == igCollageCount)
                catBtns[i]?.setTextColor(if (a) Color.WHITE else textMuted)
                catBtns[i]?.background = roundBg(if (a) Color.parseColor("#1A73E8") else Color.parseColor("#181922"), 16f, if (a) Color.parseColor("#1A73E8") else Color.parseColor("#343644"), 1)
            }
        }
        for (i in 0..8) {
            val cnt = i + 2
            val ch = TextView(this).apply {
                text = "$cnt Foto"; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(13), dp(7), dp(13), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    igCollageCount = cnt
                    igCollageTplIdx = 0
                    styleCatBtns()
                    rebuildCollageTemplateStrip()
                    renderIgCollagePreview()
                }
            }
            catBtns[i] = ch; catRow.addView(ch)
        }
        styleCatBtns()
        catScroll.addView(catRow)
        wrapCollage.addView(catScroll)

        // Template wireframe scroller for selected category (2..10)
        val tplScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        igCollageTplRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tplScroll.addView(igCollageTplRow)
        wrapCollage.addView(tplScroll)

        // Live interactive collage preview canvas (tap slot, drag to pan, pinch to zoom/crop!)
        var colLastX = 0f; var colLastY = 0f; var colLastDist = 0f; var colDragging = false
        ivIgCollagePreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#111118"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(310)).apply { bottomMargin = dp(4) }
            setOnTouchListener { v, ev ->
                val ivRef = v as ImageView
                val dr = ivRef.drawable
                val tplList = CollageEngine.templatesForCount(igCollageCount)
                val tpl = tplList[igCollageTplIdx.coerceIn(0, tplList.lastIndex)]
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        colLastX = ev.x; colLastY = ev.y; colDragging = true; colLastDist = 0f
                        if (dr != null && dr.intrinsicWidth > 0 && dr.intrinsicHeight > 0 && v.width > 0 && v.height > 0) {
                            val scale = min(v.width.toFloat() / dr.intrinsicWidth, v.height.toFloat() / dr.intrinsicHeight)
                            val dw = dr.intrinsicWidth * scale; val dh = dr.intrinsicHeight * scale
                            val ox = (v.width - dw) * 0.5f; val oy = (v.height - dh) * 0.5f
                            val nx = ((ev.x - ox) / dw).coerceIn(0f, 1f)
                            val ny = ((ev.y - oy) / dh).coerceIn(0f, 1f)
                            for (si in tpl.slots.indices.reversed()) {
                                val r = tpl.slots[si]
                                if (nx in r.left..r.right && ny in r.top..r.bottom) {
                                    igCollageActiveSlot = si.coerceIn(0, 9)
                                    tvIgSlotCtrlRef?.text = "Slot #${igCollageActiveSlot + 1} aktif • Geser/cubit foto di atas"
                                    slIgSlotZoomRef?.value = (igSlotZoom[igCollageActiveSlot] * 100f).roundToInt()
                                    renderIgCollagePreview()
                                    break
                                }
                            }
                        }
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (ev.pointerCount >= 2) {
                            val dx = ev.getX(0) - ev.getX(1); val dy = ev.getY(0) - ev.getY(1)
                            colLastDist = kotlin.math.sqrt(dx * dx + dy * dy)
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val sIdx = igCollageActiveSlot.coerceIn(0, 9)
                        if (ev.pointerCount >= 2) {
                            val dx = ev.getX(0) - ev.getX(1); val dy = ev.getY(0) - ev.getY(1)
                            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                            if (colLastDist > 10f) {
                                igSlotZoom[sIdx] = (igSlotZoom[sIdx] * (dist / colLastDist)).coerceIn(1f, 3f)
                                slIgSlotZoomRef?.value = (igSlotZoom[sIdx] * 100f).roundToInt()
                                renderIgCollagePreview(fastDraft = true)
                            }
                            colLastDist = dist
                        } else if (colDragging) {
                            val dx = ev.x - colLastX; val dy = ev.y - colLastY
                            if (kotlin.math.abs(dx) > 2f || kotlin.math.abs(dy) > 2f) {
                                val sens = 3.2f / max(180f, v.width.toFloat())
                                igSlotPanX[sIdx] = (igSlotPanX[sIdx] + dx * sens).coerceIn(-1f, 1f)
                                igSlotPanY[sIdx] = (igSlotPanY[sIdx] + dy * sens).coerceIn(-1f, 1f)
                                colLastX = ev.x; colLastY = ev.y
                                renderIgCollagePreview(fastDraft = true)
                            }
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        colDragging = false; colLastDist = 0f
                        renderIgCollagePreview(fastDraft = false)
                    }
                }
                true
            }
        }
        wrapCollage.addView(ivIgCollagePreview)

        tvIgSlotCtrlRef = TextView(this).apply {
            text = "Slot #1 aktif • Ketuk & geser/cubit foto di atas untuk crop"
            setTextColor(gold); textSize = 11f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 0, 0, dp(2))
        }
        wrapCollage.addView(tvIgSlotCtrlRef)
        val colCropRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(4)) }
        slIgSlotZoomRef = LightroomSliderView(this).apply {
            label = "Zoom / Crop Slot"; minVal = 100; maxVal = 300; defaultVal = 100; value = 100
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
            onValueChanged = {
                val sIdx = igCollageActiveSlot.coerceIn(0, 9)
                igSlotZoom[sIdx] = it / 100f
                renderIgCollagePreview(fastDraft = true)
            }
            onValueCommitted = {
                val sIdx = igCollageActiveSlot.coerceIn(0, 9)
                igSlotZoom[sIdx] = it / 100f
                renderIgCollagePreview()
            }
        }
        colCropRow.addView(slIgSlotZoomRef)
        colCropRow.addView(makeSmallBtn("RESET") {
            val sIdx = igCollageActiveSlot.coerceIn(0, 9)
            igSlotPanX[sIdx] = 0f; igSlotPanY[sIdx] = 0f; igSlotZoom[sIdx] = 1f
            slIgSlotZoomRef?.value = 100
            renderIgCollagePreview()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)))
        wrapCollage.addView(colCropRow)

        tvIgCollageHint = makeInfoLine("Pilih kategori 2–10 foto & layout di atas. Ketuk 2 foto di strip bawah untuk tukar posisi.")
        wrapCollage.addView(tvIgCollageHint)

        // Interactive photo strip for swapping order inside collage
        val stripScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, dp(2), 0, dp(8)) }
        igCollageStripRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stripScroll.addView(igCollageStripRow)
        wrapCollage.addView(stripScroll)

        // Template Gaya Kolase (8 IG Hits Templates)
        wrapCollage.addView(TextView(this).apply { text = "Template Gaya Kolase IG"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(2), 0, dp(4)) })
        val colStyleScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        val colStyleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val colStyleBtns = Array<TextView?>(CollageEngine.COLLAGE_STYLE_NAMES.size) { null }
        val colGradBtns = Array<TextView?>(CollageEngine.COLLAGE_GRADIENT_NAMES.size) { null }
        fun styleColStyleBtns() {
            for (i in colStyleBtns.indices) {
                val a = (i == igCollageStyleIdx)
                colStyleBtns[i]?.setTextColor(if (a) Color.WHITE else textMuted)
                colStyleBtns[i]?.background = roundBg(if (a) Color.parseColor("#1A73E8") else Color.parseColor("#181922"), 14f, if (a) Color.parseColor("#1A73E8") else Color.parseColor("#343644"), 1)
            }
        }
        fun styleColGradBtns() {
            for (i in colGradBtns.indices) {
                val a = (i == igCollageGradMode)
                colGradBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                colGradBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 14f, if (a) gold else Color.parseColor("#343644"), 1)
            }
        }
        var slColSpacingRef: LightroomSliderView? = null
        var slColRadiusRef: LightroomSliderView? = null
        for (i in CollageEngine.COLLAGE_STYLE_NAMES.indices) {
            val idx = i
            val b = TextView(this).apply {
                text = CollageEngine.COLLAGE_STYLE_NAMES[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    igCollageStyleIdx = idx
                    when (idx) {
                        0 -> { igCollageGradMode = 0; igCollageBgColor = Color.WHITE; igCollageSpacing = 12; igCollageRadius = 12 }
                        1 -> { igCollageGradMode = 1; igCollageAutoBg = true; igCollageSpacing = 0; igCollageRadius = 0; igCollageGradStrength = 380 }
                        2 -> { igCollageGradMode = 2; igCollageBgColor = Color.parseColor("#0E0E12"); igCollageSpacing = 10; igCollageRadius = 8 }
                        3 -> { igCollageGradMode = 4; igCollageBgColor = Color.parseColor("#F5EFE6"); igCollageSpacing = 14; igCollageRadius = 4 }
                        4 -> { igCollageGradMode = 5; igCollageBgColor = Color.WHITE; igCollageSpacing = 16; igCollageRadius = 6 }
                        5 -> { igCollageGradMode = 2; igCollageBgColor = Color.parseColor("#0B0B0F"); igCollageSpacing = 8; igCollageRadius = 2 }
                        6 -> { igCollageGradMode = 3; igCollageBgColor = Color.parseColor("#1A140B"); igCollageSpacing = 12; igCollageRadius = 16 }
                        7 -> { igCollageGradMode = 4; igCollageBgColor = Color.parseColor("#F9EFE6"); igCollageSpacing = 10; igCollageRadius = 18 }
                    }
                    slColSpacingRef?.value = igCollageSpacing
                    slColRadiusRef?.value = igCollageRadius
                    styleColStyleBtns(); styleColGradBtns(); renderIgCollagePreview()
                }
            }
            colStyleBtns[i] = b; colStyleRow.addView(b)
        }
        styleColStyleBtns()
        colStyleScroll.addView(colStyleRow)
        wrapCollage.addView(colStyleScroll)

        // Efek Gradasi Kolase chips
        wrapCollage.addView(TextView(this).apply { text = "Efek Gradasi Kolase"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(2), 0, dp(4)) })
        val colGradScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(4)) }
        val colGradRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in CollageEngine.COLLAGE_GRADIENT_NAMES.indices) {
            val idx = i
            val b = TextView(this).apply {
                text = CollageEngine.COLLAGE_GRADIENT_NAMES[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(11), dp(6), dp(11), dp(6))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener { igCollageGradMode = idx; styleColGradBtns(); renderIgCollagePreview() }
            }
            colGradBtns[i] = b; colGradRow.addView(b)
        }
        styleColGradBtns()
        colGradScroll.addView(colGradRow)
        wrapCollage.addView(colGradScroll)

        wrapCollage.addView(LightroomSliderView(this).apply {
            label = "Intensitas Gradasi (0–1000%)"; minVal = 0; maxVal = 1000; defaultVal = 180; value = igCollageGradStrength
            onValueChanged = { igCollageGradStrength = it }
            onValueCommitted = { igCollageGradStrength = it; renderIgCollagePreview() }
        })

        // Ratio pills: 1:1 | 4:5 IG | 9:16 Story | 3:4
        val ratioRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(4), 0, dp(6)) }
        val rNames = arrayOf("1:1 Feed", "4:5 IG Hits", "9:16 Story", "3:4")
        val rBtns = Array<TextView?>(4) { null }
        fun styleRatioBtns() {
            for (i in 0..3) {
                val a = (i == igCollageRatioIdx)
                rBtns[i]?.setTextColor(if (a) Color.parseColor("#101014") else textPri)
                rBtns[i]?.background = roundBg(if (a) gold else Color.parseColor("#1B1C26"), 8f, if (a) gold else Color.parseColor("#353746"), 1)
            }
        }
        for (i in 0..3) {
            val idx = i
            val rb = TextView(this).apply {
                text = rNames[i]; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(6), dp(7), dp(6), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 3) rightMargin = dp(4) }
                setOnClickListener { igCollageRatioIdx = idx; styleRatioBtns(); renderIgCollagePreview() }
            }
            rBtns[i] = rb; ratioRow.addView(rb)
        }
        styleRatioBtns()
        wrapCollage.addView(ratioRow)

        // Background color swatches (Auto Foto + 13 curated colors)
        wrapCollage.addView(TextView(this).apply { text = "Warna Latar (Auto Foto / 13 Warna)"; setTextColor(textMuted); textSize = 11.5f; setPadding(0, dp(2), 0, dp(4)) })
        val bgScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, 0, 0, dp(6)) }
        val bgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val btnAutoBg = TextView(this).apply {
            text = "AUTO FOTO"; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.parseColor("#101014"))
            background = roundBg(gold, 14f, Color.WHITE, 1)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) }
            setOnClickListener {
                igCollageAutoBg = true
                toast("Latar otomatis mengikuti warna foto!")
                renderIgCollagePreview()
            }
        }
        bgRow.addView(btnAutoBg)
        val bgColors = intArrayOf(
            Color.WHITE, Color.parseColor("#0E0E12"), Color.parseColor("#F5EFE6"), Color.parseColor("#22242C"),
            gold, Color.parseColor("#101D33"), Color.parseColor("#162A22"), Color.parseColor("#3A141E"),
            Color.parseColor("#B5654D"), Color.parseColor("#9FB3A2"), Color.parseColor("#F2D8D5"),
            Color.parseColor("#D6E4F0"), Color.parseColor("#DFD6EC")
        )
        for (colInt in bgColors) {
            val sw = View(this).apply {
                background = roundBg(colInt, 14f, Color.parseColor("#6B7082"), 1)
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { rightMargin = dp(7) }
                setOnClickListener { igCollageAutoBg = false; igCollageBgColor = colInt; renderIgCollagePreview() }
            }
            bgRow.addView(sw)
        }
        bgScroll.addView(bgRow)
        wrapCollage.addView(bgScroll)

        // Spacing & Corner Radius sliders
        slColSpacingRef = LightroomSliderView(this).apply {
            label = "Jarak / Border"; minVal = 0; maxVal = 36; defaultVal = 12; value = igCollageSpacing
            onValueChanged = { igCollageSpacing = it }
            onValueCommitted = { igCollageSpacing = it; renderIgCollagePreview() }
        }
        wrapCollage.addView(slColSpacingRef)
        slColRadiusRef = LightroomSliderView(this).apply {
            label = "Sudut Lengkung"; minVal = 0; maxVal = 40; defaultVal = 14; value = igCollageRadius
            onValueChanged = { igCollageRadius = it }
            onValueCommitted = { igCollageRadius = it; renderIgCollagePreview() }
        }
        wrapCollage.addView(slColRadiusRef)

        // Collage Banner option
        val colBanRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
        val cbColBan = CheckBox(this).apply {
            text = "Banner"; setTextColor(textPri); textSize = 11.5f; isChecked = igCollageShowBanner
            setOnCheckedChangeListener { _, chk -> igCollageShowBanner = chk; renderIgCollagePreview() }
        }
        val etColBan = makeInput("Judul kolase", InputType.TYPE_CLASS_TEXT).apply {
            setText(igCollageBannerText)
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) }
        }
        colBanRow.addView(cbColBan)
        colBanRow.addView(etColBan)
        colBanRow.addView(makeSmallBtn("OK") {
            igCollageBannerText = etColBan.text.toString().trim()
            igCollageShowBanner = true; cbColBan.isChecked = true
            renderIgCollagePreview()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)))
        wrapCollage.addView(colBanRow)

        wrapCollage.addView(TextView(this).apply { text = "Kualitas Simpan Kolase"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(4), 0, dp(4)) })
        val colQRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(6)) }
        for (i in 0..2) {
            val idx = i
            val b = TextView(this).apply {
                text = igQNames[i]; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(dp(4), dp(7), dp(4), dp(7))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < 2) rightMargin = dp(4) }
                setOnClickListener { igExportQualityIdx = idx; styleIgQualityBtns() }
            }
            colQBtns[i] = b; colQRow.addView(b)
        }
        styleIgQualityBtns()
        wrapCollage.addView(colQRow)
        wrapCollage.addView(makeBtn("SIMPAN KOLASE HD KE GALERI", true) { saveIgCollageHd() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(2) })
        col.addView(wrapCollage)

        // ---------- MODE 2: URUTAN FEED IG ----------
        wrapFeed.addView(makeInfoLine("Ketuk 2 foto untuk menukar posisi urutan feed IG."))
        igGridLayout = GridLayout(this).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        wrapFeed.addView(igGridLayout)
        col.addView(wrapFeed)

        setIgMode(1)
        rebuildCollageTemplateStrip()
        sv.addView(col)
        return sv
    }

    private fun igSplitSpecAt(idx: Int): Triple<Int, Int, Float> = when (idx) {
        0 -> Triple(2, 1, 1f)    // 2x1 Feed (2 Frame)
        1 -> Triple(2, 1, 0.8f)  // Carousel 2 Slide 4:5
        2 -> Triple(1, 2, 1f)    // 1x2 Vertikal (2 Frame)
        3 -> Triple(3, 1, 1f)    // 3x1 Banner (3)
        4 -> Triple(3, 2, 1f)    // 3x2 Feed (6)
        5 -> Triple(3, 3, 1f)    // 3x3 Full Grid (9)
        6 -> Triple(3, 4, 1f)    // 3x4 Tall (12)
        7 -> Triple(3, 1, 0.8f)  // Carousel 3 Slide 4:5
        else -> Triple(4, 1, 0.8f) // Carousel 4 Slide 4:5
    }

    private fun currentSplitOptions(): GridSplitOptions {
        val (cols, rows, aspect) = igSplitSpecAt(igSplitPresetIdx)
        return GridSplitOptions(
            cols = cols,
            rows = rows,
            tileAspect = aspect,
            gradientMode = igSplitGradMode,
            gradientStrength = igSplitGradStrength,
            templateIdx = igSplitTemplateIdx,
            showBanner = igSplitShowBanner,
            bannerText = igSplitBannerText,
            bannerPos = igSplitBannerPos,
            panX = igSplitPanX,
            panY = igSplitPanY,
            zoom = igSplitZoom
        )
    }

    private fun loadIgCachedBitmap(uri: Uri): Bitmap? {
        val key = uri.toString()
        val cached = igEditBmpCache.get(key)
        if (cached != null && !cached.isRecycled) return cached
        val dec = decodeScaled(uri, 820) ?: return null
        igEditBmpCache.put(key, dec)
        return dec
    }

    private fun renderIgSplitPreview(fastDraft: Boolean = false) {
        val iv = ivIgSplitPreview ?: return
        val uri = gridUris.firstOrNull()
        if (uri == null) { iv.setImageBitmap(null); return }
        val opt = currentSplitOptions()
        val myGen = igSplitRenderGen.incrementAndGet()
        igSplitRenderJob?.cancel()
        igSplitRenderJob = uiScope.launch {
            if (fastDraft) delay(20)
            if (igSplitRenderGen.get() != myGen) return@launch
            val bmp = withContext(Dispatchers.Default) {
                val base = loadIgCachedBitmap(uri) ?: return@withContext null
                val srcWork = if (fastDraft && max(base.width, base.height) > 480) {
                    val s = 480f / max(base.width, base.height)
                    Bitmap.createScaledBitmap(base, max(1, (base.width * s).roundToInt()), max(1, (base.height * s).roundToInt()), true)
                } else base
                val prev = CollageEngine.renderGridCutPreview(srcWork, opt)
                if (srcWork != base) srcWork.recycle()
                prev
            }
            if (igSplitRenderGen.get() == myGen && bmp != null) iv.setImageBitmap(bmp)
            else bmp?.recycle()
        }
    }

    private fun saveIgSplitTiles() {
        val uri = gridUris.firstOrNull() ?: run { toast("Tambahkan minimal 1 foto dulu."); return }
        val opt = currentSplitOptions()
        val maxDecode = when (igExportQualityIdx) { 0 -> 1800; 1 -> 2800; else -> 4096 }
        val jpgQ = when (igExportQualityIdx) { 0 -> 90; 1 -> 96; else -> 100 }
        val qLabel = when (igExportQualityIdx) { 0 -> "Standar 90%"; 1 -> "HD 96%"; else -> "Tertinggi 100% Ultra HD" }
        toast("Memotong grid ${opt.cols}×${opt.rows} ($qLabel)...")
        uiScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val src = decodeScaled(uri, maxDecode) ?: return@withContext 0
                val tiles = CollageEngine.splitGridTiles(src, opt)
                src.recycle()
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                var cnt = 0
                for ((i, t) in tiles.withIndex()) {
                    try {
                        val cv = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "AS_Grid_${ts}_${String.format("%02d", i + 1)}.jpg")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AS_Media/Grid")
                            }
                        }
                        val outU = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
                        if (outU != null) {
                            contentResolver.openOutputStream(outU)?.use { t.compress(Bitmap.CompressFormat.JPEG, jpgQ, it) }
                            cnt++
                        }
                    } catch (_: Exception) {}
                    t.recycle()
                }
                cnt
            }
            toast("$saved potongan grid ($qLabel) tersimpan di Pictures/AS_Media/Grid!")
        }
    }

    private fun rebuildCollageTemplateStrip() {
        val row = igCollageTplRow ?: return
        row.removeAllViews()
        val list = CollageEngine.templatesForCount(igCollageCount)
        if (igCollageTplIdx !in list.indices) igCollageTplIdx = 0
        for ((i, tpl) in list.withIndex()) {
            val idx = i
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(3), dp(2), dp(3), dp(2))
                layoutParams = LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    igCollageTplIdx = idx
                    rebuildCollageTemplateStrip()
                    renderIgCollagePreview()
                }
            }
            box.addView(CollageThumbView(this, tpl.slots, i == igCollageTplIdx).apply {
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
            })
            box.addView(TextView(this).apply {
                text = tpl.name; textSize = 9f; gravity = Gravity.CENTER; maxLines = 2
                setTextColor(if (i == igCollageTplIdx) gold else textMuted)
                setPadding(0, dp(3), 0, 0)
            })
            row.addView(box)
        }
    }

    private fun igCollageDimensions(baseLong: Int): Pair<Int, Int> = when (igCollageRatioIdx) {
        0 -> baseLong to baseLong
        1 -> (baseLong * 4 / 5) to baseLong
        2 -> (baseLong * 9 / 16) to baseLong
        else -> (baseLong * 3 / 4) to baseLong
    }

    private fun currentCollageStyleOptions(scale: Float = 1f, showActiveSlot: Boolean = true): CollageStyleOptions = CollageStyleOptions(
        spacingPx = (igCollageSpacing * scale).roundToInt(),
        cornerRadiusPx = igCollageRadius * scale,
        bgColor = igCollageBgColor,
        autoBgFromPhoto = igCollageAutoBg,
        gradientMode = igCollageGradMode,
        gradientStrength = igCollageGradStrength,
        styleTemplateIdx = igCollageStyleIdx,
        showBanner = igCollageShowBanner,
        bannerText = igCollageBannerText,
        slotPanX = igSlotPanX.copyOf(),
        slotPanY = igSlotPanY.copyOf(),
        slotZoom = igSlotZoom.copyOf(),
        activeSlotIdx = if (showActiveSlot) igCollageActiveSlot else -1
    )

    private fun refreshIgCollageStrip() {
        val strip = igCollageStripRow ?: return
        strip.removeAllViews()
        for (i in gridUris.indices) {
            val idx = i
            val u = gridUris[i]
            val thumbIv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(if (idx == igSwapSlot) gold else Color.parseColor("#2A2C36"))
                setPadding(dp(2), dp(2), dp(2), dp(2))
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(5) }
                setOnClickListener {
                    if (igSwapSlot == -1) {
                        igSwapSlot = idx
                    } else if (igSwapSlot == idx) {
                        igSwapSlot = -1
                    } else {
                        val tmp = gridUris[igSwapSlot]; gridUris[igSwapSlot] = gridUris[idx]; gridUris[idx] = tmp
                        igSwapSlot = -1
                    }
                    refreshIgCollageStrip()
                    renderIgCollagePreview()
                }
            }
            val cached = edThumbCache.get(u.toString())
            if (cached != null && !cached.isRecycled) thumbIv.setImageBitmap(cached) else {
                uiScope.launch {
                    val t = withContext(Dispatchers.IO) { decodeScaled(u, 180) }
                    if (t != null) { edThumbCache.put(u.toString(), t); thumbIv.setImageBitmap(t) }
                }
            }
            strip.addView(thumbIv)
        }
    }

    private fun renderIgCollagePreview(fastDraft: Boolean = false) {
        val iv = ivIgCollagePreview ?: return
        val templates = CollageEngine.templatesForCount(igCollageCount)
        val tpl = templates[igCollageTplIdx.coerceIn(0, templates.lastIndex)]
        val baseLong = if (fastDraft) 460 else 860
        val (outW, outH) = igCollageDimensions(baseLong)
        val uris = gridUris.take(igCollageCount)
        tvIgCollageHint?.text = "Kolase ${igCollageCount} Foto (${tpl.name}) • ${uris.size}/${igCollageCount} foto terisi"

        val scaleFactor = if (fastDraft) 0.55f else 1f
        val opt = currentCollageStyleOptions(scaleFactor, showActiveSlot = true)
        val myGen = igCollageRenderGen.incrementAndGet()
        igCollageRenderJob?.cancel()
        igCollageRenderJob = uiScope.launch {
            if (fastDraft) delay(22)
            if (igCollageRenderGen.get() != myGen) return@launch
            val bmp = withContext(Dispatchers.Default) {
                val bmps = uris.mapNotNull { loadIgCachedBitmap(it) }
                CollageEngine.renderCollage(bmps, tpl, outW, outH, opt)
            }
            if (igCollageRenderGen.get() == myGen) iv.setImageBitmap(bmp)
            else bmp.recycle()
        }
    }

    private fun saveIgCollageHd() {
        if (gridUris.isEmpty()) { toast("Tambahkan foto dulu untuk membuat kolase."); return }
        val templates = CollageEngine.templatesForCount(igCollageCount)
        val tpl = templates[igCollageTplIdx.coerceIn(0, templates.lastIndex)]
        val baseLong = when (igExportQualityIdx) { 0 -> 1440; 1 -> 2160; else -> 3840 }
        val jpgQ = when (igExportQualityIdx) { 0 -> 90; 1 -> 96; else -> 100 }
        val srcMax = when (igExportQualityIdx) { 0 -> 1080; 1 -> 1600; else -> 2400 }
        val qLabel = when (igExportQualityIdx) { 0 -> "Standar 90%"; 1 -> "HD 96%"; else -> "Tertinggi 100% Ultra HD" }
        val (outW, outH) = igCollageDimensions(baseLong)
        val uris = gridUris.take(igCollageCount)
        val opt = currentCollageStyleOptions(baseLong / 860f, showActiveSlot = false)
        toast("Menyimpan Kolase (${tpl.name} • $qLabel)...")
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val bmps = uris.mapNotNull { decodeScaled(it, srcMax) }
                    val res = CollageEngine.renderCollage(bmps, tpl, outW, outH, opt)
                    bmps.forEach { it.recycle() }
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val cv = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "AS_Collage_${igCollageCount}F_$ts.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AS_Media")
                        }
                    }
                    val outU = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
                    if (outU != null) {
                        contentResolver.openOutputStream(outU)?.use { res.compress(Bitmap.CompressFormat.JPEG, jpgQ, it) }
                    }
                    res.recycle()
                    outU != null
                } catch (_: Exception) { false }
            }
            toast(if (ok) "Kolase ($qLabel) tersimpan di Pictures/AS_Media!" else "Gagal menyimpan kolase.")
        }
    }

    private fun refreshIgGrid() {
        refreshIgCollageStrip()
        if (igStudioMode == 0) renderIgSplitPreview()
        else if (igStudioMode == 1) renderIgCollagePreview()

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

    // ==================== 04 EDITOR FOTO (FULL WINDOWS PARITY + LIGHTROOM MOBILE) ====================
    private fun buildEditorPage(): View {
        val container = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0B0B0F")) }

        // ---------- VIEW A: LIGHTROOM 3-COLUMN GALLERY + BLUR SCANNER + BATCH ----------
        val galRoot = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val galCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val galBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#111116"))
            setPadding(dp(14), dp(10), dp(12), dp(8))
        }
        tvEdAlbumBtn = TextView(this).apply {
            text = "Semua foto  ▾"
            setTextColor(textPri)
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { showEdAlbumDialog() }
        }
        tvEdAlbumCount = TextView(this).apply {
            text = "0 foto"
            setTextColor(textMuted)
            textSize = 11.5f
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val bGalClear = TextView(this).apply {
            text = "BERSIHKAN"
            setTextColor(textMuted)
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), dp(6), dp(6), dp(6))
            setOnClickListener {
                edLibrary.clear(); edEditedSet.clear(); edDeletedSet.clear(); edBlurScores.clear(); edPhotoParams.clear()
                saveEdState()
                refreshEdGallery()
            }
        }
        galBar.addView(tvEdAlbumBtn)
        galBar.addView(tvEdAlbumCount)
        galBar.addView(bGalClear)
        galCol.addView(galBar)

        // Windows-parity quick gallery action strip
        val galStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#14141C"))
            setPadding(dp(8), dp(4), dp(8), dp(6))
        }
        galStrip.addView(makeSmallBtn("SCAN BLUR") { scanGalleryBlur() }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) })
        galStrip.addView(makeSmallBtn("PULIHKAN") { restoreEdGallery() }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) })
        galStrip.addView(makeSmallBtn("TEMPEL SEMUA") { applyTemplateToAllGallery() }, LinearLayout.LayoutParams(0, dp(32), 1.15f).apply { rightMargin = dp(4) })
        galStrip.addView(makeSmallBtn("TANDAI SEMUA") {
            val all = activeEdGalleryList()
            if (all.isEmpty()) { toast("Belum ada foto di galeri."); return@makeSmallBtn }
            edMultiSelectMode = true
            edSelectedSet.clear()
            edSelectedSet.addAll(all)
            updateEdMultiSelectUI()
        }, LinearLayout.LayoutParams(0, dp(32), 1.15f))
        galCol.addView(galStrip)

        val galScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        edGridLayout = GridLayout(this).apply {
            columnCount = 3
            setPadding(dp(1), dp(2), dp(1), dp(82))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        galScroll.addView(edGridLayout)
        galCol.addView(galScroll)
        galRoot.addView(galCol)

        val fabImport = TextView(this).apply {
            text = "+  Import Foto"
            setTextColor(Color.parseColor("#101014"))
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundBg(gold, 26f, gold, 1)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                setMargins(0, 0, dp(16), dp(18))
            }
            setOnClickListener { pickEditorPhoto.launch("image/*") }
        }
        fabEdImportRef = fabImport
        galRoot.addView(fabImport)

        // Floating Multi-Select Action Bar (Simpan / Tempel Setelan / Kirim ke Grid IG 03)
        edMultiBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = roundBg(Color.parseColor("#16161F"), 16f, Color.parseColor("#3B3D4C"), 1)
            setPadding(dp(10), dp(8), dp(10), dp(10))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM
                setMargins(dp(10), 0, dp(10), dp(10))
            }
        }
        val mTopRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(2), 0, dp(2), dp(6)) }
        tvEdMultiCount = TextView(this).apply {
            text = "0 dipilih"; setTextColor(Color.WHITE); textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        mTopRow.addView(tvEdMultiCount)
        mTopRow.addView(TextView(this).apply {
            text = "Pilih Semua"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener {
                val all = activeEdGalleryList()
                if (edSelectedSet.size == all.size) edSelectedSet.clear() else edSelectedSet.addAll(all)
                if (edSelectedSet.isEmpty()) exitEdMultiSelect() else updateEdMultiSelectUI()
            }
        })
        mTopRow.addView(TextView(this).apply {
            text = "Batal"; setTextColor(textMuted); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener { exitEdMultiSelect() }
        })
        edMultiBar!!.addView(mTopRow)

        val mActRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        mActRow.addView(makeBtn("SIMPAN", true) {
            val targets = edSelectedSet.toList()
            if (targets.isEmpty()) { toast("Tandai minimal 1 foto."); return@makeBtn }
            showLightroomExportDialog(targets)
        }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(5) })
        mActRow.addView(makeSmallBtn("TEMPEL SETELAN") {
            val targets = edSelectedSet.toList()
            if (targets.isEmpty()) { toast("Tandai minimal 1 foto."); return@makeSmallBtn }
            val srcP = edCopiedSettings ?: edParams
            for (u in targets) {
                edPhotoParams[u] = srcP.deepCopy()
                edEditedSet.add(u)
            }
            saveEdState()
            exitEdMultiSelect()
            toast("Pengaturan ditempel ke ${targets.size} foto terpilih!")
        }, LinearLayout.LayoutParams(0, dp(38), 1.2f).apply { rightMargin = dp(5) })
        mActRow.addView(makeSmallBtn("GRID IG 03") {
            val targets = edSelectedSet.toList()
            if (targets.isEmpty()) { toast("Tandai minimal 1 foto."); return@makeSmallBtn }
            for (u in targets.reversed()) {
                if (!gridUris.contains(u)) {
                    gridUris.add(0, u)
                }
            }
            refreshIgGrid()
            exitEdMultiSelect()
            switchTab(2)
            toast("${targets.size} foto dikirim ke 03 GRID IG!")
        }, LinearLayout.LayoutParams(0, dp(38), 1.05f))
        edMultiBar!!.addView(mActRow)
        galRoot.addView(edMultiBar)

        // ---------- VIEW B: FULLSCREEN LIGHTROOM EDITOR ----------
        val detRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#08080B"))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val detTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.argb(110, 8, 8, 12))
            setPadding(dp(4), dp(6), dp(8), dp(6))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP
            }
        }
        val bBack = makeTopIconBtn("←") { closeEdDetail() }
        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        val bUndo = TextView(this).apply {
            text = "↶▾"
            setTextColor(textPri)
            textSize = 16.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
            setOnClickListener { showEdHistoryPopup() }
        }
        val bSplitBA = makeTopIconBtn("B|A") {
            edSideBySide = !edSideBySide
            updateEdPreviewMode()
        }
        val bInfo = makeTopIconBtn("INFO") { showEditorExifDialog() }
        val bDel = makeTopIconBtn("HAPUS") {
            val u = edUri ?: return@makeTopIconBtn
            edDeletedSet.add(u)
            toast("Foto dipindah ke Dihapus")
            closeEdDetail()
        }
        val bSave = TextView(this).apply {
            text = "SIMPAN"
            setTextColor(Color.parseColor("#101014"))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            background = roundBg(gold, 14f, gold, 1)
            setPadding(dp(11), dp(6), dp(11), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(4) }
            setOnClickListener { showLightroomExportDialog() }
        }
        detTop.addView(bBack)
        detTop.addView(spacer)
        detTop.addView(bUndo)
        detTop.addView(bSplitBA)
        detTop.addView(bInfo)
        val bMore = TextView(this).apply {
            text = "⋮"
            setTextColor(textPri)
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener { showEditorMoreMenu() }
        }
        detTop.addView(bDel)
        detTop.addView(bSave)
        detTop.addView(bMore)
        edTopBarRef = detTop

        // Full-bleed preview stage with transparent floating top bar!
        val previewBox = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#08080B"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        ivEdPreview = ZoomImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            onHoldCompareChanged = { holding ->
                if (!edSideBySide) {
                    edShowBefore = holding
                    setImageBitmap(if (holding) edOrigPreview else edEditPreview)
                    tvHoldBadge?.visibility = if (holding) View.VISIBLE else View.GONE
                }
            }
            onSingleTap = { toggleEdCleanMode() }
            onSwipeHorizontal = { dir -> navigateEdPhoto(dir) }
        }
        edSideWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ivEdBeforeSide = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.parseColor("#0A0A0E"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val divider = View(this).apply {
            setBackgroundColor(gold)
            layoutParams = LinearLayout.LayoutParams(dp(2), ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val rightSideHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        edSideWrap!!.addView(ivEdBeforeSide)
        edSideWrap!!.addView(divider)
        edSideWrap!!.addView(rightSideHost)
        edMaskView = MaskPaintView(this).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            imageRectProvider = { ivEdPreview?.getDisplayImageRect() }
            onLiveMaskChanged = {
                if (edActiveMain == 4 && edMaskAdj.isActive()) {
                    scheduleEditorPreview(false)
                }
            }
            onStrokeDone = {
                if (edActiveMain == 4) {
                    if (edMaskAdj.isActive()) scheduleInstantThenCrisp()
                } else if (edActiveMain == 5 && hasStrokes()) {
                    applyRemoveObjectAction(useOnlineApi = edRemoveAiGen)
                }
            }
        }
        tvHoldBadge = TextView(this).apply {
            text = "ASLI (BEFORE)"
            setTextColor(gold)
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            background = roundBg(Color.argb(210, 16, 16, 22), 14f, gold, 1)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = dp(52)
            }
        }
        previewBox.addView(ivEdPreview)
        previewBox.addView(edSideWrap)
        // Floating right-side Lightroom Masking Dock (blue +, overlay eye, invert, delete)
        edMaskDock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            background = roundBg(Color.argb(215, 22, 22, 28), 16f, Color.parseColor("#383A46"), 1)
            setPadding(dp(7), dp(10), dp(7), dp(10))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END or Gravity.BOTTOM
                setMargins(0, 0, dp(10), dp(16))
            }
        }
        val bMaskAdd = TextView(this).apply {
            text = "+"; setTextColor(Color.WHITE); textSize = 22f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = roundBg(Color.parseColor("#1A73E8"), 22f, Color.parseColor("#1A73E8"), 0)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(10) }
            setOnClickListener { showCreateMaskSheet() }
        }
        val bMaskEye = TextView(this).apply {
            text = "👁"; setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER
            background = roundBg(Color.parseColor("#2A2A34"), 10f, Color.parseColor("#484A56"), 1)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(36)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                val mv = edMaskView ?: return@setOnClickListener
                mv.showOverlay = !mv.showOverlay
                mv.hideRedWhileAdjusting = false
                mv.invalidate()
                toast(if (mv.showOverlay) "Overlay merah Mask aktif" else "Overlay merah Mask disembunyikan")
            }
        }
        val bMaskInv = TextView(this).apply {
            text = "⇄"; setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER
            background = roundBg(Color.parseColor("#2A2A34"), 10f, Color.parseColor("#484A56"), 1)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(36)).apply { bottomMargin = dp(8) }
            setOnClickListener {
                val mv = edMaskView ?: return@setOnClickListener
                mv.invertMask = !mv.invertMask; mv.invalidate()
                if (edMaskAdj.isActive()) scheduleInstantThenCrisp()
                toast(if (mv.invertMask) "Mask dibalik (Invert)" else "Mask normal")
            }
        }
        val bMaskDel = TextView(this).apply {
            text = "🗑"; setTextColor(danger); textSize = 16f; gravity = Gravity.CENTER
            background = roundBg(Color.parseColor("#2A2A34"), 10f, Color.parseColor("#484A56"), 1)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(36))
            setOnClickListener {
                edMaskView?.clearAll()
                resetMaskAdjustments()
                scheduleInstantThenCrisp()
                toast("Mask dihapus")
            }
        }
        edMaskDock!!.addView(bMaskAdd); edMaskDock!!.addView(bMaskEye); edMaskDock!!.addView(bMaskInv); edMaskDock!!.addView(bMaskDel)

        previewBox.addView(edMaskView)
        previewBox.addView(edMaskDock)
        previewBox.addView(tvHoldBadge)
        previewBox.addView(detTop)
        detRoot.addView(previewBox)

        // Bottom Lightroom Chrome (collapsible cleanly on 1-tap photo!)
        val bottomChrome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141418"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        edBottomChromeRef = bottomChrome

        // Collapsible slider/tool drawer (Lightroom translucent dark surface)
        edToolDrawer = ScrollView(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#141418"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(146))
        }
        val drawerInner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(10))
        }

        // Panel 0: Tindakan / Otomatis (JPG/RAW aware + Preset Sering/Baru Dipakai + Respon Instan)
        val p0Auto = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val actRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 0, 0, dp(6)) }
        actRow.addView(makeBtn("AUTO ENHANCE", true) {
            if (edIsJpgMode) {
                edParams.exposure = 6; edParams.contrast = 8; edParams.highlights = -18; edParams.shadows = 20
                edParams.whites = 4; edParams.blacks = -4; edParams.vibrance = 10; edParams.clarity = 6
            } else {
                edParams.exposure = 12; edParams.contrast = 16; edParams.highlights = -42; edParams.shadows = 45
                edParams.whites = 10; edParams.blacks = -10; edParams.vibrance = 16; edParams.clarity = 14
            }
            edParams.bwMode = false
            pushEdHistory("Auto Enhance (${if (edIsJpgMode) "JPG" else "RAW"})")
            syncSlidersFromParams(); markCurrentEdited(); scheduleInstantThenCrisp()
        }, LinearLayout.LayoutParams(0, dp(38), 1.35f).apply { rightMargin = dp(4) })
        actRow.addView(makeSmallBtn("B&W") {
            edParams.bwMode = !edParams.bwMode
            if (edParams.bwMode) {
                edParams.saturation = -100
                if (edIsJpgMode) { edParams.contrast = 14; edParams.highlights = -12; edParams.shadows = 14; edParams.clarity = 10 }
                else { edParams.contrast = 28; edParams.highlights = -30; edParams.shadows = 26; edParams.whites = 12; edParams.blacks = -18; edParams.clarity = 20 }
            } else {
                edParams.saturation = 0
            }
            pushEdHistory("B&W (${if (edIsJpgMode) "JPG" else "RAW"})")
            syncSlidersFromParams(); markCurrentEdited(); scheduleInstantThenCrisp()
        }, LinearLayout.LayoutParams(0, dp(38), 0.85f).apply { rightMargin = dp(4) })
        actRow.addView(makeSmallBtn("HDR POP") {
            edParams.bwMode = false
            if (edIsJpgMode) {
                edParams.highlights = -24; edParams.shadows = 28; edParams.clarity = 14; edParams.dehaze = 8; edParams.vibrance = 12
            } else {
                edParams.highlights = -58; edParams.shadows = 62; edParams.whites = 12; edParams.blacks = -10
                edParams.clarity = 28; edParams.dehaze = 18; edParams.vibrance = 22
            }
            pushEdHistory("HDR Pop (${if (edIsJpgMode) "JPG" else "RAW"})")
            syncSlidersFromParams(); markCurrentEdited(); scheduleInstantThenCrisp()
        }, LinearLayout.LayoutParams(0, dp(38), 0.9f))
        p0Auto.addView(actRow)
        p0Auto.addView(TextView(this).apply {
            text = "PRESET SERING / BARU DIPAKAI (${if (edIsJpgMode) "JPG" else "RAW"})"
            setTextColor(textMuted); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(2), 0, dp(4))
        })
        val recScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        edRecentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recScroll.addView(edRecentRow)
        p0Auto.addView(recScroll)
        loadRecentPresets()
        refreshRecentPresetRow()
        edPanels[0] = p0Auto; drawerInner.addView(p0Auto)

        // Panel 1: Preset (38 + Custom Saver + Mode JPG/RAW)
        val p1Preset = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val spMode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, arrayOf("Mode: JPG (Halus & Natural)", "Mode: RAW (Full Latitude)"))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { edIsJpgMode = (pos == 0) }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        val presetNamesAll = mutableListOf<String>().apply {
            addAll(PresetCatalog.NAMES)
            edCustomPresets.forEach { add("[Custom] ${it.first}") }
        }
        val presetAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, presetNamesAll)
        val spPreset = Spinner(this).apply { adapter = presetAdapter }
        edPresetNamesRef = presetNamesAll
        edPresetAdapterRef = presetAdapter
        edPresetSpinnerRef = spPreset
        val prBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prBtnRow.addView(makeBtn("TERAPKAN", true) {
            val idx = spPreset.selectedItemPosition
            if (idx < PresetCatalog.NAMES.size) {
                PresetCatalog.applyPreset(idx, edIsJpgMode, edParams)
                recordRecentPreset(idx)
                pushEdHistory("Preset: ${PresetCatalog.NAMES[idx]}")
            } else {
                val ci = idx - PresetCatalog.NAMES.size
                if (ci in edCustomPresets.indices) {
                    val copy = edCustomPresets[ci].second.deepCopy()
                    copy.watermarkText = edParams.watermarkText
                    copy.rotationDeg = edParams.rotationDeg
                    applyParamsInto(copy, edParams)
                    pushEdHistory("Preset: ${edCustomPresets[ci].first}")
                }
            }
            syncSlidersFromParams(); markCurrentEdited(); scheduleInstantThenCrisp()
        }, LinearLayout.LayoutParams(0, dp(38), 1.5f).apply { rightMargin = dp(4) })
        prBtnRow.addView(makeBtn("+ SIMPAN", false) {
            val etPName = makeInput("Nama preset kustom", InputType.TYPE_CLASS_TEXT)
            AlertDialog.Builder(this)
                .setTitle("Simpan Preset Kustom")
                .setView(etPName)
                .setPositiveButton("SIMPAN") { _, _ ->
                    val nm = etPName.text.toString().trim().ifEmpty { "Preset ${edCustomPresets.size + 1}" }
                    addCustomPreset(nm, edParams.deepCopy())
                    toast("Preset [Custom] '$nm' tersimpan!")
                }
                .setNegativeButton("BATAL", null).show()
        }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) })
        prBtnRow.addView(makeSmallBtn("HAPUS") {
            val idx = spPreset.selectedItemPosition
            if (idx >= PresetCatalog.NAMES.size) {
                val ci = idx - PresetCatalog.NAMES.size
                if (ci in edCustomPresets.indices) {
                    val nm = edCustomPresets[ci].first
                    edCustomPresets.removeAt(ci)
                    saveCustomPresetsToPrefs()
                    presetNamesAll.removeAt(idx)
                    presetAdapter.notifyDataSetChanged()
                    spPreset.setSelection(0)
                    toast("Preset [Custom] '$nm' dihapus.")
                }
            } else {
                edParams.reset()
                pushEdHistory("Hapus Efek Preset")
                syncSlidersFromParams(); saveEdState(); scheduleInstantThenCrisp()
                toast("Efek preset dibersihkan dari foto (preset bawaan tetap aman).")
            }
        }, LinearLayout.LayoutParams(0, dp(38), 0.85f))
        p1Preset.addView(sectionTitle("PRESET (${PresetCatalog.NAMES.size}+ PRESET — JPG & RAW)"))
        p1Preset.addView(spMode); p1Preset.addView(spPreset); p1Preset.addView(prBtnRow)
        edPanels[1] = p1Preset; drawerInner.addView(p1Preset)

        // Panel 2: Pangkas (Lightroom Aspek & Geometri + Watermark)
        val p2Crop = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val cropTabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(6)) }
        val aspekWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val geoWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        var tvTabAspek: TextView? = null
        var tvTabGeo: TextView? = null
        var lnAspek: View? = null
        var lnGeo: View? = null
        fun setCropSubTab(isGeo: Boolean) {
            aspekWrap.visibility = if (isGeo) View.GONE else View.VISIBLE
            geoWrap.visibility = if (isGeo) View.VISIBLE else View.GONE
            tvTabAspek?.setTextColor(if (isGeo) textMuted else Color.WHITE)
            tvTabGeo?.setTextColor(if (isGeo) Color.WHITE else textMuted)
            lnAspek?.visibility = if (isGeo) View.INVISIBLE else View.VISIBLE
            lnGeo?.visibility = if (isGeo) View.VISIBLE else View.INVISIBLE
        }
        fun makeCropTab(title: String, isGeo: Boolean): LinearLayout {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT)
                setOnClickListener { setCropSubTab(isGeo) }
            }
            val tv = TextView(this).apply {
                text = title; textSize = 13f; setTextColor(if (isGeo) textMuted else Color.WHITE)
                gravity = Gravity.CENTER; setPadding(dp(8), dp(4), dp(8), dp(6))
            }
            val ul = View(this).apply {
                setBackgroundColor(Color.WHITE)
                visibility = if (isGeo) View.INVISIBLE else View.VISIBLE
                layoutParams = LinearLayout.LayoutParams(dp(72), dp(2))
            }
            if (isGeo) { tvTabGeo = tv; lnGeo = ul } else { tvTabAspek = tv; lnAspek = ul }
            box.addView(tv); box.addView(ul)
            return box
        }
        cropTabRow.addView(makeCropTab("Aspek", false))
        cropTabRow.addView(makeCropTab("Geometri", true))
        p2Crop.addView(cropTabRow)

        val ratioScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, dp(2), 0, dp(6)) }
        val ratioRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val ratioLabels = arrayOf("Versi Asli", "1:1 IG", "4:5 IG", "9:16 TikTok", "16:9", "3:2", "4:3")
        val ratioBtns = Array<TextView?>(ratioLabels.size) { null }
        fun refreshRatioBtns() {
            for (ri in ratioBtns.indices) {
                val act = (edParams.aspectRatioIdx == ri)
                ratioBtns[ri]?.background = roundBg(if (act) Color.parseColor("#2A2A34") else Color.parseColor("#18181F"), 10f, if (act) Color.WHITE else Color.parseColor("#3E404C"), 1)
                ratioBtns[ri]?.setTextColor(if (act) Color.WHITE else textMuted)
            }
        }
        for (ri in ratioLabels.indices) {
            val idx = ri
            val rb = TextView(this).apply {
                text = ratioLabels[ri]; textSize = 11f; gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    edParams.aspectRatioIdx = idx; refreshRatioBtns(); markCurrentEdited(); saveEdState(); scheduleEditorPreview(true)
                }
            }
            ratioBtns[ri] = rb; ratioRow.addView(rb)
        }
        refreshRatioBtns()
        ratioScroll.addView(ratioRow)
        aspekWrap.addView(ratioScroll)
        aspekWrap.addView(makeEdSlider("Luruskan (Sudut)", "strDeg", -45, 45, isDegree = true) { edParams.straightenDeg = it.toFloat(); markCurrentEdited() })
        val rotRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(6)) }
        rotRow.addView(makeSmallBtn("PUTAR 90°") { edParams.rotationDeg = (edParams.rotationDeg + 90f) % 360f; markCurrentEdited(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        rotRow.addView(makeSmallBtn("BALIK H") { edParams.flipH = !edParams.flipH; markCurrentEdited(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        rotRow.addView(makeSmallBtn("BALIK V") { edParams.flipV = !edParams.flipV; markCurrentEdited(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        rotRow.addView(makeSmallBtn("RESET") { edParams.aspectRatioIdx = 0; edParams.straightenDeg = 0f; edParams.rotationDeg = 0f; edParams.flipH = false; edParams.flipV = false; refreshRatioBtns(); syncSlidersFromParams(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f))
        aspekWrap.addView(rotRow)
        val etWm = makeInput("Teks watermark (contoh: @angleshoot.media)", InputType.TYPE_CLASS_TEXT)
        aspekWrap.addView(etWm)
        val wmRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        wmRow.addView(makeSmallBtn("TERAPKAN WM") { edParams.watermarkText = etWm.text.toString(); markCurrentEdited(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        wmRow.addView(makeSmallBtn("TEMPEL SEMUA") { applyTemplateToAllGallery() }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        wmRow.addView(makeSmallBtn("RESET ALL") { edParams.reset(); refreshRatioBtns(); syncSlidersFromParams(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(36), 1f))
        aspekWrap.addView(wmRow)
        p2Crop.addView(aspekWrap)

        val geoPresetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(6)) }
        geoPresetRow.addView(makeSmallBtn("Otomatis") { edParams.geoVert = 0; edParams.geoHoriz = 0; edParams.straightenDeg = 0f; edParams.geoScale = 104; syncSlidersFromParams(); markCurrentEdited(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) })
        geoPresetRow.addView(makeSmallBtn("Level") { edParams.straightenDeg = 0f; edParams.geoHoriz = 0; syncSlidersFromParams(); markCurrentEdited(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) })
        geoPresetRow.addView(makeSmallBtn("Vertikal") { edParams.geoVert = 12; edParams.geoScale = 108; syncSlidersFromParams(); markCurrentEdited(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) })
        geoPresetRow.addView(makeSmallBtn("Penuh") { edParams.geoVert = 8; edParams.geoHoriz = 6; edParams.geoScale = 110; syncSlidersFromParams(); markCurrentEdited(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) })
        geoPresetRow.addView(makeSmallBtn("Reset") { edParams.geoVert = 0; edParams.geoHoriz = 0; edParams.geoDistort = 0; edParams.geoScale = 100; edParams.straightenDeg = 0f; syncSlidersFromParams(); saveEdState(); scheduleEditorPreview(true) }, LinearLayout.LayoutParams(0, dp(38), 1f))
        geoWrap.addView(geoPresetRow)
        geoWrap.addView(makeEdSlider("Vertikal", "geoV", -50, 50) { edParams.geoVert = it; markCurrentEdited() })
        geoWrap.addView(makeEdSlider("Horizontal", "geoH", -50, 50) { edParams.geoHoriz = it; markCurrentEdited() })
        geoWrap.addView(makeEdSlider("Distorsi", "geoD", -50, 50) { edParams.geoDistort = it; markCurrentEdited() })
        geoWrap.addView(makeEdSlider("Skala", "geoS", 50, 150, defaultV = 100) { edParams.geoScale = it; markCurrentEdited() })
        p2Crop.addView(geoWrap)
        edPanels[2] = p2Crop; drawerInner.addView(p2Crop)

        // Panel 3: Cahaya (Lightroom exact: top-right "Kurva" pill + Pencahayaan, Kontras, Sorotan, Bayangan, Rona Putih, Hitam)
        val p3Light = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val lightTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(4))
        }
        val lightSlidersWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val lightCurveWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val bKurvaToggle = TextView(this).apply {
            text = "📈  Kurva"
            setTextColor(textPri)
            textSize = 12f
            background = roundBg(Color.parseColor("#18181F"), 10f, Color.parseColor("#585A66"), 1)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setOnClickListener {
                val showCurve = lightCurveWrap.visibility != View.VISIBLE
                lightCurveWrap.visibility = if (showCurve) View.VISIBLE else View.GONE
                lightSlidersWrap.visibility = if (showCurve) View.GONE else View.VISIBLE
                text = if (showCurve) "✓  Selesai" else "📈  Kurva"
                background = roundBg(if (showCurve) Color.parseColor("#1A73E8") else Color.parseColor("#18181F"), 10f, if (showCurve) Color.parseColor("#1A73E8") else Color.parseColor("#585A66"), 1)
            }
        }
        lightTopRow.addView(bKurvaToggle)
        p3Light.addView(lightTopRow)

        val toneGrad = intArrayOf(Color.parseColor("#2A2C34"), Color.parseColor("#767A88"), Color.parseColor("#E4E6EE"))
        lightSlidersWrap.addView(makeEdSlider("Pencahayaan", "exp", -100, 100, isExposure = true, gradient = toneGrad) { edParams.exposure = it; markCurrentEdited() })
        lightSlidersWrap.addView(makeEdSlider("Kontras", "con", -100, 100, gradient = toneGrad) { edParams.contrast = it; markCurrentEdited() })
        lightSlidersWrap.addView(makeEdSlider("Sorotan", "hi", -100, 100, gradient = toneGrad) { edParams.highlights = it; markCurrentEdited() })
        lightSlidersWrap.addView(makeEdSlider("Bayangan", "sh", -100, 100, gradient = toneGrad) { edParams.shadows = it; markCurrentEdited() })
        lightSlidersWrap.addView(makeEdSlider("Rona Putih", "wh", -100, 100, gradient = toneGrad) { edParams.whites = it; markCurrentEdited() })
        lightSlidersWrap.addView(makeEdSlider("Hitam", "bl", -100, 100, gradient = toneGrad) { edParams.blacks = it; markCurrentEdited() })
        p3Light.addView(lightSlidersWrap)

        val chRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chNames = arrayOf("RGB", "R", "G", "B")
        for (ci in 0..3) {
            val idx = ci
            chRow.addView(makeSmallBtn(chNames[ci]) {
                edCurveChannel = idx
                curveView?.points = getActiveCurveList().toMutableList()
                curveView?.invalidate()
            }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = if (ci < 3) dp(4) else 0 })
        }
        lightCurveWrap.addView(chRow)
        curveView = PointCurveView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(155)).apply { topMargin = dp(4) }
            onCurveChanged = {
                setActiveCurveList(points.toMutableList())
                markCurrentEdited()
                scheduleEditorPreview(true)
            }
        }
        lightCurveWrap.addView(curveView)
        lightCurveWrap.addView(makeEdSlider("Refine Saturation", "rsat", 0, 100, defaultV = 100) { edParams.curveRefineSat = it })
        lightCurveWrap.addView(makeSmallBtn("RESET KURVA") {
            setActiveCurveList(mutableListOf(android.graphics.PointF(0f, 0f), android.graphics.PointF(1f, 1f)))
            curveView?.points = getActiveCurveList().toMutableList()
            curveView?.invalidate()
            scheduleEditorPreview(true)
        })
        p3Light.addView(lightCurveWrap)
        edPanels[3] = p3Light; drawerInner.addView(p3Light)

        // Panel 4: Warna (Lightroom exact: top-right "Campuran" & "Gradasi" pills + Temp, Corak, Vibrance, Kejenuhan)
        val p4Color = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val colorTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(4))
        }
        val colorBaseWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val colorHslWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val colorGradWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        var bHslPill: TextView? = null
        var bGradPill: TextView? = null
        fun setColorMode(mode: Int) {
            colorBaseWrap.visibility = if (mode == 0) View.VISIBLE else View.GONE
            colorHslWrap.visibility = if (mode == 1) View.VISIBLE else View.GONE
            colorGradWrap.visibility = if (mode == 2) View.VISIBLE else View.GONE
            bHslPill?.background = roundBg(if (mode == 1) Color.parseColor("#1A73E8") else Color.parseColor("#18181F"), 10f, if (mode == 1) Color.parseColor("#1A73E8") else Color.parseColor("#585A66"), 1)
            bGradPill?.background = roundBg(if (mode == 2) Color.parseColor("#1A73E8") else Color.parseColor("#18181F"), 10f, if (mode == 2) Color.parseColor("#1A73E8") else Color.parseColor("#585A66"), 1)
        }
        bHslPill = TextView(this).apply {
            text = "Campuran (HSL)"; setTextColor(textPri); textSize = 11.5f
            background = roundBg(Color.parseColor("#18181F"), 10f, Color.parseColor("#585A66"), 1)
            setPadding(dp(11), dp(6), dp(11), dp(6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
            setOnClickListener { setColorMode(if (colorHslWrap.visibility == View.VISIBLE) 0 else 1) }
        }
        bGradPill = TextView(this).apply {
            text = "Gradasi"; setTextColor(textPri); textSize = 11.5f
            background = roundBg(Color.parseColor("#18181F"), 10f, Color.parseColor("#585A66"), 1)
            setPadding(dp(11), dp(6), dp(11), dp(6))
            setOnClickListener { setColorMode(if (colorGradWrap.visibility == View.VISIBLE) 0 else 2) }
        }
        colorTopRow.addView(bHslPill); colorTopRow.addView(bGradPill)
        p4Color.addView(colorTopRow)

        colorBaseWrap.addView(makeEdSlider("Temperatur", "tmp", -100, 100, gradient = intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#636878"), Color.parseColor("#F59E0B"))) { edParams.temp = it; markCurrentEdited() })
        colorBaseWrap.addView(makeEdSlider("Corak", "tnt", -100, 100, gradient = intArrayOf(Color.parseColor("#22C55E"), Color.parseColor("#636878"), Color.parseColor("#EC4899"))) { edParams.tint = it; markCurrentEdited() })
        val rainbowGrad = intArrayOf(Color.parseColor("#545864"), Color.parseColor("#EF4444"), Color.parseColor("#FACC15"), Color.parseColor("#22C55E"), Color.parseColor("#38BDF8"), Color.parseColor("#A855F7"))
        colorBaseWrap.addView(makeEdSlider("Vibrance", "vib", -100, 100, gradient = rainbowGrad) { edParams.vibrance = it; markCurrentEdited() })
        colorBaseWrap.addView(makeEdSlider("Kejenuhan", "sat", -100, 100, gradient = rainbowGrad) { edParams.saturation = it; markCurrentEdited() })
        p4Color.addView(colorBaseWrap)

        val hslColors = intArrayOf(
            Color.parseColor("#EF4444"), Color.parseColor("#F97316"), Color.parseColor("#EAB308"), Color.parseColor("#22C55E"),
            Color.parseColor("#06B6D4"), Color.parseColor("#3B82F6"), Color.parseColor("#8B5CF6"), Color.parseColor("#EC4899")
        )
        val hslDotRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        val hslDots = Array<View?>(8) { null }
        fun updateHslChannelUi(pos: Int) {
            edHslActive = pos
            val prevC = hslColors[(pos + 7) % 8]
            val curC = hslColors[pos]
            val nextC = hslColors[(pos + 1) % 8]
            for (ci in 0..7) {
                val active = (ci == pos)
                hslDots[ci]?.background = roundBg(hslColors[ci], 14f, if (active) Color.WHITE else Color.TRANSPARENT, if (active) 2 else 0)
            }
            edSliders["hslH"]?.apply { trackGradientColors = intArrayOf(prevC, curC, nextC); value = edParams.hslHue[pos] }
            edSliders["hslS"]?.apply { trackGradientColors = intArrayOf(Color.parseColor("#525560"), curC); value = edParams.hslSat[pos] }
            edSliders["hslL"]?.apply { trackGradientColors = intArrayOf(Color.parseColor("#1A1A20"), curC, Color.parseColor("#F5F6FA")); value = edParams.hslLum[pos] }
        }
        for (ci in 0..7) {
            val idx = ci
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { setMargins(dp(5), 0, dp(5), 0) }
                setOnClickListener { updateHslChannelUi(idx) }
            }
            hslDots[ci] = dot; hslDotRow.addView(dot)
        }
        colorHslWrap.addView(hslDotRow)
        colorHslWrap.addView(makeEdSlider("Rona (Hue)", "hslH", -100, 100) { edParams.hslHue[edHslActive] = it; markCurrentEdited() })
        colorHslWrap.addView(makeEdSlider("Kejenuhan", "hslS", -100, 100) { edParams.hslSat[edHslActive] = it; markCurrentEdited() })
        colorHslWrap.addView(makeEdSlider("Luminans", "hslL", -100, 100) { edParams.hslLum[edHslActive] = it; markCurrentEdited() })
        updateHslChannelUi(0)
        p4Color.addView(colorHslWrap)

        val cgRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        cgMidWheel = ColorWheelView(this).apply { onWheelChanged = { h, s -> edParams.cgMidHue = h; edParams.cgMidSat = s; markCurrentEdited(); scheduleEditorPreview(true) } }
        cgShdWheel = ColorWheelView(this).apply { onWheelChanged = { h, s -> edParams.cgShdHue = h; edParams.cgShdSat = s; markCurrentEdited(); scheduleEditorPreview(true) } }
        cgHiWheel = ColorWheelView(this).apply { onWheelChanged = { h, s -> edParams.cgHiHue = h; edParams.cgHiSat = s; markCurrentEdited(); scheduleEditorPreview(true) } }
        cgRow.addView(wrapWheelWithLabel(cgMidWheel!!, "Midtones"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        cgRow.addView(wrapWheelWithLabel(cgShdWheel!!, "Bayangan"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        cgRow.addView(wrapWheelWithLabel(cgHiWheel!!, "Sorotan"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        colorGradWrap.addView(cgRow)
        colorGradWrap.addView(makeEdSlider("Lum Midtones", "cgML", -100, 100) { edParams.cgMidLum = it; markCurrentEdited() })
        colorGradWrap.addView(makeEdSlider("Lum Bayangan", "cgSL", -100, 100) { edParams.cgShdLum = it; markCurrentEdited() })
        colorGradWrap.addView(makeEdSlider("Lum Sorotan", "cgHL", -100, 100) { edParams.cgHiLum = it; markCurrentEdited() })
        colorGradWrap.addView(makeEdSlider("Keseimbangan", "cgBal", -100, 100) { edParams.cgBalance = it; markCurrentEdited() })
        p4Color.addView(colorGradWrap)
        edPanels[4] = p4Color; drawerInner.addView(p4Color)

        // Panel 5: Efek (Tekstur/Clarity, Hapus Kabut, Vinyet, Grain)
        val p5Efek = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        p5Efek.addView(makeEdSlider("Kejelasan (Clarity)", "clr", -100, 100) { edParams.clarity = it; markCurrentEdited() })
        p5Efek.addView(makeEdSlider("Hapus Kabut", "dhz", -100, 100) { edParams.dehaze = it; markCurrentEdited() })
        p5Efek.addView(makeEdSlider("Vinyet", "vig", -100, 100) { edParams.vignette = it; markCurrentEdited() })
        p5Efek.addView(makeEdSlider("Grain", "grn", 0, 100) { edParams.grain = it; markCurrentEdited() })
        edPanels[5] = p5Efek; drawerInner.addView(p5Efek)

        // Panel 6: Detail (Penajaman, Reduksi Noise Luma, Noise Warna)
        val p6Detail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        p6Detail.addView(makeEdSlider("Penajaman", "shp", 0, 100) { edParams.sharpness = it; markCurrentEdited() })
        p6Detail.addView(makeEdSlider("Reduksi Noise", "nrL", 0, 100) { edParams.nrLuma = it; markCurrentEdited() })
        p6Detail.addView(makeEdSlider("Noise Warna", "nrC", 0, 100) { edParams.nrColor = it; markCurrentEdited() })
        edPanels[6] = p6Detail; drawerInner.addView(p6Detail)

        // Panel 7: Masking (Lightroom live real-time: Cahaya | Warna | Kuas — auto-apply, auto-hide red overlay on slide)
        val p7Mask = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val maskSubRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(4)) }
        val mLightWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val mColorWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val mBrushWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val maskSubBtns = Array<TextView?>(3) { null }
        fun setMaskSub(idx: Int) {
            mLightWrap.visibility = if (idx == 0) View.VISIBLE else View.GONE
            mColorWrap.visibility = if (idx == 1) View.VISIBLE else View.GONE
            mBrushWrap.visibility = if (idx == 2) View.VISIBLE else View.GONE
            for (i in 0..2) {
                maskSubBtns[i]?.setTextColor(if (i == idx) Color.WHITE else textMuted)
                maskSubBtns[i]?.background = if (i == idx) roundBg(Color.parseColor("#2A2A34"), 8f, Color.parseColor("#484A56"), 1) else null
            }
        }
        val mSubLabels = arrayOf("☀ Cahaya", "◑ Warna", "✎ Kuas")
        for (i in 0..2) {
            val idx = i
            val b = TextView(this).apply {
                text = mSubLabels[i]; textSize = 11.5f; gravity = Gravity.CENTER; setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { setMaskSub(idx) }
            }
            maskSubBtns[i] = b; maskSubRow.addView(b)
        }
        setMaskSub(0)
        p7Mask.addView(maskSubRow)

        fun makeMaskSlider(
            lbl: String, minV: Int, maxV: Int, defV: Int,
            grad: IntArray? = null, isExp: Boolean = false,
            onSet: (Int) -> Unit
        ): LightroomSliderView {
            val sl = LightroomSliderView(this).apply {
                label = lbl; minVal = minV; maxVal = maxV; defaultVal = defV; value = defV
                isExposureFormat = isExp
                trackGradientColors = grad
                onValueChanged = { v ->
                    onSet(v)
                    // Auto-hide red transparent overlay when adjusting sliders, leaving only crisp guide lines!
                    edMaskView?.let { mv ->
                        if (!mv.hideRedWhileAdjusting) {
                            mv.hideRedWhileAdjusting = true
                            mv.invalidate()
                        }
                    }
                    markCurrentEdited()
                    scheduleEditorPreview(false)
                }
                onValueCommitted = { v ->
                    onSet(v)
                    pushEdHistory("Mask $lbl $v")
                    scheduleEditorPreview(true)
                }
            }
            edMaskSliders.add(sl)
            return sl
        }

        val mToneGrad = intArrayOf(Color.parseColor("#1C1D24"), Color.parseColor("#7A7D8A"), Color.parseColor("#F4F5F8"))
        val mTempGrad = intArrayOf(Color.parseColor("#2563EB"), Color.parseColor("#636878"), Color.parseColor("#F59E0B"))
        val mTintGrad = intArrayOf(Color.parseColor("#22C55E"), Color.parseColor("#636878"), Color.parseColor("#EC4899"))
        val mSatGrad = intArrayOf(Color.parseColor("#525560"), Color.parseColor("#F59E0B"), Color.parseColor("#EF4444"))

        // Cahaya (live)
        mLightWrap.addView(makeMaskSlider("Pencahayaan", -100, 100, 0, mToneGrad, true) { edMaskAdj.exposure = it })
        mLightWrap.addView(makeMaskSlider("Kontras", -100, 100, 0, mToneGrad) { edMaskAdj.contrast = it })
        mLightWrap.addView(makeMaskSlider("Highlight", -100, 100, 0, mToneGrad) { edMaskAdj.highlights = it })
        mLightWrap.addView(makeMaskSlider("Bayangan", -100, 100, 0, mToneGrad) { edMaskAdj.shadows = it })

        // Warna (live)
        mColorWrap.addView(makeMaskSlider("Temperatur", -100, 100, 0, mTempGrad) { edMaskAdj.temp = it })
        mColorWrap.addView(makeMaskSlider("Corak", -100, 100, 0, mTintGrad) { edMaskAdj.tint = it })
        mColorWrap.addView(makeMaskSlider("Kejenuhan", -100, 100, 0, mSatGrad) { edMaskAdj.saturation = it })

        // Kuas (Ukuran + Bulu/Feather gradasi seperti Lightroom!)
        mBrushWrap.addView(LightroomSliderView(this).apply {
            label = "Ukuran Kuas"; minVal = 14; maxVal = 150; defaultVal = 56; value = 56
            onValueChanged = { v -> edBrushSize = v.toFloat(); edMaskView?.brushSizePx = edBrushSize }
        })
        mBrushWrap.addView(LightroomSliderView(this).apply {
            label = "Bulu (Gradasi Kuas)"; minVal = 0; maxVal = 100; defaultVal = 65; value = 65
            onValueChanged = { v -> edMaskView?.featherPct = v; edMaskView?.invalidate() }
            onValueCommitted = { v -> edMaskView?.featherPct = v; if (edMaskAdj.isActive()) scheduleInstantThenCrisp() }
        })
        val mBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(2), 0, dp(2)) }
        mBtnRow.addView(makeSmallBtn("+ MASK") { showCreateMaskSheet() }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) })
        mBtnRow.addView(makeSmallBtn("KUAS") { edMaskView?.maskMode = 0; edMaskView?.eraseMode = false; edMaskView?.hideRedWhileAdjusting = false; edMaskView?.invalidate(); toast("Kuas gradasi aktif") }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) })
        mBtnRow.addView(makeSmallBtn("HAPUS") { edMaskView?.eraseMode = true; edMaskView?.hideRedWhileAdjusting = false; edMaskView?.invalidate(); toast("Penghapus kuas aktif") }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { rightMargin = dp(4) })
        mBtnRow.addView(makeSmallBtn("UNDO") { edMaskView?.undo() }, LinearLayout.LayoutParams(0, dp(32), 1f))
        mBrushWrap.addView(mBtnRow)
        p7Mask.addView(mLightWrap); p7Mask.addView(mColorWrap); p7Mask.addView(mBrushWrap)

        // Clean auto-apply status footer (no ✕ / ✓ buttons needed!)
        val maskFoot = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(4), dp(4), 0) }
        maskFoot.addView(TextView(this).apply {
            text = "Masking • Otomatis diterapkan saat digeser"
            setTextColor(textMuted); textSize = 11f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        maskFoot.addView(TextView(this).apply {
            text = "Reset"; setTextColor(gold); textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setOnClickListener {
                resetMaskAdjustments()
                scheduleInstantThenCrisp()
                toast("Pengaturan Mask direset")
            }
        })
        p7Mask.addView(maskFoot)
        edPanels[7] = p7Mask; drawerInner.addView(p7Mask)

        // Panel 8: Hapus / Remove (Lightroom exact: Mode dropdown Hapus/Healing/Kloning + Ukuran + Deteksi Objek + AI Generatif + Poles)
        val p8Rem = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val remMainWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val remPolesWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        val remTopRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val remModes = arrayOf("⌫ Hapus", "🩹 Healing", "⌖ Kloning")
        val bRemMode = TextView(this).apply {
            text = "⌫\nHapus ▾"
            setTextColor(Color.WHITE); textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            background = roundBg(Color.parseColor("#1A73E8"), 10f, Color.parseColor("#1A73E8"), 0)
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(48)).apply { rightMargin = dp(8) }
        }
        bRemMode.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Mode Hapus")
                .setSingleChoiceItems(remModes, edRemoveModeIdx) { ad, which ->
                    edRemoveModeIdx = which
                    val shortLbl = when (which) { 1 -> "🩹\nHealing"; 2 -> "⌖\nKloning"; else -> "⌫\nHapus" }
                    bRemMode.text = "$shortLbl ▾"
                    edMaskView?.overlayColor = when (which) {
                        1 -> Color.argb(120, 52, 211, 153)
                        2 -> Color.argb(120, 59, 130, 246)
                        else -> Color.argb(125, 248, 113, 113)
                    }
                    edMaskView?.invalidate()
                    ad.dismiss()
                }.show()
        }
        val slRemSize = LightroomSliderView(this).apply {
            label = "Ukuran"; minVal = 14; maxVal = 140; defaultVal = 34; value = 34
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            onValueChanged = { v -> edBrushSize = v.toFloat(); edMaskView?.brushSizePx = edBrushSize }
        }
        remTopRow.addView(bRemMode); remTopRow.addView(slRemSize)
        remMainWrap.addView(remTopRow)

        val remSwRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(2), 0, dp(2)) }
        remSwRow1.addView(Switch(this).apply { isChecked = edRemoveDetectObj; setOnCheckedChangeListener { _, on -> edRemoveDetectObj = on } })
        remSwRow1.addView(TextView(this).apply { text = "Deteksi objek"; setTextColor(textPri); textSize = 12.5f; setPadding(dp(6), 0, 0, 0); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        remMainWrap.addView(remSwRow1)

        val remSwRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(2), 0, dp(2)) }
        remSwRow2.addView(Switch(this).apply { isChecked = edRemoveAiGen; setOnCheckedChangeListener { _, on -> edRemoveAiGen = on } })
        remSwRow2.addView(TextView(this).apply { text = "AI Generatif"; setTextColor(textPri); textSize = 12.5f; setPadding(dp(6), 0, 0, 0); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        remSwRow2.addView(TextView(this).apply {
            text = "✎  Poles"; setTextColor(textPri); textSize = 11.5f
            background = roundBg(Color.parseColor("#18181F"), 8f, Color.parseColor("#4C4E5A"), 1)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { remMainWrap.visibility = View.GONE; remPolesWrap.visibility = View.VISIBLE }
        })
        remMainWrap.addView(remSwRow2)

        // Sub-panel Poles hapus (exact Lightroom 104616)
        val polTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, dp(6)) }
        polTop.addView(TextView(this).apply { text = "Poles hapus"; setTextColor(textPri); textSize = 13f; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        polTop.addView(TextView(this).apply {
            text = "Selesai"; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD
            background = roundBg(Color.parseColor("#1A73E8"), 16f, Color.parseColor("#1A73E8"), 0)
            setPadding(dp(16), dp(7), dp(16), dp(7))
            setOnClickListener { remPolesWrap.visibility = View.GONE; remMainWrap.visibility = View.VISIBLE }
        })
        remPolesWrap.addView(polTop)
        val polBtns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4)) }
        polBtns.addView(makeSmallBtn("Segarkan") { edMaskView?.clearAll(); toast("Kuas disegarkan") }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        polBtns.addView(makeSmallBtn("Undo") { if (edMaskView?.hasStrokes() == true) edMaskView?.undo() else undoEdStep() }, LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) })
        polBtns.addView(makeSmallBtn("Pulihkan") { restoreOriginalPhotoFile() }, LinearLayout.LayoutParams(0, dp(36), 1f))
        remPolesWrap.addView(polBtns)

        p8Rem.addView(remMainWrap); p8Rem.addView(remPolesWrap)

        val remFoot = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(6), dp(4), 0) }
        remFoot.addView(TextView(this).apply {
            text = "✕"; setTextColor(textPri); textSize = 18f; setPadding(dp(10), dp(4), dp(14), dp(4))
            setOnClickListener { edMaskView?.clearAll(); toggleMainEdTool(5) }
        })
        remFoot.addView(TextView(this).apply {
            text = "Hapus"; setTextColor(textPri); textSize = 13.5f; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        remFoot.addView(TextView(this).apply {
            text = "✓"; setTextColor(Color.WHITE); textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setPadding(dp(14), dp(4), dp(10), dp(4))
            setOnClickListener { applyRemoveObjectAction(useOnlineApi = edRemoveAiGen) }
        })
        p8Rem.addView(remFoot)
        edPanels[8] = p8Rem; drawerInner.addView(p8Rem)

        edToolDrawer!!.addView(drawerInner)
        bottomChrome.addView(edToolDrawer)

        // Row 1: Lightroom Edit Sub-Tab Strip (Otomatis | Cahaya | Warna | Efek | Detail)
        val subScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.parseColor("#141418"))
            visibility = View.GONE
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        val subRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val subNames = arrayOf("Otomatis", "Cahaya", "Warna", "Efek", "Detail")
        val subIcons = arrayOf("✦", "☀", "◑", "◉", "△")
        for (i in 0..4) {
            val si = i
            val sBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(72), dp(58)).apply { rightMargin = dp(4) }
                setPadding(dp(4), dp(6), dp(4), dp(4))
                setOnClickListener { selectEditSubTab(si) }
            }
            val sic = TextView(this).apply { text = subIcons[i]; textSize = 17f; setTextColor(textPri); gravity = Gravity.CENTER }
            val slb = TextView(this).apply { text = subNames[i]; textSize = 10f; setTextColor(textMuted); gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) }
            val sdot = View(this).apply {
                background = roundBg(Color.WHITE, 4f, Color.WHITE, 0); visibility = View.INVISIBLE
                layoutParams = LinearLayout.LayoutParams(dp(4), dp(4)).apply { topMargin = dp(3) }
            }
            edSubBoxes[i] = sBox; edSubLabels[i] = slb; edSubDots[i] = sdot
            sBox.addView(sic); sBox.addView(slb); sBox.addView(sdot)
            subRow.addView(sBox)
        }
        subScroll.addView(subRow)
        edSubBarWrap = subScroll
        bottomChrome.addView(subScroll)

        // Row 2: Lightroom Main 6-Icon Bar (Tindakan | Preset | Pangkas | Edit | Masking | Hapus)
        val mainBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#101014"))
            setPadding(dp(6), dp(6), dp(6), dp(10))
        }
        val mainIcons = arrayOf("✧", "✦", "⌹", "⊶", "◎", "⌫")
        val mainNames = arrayOf("Tindakan", "Preset", "Pangkas", "Edit", "Masking", "Hapus")
        for (i in 0..5) {
            val mi = i
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { toggleMainEdTool(mi) }
            }
            val iconPill = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(40))
            }
            val ic = TextView(this).apply { text = mainIcons[i]; textSize = 18f; setTextColor(textPri); gravity = Gravity.CENTER }
            iconPill.addView(ic)
            val lb = TextView(this).apply { text = mainNames[i]; textSize = 9f; setTextColor(textMuted); gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) }
            val dot = View(this).apply {
                background = roundBg(Color.WHITE, 4f, Color.WHITE, 0); visibility = View.INVISIBLE
                layoutParams = LinearLayout.LayoutParams(dp(4), dp(4)).apply { topMargin = dp(2) }
            }
            edMainBoxes[i] = iconPill; edMainIcons[i] = ic; edMainDots[i] = dot
            col.addView(iconPill); col.addView(lb); col.addView(dot)
            mainBar.addView(col)
        }
        bottomChrome.addView(mainBar)
        detRoot.addView(bottomChrome)

        edGalleryWrap = galRoot
        edDetailWrap = detRoot
        container.addView(galRoot)
        container.addView(detRoot)
        refreshEdGallery()
        return container
    }

    private fun getActiveCurveList(): MutableList<android.graphics.PointF> = when (edCurveChannel) {
        1 -> edParams.curveR
        2 -> edParams.curveG
        3 -> edParams.curveB
        else -> edParams.curvePoints
    }

    private fun setActiveCurveList(pts: MutableList<android.graphics.PointF>) {
        when (edCurveChannel) {
            1 -> edParams.curveR = pts
            2 -> edParams.curveG = pts
            3 -> edParams.curveB = pts
            else -> edParams.curvePoints = pts
        }
    }

    private fun applyParamsInto(src: EditParams, dst: EditParams) {
        dst.exposure = src.exposure; dst.contrast = src.contrast; dst.highlights = src.highlights; dst.shadows = src.shadows
        dst.whites = src.whites; dst.blacks = src.blacks; dst.temp = src.temp; dst.tint = src.tint
        dst.vibrance = src.vibrance; dst.saturation = src.saturation; dst.clarity = src.clarity; dst.dehaze = src.dehaze
        dst.vignette = src.vignette; dst.grain = src.grain; dst.sharpness = src.sharpness
        dst.nrLuma = src.nrLuma; dst.nrColor = src.nrColor; dst.bwMode = src.bwMode
        for (i in 0..7) { dst.hslHue[i] = src.hslHue[i]; dst.hslSat[i] = src.hslSat[i]; dst.hslLum[i] = src.hslLum[i] }
        dst.curvePoints = src.curvePoints.map { android.graphics.PointF(it.x, it.y) }.toMutableList()
        dst.curveR = src.curveR.map { android.graphics.PointF(it.x, it.y) }.toMutableList()
        dst.curveG = src.curveG.map { android.graphics.PointF(it.x, it.y) }.toMutableList()
        dst.curveB = src.curveB.map { android.graphics.PointF(it.x, it.y) }.toMutableList()
        dst.curveRefineSat = src.curveRefineSat
        dst.cgMidHue = src.cgMidHue; dst.cgMidSat = src.cgMidSat; dst.cgMidLum = src.cgMidLum
        dst.cgShdHue = src.cgShdHue; dst.cgShdSat = src.cgShdSat; dst.cgShdLum = src.cgShdLum
        dst.cgHiHue = src.cgHiHue; dst.cgHiSat = src.cgHiSat; dst.cgHiLum = src.cgHiLum
        dst.cgBlending = src.cgBlending; dst.cgBalance = src.cgBalance
        dst.rotationDeg = src.rotationDeg; dst.aspectRatioIdx = src.aspectRatioIdx; dst.straightenDeg = src.straightenDeg
        dst.flipH = src.flipH; dst.flipV = src.flipV; dst.geoVert = src.geoVert; dst.geoHoriz = src.geoHoriz
        dst.geoScale = src.geoScale; dst.geoDistort = src.geoDistort; dst.watermarkText = src.watermarkText
    }

    private fun markCurrentEdited() {
        edUri?.let {
            edEditedSet.add(it)
            edPhotoParams[it] = edParams.deepCopy()
        }
    }

    private fun updateEdPreviewMode() {
        val side = edSideWrap ?: return
        val single = ivEdPreview ?: return
        if (edSideBySide) {
            side.visibility = View.VISIBLE
            ivEdBeforeSide?.setImageBitmap(edOrigPreview)
            val rightHost = side.getChildAt(2) as FrameLayout
            (single.parent as? ViewGroup)?.removeView(single)
            rightHost.addView(single, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            single.setImageBitmap(edEditPreview)
        } else {
            side.visibility = View.GONE
            val rootBox = side.parent as FrameLayout
            (single.parent as? ViewGroup)?.removeView(single)
            rootBox.addView(single, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            single.setImageBitmap(if (edShowBefore) edOrigPreview else edEditPreview)
        }
    }

    private fun scanGalleryBlur() {
        if (edLibrary.isEmpty()) { toast("Import foto dulu."); return }
        toast("Memindai ketajaman ${edLibrary.size} foto...")
        uiScope.launch {
            withContext(Dispatchers.IO) {
                for (u in edLibrary) {
                    if (edDeletedSet.contains(u)) continue
                    val bmp = decodeScaled(u, 360) ?: continue
                    val sc = PhotoEngine.computeBlurScore(bmp)
                    bmp.recycle()
                    edBlurScores[u] = sc
                }
            }
            val sangat = edBlurScores.values.count { it < 35.0 }
            val std = edBlurScores.values.count { it in 35.0..74.99 }
            val ketat = edBlurScores.values.count { it in 75.0..129.99 }
            saveEdState()
            toast("Scan selesai! Sangat Blur: $sangat • Standar: $std • Ketat: $ketat")
            refreshEdGallery()
        }
    }

    private fun restoreEdGallery() {
        var count = 0
        if (edAlbumFilter == 3) {
            count = edDeletedSet.size; edDeletedSet.clear()
        } else {
            for (u in edLibrary) {
                val sc = edBlurScores[u] ?: 999.0
                if ((edAlbumFilter == 4 && sc < 35.0) || (edAlbumFilter == 5 && sc in 35.0..74.99) || (edAlbumFilter == 6 && sc in 75.0..129.99) || (edAlbumFilter == 0 && sc < 130.0)) {
                    edBlurScores[u] = 999.0; count++
                }
            }
        }
        edAlbumFilter = 0
        saveEdState()
        refreshEdGallery()
        toast("Dipulihkan: $count foto kembali ke Semua foto.")
    }

    private fun applyTemplateToAllGallery() {
        if (edLibrary.isEmpty()) { toast("Belum ada foto di galeri."); return }
        val tpl = edParams.deepCopy()
        for (u in edLibrary) {
            if (!edDeletedSet.contains(u)) {
                edPhotoParams[u] = tpl.deepCopy()
                edEditedSet.add(u)
            }
        }
        saveEdState()
        refreshEdGallery()
        toast("Edit diterapkan ke semua ${edEditedSet.size} foto!")
    }

    private fun exportAllGalleryBatch() {
        val list = edLibrary.filter { !edDeletedSet.contains(it) && edEditedSet.contains(it) }
        if (list.isEmpty()) { toast("Belum ada foto yang diedit untuk diekspor."); return }
        toast("Mengekspor ${list.size} foto ke Pictures/AS_Media...")
        uiScope.launch {
            var okCnt = 0
            withContext(Dispatchers.IO) {
                for (u in list) {
                    try {
                        val full = decodeScaled(u, 4096) ?: continue
                        val p = edPhotoParams[u] ?: edParams
                        val outBmp = PhotoEngine.applyEdits(full, p)
                        val cv = ContentValues().apply {
                            put(MediaStore.Images.Media.DISPLAY_NAME, "AS_Media_${System.currentTimeMillis()}_${okCnt}.jpg")
                            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AS_Media")
                            }
                        }
                        val target = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
                        if (target != null) {
                            contentResolver.openOutputStream(target)?.use { outBmp.compress(Bitmap.CompressFormat.JPEG, 93, it) }
                            okCnt++
                        }
                        full.recycle(); outBmp.recycle()
                    } catch (_: Exception) {}
                }
            }
            toast("Batch export selesai! $okCnt / ${list.size} foto tersimpan.")
        }
    }

    private fun wrapWheelWithLabel(wheel: ColorWheelView, label: String): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        wheel.layoutParams = LinearLayout.LayoutParams(dp(92), dp(92))
        val tv = TextView(this).apply {
            text = label; setTextColor(textMuted); textSize = 10.5f; gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
        }
        box.addView(wheel); box.addView(tv)
        return box
    }

    private fun makeTopIconBtn(txt: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = txt; setTextColor(textPri)
        textSize = if (txt == "←") 18f else 10f
        typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setPadding(dp(7), dp(6), dp(7), dp(6))
        setOnClickListener { onClick() }
    }

    private fun toggleEdCleanMode() {
        edCleanMode = !edCleanMode
        edTopBarRef?.visibility = if (edCleanMode) View.GONE else View.VISIBLE
        edBottomChromeRef?.visibility = if (edCleanMode) View.GONE else View.VISIBLE
    }

    private fun resetMaskAdjustments() {
        edMaskAdj.reset()
        syncMaskSlidersFromAdj()
    }

    private fun syncMaskSlidersFromAdj() {
        val vals = intArrayOf(
            edMaskAdj.exposure, edMaskAdj.contrast, edMaskAdj.highlights, edMaskAdj.shadows,
            edMaskAdj.temp, edMaskAdj.tint, edMaskAdj.saturation
        )
        for (i in edMaskSliders.indices) {
            if (i < vals.size) edMaskSliders[i].value = vals[i]
        }
    }

    private fun toggleMainEdTool(idx: Int) {
        val leavingMask = (edActiveMain == 4 && idx != 4)
        if (leavingMask && edMaskView?.hasStrokes() == true && edMaskAdj.isActive()) {
            bakeActiveMaskSilently()
        }
        if (edActiveMain == idx) {
            edActiveMain = -1
        } else {
            edActiveMain = idx
        }
        updateEdToolChrome()
    }

    private fun selectEditSubTab(subIdx: Int) {
        edEditSub = subIdx
        edActiveMain = 3
        updateEdToolChrome()
    }

    private fun updateEdToolChrome() {
        val activePanel = when (edActiveMain) {
            0 -> 0 // Tindakan
            1 -> 1 // Preset
            2 -> 2 // Pangkas
            3 -> when (edEditSub) {
                0 -> 0 // Otomatis
                1 -> 3 // Cahaya
                2 -> 4 // Warna
                3 -> 5 // Efek
                else -> 6 // Detail
            }
            4 -> 7 // Masking
            5 -> 8 // Hapus
            else -> -1
        }

        edToolDrawer?.visibility = if (activePanel >= 0) View.VISIBLE else View.GONE
        if (activePanel >= 0) edToolDrawer?.scrollTo(0, 0)
        edSubBarWrap?.visibility = if (edActiveMain == 3) View.VISIBLE else View.GONE

        for (i in 0..8) {
            edPanels[i]?.visibility = if (i == activePanel) View.VISIBLE else View.GONE
        }
        for (i in 0..5) {
            val active = (i == edActiveMain)
            edMainBoxes[i]?.background = if (active) roundBg(Color.parseColor("#1A73E8"), 12f, Color.parseColor("#1A73E8"), 0) else null
            edMainIcons[i]?.setTextColor(if (active) Color.WHITE else Color.parseColor("#D4D6DE"))
            edMainDots[i]?.visibility = if (active) View.VISIBLE else View.INVISIBLE
        }
        for (i in 0..4) {
            val active = (edActiveMain == 3 && i == edEditSub)
            edSubBoxes[i]?.background = if (active) roundBg(Color.parseColor("#2A2A32"), 12f, Color.parseColor("#3B3B46"), 1) else null
            edSubLabels[i]?.setTextColor(if (active) Color.WHITE else textMuted)
            edSubDots[i]?.visibility = if (active) View.VISIBLE else View.INVISIBLE
        }

        val mv = edMaskView
        if (edActiveMain == 4 || edActiveMain == 5) {
            if (edSideBySide) { edSideBySide = false; updateEdPreviewMode() }
            mv?.visibility = View.VISIBLE
            mv?.overlayColor = if (edActiveMain == 4) Color.argb(130, 236, 48, 86) else Color.argb(125, 248, 113, 113)
            if (edActiveMain == 5) mv?.maskMode = 0
            mv?.eraseMode = false
            mv?.brushSizePx = edBrushSize
            mv?.invalidate()
            edMaskDock?.visibility = if (edActiveMain == 4) View.VISIBLE else View.GONE
        } else {
            mv?.visibility = View.GONE
            edMaskDock?.visibility = View.GONE
        }
    }

    private fun loadCustomPresetsFromPrefs() {
        edCustomPresets.clear()
        try {
            val raw = prefs.getString("ed_custom_presets_json", "[]") ?: "[]"
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val nm = o.optString("name", "Preset ${i + 1}")
                val po = o.optJSONObject("params") ?: continue
                edCustomPresets.add(nm to EditorStore.paramsFromJson(po))
            }
        } catch (_: Exception) {}
    }

    private fun saveCustomPresetsToPrefs() {
        try {
            val arr = org.json.JSONArray()
            for ((nm, p) in edCustomPresets) {
                arr.put(org.json.JSONObject().put("name", nm).put("params", EditorStore.paramsToJson(p)))
            }
            prefs.edit().putString("ed_custom_presets_json", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun addCustomPreset(name: String, params: EditParams) {
        edCustomPresets.add(name to params)
        saveCustomPresetsToPrefs()
        edPresetNamesRef?.add("[Custom] $name")
        edPresetAdapterRef?.notifyDataSetChanged()
        edPresetNamesRef?.let { if (it.isNotEmpty()) edPresetSpinnerRef?.setSelection(it.lastIndex) }
    }

    private fun showEditorMoreMenu() {
        val items = arrayOf("Salin Pengaturan", "Tempelkan Pengaturan", "Buat Preset (Custom)")
        AlertDialog.Builder(this)
            .setTitle("Pengaturan Edit")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        edCopiedSettings = edParams.deepCopy()
                        toast("Pengaturan disalin!")
                    }
                    1 -> {
                        val cp = edCopiedSettings
                        if (cp == null) {
                            toast("Belum ada pengaturan yang disalin.")
                        } else {
                            applyParamsInto(cp, edParams)
                            pushEdHistory("Tempel Pengaturan")
                            syncSlidersFromParams(); markCurrentEdited(); saveEdState(); scheduleInstantThenCrisp()
                            toast("Pengaturan ditempel!")
                        }
                    }
                    2 -> {
                        val etPName = makeInput("Nama preset kustom", InputType.TYPE_CLASS_TEXT)
                        AlertDialog.Builder(this)
                            .setTitle("Buat Preset Custom")
                            .setView(etPName)
                            .setPositiveButton("BUAT PRESET") { _, _ ->
                                val nm = etPName.text.toString().trim().ifEmpty { "Custom ${edCustomPresets.size + 1}" }
                                addCustomPreset(nm, edParams.deepCopy())
                                toast("Preset '[Custom] $nm' dibuat & muncul di menu Preset!")
                            }
                            .setNegativeButton("BATAL", null).show()
                    }
                }
            }
            .show()
    }

    private fun showCreateMaskSheet() {
        val dlg = Dialog(this)
        dlg.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Color.parseColor("#18181E"), 16f, Color.parseColor("#383A46"), 1)
            setPadding(dp(16), dp(14), dp(16), dp(16))
            minimumWidth = (resources.displayMetrics.widthPixels * 0.88f).toInt()
        }
        box.addView(TextView(this).apply {
            text = "Buat Mask baru"; setTextColor(Color.WHITE); textSize = 15.5f; typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(2), dp(4), dp(10))
        })
        val maskOpts = arrayOf(
            "👤   Pilih Subjek" to 3,
            "☁   Pilih Langit" to 4,
            "🖼   Pilih Latar Belakang" to 5,
            "🖌   Brush" to 0,
            "▤   Gradien Linier" to 1,
            "◎   Gradien Radial" to 2,
            "💧   Rentang Warna" to 2,
            "☀   Rentang Luminans" to 1
        )
        for ((lbl, mode) in maskOpts) {
            val row = TextView(this).apply {
                text = lbl; setTextColor(textPri); textSize = 13.5f
                background = roundBg(Color.parseColor("#22222A"), 10f, Color.parseColor("#32343F"), 1)
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
                setOnClickListener {
                    edMaskView?.setAutoMaskMode(mode)
                    edMaskView?.showOverlay = true
                    dlg.dismiss()
                    toast("Mask aktif: ${lbl.substringAfter("   ")}")
                }
            }
            box.addView(row)
        }
        dlg.setContentView(box)
        dlg.show()
    }

    private fun saveHistorySnapshot(uri: Uri?): String? {
        if (uri == null || uri.scheme != "file") return edCurSnapPath
        val srcFile = uri.path?.let { java.io.File(it) } ?: return edCurSnapPath
        if (!srcFile.exists()) return edCurSnapPath
        return try {
            val dir = java.io.File(cacheDir, "ed_hist").apply { if (!exists()) mkdirs() }
            edHistSnapSeq++
            val dst = java.io.File(dir, "snap_${srcFile.name.hashCode()}_${edHistSnapSeq}.jpg")
            srcFile.copyTo(dst, overwrite = true)
            edCurSnapPath = dst.absolutePath
            dst.absolutePath
        } catch (_: Exception) { edCurSnapPath }
    }

    private fun pushEdHistory(label: String, snapPath: String? = edCurSnapPath) {
        while (edHistory.size > edHistoryIdx + 1) edHistory.removeAt(edHistory.lastIndex)
        edHistory.add(EdHistoryEntry(label, edParams.deepCopy(), edMaskAdj.copyState(), snapPath))
        if (edHistory.size > 40) edHistory.removeAt(0)
        edHistoryIdx = edHistory.lastIndex
    }

    private fun restoreHistoryEntry(entry: EdHistoryEntry, prefix: String) {
        applyParamsInto(entry.params, edParams)
        edMaskAdj.exposure = entry.maskAdj.exposure
        edMaskAdj.contrast = entry.maskAdj.contrast
        edMaskAdj.highlights = entry.maskAdj.highlights
        edMaskAdj.shadows = entry.maskAdj.shadows
        edMaskAdj.temp = entry.maskAdj.temp
        edMaskAdj.tint = entry.maskAdj.tint
        edMaskAdj.saturation = entry.maskAdj.saturation
        syncSlidersFromParams()
        syncMaskSlidersFromAdj()
        markCurrentEdited()
        saveEdState()

        val uri = edUri
        val targetSnap = entry.imageSnapPath
        if (uri != null && uri.scheme == "file" && targetSnap != null && targetSnap != edCurSnapPath) {
            val snapFile = java.io.File(targetSnap)
            val photoFile = uri.path?.let { java.io.File(it) }
            if (snapFile.exists() && photoFile != null) {
                try {
                    snapFile.copyTo(photoFile, overwrite = true)
                    edCurSnapPath = targetSnap
                    loadEditorPhoto(uri)
                    toast("$prefix: ${entry.label}")
                    return
                } catch (_: Exception) {}
            }
        }
        scheduleInstantThenCrisp()
        toast("$prefix: ${entry.label}")
    }

    private fun undoEdStep() {
        if (edHistoryIdx > 0) {
            edHistoryIdx--
            restoreHistoryEntry(edHistory[edHistoryIdx], "Undo")
        } else if (edActiveMain == 4 && edMaskView?.hasStrokes() == true) {
            edMaskView?.undo()
            toast("Undo sapuan kuas Mask")
        } else {
            toast("Sudah di langkah paling awal.")
        }
    }

    private fun redoEdStep() {
        if (edHistoryIdx in 0 until edHistory.lastIndex) {
            edHistoryIdx++
            restoreHistoryEntry(edHistory[edHistoryIdx], "Redo")
        } else {
            toast("Sudah di langkah terbaru.")
        }
    }

    private fun showEdHistoryPopup() {
        val dlg = Dialog(this)
        dlg.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(Color.parseColor("#1E1E24"), 14f, Color.parseColor("#3E404C"), 1)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            minimumWidth = dp(220)
        }
        val urRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(12)) }
        val bU = TextView(this).apply {
            text = "↶"; textSize = 24f; gravity = Gravity.CENTER
            setTextColor(if (edHistoryIdx > 0) Color.WHITE else Color.parseColor("#565864"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { dlg.dismiss(); undoEdStep() }
        }
        val bR = TextView(this).apply {
            text = "↷"; textSize = 24f; gravity = Gravity.CENTER
            setTextColor(if (edHistoryIdx in 0 until edHistory.lastIndex) Color.WHITE else Color.parseColor("#565864"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { dlg.dismiss(); redoEdStep() }
        }
        urRow.addView(bU); urRow.addView(bR)
        card.addView(urRow)

        fun makePopRow(icon: String, title: String, onTap: () -> Unit): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(11), dp(4), dp(11))
            addView(TextView(this@MainActivity).apply { text = icon; textSize = 18f; setTextColor(Color.WHITE); setPadding(0, 0, dp(14), 0) })
            addView(TextView(this@MainActivity).apply { text = title; textSize = 14.5f; setTextColor(textPri) })
            setOnClickListener { dlg.dismiss(); onTap() }
        }
        card.addView(makePopRow("↺", "Reset Semua") {
            edParams.reset()
            edMaskView?.clearAll()
            resetMaskAdjustments()
            val uri = edUri
            if (uri != null && uri.scheme == "file") {
                val f = uri.path?.let { java.io.File(it) }
                val bak = f?.let { java.io.File(it.parentFile, "${it.name}.orig") }
                if (f != null && bak != null && bak.exists()) {
                    bak.copyTo(f, overwrite = true)
                    val snap = saveHistorySnapshot(uri)
                    pushEdHistory("Reset Semua", snap)
                    syncSlidersFromParams(); saveEdState(); loadEditorPhoto(uri)
                    toast("Foto & semua pengaturan dikembalikan ke asli.")
                    return@makePopRow
                }
            }
            pushEdHistory("Reset Semua")
            syncSlidersFromParams(); saveEdState(); scheduleInstantThenCrisp()
            toast("Semua pengaturan direset.")
        })
        card.addView(makePopRow("🕒", "Versi / Riwayat (${edHistory.size})") {
            if (edHistory.isEmpty()) { toast("Belum ada riwayat edit."); return@makePopRow }
            val labels = edHistory.mapIndexed { idx, entry ->
                val mark = if (idx == edHistoryIdx) "● " else "   "
                "$mark${idx + 1}. ${entry.label}"
            }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Riwayat & Versi Edit")
                .setItems(labels) { _, which ->
                    edHistoryIdx = which
                    restoreHistoryEntry(edHistory[which], "Langkah ${which + 1}")
                }
                .setNegativeButton("TUTUP", null)
                .show()
        })
        dlg.setContentView(card)
        dlg.show()
    }

    private fun loadRecentPresets() {
        edRecentPresets.clear()
        val raw = prefs.getString("ed_recent_presets", "34,14,2,22") ?: "34,14,2,22"
        for (tok in raw.split(",")) {
            val v = tok.trim().toIntOrNull()
            if (v != null && v in PresetCatalog.NAMES.indices && !edRecentPresets.contains(v)) edRecentPresets.add(v)
        }
        if (edRecentPresets.isEmpty()) edRecentPresets.addAll(listOf(0, 1, 2, 14))
    }

    private fun recordRecentPreset(idx: Int) {
        edRecentPresets.remove(idx)
        edRecentPresets.add(0, idx)
        while (edRecentPresets.size > 6) edRecentPresets.removeAt(edRecentPresets.lastIndex)
        prefs.edit().putString("ed_recent_presets", edRecentPresets.joinToString(",")).apply()
        refreshRecentPresetRow()
    }

    private fun refreshRecentPresetRow() {
        val row = edRecentRow ?: return
        row.removeAllViews()
        for (idx in edRecentPresets) {
            if (idx !in PresetCatalog.NAMES.indices) continue
            val nm = PresetCatalog.NAMES[idx]
            val chip = TextView(this).apply {
                text = nm; setTextColor(textPri); textSize = 11f
                background = roundBg(Color.parseColor("#23232C"), 10f, Color.parseColor("#444654"), 1)
                setPadding(dp(11), dp(7), dp(11), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) }
                setOnClickListener {
                    PresetCatalog.applyPreset(idx, edIsJpgMode, edParams)
                    recordRecentPreset(idx)
                    pushEdHistory("Preset: $nm")
                    syncSlidersFromParams(); markCurrentEdited(); scheduleInstantThenCrisp()
                }
            }
            row.addView(chip)
        }
    }

    private fun openEdDetail(uri: Uri) {
        edInDetailMode = true
        edCleanMode = false
        edSideBySide = false
        edActiveMain = -1
        edTopBarRef?.visibility = View.VISIBLE
        edBottomChromeRef?.visibility = View.VISIBLE
        updateEdToolChrome()
        edGalleryWrap?.visibility = View.GONE
        edDetailWrap?.visibility = View.VISIBLE
        mainHeaderView?.visibility = View.GONE
        mainNavBarView?.visibility = View.GONE
        val saved = edPhotoParams[uri]
        if (saved != null) applyParamsInto(saved, edParams) else edParams.reset()
        edHistory.clear()
        edMaskView?.clearAll()
        resetMaskAdjustments()
        val initSnap = saveHistorySnapshot(uri)
        edHistory.add(EdHistoryEntry("Versi Awal", edParams.deepCopy(), MaskAdjust(), initSnap))
        edHistoryIdx = 0
        syncSlidersFromParams()
        loadEditorPhoto(uri)
    }

    private fun saveEdState(immediate: Boolean = false) {
        val libCopy = edLibrary.toList()
        val edCopy = edEditedSet.toSet()
        val delCopy = edDeletedSet.toSet()
        val blurCopy = edBlurScores.toMap()
        val paramsCopy = LinkedHashMap<Uri, EditParams>(edPhotoParams.size)
        for ((k, v) in edPhotoParams) paramsCopy[k] = v.deepCopy()
        edSaveStateJob?.cancel()
        if (immediate) {
            Thread {
                try { EditorStore.saveState(this, libCopy, edCopy, delCopy, blurCopy, paramsCopy) } catch (_: Exception) {}
            }.start()
            return
        }
        edSaveStateJob = uiScope.launch {
            delay(220)
            withContext(Dispatchers.IO) {
                try { EditorStore.saveState(this@MainActivity, libCopy, edCopy, delCopy, blurCopy, paramsCopy) } catch (_: Exception) {}
            }
        }
    }

    override fun onPause() {
        super.onPause()
        edUri?.let { edPhotoParams[it] = edParams.deepCopy() }
        saveEdState(immediate = true)
    }

    private fun closeEdDetail() {
        edUri?.let {
            if (edEditedSet.contains(it)) edPhotoParams[it] = edParams.deepCopy()
        }
        saveEdState()
        edMaskView?.clearAll()
        edMaskView?.visibility = View.GONE
        edInDetailMode = false
        edCleanMode = false
        edActiveMain = -1
        edTopBarRef?.visibility = View.VISIBLE
        edBottomChromeRef?.visibility = View.VISIBLE
        edSubBarWrap?.visibility = View.GONE
        edToolDrawer?.visibility = View.GONE
        edDetailWrap?.visibility = View.GONE
        edGalleryWrap?.visibility = View.VISIBLE
        mainHeaderView?.visibility = View.VISIBLE
        mainNavBarView?.visibility = View.VISIBLE
        refreshEdGallery()
    }

    private fun backupOriginalFileIfNeeded(uri: Uri): java.io.File? {
        if (uri.scheme != "file") return null
        val f = uri.path?.let { java.io.File(it) } ?: return null
        if (!f.exists()) return null
        val bak = java.io.File(f.parentFile, "${f.name}.orig")
        if (!bak.exists()) f.copyTo(bak, overwrite = false)
        return f
    }

    private fun bakeActiveMaskSilently() {
        val mv = edMaskView ?: return
        val uri = edUri ?: return
        if (!mv.hasStrokes() || !edMaskAdj.isActive()) return
        val adjCopy = edMaskAdj.copyState()
        val maskSnapshot = mv.renderMaskBitmap(1200, 1200, blackWhiteForApi = false)
        mv.clearAll()
        resetMaskAdjustments()
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val f = backupOriginalFileIfNeeded(uri) ?: return@withContext false
                    val src = decodeScaled(uri, 2400) ?: return@withContext false
                    val res = EditorStore.applySelectiveMaskPro(src, maskSnapshot, adjCopy)
                    f.outputStream().use { res.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    src.recycle(); maskSnapshot.recycle(); res.recycle()
                    true
                } catch (_: Exception) {
                    maskSnapshot.recycle()
                    false
                }
            }
            if (ok) {
                val snap = saveHistorySnapshot(uri)
                pushEdHistory("Mask Diterapkan", snap)
                markCurrentEdited()
                saveEdState()
                loadEditorPhoto(uri)
            }
        }
    }

    private fun applyRemoveObjectAction(useOnlineApi: Boolean) {
        val mv = edMaskView ?: return
        val uri = edUri ?: run { toast("Pilih foto dulu."); return }
        if (!mv.hasStrokes()) { toast("Sapu jari pada objek yang ingin dihapus."); return }
        val apiKey = prefs.getString("ai_api_key", "")?.trim() ?: ""
        if (useOnlineApi && apiKey.isEmpty()) {
            toast("Isi API Key BYOK dulu di tab 05 SETELAN (atau matikan AI Generatif untuk mode Offline).")
            return
        }
        val modeNow = edRemoveModeIdx
        val modeName = when (modeNow) { 1 -> "Healing"; 2 -> "Kloning"; else -> "Hapus" }
        toast(if (useOnlineApi) "Menghapus objek via AI API..." else "Memproses $modeName objek...")
        uiScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val f = backupOriginalFileIfNeeded(uri) ?: return@withContext false
                    val src = decodeScaled(uri, if (useOnlineApi) 1400 else 1280) ?: return@withContext false
                    val maskBmp = mv.renderMaskBitmap(src.width, src.height, blackWhiteForApi = useOnlineApi)
                    val res = if (useOnlineApi) {
                        EditorStore.callClipdropCleanup(src, maskBmp, apiKey)
                    } else {
                        EditorStore.proInpaint(src, maskBmp, modeNow)
                    }
                    src.recycle(); maskBmp.recycle()
                    if (res == null) return@withContext false
                    f.outputStream().use { res.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    res.recycle()
                    true
                } catch (_: Exception) { false }
            }
            if (ok) {
                mv.clearAll()
                val snap = saveHistorySnapshot(uri)
                pushEdHistory(if (useOnlineApi) "Hapus AI" else "$modeName Objek", snap)
                markCurrentEdited()
                saveEdState()
                loadEditorPhoto(uri)
                toast(if (useOnlineApi) "Objek dihapus via AI!" else "$modeName selesai!")
            } else {
                toast(if (useOnlineApi) "Gagal memanggil API. Cek koneksi & API Key." else "Gagal memproses penghapusan.")
            }
        }
    }

    private fun restoreOriginalPhotoFile() {
        val uri = edUri ?: return
        if (uri.scheme != "file") { toast("Belum ada backup asli."); return }
        val f = uri.path?.let { java.io.File(it) } ?: return
        val bak = java.io.File(f.parentFile, "${f.name}.orig")
        if (!bak.exists()) { toast("Foto ini belum pernah diubah dengan Mask/Remove."); return }
        bak.copyTo(f, overwrite = true)
        edMaskView?.clearAll()
        loadEditorPhoto(uri)
        toast("Foto dikembalikan ke versi asli!")
    }

    private fun showEdAlbumDialog() {
        val active = edLibrary.filter { !edDeletedSet.contains(it) }
        val items = arrayOf(
            "Semua foto   (${active.size})",
            "Editan Anda   (${active.count { edEditedSet.contains(it) }})",
            "Tidak diedit   (${active.count { !edEditedSet.contains(it) }})",
            "Dihapus   (${edDeletedSet.size})",
            "Sangat Blur <35   (${active.count { (edBlurScores[it] ?: 999.0) < 35.0 }})",
            "Standar 35–74   (${active.count { (edBlurScores[it] ?: 999.0) in 35.0..74.99 }})",
            "Ketat 75–129   (${active.count { (edBlurScores[it] ?: 999.0) in 75.0..129.99 }})"
        )
        AlertDialog.Builder(this)
            .setTitle("Album AS_Media")
            .setItems(items) { _, which ->
                edAlbumFilter = which
                refreshEdGallery()
            }
            .show()
    }

    private fun activeEdGalleryList(): List<Uri> = when (edAlbumFilter) {
        1 -> edLibrary.filter { !edDeletedSet.contains(it) && edEditedSet.contains(it) }
        2 -> edLibrary.filter { !edDeletedSet.contains(it) && !edEditedSet.contains(it) }
        3 -> edLibrary.filter { edDeletedSet.contains(it) }
        4 -> edLibrary.filter { !edDeletedSet.contains(it) && (edBlurScores[it] ?: 999.0) < 35.0 }
        5 -> edLibrary.filter { !edDeletedSet.contains(it) && (edBlurScores[it] ?: 999.0) in 35.0..74.99 }
        6 -> edLibrary.filter { !edDeletedSet.contains(it) && (edBlurScores[it] ?: 999.0) in 75.0..129.99 }
        else -> edLibrary.filter { !edDeletedSet.contains(it) }
    }

    private fun exitEdMultiSelect() {
        edMultiSelectMode = false
        edSelectedSet.clear()
        updateEdMultiSelectUI()
    }

    private fun updateEdMultiSelectUI() {
        edMultiBar?.visibility = if (edMultiSelectMode && edSelectedSet.isNotEmpty()) View.VISIBLE else View.GONE
        fabEdImportRef?.visibility = if (edMultiSelectMode && edSelectedSet.isNotEmpty()) View.GONE else View.VISIBLE
        tvEdMultiCount?.text = "${edSelectedSet.size} foto dipilih"
        for ((u, pair) in edGalleryCells) {
            val wrap = pair.first
            val chk = pair.second
            val isSel = edSelectedSet.contains(u)
            wrap.setBackgroundColor(if (isSel) Color.parseColor("#1A73E8") else Color.parseColor("#181820"))
            if (isSel) wrap.setPadding(dp(3), dp(3), dp(3), dp(3)) else wrap.setPadding(0, 0, 0, 0)
            chk.visibility = if (edMultiSelectMode) View.VISIBLE else View.GONE
            chk.text = if (isSel) "✓" else ""
            chk.background = roundBg(
                if (isSel) Color.parseColor("#1A73E8") else Color.argb(140, 18, 18, 24),
                12f,
                Color.WHITE,
                1
            )
        }
    }

    private fun navigateEdPhoto(delta: Int) {
        val cur = edUri ?: return
        val list = activeEdGalleryList()
        val idx = list.indexOf(cur)
        if (idx < 0) return
        val nextIdx = idx + delta
        if (nextIdx !in list.indices) {
            toast(if (delta > 0) "Sudah di foto terakhir" else "Sudah di foto pertama")
            return
        }
        if (edEditedSet.contains(cur)) edPhotoParams[cur] = edParams.deepCopy()
        saveEdState()
        openEdDetail(list[nextIdx])
        toast("Foto ${nextIdx + 1} / ${list.size}")
    }

    private fun refreshEdGallery() {
        val grid = edGridLayout ?: return
        edGalleryLoadJob?.cancel()
        edGalleryCells.clear()
        grid.removeAllViews()
        val albumNames = arrayOf("Semua foto  ▾", "Editan Anda  ▾", "Tidak diedit  ▾", "Dihapus  ▾", "Sangat Blur  ▾", "Standar  ▾", "Ketat  ▾")
        tvEdAlbumBtn?.text = albumNames[edAlbumFilter]

        val list = activeEdGalleryList()
        tvEdAlbumCount?.text = "${list.size} foto"

        edMultiBar?.visibility = if (edMultiSelectMode && edSelectedSet.isNotEmpty()) View.VISIBLE else View.GONE
        fabEdImportRef?.visibility = if (edMultiSelectMode && edSelectedSet.isNotEmpty()) View.GONE else View.VISIBLE
        tvEdMultiCount?.text = "${edSelectedSet.size} foto dipilih"

        if (list.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = if (edAlbumFilter >= 3) "Tidak ada foto di album ini." else "Belum ada foto.\nKetuk tombol '+ Import Foto' di kanan bawah."
                setTextColor(textMuted); textSize = 13f; gravity = Gravity.CENTER
                setPadding(dp(20), dp(80), dp(20), dp(20))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = resources.displayMetrics.widthPixels - dp(4)
                    columnSpec = GridLayout.spec(0, 3)
                }
            }
            grid.addView(emptyTv)
            return
        }

        val cell = (resources.displayMetrics.widthPixels - dp(14)) / 3
        val pendingLoads = mutableListOf<Pair<Uri, ImageView>>()
        for (u in list) {
            val isSel = edSelectedSet.contains(u)
            val wrap = FrameLayout(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cell; height = cell
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                }
                setBackgroundColor(if (isSel) Color.parseColor("#1A73E8") else Color.parseColor("#181820"))
                if (isSel) setPadding(dp(3), dp(3), dp(3), dp(3)) else setPadding(0, 0, 0, 0)
                setOnClickListener {
                    if (edMultiSelectMode) {
                        if (edSelectedSet.contains(u)) edSelectedSet.remove(u) else edSelectedSet.add(u)
                        if (edSelectedSet.isEmpty()) exitEdMultiSelect() else updateEdMultiSelectUI()
                    } else {
                        openEdDetail(u)
                    }
                }
                setOnLongClickListener {
                    edMultiSelectMode = true
                    if (edSelectedSet.contains(u)) edSelectedSet.remove(u) else edSelectedSet.add(u)
                    if (edSelectedSet.isEmpty()) exitEdMultiSelect() else updateEdMultiSelectUI()
                    true
                }
            }
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val cached = edThumbCache.get(u.toString())
            if (cached != null && !cached.isRecycled) {
                iv.setImageBitmap(cached)
            } else {
                pendingLoads.add(u to iv)
            }
            wrap.addView(iv)
            if (edEditedSet.contains(u)) {
                val badge = TextView(this).apply {
                    text = "✎"; setTextColor(Color.parseColor("#101014")); textSize = 9.5f; gravity = Gravity.CENTER
                    background = roundBg(gold, 10f, gold, 0)
                    layoutParams = FrameLayout.LayoutParams(dp(18), dp(18)).apply { gravity = Gravity.BOTTOM or Gravity.END; setMargins(0, 0, dp(5), dp(5)) }
                }
                wrap.addView(badge)
            }
            val chk = TextView(this).apply {
                text = if (isSel) "✓" else ""
                setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                visibility = if (edMultiSelectMode) View.VISIBLE else View.GONE
                background = roundBg(
                    if (isSel) Color.parseColor("#1A73E8") else Color.argb(140, 18, 18, 24),
                    12f,
                    Color.WHITE,
                    1
                )
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22)).apply { gravity = Gravity.TOP or Gravity.END; setMargins(0, dp(5), dp(5), 0) }
            }
            wrap.addView(chk)
            edGalleryCells[u] = wrap to chk
            grid.addView(wrap)
        }

        if (pendingLoads.isNotEmpty()) {
            edGalleryLoadJob = uiScope.launch {
                for ((u, iv) in pendingLoads) {
                    val thumb = withContext(Dispatchers.IO) { decodeScaled(u, 260) }
                    if (thumb != null) {
                        edThumbCache.put(u.toString(), thumb)
                        iv.setImageBitmap(thumb)
                    }
                }
            }
        }
    }

    private fun makeEdSlider(label: String, key: String, minV: Int, maxV: Int, defaultV: Int = 0, isExposure: Boolean = false, isDegree: Boolean = false, gradient: IntArray? = null, onChange: (Int) -> Unit): View {
        val sl = LightroomSliderView(this).apply {
            this.label = label
            this.minVal = minV
            this.maxVal = maxV
            this.defaultVal = defaultV
            this.isExposureFormat = isExposure
            this.isDegreeFormat = isDegree
            this.trackGradientColors = gradient
            this.value = defaultV
            onValueChanged = { v -> onChange(v); scheduleEditorPreview(false) }
            onValueCommitted = { v -> onChange(v); pushEdHistory("$label $v"); scheduleEditorPreview(true) }
        }
        edSliders[key] = sl
        return sl
    }

    private fun syncSlidersFromParams() {
        edSliders["exp"]?.value = edParams.exposure
        edSliders["con"]?.value = edParams.contrast
        edSliders["hi"]?.value = edParams.highlights
        edSliders["sh"]?.value = edParams.shadows
        edSliders["wh"]?.value = edParams.whites
        edSliders["bl"]?.value = edParams.blacks
        edSliders["tmp"]?.value = edParams.temp
        edSliders["tnt"]?.value = edParams.tint
        edSliders["vib"]?.value = edParams.vibrance
        edSliders["sat"]?.value = edParams.saturation
        edSliders["clr"]?.value = edParams.clarity
        edSliders["dhz"]?.value = edParams.dehaze
        edSliders["vig"]?.value = edParams.vignette
        edSliders["grn"]?.value = edParams.grain
        edSliders["shp"]?.value = edParams.sharpness
        edSliders["nrL"]?.value = edParams.nrLuma
        edSliders["nrC"]?.value = edParams.nrColor
        edSliders["hslH"]?.value = edParams.hslHue[edHslActive]
        edSliders["hslS"]?.value = edParams.hslSat[edHslActive]
        edSliders["hslL"]?.value = edParams.hslLum[edHslActive]
        edSliders["rsat"]?.value = edParams.curveRefineSat
        edSliders["cgML"]?.value = edParams.cgMidLum
        edSliders["cgSL"]?.value = edParams.cgShdLum
        edSliders["cgHL"]?.value = edParams.cgHiLum
        edSliders["cgBal"]?.value = edParams.cgBalance
        edSliders["strDeg"]?.value = edParams.straightenDeg.roundToInt()
        edSliders["geoV"]?.value = edParams.geoVert
        edSliders["geoH"]?.value = edParams.geoHoriz
        edSliders["geoD"]?.value = edParams.geoDistort
        edSliders["geoS"]?.value = edParams.geoScale
        curveView?.points = getActiveCurveList().toMutableList(); curveView?.invalidate()
        cgMidWheel?.apply { hueDeg = edParams.cgMidHue; satPct = edParams.cgMidSat; invalidate() }
        cgShdWheel?.apply { hueDeg = edParams.cgShdHue; satPct = edParams.cgShdSat; invalidate() }
        cgHiWheel?.apply { hueDeg = edParams.cgHiHue; satPct = edParams.cgHiSat; invalidate() }
    }

    private fun loadEditorPhoto(uri: Uri) {
        edUri = uri
        uiScope.launch {
            val pair = withContext(Dispatchers.IO) {
                val full = decodeScaled(uri, 4096) ?: return@withContext null
                val maxSide = max(full.width, full.height)
                val drag = if (maxSide > 480) {
                    val scale = 480f / maxSide
                    Bitmap.createScaledBitmap(full, max(1, (full.width * scale).roundToInt()), max(1, (full.height * scale).roundToInt()), true)
                } else full
                full to drag
            }
            if (pair == null) { toast("Gagal membaca foto."); return@launch }
            edOrigPreview = pair.first
            edDragPreview = pair.second
            edEditPreview = pair.first
            edShowBefore = false
            tvHoldBadge?.visibility = View.GONE
            ivEdBeforeSide?.setImageBitmap(pair.first)
            ivEdPreview?.setImageBitmap(pair.first)
            ivEdPreview?.resetZoom()
            scheduleEditorPreview(true)
        }
    }

    private fun applyLiveMaskIfActive(baseBmp: Bitmap, maskBmp: Bitmap?, adj: MaskAdjust?): Bitmap {
        if (maskBmp == null || adj == null || !adj.isActive()) return baseBmp
        val masked = EditorStore.applySelectiveMaskPro(baseBmp, maskBmp, adj)
        baseBmp.recycle()
        return masked
    }

    private fun scheduleEditorPreview(finalPass: Boolean = false) {
        val src = (if (finalPass) edOrigPreview else edDragPreview) ?: edOrigPreview ?: return
        val myGen = edRenderGen.incrementAndGet()
        edRenderJob?.cancel()
        val snapshot = edParams.deepCopy()
        val mv = edMaskView
        val useMask = (edActiveMain == 4 && mv != null && mv.hasStrokes() && edMaskAdj.isActive())
        val maskSnap = if (useMask) mv!!.renderMaskBitmap(src.width, src.height, false) else null
        val maskAdjSnap = if (useMask) edMaskAdj.copyState() else null
        edRenderJob = uiScope.launch {
            if (!finalPass) delay(16)
            if (edRenderGen.get() != myGen) { maskSnap?.recycle(); return@launch }
            val edited = withContext(Dispatchers.Default) {
                val base = PhotoEngine.applyEdits(src, snapshot, fastMode = !finalPass) { edRenderGen.get() != myGen }
                val res = applyLiveMaskIfActive(base, maskSnap, maskAdjSnap)
                maskSnap?.recycle()
                res
            }
            if (edRenderGen.get() != myGen) {
                edited.recycle()
                return@launch
            }
            edEditPreview = edited
            if (!edShowBefore) ivEdPreview?.setImageBitmap(edited)
        }
    }

    private fun scheduleInstantThenCrisp() {
        val fastSrc = edDragPreview ?: edOrigPreview ?: return
        val crispSrc = edOrigPreview ?: fastSrc
        val myGen = edRenderGen.incrementAndGet()
        edRenderJob?.cancel()
        val snapshot = edParams.deepCopy()
        val mv = edMaskView
        val useMask = (edActiveMain == 4 && mv != null && mv.hasStrokes() && edMaskAdj.isActive())
        val fastMask = if (useMask) mv!!.renderMaskBitmap(fastSrc.width, fastSrc.height, false) else null
        val crispMask = if (useMask && crispSrc != fastSrc) mv!!.renderMaskBitmap(crispSrc.width, crispSrc.height, false) else null
        val maskAdjSnap = if (useMask) edMaskAdj.copyState() else null
        edRenderJob = uiScope.launch {
            val fast = withContext(Dispatchers.Default) {
                val base = PhotoEngine.applyEdits(fastSrc, snapshot, fastMode = true) { edRenderGen.get() != myGen }
                val res = applyLiveMaskIfActive(base, fastMask, maskAdjSnap)
                fastMask?.recycle()
                res
            }
            if (edRenderGen.get() != myGen) { fast.recycle(); crispMask?.recycle(); return@launch }
            edEditPreview = fast
            if (!edShowBefore) ivEdPreview?.setImageBitmap(fast)
            if (crispSrc != fastSrc) {
                delay(110)
                if (edRenderGen.get() != myGen) { crispMask?.recycle(); return@launch }
                val crisp = withContext(Dispatchers.Default) {
                    val base = PhotoEngine.applyEdits(crispSrc, snapshot, fastMode = false) { edRenderGen.get() != myGen }
                    val res = applyLiveMaskIfActive(base, crispMask, maskAdjSnap)
                    crispMask?.recycle()
                    res
                }
                if (edRenderGen.get() != myGen) { crisp.recycle(); return@launch }
                edEditPreview = crisp
                if (!edShowBefore) ivEdPreview?.setImageBitmap(crisp)
            }
        }
    }

    private fun formatFileSizeReadable(bytes: Long): String {
        if (bytes <= 0L) return "-"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale("id", "ID"), "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale("id", "ID"), "%.2f MB", mb)
    }

    private fun getUriFileSize(uri: Uri): Long {
        if (uri.scheme == "file") {
            val f = uri.path?.let { java.io.File(it) }
            if (f != null && f.exists()) return f.length()
        }
        return try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        } catch (_: Exception) { -1L }
    }

    private fun showEditorExifDialog() {
        val uri = edUri ?: run { toast("Pilih foto dulu."); return }
        val origFileName = EditorStore.extractOriginalFileName(this, uri)
        val fileBytes = getUriFileSize(uri)
        val sizeStr = formatFileSizeReadable(fileBytes)
        val info = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            contentResolver.openInputStream(uri)?.use { stream ->
                val ex = ExifInterface(stream)
                val wPx = ex.getAttribute(ExifInterface.TAG_IMAGE_WIDTH)?.takeIf { it != "0" } ?: if (bounds.outWidth > 0) "${bounds.outWidth}" else "-"
                val hPx = ex.getAttribute(ExifInterface.TAG_IMAGE_LENGTH)?.takeIf { it != "0" } ?: if (bounds.outHeight > 0) "${bounds.outHeight}" else "-"
                buildString {
                    appendLine("Nama File: $origFileName")
                    appendLine("Ukuran File: $sizeStr")
                    appendLine("Resolusi: $wPx x $hPx px")
                    appendLine("Kamera: ${ex.getAttribute(ExifInterface.TAG_MODEL) ?: "-"}")
                    appendLine("Lensa: ${ex.getAttribute(ExifInterface.TAG_LENS_MODEL) ?: "-"}")
                    appendLine("Shutter: ${ex.getAttribute(ExifInterface.TAG_EXPOSURE_TIME) ?: "-"} s")
                    appendLine("Aperture: f/${ex.getAttribute(ExifInterface.TAG_F_NUMBER) ?: "-"}")
                    appendLine("ISO: ${ex.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY) ?: "-"}")
                    appendLine("Focal Length: ${ex.getAttribute(ExifInterface.TAG_FOCAL_LENGTH) ?: "-"}")
                    appendLine("Tanggal: ${ex.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: "-"}")
                }
            } ?: "Nama File: $origFileName\nUkuran File: $sizeStr\nTidak ada data EXIF."
        } catch (e: Exception) { "Nama File: $origFileName\nUkuran File: $sizeStr\nGagal membaca EXIF: ${e.message}" }
        AlertDialog.Builder(this).setTitle("Info & Detail EXIF").setMessage(info).setPositiveButton("TUTUP", null).show()
    }

    private fun showLightroomExportDialog(batchUris: List<Uri>? = null) {
        val targets = if (!batchUris.isNullOrEmpty()) batchUris else listOfNotNull(edUri)
        if (targets.isEmpty()) { toast("Pilih foto dulu."); return }
        val uri = targets[0]
        val dlg = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val bgModal = Color.parseColor("#141418")
        val lineCol = Color.parseColor("#2A2A32")

        val root = FrameLayout(this).apply {
            setBackgroundColor(bgModal)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Export options state (remembered in prefs)
        var fmtIdx = prefs.getInt("exp_fmt", 0)         // 0=JPG, 1=PNG, 2=WEBP
        var dimIdx = prefs.getInt("exp_dim", 0)         // 0=4096, 1=2048, 2=1600, 3=1080
        var qualIdx = prefs.getInt("exp_qual", 3).coerceIn(0, 7)
        var folderIdx = prefs.getInt("exp_folder_idx", 0).coerceIn(0, 4)
        var customFolder = prefs.getString("exp_custom_folder", "Client_Edit") ?: "Client_Edit"
        var incWm = prefs.getBoolean("exp_wm", edParams.watermarkText.isNotBlank())
        var incBorder = prefs.getBoolean("exp_border", false)
        var incMeta = prefs.getBoolean("exp_meta", true)
        var incCamInfo = prefs.getBoolean("exp_cam", true)
        var incLocInfo = prefs.getBoolean("exp_loc", false)
        var nameIdx = prefs.getInt("exp_name", 0)       // 0=Versi Asli, 1=AS_Media_Tanggal, 2=Nama Kustom
        var customPrefix = prefs.getString("exp_prefix", "AS_Media") ?: "AS_Media"
        var sharpIdx = prefs.getInt("exp_sharp", 0)     // 0=Tidak Ada, 1=Rendah, 2=Standar, 3=Tinggi
        var colorSpaceIdx = prefs.getInt("exp_cs", 0)   // 0=sRGB, 1=Display P3

        val fmtNames = arrayOf("JPG", "PNG", "WEBP")
        val dimNames = arrayOf("Dimensi Terbesar yang Tersedia", "Kecil (2048 px)", "Media Sosial (1600 px)", "Ringan (1080 px)")
        val dimValues = intArrayOf(4096, 2048, 1600, 1080)
        val qualNames = arrayOf("200% (Ultra HD 2×)", "150% (Super Detail)", "125% (Ultra Crisp)", "100% (Maksimal)", "90%", "80%", "70%", "60%")
        val qualValues = intArrayOf(200, 150, 125, 100, 90, 80, 70, 60)
        val folderNames = arrayOf("Pictures/AS_Media", "Pictures/AS_Media/Client", "Pictures/AS_Media/IG_Ready", "DCIM/AS_Media", "Folder Kustom...")
        val namingNames = arrayOf("Versi Asli", "AS_Media + Tanggal", "Nama Kustom")
        val sharpNames = arrayOf("Tidak Ada", "Layar - Rendah", "Layar - Standar", "Layar - Tinggi")
        val csNames = arrayOf("sRGB", "Display P3")

        fun makeLrDivider(): View = View(this).apply {
            setBackgroundColor(lineCol)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                topMargin = dp(14); bottomMargin = dp(14)
            }
        }

        fun makeLrDropdown(label: String, options: Array<String>, curIdx: Int, onPick: (Int) -> Unit): LinearLayout {
            val wrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(14) }
            }
            wrap.addView(TextView(this).apply {
                text = label; setTextColor(textMuted); textSize = 12f
                setPadding(0, 0, 0, dp(6))
            })
            var chosen = curIdx
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = roundBg(Color.parseColor("#0C0C10"), 8f, Color.parseColor("#484A56"), 1)
                setPadding(dp(14), dp(13), dp(14), dp(13))
            }
            val tvVal = TextView(this).apply {
                text = options[chosen.coerceIn(0, options.lastIndex)]
                setTextColor(textPri); textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvArr = TextView(this).apply { text = "▾"; setTextColor(textPri); textSize = 16f }
            box.addView(tvVal); box.addView(tvArr)
            box.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle(label)
                    .setSingleChoiceItems(options, chosen) { ad, which ->
                        chosen = which
                        tvVal.text = options[which]
                        onPick(which)
                        ad.dismiss()
                    }
                    .show()
            }
            wrap.addView(box)
            return wrap
        }

        fun makeLrSwitchRow(title: String, checked: Boolean, indentDp: Int = 0, onToggle: (Boolean) -> Unit): LinearLayout {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(indentDp), dp(10), 0, dp(10))
            }
            val tv = TextView(this).apply {
                text = title; setTextColor(textPri); textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val sw = Switch(this).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
            }
            row.addView(tv); row.addView(sw)
            return row
        }

        val pageMain = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val pageMore = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // ---------- PAGE 1: Ekspor sebagai... (1) ----------
        val top1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#1C1C22"))
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        val bClose1 = TextView(this).apply {
            text = "✕"; setTextColor(textPri); textSize = 20f; setPadding(dp(8), dp(4), dp(16), dp(4))
            setOnClickListener { dlg.dismiss() }
        }
        val tvTitle1 = TextView(this).apply {
            text = "Ekspor sebagai... (${targets.size})"; setTextColor(textPri); textSize = 16.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val bConfirmExport = TextView(this).apply {
            text = "✓"; setTextColor(Color.WHITE); textSize = 22f; typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(4), dp(8), dp(4))
        }
        top1.addView(bClose1); top1.addView(tvTitle1); top1.addView(bConfirmExport)
        pageMain.addView(top1)

        val sv1 = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        val col1 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(16), dp(18), dp(24)) }

        val hdrRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(14))
        }
        hdrRow1.addView(TextView(this).apply {
            text = "Pengaturan"; setTextColor(textMuted); textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        hdrRow1.addView(TextView(this).apply { text = "AS_Media Pro"; setTextColor(gold); textSize = 12f; typeface = Typeface.DEFAULT_BOLD })
        col1.addView(hdrRow1)

        var tvExamplePath: TextView? = null
        fun resolveTargetFolder(): String = when (folderIdx) {
            1 -> Environment.DIRECTORY_PICTURES + "/AS_Media/Client"
            2 -> Environment.DIRECTORY_PICTURES + "/AS_Media/IG_Ready"
            3 -> Environment.DIRECTORY_DCIM + "/AS_Media"
            4 -> Environment.DIRECTORY_PICTURES + "/AS_Media/" + customFolder.replace(Regex("[^a-zA-Z0-9 _-]"), "_").trim().ifBlank { "Custom" }
            else -> Environment.DIRECTORY_PICTURES + "/AS_Media"
        }
        val origSampleStem = EditorStore.extractOriginalFileName(this, uri).substringBeforeLast('.')
        fun updateExamplePath() {
            val ext = when (fmtIdx) { 1 -> "png"; 2 -> "webp"; else -> "jpg" }
            val sampleName = when (nameIdx) {
                0 -> "$origSampleStem.$ext"
                1 -> "AS_Media_20261229.$ext"
                else -> "${customPrefix.ifBlank { "AS_Media" }}_001.$ext"
            }
            tvExamplePath?.text = "Contoh   /storage/emulated/0/${resolveTargetFolder()}/$sampleName"
        }

        col1.addView(makeLrDropdown("Jenis File", fmtNames, fmtIdx) { fmtIdx = it; updateExamplePath() })
        col1.addView(makeLrDropdown("Dimensi", dimNames, dimIdx) { dimIdx = it })
        col1.addView(makeLrDropdown("Kualitas", qualNames, qualIdx) { qualIdx = it })

        val customFolderBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (folderIdx == 4) View.VISIBLE else View.GONE
            setPadding(0, 0, 0, dp(10))
        }
        val etCustomFolder = makeInput("Nama subfolder (mis. Wedding_Budi)", InputType.TYPE_CLASS_TEXT).apply {
            setText(customFolder)
        }
        etCustomFolder.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                customFolder = s?.toString()?.trim().orEmpty()
                updateExamplePath()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        customFolderBox.addView(etCustomFolder)
        col1.addView(makeLrDropdown("Folder Tujuan", folderNames, folderIdx) {
            folderIdx = it
            customFolderBox.visibility = if (it == 4) View.VISIBLE else View.GONE
            updateExamplePath()
        })
        col1.addView(customFolderBox)
        col1.addView(makeLrDivider())

        var wmIsGraphic = prefs.getBoolean("exp_wm_is_graphic", false)
        var wmLogoPath = prefs.getString("exp_wm_logo_path", "") ?: ""
        var wmLogoScale = prefs.getInt("exp_wm_logo_scale", 15)
        var wmLogoAlpha = prefs.getInt("exp_wm_logo_alpha", 80)
        var wmAnchor = prefs.getInt("exp_wm_anchor", 7) // 7 = bottom-center
        var wmOffH = prefs.getInt("exp_wm_off_h", 3)
        var wmOffV = prefs.getInt("exp_wm_off_v", 3)
        var wmRot = prefs.getInt("exp_wm_rot", 0)
        val etWmExport = makeInput("Teks Watermark (mis. © Angle Shoot Media)", InputType.TYPE_CLASS_TEXT).apply {
            setText(edParams.watermarkText.ifBlank { prefs.getString("last_wm_text", "© Angle Shoot Media") ?: "© Angle Shoot Media" })
        }

        val pageWm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val tvWmCustomizeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            visibility = if (incWm) View.VISIBLE else View.GONE
            setPadding(dp(12), dp(8), 0, dp(8))
            setOnClickListener {
                pageMain.visibility = View.GONE
                pageWm.visibility = View.VISIBLE
            }
        }
        tvWmCustomizeRow.addView(TextView(this).apply {
            text = "Sesuaikan Watermark"; setTextColor(Color.parseColor("#3B82F6")); textSize = 13.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        tvWmCustomizeRow.addView(TextView(this).apply { text = "›"; setTextColor(Color.parseColor("#3B82F6")); textSize = 20f })

        col1.addView(makeLrSwitchRow("Sertakan Watermark", incWm) { on ->
            incWm = on
            tvWmCustomizeRow.visibility = if (on) View.VISIBLE else View.GONE
        })
        col1.addView(tvWmCustomizeRow)

        // ---------- PAGE 3: Sesuaikan Watermark (Exact Lightroom 104647) ----------
        val topWm = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#1C1C22"))
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        topWm.addView(TextView(this).apply {
            text = "←"; setTextColor(textPri); textSize = 22f; setPadding(dp(8), dp(4), dp(16), dp(4))
            setOnClickListener {
                pageWm.visibility = View.GONE
                pageMain.visibility = View.VISIBLE
            }
        })
        topWm.addView(TextView(this).apply {
            text = "Sesuaikan Watermark"; setTextColor(textPri); textSize = 16.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        pageWm.addView(topWm)

        val svWm = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        val colWm = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(24)) }

        // Tabs: Teks | Grafis
        val wmTabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(12)) }
        var tvWmTabTeks: TextView? = null; var tvWmTabGraf: TextView? = null
        var lnWmTeks: View? = null; var lnWmGraf: View? = null
        val wmTeksBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val wmGrafBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = roundBg(Color.parseColor("#0D0D12"), 8f, Color.parseColor("#484A56"), 1); setPadding(dp(14), dp(10), dp(12), dp(10)) }
        val tvWmFileBox = TextView(this).apply {
            text = if (wmLogoPath.isNotBlank() && java.io.File(wmLogoPath).exists()) "AS_LOGO.PNG" else "Pilih file logo PNG / JPG..."
            setTextColor(textPri); textSize = 13.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        wmGrafBox.addView(tvWmFileBox)
        wmGrafBox.addView(TextView(this).apply { text = "🖼+"; setTextColor(Color.WHITE); textSize = 20f; setPadding(dp(10), 0, dp(4), 0) })
        wmGrafBox.setOnClickListener { pickWatermarkLogo.launch("image/*") }

        val wmPrevView = WatermarkPreviewView(this).apply {
            photoBitmap = edEditPreview ?: edOrigPreview
            logoBitmap = if (wmLogoPath.isNotBlank() && java.io.File(wmLogoPath).exists()) BitmapFactory.decodeFile(wmLogoPath) else null
            isGraphicMode = wmIsGraphic
            wmText = etWmExport.text.toString()
            anchorIdx = wmAnchor
            sizePct = wmLogoScale
            opacityPct = wmLogoAlpha
            offsetH = wmOffH
            offsetV = wmOffV
            rotationDeg = wmRot
            onAnchorPicked = { wmAnchor = it }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)).apply { topMargin = dp(10); bottomMargin = dp(8) }
        }
        onWatermarkFilePicked = { path ->
            wmLogoPath = path
            wmIsGraphic = true
            tvWmFileBox.text = "AS_LOGO.PNG"
            wmPrevView.logoBitmap = BitmapFactory.decodeFile(path)
            wmPrevView.isGraphicMode = true
        }
        wmTeksBox.addView(etWmExport)
        etWmExport.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { wmPrevView.wmText = s?.toString() ?: "" }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        fun setWmModeTab(graphic: Boolean) {
            wmIsGraphic = graphic
            wmTeksBox.visibility = if (graphic) View.GONE else View.VISIBLE
            wmGrafBox.visibility = if (graphic) View.VISIBLE else View.GONE
            tvWmTabTeks?.setTextColor(if (!graphic) Color.WHITE else textMuted)
            tvWmTabGraf?.setTextColor(if (graphic) Color.WHITE else textMuted)
            lnWmTeks?.visibility = if (!graphic) View.VISIBLE else View.INVISIBLE
            lnWmGraf?.visibility = if (graphic) View.VISIBLE else View.INVISIBLE
            wmPrevView.isGraphicMode = graphic
        }
        fun makeWmTab(lbl: String, isG: Boolean): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(18), dp(4), dp(18), dp(2))
            val tv = TextView(this@MainActivity).apply { text = lbl; textSize = 14f }
            val ln = View(this@MainActivity).apply { setBackgroundColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(dp(34), dp(2)).apply { topMargin = dp(6) } }
            if (isG) { tvWmTabGraf = tv; lnWmGraf = ln } else { tvWmTabTeks = tv; lnWmTeks = ln }
            addView(tv); addView(ln)
            setOnClickListener { setWmModeTab(isG) }
        }
        wmTabRow.addView(makeWmTab("Teks", false))
        wmTabRow.addView(makeWmTab("Grafis", true))
        colWm.addView(wmTabRow)
        colWm.addView(wmTeksBox)
        colWm.addView(wmGrafBox)
        colWm.addView(wmPrevView)
        setWmModeTab(wmIsGraphic)

        // Centered Rotate button ↻ just like Lightroom 104647
        val rotBtn = TextView(this).apply {
            text = "↻"; setTextColor(Color.WHITE); textSize = 24f; gravity = Gravity.CENTER
            setPadding(dp(14), dp(4), dp(14), dp(8))
            setOnClickListener { wmRot = (wmRot + 90) % 360; wmPrevView.rotationDeg = wmRot }
        }
        colWm.addView(rotBtn)

        colWm.addView(LightroomSliderView(this).apply {
            label = "Ukuran"; minVal = 5; maxVal = 60; defaultVal = 15; value = wmLogoScale
            onValueChanged = { wmLogoScale = it; wmPrevView.sizePct = it }
        })
        colWm.addView(LightroomSliderView(this).apply {
            label = "Keburaman"; minVal = 10; maxVal = 100; defaultVal = 80; value = wmLogoAlpha
            onValueChanged = { wmLogoAlpha = it; wmPrevView.opacityPct = it }
        })
        colWm.addView(LightroomSliderView(this).apply {
            label = "Offset Horizontal"; minVal = 0; maxVal = 100; defaultVal = 3; value = wmOffH
            onValueChanged = { wmOffH = it; wmPrevView.offsetH = it }
        })
        colWm.addView(LightroomSliderView(this).apply {
            label = "Offset Vertikal"; minVal = 0; maxVal = 100; defaultVal = 3; value = wmOffV
            onValueChanged = { wmOffV = it; wmPrevView.offsetV = it }
        })
        svWm.addView(colWm)
        pageWm.addView(svWm)
        col1.addView(makeLrDivider())
        col1.addView(makeLrSwitchRow("Sertakan Tepi", incBorder) { incBorder = it })
        col1.addView(makeLrDivider())

        val moreRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener {
                pageMain.visibility = View.GONE
                pageMore.visibility = View.VISIBLE
            }
        }
        moreRow.addView(TextView(this).apply {
            text = "Opsi Lainnya"; setTextColor(textPri); textSize = 14.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        moreRow.addView(TextView(this).apply { text = "›"; setTextColor(textPri); textSize = 22f })
        col1.addView(moreRow)

        sv1.addView(col1)
        pageMain.addView(sv1)

        // ---------- PAGE 2: Opsi Lainnya ----------
        val top2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#1C1C22"))
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        top2.addView(TextView(this).apply {
            text = "←"; setTextColor(textPri); textSize = 22f; setPadding(dp(8), dp(4), dp(16), dp(4))
            setOnClickListener {
                pageMore.visibility = View.GONE
                pageMain.visibility = View.VISIBLE
            }
        })
        top2.addView(TextView(this).apply { text = "Opsi Lainnya"; setTextColor(textPri); textSize = 16.5f })
        pageMore.addView(top2)

        val sv2 = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        val col2 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(24)) }

        col2.addView(makeLrSwitchRow("Sertakan Metadata", incMeta) { incMeta = it })
        col2.addView(makeLrSwitchRow("Kamera & Info Mentah Kamera", incCamInfo, indentDp = 14) { incCamInfo = it })
        col2.addView(makeLrSwitchRow("Info Lokasi", incLocInfo, indentDp = 14) { incLocInfo = it })
        col2.addView(TextView(this).apply {
            text = "Info hak cipta selalu disertakan"
            setTextColor(textMuted); textSize = 12f; setTypeface(null, Typeface.ITALIC)
            setPadding(dp(14), dp(6), 0, dp(4))
        })
        col2.addView(makeLrDivider())

        val etCustomPref = makeInput("Awalan nama file kustom", InputType.TYPE_CLASS_TEXT).apply {
            setText(customPrefix)
            visibility = if (nameIdx == 2) View.VISIBLE else View.GONE
        }
        col2.addView(makeLrDropdown("Penamaan File", namingNames, nameIdx) { idx ->
            nameIdx = idx
            etCustomPref.visibility = if (idx == 2) View.VISIBLE else View.GONE
            updateExamplePath()
        })
        col2.addView(etCustomPref)
        tvExamplePath = TextView(this).apply {
            setTextColor(textMuted); textSize = 11.5f; setTypeface(null, Typeface.ITALIC)
            setPadding(0, 0, 0, dp(4))
        }
        updateExamplePath()
        col2.addView(tvExamplePath)
        col2.addView(makeLrDivider())

        col2.addView(makeLrDropdown("Penajaman Keluaran", sharpNames, sharpIdx) { sharpIdx = it })
        col2.addView(makeLrDivider())
        col2.addView(makeLrDropdown("Ruang Warna", csNames, colorSpaceIdx) { colorSpaceIdx = it })

        sv2.addView(col2)
        pageMore.addView(sv2)

        bConfirmExport.setOnClickListener {
            customPrefix = etCustomPref.text.toString().trim().ifBlank { "AS_Media" }
            val wmTxt = if (incWm) etWmExport.text.toString().trim() else ""
            prefs.edit()
                .putInt("exp_fmt", fmtIdx).putInt("exp_dim", dimIdx).putInt("exp_qual", qualIdx)
                .putBoolean("exp_wm", incWm).putBoolean("exp_border", incBorder)
                .putBoolean("exp_meta", incMeta).putBoolean("exp_cam", incCamInfo).putBoolean("exp_loc", incLocInfo)
                .putInt("exp_name", nameIdx).putString("exp_prefix", customPrefix)
                .putInt("exp_sharp", sharpIdx).putInt("exp_cs", colorSpaceIdx)
                .putString("last_wm_text", etWmExport.text.toString().trim())
                .putBoolean("exp_wm_is_graphic", wmIsGraphic)
                .putInt("exp_wm_logo_scale", wmLogoScale)
                .putInt("exp_wm_logo_alpha", wmLogoAlpha)
                .putInt("exp_wm_anchor", wmAnchor)
                .putInt("exp_wm_off_h", wmOffH)
                .putInt("exp_wm_off_v", wmOffV)
                .putInt("exp_wm_rot", wmRot)
                .putInt("exp_folder_idx", folderIdx)
                .putString("exp_custom_folder", customFolder)
                .apply()
            val targetFolderRel = resolveTargetFolder()
            dlg.dismiss()
            if (targets.size > 1) exitEdMultiSelect()
            exportBatchWithProgress(
                targets = targets,
                fmtIdx = fmtIdx,
                maxDim = dimValues[dimIdx],
                quality = qualValues[qualIdx],
                wmText = if (incWm && !wmIsGraphic) wmTxt else "",
                wmLogoPath = if (incWm && wmIsGraphic) wmLogoPath else "",
                wmLogoScale = wmLogoScale,
                wmLogoAlpha = wmLogoAlpha,
                addBorder = incBorder,
                includeMeta = incMeta,
                includeCam = incCamInfo,
                includeLoc = incLocInfo,
                nameIdx = nameIdx,
                customPrefix = customPrefix,
                outputSharpIdx = sharpIdx,
                targetRelPath = targetFolderRel
            )
        }

        root.addView(pageMain)
        root.addView(pageMore)
        root.addView(pageWm)
        dlg.setContentView(root)
        dlg.show()
    }

    private fun updateExportNotification(title: String, text: String, progress: Int, maxVal: Int, done: Boolean) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val chId = "as_media_export_ch"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(chId, "Progres Ekspor Foto AS_Media", NotificationManager.IMPORTANCE_LOW)
                nm.createNotificationChannel(ch)
            }
            val nb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, chId)
            } else {
                @Suppress("DEPRECATION") Notification.Builder(this)
            }
            nb.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(text)
                .setOnlyAlertOnce(true)
                .setOngoing(!done)
                .setAutoCancel(done)
            if (!done && maxVal > 0) nb.setProgress(maxVal, progress, false)
            else nb.setProgress(0, 0, false)
            nm.notify(7701, nb.build())
        } catch (_: Exception) {}
    }

    private fun exportBatchWithProgress(
        targets: List<Uri>,
        fmtIdx: Int,
        maxDim: Int,
        quality: Int,
        wmText: String,
        wmLogoPath: String,
        wmLogoScale: Int,
        wmLogoAlpha: Int,
        addBorder: Boolean,
        includeMeta: Boolean,
        includeCam: Boolean,
        includeLoc: Boolean,
        nameIdx: Int,
        customPrefix: String,
        outputSharpIdx: Int,
        targetRelPath: String
    ) {
        val total = targets.size
        val progWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(10))
        }
        val tvProgStatus = TextView(this).apply {
            text = "Menyiapkan ekspor 0 / $total foto..."
            setTextColor(textPri); textSize = 13.5f; typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(6))
        }
        val tvProgFile = TextView(this).apply {
            text = "Folder: $targetRelPath"
            setTextColor(textMuted); textSize = 11.5f
            setPadding(0, 0, 0, dp(10))
        }
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = total.coerceAtLeast(1)
            progress = 0
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18))
        }
        progWrap.addView(tvProgStatus)
        progWrap.addView(tvProgFile)
        progWrap.addView(pb)

        val progDlg = AlertDialog.Builder(this)
            .setTitle("Menyimpan Foto ($quality%)")
            .setView(progWrap)
            .setCancelable(false)
            .setNegativeButton("JALAN DI LATAR") { d, _ -> d.dismiss() }
            .create()
        progDlg.show()

        updateExportNotification("AS_Media Mengekspor Foto", "0 / $total foto...", 0, total, false)

        uiScope.launch {
            var okCnt = 0
            var lastSavedName = ""
            for ((idx, itemUri) in targets.withIndex()) {
                val origFull = EditorStore.extractOriginalFileName(this@MainActivity, itemUri)
                val pct = ((idx) * 100 / total.coerceAtLeast(1))
                tvProgStatus.text = "Menyimpan ${idx + 1} / $total foto ($pct%)..."
                tvProgFile.text = "File: $origFull  •  $targetRelPath"
                pb.progress = idx
                updateExportNotification("AS_Media Mengekspor ($pct%)", "${idx + 1}/$total • $origFull", idx, total, false)

                val pForItem = if (total == 1) edParams else (edPhotoParams[itemUri] ?: EditParams())
                val itemPrefix = if (total > 1) "${customPrefix}_${idx + 1}" else customPrefix
                val savedName = withContext(Dispatchers.IO) {
                    exportSingleFileSync(
                        uri = itemUri,
                        fmtIdx = fmtIdx,
                        maxDim = maxDim,
                        quality = quality,
                        wmText = wmText,
                        wmLogoPath = wmLogoPath,
                        wmLogoScale = wmLogoScale,
                        wmLogoAlpha = wmLogoAlpha,
                        addBorder = addBorder,
                        includeMeta = includeMeta,
                        includeCam = includeCam,
                        includeLoc = includeLoc,
                        nameIdx = nameIdx,
                        customPrefix = itemPrefix,
                        outputSharpIdx = outputSharpIdx,
                        overrideParams = pForItem,
                        targetRelPath = targetRelPath
                    )
                }
                if (savedName != null) {
                    okCnt++
                    lastSavedName = savedName
                }
            }
            pb.progress = total
            if (progDlg.isShowing) progDlg.dismiss()
            val doneMsg = if (total == 1 && okCnt == 1) "Tersimpan: $lastSavedName di $targetRelPath"
            else "Selesai: $okCnt / $total foto tersimpan di $targetRelPath!"
            updateExportNotification("Ekspor AS_Media Selesai", doneMsg, total, total, true)
            toast(doneMsg)
        }
    }

    private fun exportSingleFileSync(
        uri: Uri,
        fmtIdx: Int,
        maxDim: Int,
        quality: Int,
        wmText: String,
        wmLogoPath: String,
        wmLogoScale: Int,
        wmLogoAlpha: Int,
        addBorder: Boolean,
        includeMeta: Boolean,
        includeCam: Boolean,
        includeLoc: Boolean,
        nameIdx: Int,
        customPrefix: String,
        outputSharpIdx: Int,
        overrideParams: EditParams,
        targetRelPath: String
    ): String? {
        return try {
            val ext = when (fmtIdx) { 1 -> "png"; 2 -> "webp"; else -> "jpg" }
            val mime = when (fmtIdx) { 1 -> "image/png"; 2 -> "image/webp"; else -> "image/jpeg" }
            val compressFmt = when (fmtIdx) {
                1 -> Bitmap.CompressFormat.PNG
                2 -> Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val origStem = EditorStore.extractOriginalFileName(this, uri)
                .substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "IMG_$ts" }
            val baseName = when (nameIdx) {
                0 -> origStem // Nama bawaan kamera / file asli!
                1 -> "AS_Media_$ts"
                else -> "${customPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_$ts"
            }

            val full = decodeScaled(uri, maxDim) ?: return null
            val pCopy = overrideParams.deepCopy()
            pCopy.watermarkText = ""
            val sharpBoost = when (outputSharpIdx) { 1 -> 12; 2 -> 24; 3 -> 38; else -> 0 }
            val ultraBoost = if (quality > 100) ((quality - 100) / 6).coerceAtMost(22) else 0
            pCopy.sharpness = (pCopy.sharpness + sharpBoost + ultraBoost).coerceAtMost(100)
            var outBmp = PhotoEngine.applyEdits(full, pCopy, fastMode = false)
            full.recycle()

            // Quality > 100%: real High-Res Super-Detail Upscale (capped safely at 5600px)
            if (quality > 100) {
                val factor = (quality / 100f).coerceIn(1.05f, 2.0f)
                val maxCur = max(outBmp.width, outBmp.height).coerceAtLeast(1)
                val safeFactor = min(factor, 5600f / maxCur)
                if (safeFactor > 1.03f) {
                    val nw = max(1, (outBmp.width * safeFactor).roundToInt())
                    val nh = max(1, (outBmp.height * safeFactor).roundToInt())
                    val up = Bitmap.createScaledBitmap(outBmp, nw, nh, true)
                    outBmp.recycle()
                    outBmp = up
                }
            }

            val wmAnchorNow = prefs.getInt("exp_wm_anchor", 7)
            val wmOffHNow = prefs.getInt("exp_wm_off_h", 3)
            val wmOffVNow = prefs.getInt("exp_wm_off_v", 3)
            val wmRotNow = prefs.getInt("exp_wm_rot", 0)
            val aCol = wmAnchorNow % 3
            val aRow = wmAnchorNow / 3
            val padH = outBmp.width * (0.015f + wmOffHNow * 0.0045f)
            val padV = outBmp.height * (0.015f + wmOffVNow * 0.0045f)
            val alphaVal = (wmLogoAlpha * 255 / 100).coerceIn(20, 255)

            if (wmLogoPath.isNotBlank() && java.io.File(wmLogoPath).exists()) {
                try {
                    val logo = BitmapFactory.decodeFile(wmLogoPath)
                    if (logo != null && logo.width > 0 && logo.height > 0) {
                        val targetW = max(48, (outBmp.width * (wmLogoScale / 100f)).roundToInt())
                        val targetH = max(24, (logo.height * (targetW.toFloat() / logo.width)).roundToInt())
                        val scaledLogo = Bitmap.createScaledBitmap(logo, targetW, targetH, true)
                        val cx = when (aCol) {
                            0 -> padH + targetW * 0.5f
                            2 -> outBmp.width - padH - targetW * 0.5f
                            else -> outBmp.width * 0.5f + (wmOffHNow - 3) * outBmp.width * 0.003f
                        }
                        val cy = when (aRow) {
                            0 -> padV + targetH * 0.5f
                            2 -> outBmp.height - padV - targetH * 0.5f
                            else -> outBmp.height * 0.5f + (wmOffVNow - 3) * outBmp.height * 0.003f
                        }
                        val c = Canvas(outBmp)
                        val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaVal }
                        c.save()
                        c.rotate(wmRotNow.toFloat(), cx, cy)
                        c.drawBitmap(scaledLogo, cx - targetW * 0.5f, cy - targetH * 0.5f, pt)
                        c.restore()
                        scaledLogo.recycle(); logo.recycle()
                    }
                } catch (_: Exception) {}
            } else if (wmText.isNotBlank()) {
                val c = Canvas(outBmp)
                val txtSize = (outBmp.width * (wmLogoScale / 260f)).coerceIn(22f, outBmp.width * 0.14f)
                val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alphaVal, 255, 255, 255)
                    textSize = txtSize
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setShadowLayer(6f, 2f, 2f, Color.argb((alphaVal * 0.7f).toInt(), 0, 0, 0))
                }
                val tw = pt.measureText(wmText)
                val cx = when (aCol) {
                    0 -> padH + tw * 0.5f
                    2 -> outBmp.width - padH - tw * 0.5f
                    else -> outBmp.width * 0.5f + (wmOffHNow - 3) * outBmp.width * 0.003f
                }
                val cy = when (aRow) {
                    0 -> padV + txtSize * 0.5f
                    2 -> outBmp.height - padV - txtSize * 0.5f
                    else -> outBmp.height * 0.5f + (wmOffVNow - 3) * outBmp.height * 0.003f
                }
                c.save()
                c.rotate(wmRotNow.toFloat(), cx, cy)
                c.drawText(wmText, cx - tw * 0.5f, cy + txtSize * 0.35f, pt)
                c.restore()
            }

            if (addBorder) {
                val pad = max(24, (min(outBmp.width, outBmp.height) * 0.045f).roundToInt())
                val framed = Bitmap.createBitmap(outBmp.width + pad * 2, outBmp.height + pad * 2, Bitmap.Config.ARGB_8888)
                val c = Canvas(framed)
                c.drawColor(Color.WHITE)
                c.drawBitmap(outBmp, pad.toFloat(), pad.toFloat(), null)
                outBmp.recycle()
                outBmp = framed
            }

            val finalFileName = "$baseName.$ext"
            val cv = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, finalFileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, targetRelPath)
                }
            }
            val target = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: run {
                outBmp.recycle(); return null
            }
            val compressQ = quality.coerceIn(50, 100)
            contentResolver.openOutputStream(target)?.use { outBmp.compress(compressFmt, compressQ, it) }
            outBmp.recycle()

            if (fmtIdx == 0 && includeMeta) {
                try {
                    val srcExif = contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                    if (srcExif != null) {
                        contentResolver.openFileDescriptor(target, "rw")?.use { pfd ->
                            val dstExif = ExifInterface(pfd.fileDescriptor)
                            val camTags = arrayOf(
                                ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MODEL,
                                ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER,
                                ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH,
                                ExifInterface.TAG_DATETIME_ORIGINAL
                            )
                            if (includeCam) {
                                for (t in camTags) srcExif.getAttribute(t)?.let { dstExif.setAttribute(t, it) }
                            }
                            if (includeLoc) {
                                val gpsTags = arrayOf(
                                    ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
                                    ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF
                                )
                                for (t in gpsTags) srcExif.getAttribute(t)?.let { dstExif.setAttribute(t, it) }
                            }
                            dstExif.setAttribute(ExifInterface.TAG_COPYRIGHT, "AS_Media")
                            dstExif.saveAttributes()
                        }
                    }
                } catch (_: Exception) {}
            }
            finalFileName
        } catch (_: Exception) { null }
    }

    // ==================== 05 SETELAN ====================
    private fun buildSettingsPage(): View {
        val sv = ScrollView(this).apply { setBackgroundColor(bgDark) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(16)) }

        val licCard = makeCard()
        licCard.addView(sectionTitle("LISENSI & AKTIVASI PRO (DEVICE LOCK)"))
        val devIdStr = LicenseManager.getDeviceId(this)
        val tvLicStatus = makeInfoLine("Status: ${LicenseManager.getStatusSummary(this)}").apply {
            setTextColor(if (LicenseManager.isActivatedOffline(this@MainActivity)) emerald else gold)
            typeface = Typeface.DEFAULT_BOLD
        }
        val tvLicDev = makeInfoLine("Device ID: $devIdStr")
        licCard.addView(tvLicStatus)
        licCard.addView(tvLicDev)

        val etLicServer = makeInput("URL Server Cloudflare Worker", InputType.TYPE_TEXT_VARIATION_URI).apply {
            setText(LicenseManager.getServerUrl(this@MainActivity))
        }
        val etLicKey = makeInput("Kode Lisensi (ASM-XXXX-XXXX-XXXX)", InputType.TYPE_CLASS_TEXT).apply {
            setText(LicenseManager.getSavedKey(this@MainActivity))
        }
        licCard.addView(fieldLabel("URL Server Verifikasi Lisensi"))
        licCard.addView(etLicServer)
        licCard.addView(fieldLabel("Kode Lisensi Pembeli"))
        licCard.addView(etLicKey)

        val licBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
        licBtnRow.addView(makeBtn("AKTIVASI PRO", true) {
            LicenseManager.setCustomServerUrl(this, etLicServer.text.toString())
            val keyIn = etLicKey.text.toString().trim()
            toast("Memverifikasi kode lisensi ke server...")
            uiScope.launch {
                val res = withContext(Dispatchers.IO) { LicenseManager.activateOnline(this@MainActivity, keyIn) }
                tvLicStatus.text = "Status: ${LicenseManager.getStatusSummary(this@MainActivity)}"
                tvLicStatus.setTextColor(if (LicenseManager.isActivatedOffline(this@MainActivity)) emerald else gold)
                toast(res.message)
            }
        }, LinearLayout.LayoutParams(0, dp(40), 1.4f).apply { rightMargin = dp(5) })
        licBtnRow.addView(makeSmallBtn("SALIN DEVICE ID") {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cb.setPrimaryClip(android.content.ClipData.newPlainText("AS_Media Device ID", devIdStr))
            toast("Device ID disalin: $devIdStr")
        }, LinearLayout.LayoutParams(0, dp(40), 1f))
        licCard.addView(licBtnRow)
        col.addView(licCard)

        val bookCard = makeCard()
        bookCard.addView(sectionTitle("JADWAL & BOOKING PEMOTRETAN"))
        bookCard.addView(makeBtn("📅  BUKA KALENDER JADWAL & BOOKING", false) { switchTab(1) })
        col.addView(bookCard)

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
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / (sample * 2) >= maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val curMax = max(bmp.width, bmp.height)
        if (curMax > maxDim) {
            val sc = maxDim.toFloat() / curMax.toFloat()
            val exact = Bitmap.createScaledBitmap(bmp, max(1, (bmp.width * sc).roundToInt()), max(1, (bmp.height * sc).roundToInt()), true)
            if (exact != bmp) bmp.recycle()
            bmp = exact
        }
        val orientation = try {
            contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bmp
        }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        if (rotated != bmp) bmp.recycle()
        return rotated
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

    private fun showLicenseGateDialog() {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(8))
        }
        val devId = LicenseManager.getDeviceId(this)
        wrap.addView(makeInfoLine("Masa trial AS_Media telah berakhir. Masukkan Kode Lisensi Pro untuk membuka aplikasi secara permanen di perangkat ini."))
        wrap.addView(makeInfoLine("Device ID: $devId"))
        val etKey = makeInput("ASM-XXXX-XXXX-XXXX", InputType.TYPE_CLASS_TEXT)
        wrap.addView(etKey)
        val dlg = AlertDialog.Builder(this)
            .setTitle("Aktivasi AS_Media Pro")
            .setView(wrap)
            .setCancelable(false)
            .setPositiveButton("AKTIVASI", null)
            .create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val k = etKey.text.toString().trim()
                uiScope.launch {
                    val res = withContext(Dispatchers.IO) { LicenseManager.activateOnline(this@MainActivity, k) }
                    toast(res.message)
                    if (res.ok) dlg.dismiss()
                }
            }
        }
        dlg.show()
    }

}

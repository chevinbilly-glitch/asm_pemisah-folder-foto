package com.angleshootmedia.pemisahfoto

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.text.method.ScrollingMovementMethod
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "asm_prefs"
        private const val KEY_DARK = "is_dark"
        private const val REQ_LEGACY_STORAGE = 1001

        private val EKSTENSI_FOTO = setOf(
            "jpg", "jpeg", "png", "webp", "heic",
            "raw", "cr2", "arw", "dng", "tif", "tiff"
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var workerJob: Job? = null
    private val cancelRequested = AtomicBoolean(false)

    private lateinit var cardIzin: MaterialCardView
    private lateinit var btnIzin: MaterialButton
    private lateinit var btnTema: MaterialButton
    private lateinit var edtAsal: EditText
    private lateinit var edtTujuan: EditText
    private lateinit var edtJumlah: EditText
    private lateinit var rbMove: RadioButton
    private lateinit var rbCopy: RadioButton
    private lateinit var rbPerFolder: RadioButton
    private lateinit var tvStatus: TextView
    private lateinit var tvPersen: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvLog: TextView
    private lateinit var btnMulai: MaterialButton
    private lateinit var btnBatal: MaterialButton

    private val pickAsalLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            val path = resolveTreeUriToPath(it)
            if (path != null) {
                edtAsal.setText(path)
                if (edtTujuan.text.isNullOrBlank()) {
                    val parent = File(path).parentFile?.absolutePath ?: path
                    edtTujuan.setText(File(parent, "Hasil_Pecahan").absolutePath)
                }
            } else {
                showAlert("Info", "Folder tidak dapat dibaca path-nya secara langsung. Anda bisa mengetik path folder secara manual.")
            }
        }
    }

    private val pickTujuanLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            val path = resolveTreeUriToPath(it)
            if (path != null) {
                edtTujuan.setText(path)
            } else {
                showAlert("Info", "Folder tujuan tidak dapat dibaca path-nya secara langsung. Silakan ketik path secara manual.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val isDark = prefs.getBoolean(KEY_DARK, true)
        AppCompatDelegate.setDefaultNightMode(
            if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        cardIzin = findViewById(R.id.cardIzin)
        btnIzin = findViewById(R.id.btnIzin)
        btnTema = findViewById(R.id.btnTema)
        edtAsal = findViewById(R.id.edtAsal)
        edtTujuan = findViewById(R.id.edtTujuan)
        edtJumlah = findViewById(R.id.edtJumlah)
        rbMove = findViewById(R.id.rbMove)
        rbCopy = findViewById(R.id.rbCopy)
        rbPerFolder = findViewById(R.id.rbPerFolder)
        tvStatus = findViewById(R.id.tvStatus)
        tvPersen = findViewById(R.id.tvPersen)
        progressBar = findViewById(R.id.progressBar)
        tvLog = findViewById(R.id.tvLog)
        btnMulai = findViewById(R.id.btnMulai)
        btnBatal = findViewById(R.id.btnBatal)

        tvLog.movementMethod = ScrollingMovementMethod()
        btnTema.text = if (isDark) "Terang" else "Gelap"

        if (edtAsal.text.isNullOrBlank()) {
            val dcim = File(Environment.getExternalStorageDirectory(), "DCIM")
            edtAsal.setText(dcim.absolutePath)
            edtTujuan.setText(File(Environment.getExternalStorageDirectory(), "Hasil_Pecahan").absolutePath)
        }

        btnTema.setOnClickListener {
            val nextDark = !prefs.getBoolean(KEY_DARK, true)
            prefs.edit().putBoolean(KEY_DARK, nextDark).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (nextDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        btnIzin.setOnClickListener { requestStoragePermission() }
        findViewById<MaterialButton>(R.id.btnPilihAsal).setOnClickListener { pickAsalLauncher.launch(null) }
        findViewById<MaterialButton>(R.id.btnPilihTujuan).setOnClickListener { pickTujuanLauncher.launch(null) }

        btnMulai.setOnClickListener { mulaiProses() }
        btnBatal.setOnClickListener {
            cancelRequested.set(true)
            btnBatal.isEnabled = false
            tvStatus.text = "Membatalkan proses..."
        }

        updatePermissionBanner()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionBanner()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelRequested.set(true)
        scope.cancel()
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val readOk = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            val writeOk = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            readOk && writeOk
        }
    }

    private fun updatePermissionBanner() {
        cardIzin.visibility = if (hasStoragePermission()) View.GONE else View.VISIBLE
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            } catch (_: Exception) {
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                startActivity(intent)
            }
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQ_LEGACY_STORAGE
            )
        }
    }

    private fun resolveTreeUriToPath(treeUri: Uri): String? {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val split = docId.split(":")
        if (split.isEmpty()) return null
        val type = split[0]
        val rel = if (split.size > 1) split[1] else ""
        return if (type.equals("primary", ignoreCase = true)) {
            val base = Environment.getExternalStorageDirectory().absolutePath
            if (rel.isEmpty()) base else "$base/$rel"
        } else {
            val base = "/storage/$type"
            if (rel.isEmpty()) base else "$base/$rel"
        }
    }

    private fun appendLog(msg: String) {
        tvLog.append("$msg\n")
    }

    private fun showAlert(title: String, msg: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun mulaiProses() {
        if (!hasStoragePermission()) {
            requestStoragePermission()
            return
        }

        val asalPath = edtAsal.text.toString().trim()
        val tujuanPath = edtTujuan.text.toString().trim()
        val jumlah = edtJumlah.text.toString().trim().toIntOrNull()
        val isCopy = rbCopy.isChecked
        val perFolder = rbPerFolder.isChecked

        if (jumlah == null || jumlah <= 0) {
            showAlert("Error", "Jumlah foto per folder harus berupa angka positif.")
            return
        }

        val asalDir = File(asalPath)
        if (asalPath.isEmpty() || !asalDir.exists() || !asalDir.isDirectory) {
            showAlert("Error", "Folder induk tidak ditemukan.")
            return
        }
        if (tujuanPath.isEmpty()) {
            showAlert("Error", "Folder tujuan belum diisi.")
            return
        }
        val tujuanDir = File(tujuanPath)
        if (asalDir.canonicalPath.equals(tujuanDir.canonicalPath, ignoreCase = true)) {
            showAlert("Error", "Folder tujuan tidak boleh sama dengan folder induk.")
            return
        }

        cancelRequested.set(false)
        tvLog.text = ""
        btnMulai.isEnabled = false
        btnBatal.isEnabled = true
        tvPersen.text = "0%"
        progressBar.progress = 0
        tvStatus.text = "Memindai seluruh subfolder dan menyiapkan antrean cepat..."

        workerJob = scope.launch {
            prosesWorker(asalDir, tujuanDir, jumlah, isCopy, perFolder)
        }
    }

    private data class FolderGroup(val relDir: String, val files: List<File>)
    private data class FileJob(val src: File, val dst: File)

    private fun pindaiSemuaFoto(asalDir: File, tujuanDir: File): List<FolderGroup> {
        val asalAbs = asalDir.canonicalFile
        val tujuanAbs = tujuanDir.canonicalFile
        val result = mutableListOf<FolderGroup>()
        val stack = ArrayDeque<File>()
        stack.addLast(asalAbs)

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (current.canonicalPath.equals(tujuanAbs.canonicalPath, ignoreCase = true)) continue

            val children = current.listFiles() ?: continue
            val fotos = children
                .filter { it.isFile && EKSTENSI_FOTO.contains(it.extension.lowercase(Locale.ROOT)) }
                .sortedBy { it.name.lowercase(Locale.ROOT) }

            if (fotos.isNotEmpty()) {
                val rel = current.canonicalPath.removePrefix(asalAbs.canonicalPath).trimStart(File.separatorChar)
                result.add(FolderGroup(rel, fotos))
            }

            val subDirs = children
                .filter { it.isDirectory && !it.canonicalPath.equals(tujuanAbs.canonicalPath, ignoreCase = true) }
                .sortedByDescending { it.name.lowercase(Locale.ROOT) }

            for (sub in subDirs) {
                stack.addLast(sub)
            }
        }
        return result
    }

    private fun copyOrMoveFast(src: File, dst: File, isCopy: Boolean) {
        if (!isCopy) {
            if (src.renameTo(dst)) return
        }
        FileInputStream(src).channel.use { srcCh ->
            FileOutputStream(dst).channel.use { dstCh ->
                val totalSize = srcCh.size()
                var position = 0L
                while (position < totalSize) {
                    val transferred = srcCh.transferTo(position, totalSize - position, dstCh)
                    if (transferred <= 0L) break
                    position += transferred
                }
            }
        }
        dst.setLastModified(src.lastModified())
        if (!isCopy) {
            src.delete()
        }
    }

    private fun rencanakanPekerjaan(
        asalDir: File,
        tujuanDir: File,
        jumlah: Int,
        perFolder: Boolean,
        grupFolder: List<FolderGroup>,
        logs: MutableList<String>
    ): Pair<List<FileJob>, Int> {
        val jobs = ArrayList<FileJob>()
        val usedDests = HashSet<String>()
        val dirsToCreate = HashSet<String>()

        fun daftarTujuanLangsung(baseDir: File, namaFile: String): File {
            val dst = File(baseDir, namaFile)
            val key = dst.absolutePath.lowercase(Locale.ROOT)
            if (!usedDests.contains(key) && !dst.exists()) {
                usedDests.add(key)
                dirsToCreate.add(baseDir.absolutePath)
                return dst
            }
            var nomor = 2
            while (true) {
                val altDir = File(baseDir, "Bagian_%02d".format(nomor))
                val altFile = File(altDir, namaFile)
                val altKey = altFile.absolutePath.lowercase(Locale.ROOT)
                if (!usedDests.contains(altKey) && !altFile.exists()) {
                    usedDests.add(altKey)
                    dirsToCreate.add(altDir.absolutePath)
                    return altFile
                }
                nomor++
            }
        }

        if (perFolder) {
            for (grup in grupFolder) {
                val baseOut = if (grup.relDir.isEmpty()) tujuanDir else File(tujuanDir, grup.relDir)
                val namaLabel = if (grup.relDir.isEmpty()) asalDir.name else grup.relDir

                if (grup.files.size <= jumlah) {
                    logs.add("[Langsung] $namaLabel (${grup.files.size} foto <= $jumlah) -> folder bawaan")
                    for (src in grup.files) {
                        val dst = daftarTujuanLangsung(baseOut, src.name)
                        jobs.add(FileJob(src, dst))
                    }
                } else {
                    val est = ceil(grup.files.size.toDouble() / jumlah).toInt()
                    val lebar = maxOf(2, est.toString().length)
                    logs.add("[Pecah] $namaLabel (${grup.files.size} foto) -> $est folder Bagian")

                    var nomorBagian = 1
                    var isiBagian = 0
                    var pathSub = File(baseOut, "Bagian_%0${lebar}d".format(nomorBagian))

                    for (src in grup.files) {
                        var dst = File(pathSub, src.name)
                        var key = dst.absolutePath.lowercase(Locale.ROOT)
                        if (isiBagian >= jumlah || usedDests.contains(key) || dst.exists()) {
                            while (true) {
                                nomorBagian++
                                pathSub = File(baseOut, "Bagian_%0${lebar}d".format(nomorBagian))
                                dst = File(pathSub, src.name)
                                key = dst.absolutePath.lowercase(Locale.ROOT)
                                if (!usedDests.contains(key) && !dst.exists()) break
                            }
                            isiBagian = 0
                        }
                        usedDests.add(key)
                        dirsToCreate.add(pathSub.absolutePath)
                        jobs.add(FileJob(src, dst))
                        isiBagian++
                    }
                }
            }
        } else {
            val semuaFoto = grupFolder.flatMap { it.files }
            val total = semuaFoto.size
            if (total <= jumlah) {
                logs.add("[Langsung] Total $total foto <= $jumlah -> folder tujuan")
                for (src in semuaFoto) {
                    val dst = daftarTujuanLangsung(tujuanDir, src.name)
                    jobs.add(FileJob(src, dst))
                }
            } else {
                val est = ceil(total.toDouble() / jumlah).toInt()
                val lebar = maxOf(2, est.toString().length)
                logs.add("[Gabung] Total $total foto -> dibagi ke ~$est folder Bagian")

                var nomorBagian = 1
                var isiBagian = 0
                var pathSub = File(tujuanDir, "Bagian_%0${lebar}d".format(nomorBagian))

                for (src in semuaFoto) {
                    var dst = File(pathSub, src.name)
                    var key = dst.absolutePath.lowercase(Locale.ROOT)
                    if (isiBagian >= jumlah || usedDests.contains(key) || dst.exists()) {
                        while (true) {
                            nomorBagian++
                            pathSub = File(tujuanDir, "Bagian_%0${lebar}d".format(nomorBagian))
                            dst = File(pathSub, src.name)
                            key = dst.absolutePath.lowercase(Locale.ROOT)
                            if (!usedDests.contains(key) && !dst.exists()) break
                        }
                        isiBagian = 0
                    }
                    usedDests.add(key)
                    dirsToCreate.add(pathSub.absolutePath)
                    jobs.add(FileJob(src, dst))
                    isiBagian++
                }
            }
        }

        for (d in dirsToCreate) {
            File(d).mkdirs()
        }
        return Pair(jobs, dirsToCreate.size)
    }

    private suspend fun prosesWorker(
        asalDir: File,
        tujuanDir: File,
        jumlah: Int,
        isCopy: Boolean,
        perFolder: Boolean
    ) {
        try {
            val grupFolder = withContext(Dispatchers.IO) {
                tujuanDir.mkdirs()
                pindaiSemuaFoto(asalDir, tujuanDir)
            }
            val total = grupFolder.sumOf { it.files.size }
            val jumlahFolderAsal = grupFolder.size

            if (total == 0) {
                tvStatus.text = "Tidak ada file foto ditemukan."
                showAlert("Info", "Tidak ada file foto di folder induk maupun subfolder-nya.")
                return
            }

            val maxThreads = minOf(6, maxOf(2, Runtime.getRuntime().availableProcessors()))
            val planLogs = mutableListOf<String>()
            val (jobs, totalFolderOutput) = withContext(Dispatchers.IO) {
                rencanakanPekerjaan(asalDir, tujuanDir, jumlah, perFolder, grupFolder, planLogs)
            }

            progressBar.max = total
            progressBar.progress = 0
            val modeLabel = if (isCopy) "Zero-Copy Paralel" else "Pindah Instan"
            tvStatus.text = "Ditemukan %,d foto (%d thread). Memulai...".format(total, maxThreads)
            appendLog("Ditemukan %,d foto di %d folder | %s (%d thread).".format(total, jumlahFolderAsal, modeLabel, maxThreads))
            for (line in planLogs) {
                appendLog(line)
            }

            val diproses = AtomicInteger(0)
            val lastUiMs = AtomicLong(0L)
            val startMs = System.currentTimeMillis()

            withContext(Dispatchers.IO) {
                val pool = Executors.newFixedThreadPool(maxThreads)
                val futures = ArrayList<Future<*>>(jobs.size)
                try {
                    for (job in jobs) {
                        futures.add(pool.submit {
                            if (cancelRequested.get()) return@submit
                            copyOrMoveFast(job.src, job.dst, isCopy)
                            val cur = diproses.incrementAndGet()
                            val now = System.currentTimeMillis()
                            val prev = lastUiMs.get()
                            if (cur == total || (now - prev >= 150L && lastUiMs.compareAndSet(prev, now))) {
                                val elapsedSec = maxOf(0.1, (now - startMs) / 1000.0)
                                val speed = cur / elapsedSec
                                val pct = (cur * 100) / total
                                runOnUiThread {
                                    progressBar.progress = cur
                                    tvPersen.text = "$pct%"
                                    tvStatus.text = "Menyalin cepat... %,d/%,d (%.1f foto/dtk)".format(cur, total, speed)
                                }
                            }
                        })
                    }
                    for (f in futures) {
                        if (cancelRequested.get()) {
                            for (pending in futures) {
                                pending.cancel(false)
                            }
                            break
                        }
                        try {
                            f.get()
                        } catch (_: Exception) {
                            if (!cancelRequested.get()) throw RuntimeException("Gagal memproses salah satu file.")
                        }
                    }
                } finally {
                    pool.shutdownNow()
                }
            }

            val curDone = diproses.get()
            val totalSec = maxOf(0.1, (System.currentTimeMillis() - startMs) / 1000.0)
            if (cancelRequested.get()) {
                progressBar.progress = curDone
                tvStatus.text = "Dibatalkan. %,d/%,d foto sudah diproses.".format(curDone, total)
                appendLog("Dibatalkan (%,d/%,d foto).".format(curDone, total))
                showAlert("Dibatalkan", "Proses dibatalkan setelah memproses %,d dari %,d foto.".format(curDone, total))
            } else {
                val avgSpeed = total / totalSec
                progressBar.progress = total
                tvPersen.text = "100%"
                tvStatus.text = "Selesai dalam %.1f dtk! (%.1f foto/dtk)".format(totalSec, avgSpeed)
                appendLog("Selesai dalam %.1f dtk! %,d foto -> %d folder.".format(totalSec, total, totalFolderOutput))
                showAlert("Selesai", "%,d foto selesai diproses dalam %.1f detik ke %d folder tanpa mengubah nama file.".format(total, totalSec, totalFolderOutput))
            }
        } catch (e: Exception) {
            tvStatus.text = "Terjadi error saat memproses."
            appendLog("ERROR: ${e.message}")
            showAlert("Gagal", "Terjadi error:\n${e.message}")
        } finally {
            btnMulai.isEnabled = true
            btnBatal.isEnabled = false
        }
    }
}

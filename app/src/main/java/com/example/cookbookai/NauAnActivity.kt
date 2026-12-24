package com.example.cookbookai

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

import android.util.Log
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

/** Chế độ nấu ăn theo bước: dùng chung MonAn và Firebase của CookBook AI. */
class NauAnActivity : CookBookActivity() {

    private lateinit var mon: MonAn
    private lateinit var tenBuoc: TextView
    private lateinit var moTaBuoc: TextView
    private lateinit var chiSoBuoc: TextView
    private lateinit var thanhTienDo: ProgressBar
    private lateinit var dongHo: TextView
    private lateinit var nutTruoc: Button
    private lateinit var nutSau: Button
    private lateinit var nutHenGio: Button
    private lateinit var nutDoc: Button
    private lateinit var nutNgheLenh: Button
    private lateinit var nguyenLieuBuoc: LinearLayout
    private lateinit var trangThaiGiongNoi: TextView

    private val tienDoPrefs by lazy { DuLieuCaNhan.prefs(this, "cookbook_tiendo") }
    private val timerPrefs by lazy { DuLieuCaNhan.prefs(this, "cookbook_timer_nauan") }
    private val aiPrefs by lazy { DuLieuCaNhan.prefs(this, "cookbook_hoi_ai_nauan") }
    private val aiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var buocHienTai = 0
    private var tts: GiongDoc? = null

    private var nhanGiongNoi: SpeechRecognizer? = null
    private var dangNgheLenh = false
    private val handlerGiongNoi = Handler(Looper.getMainLooper())
    private var tacVuHetHanNghe: Runnable? = null
    private val maNhanDangGoogle = 321
    private var boDem: CountDownTimer? = null
    private var giayConLai = 0L
    private var dangDem = false
    private var mocKetThuc = 0L
    private val lichSuAI = NangCapGemini.HoiThoai()

    private fun dp(value: Int) = (resources.displayMetrics.density * value + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nau_an)


        // Cùng Debug Provider đã sử dụng thành công ở màn hình Chi tiết.
        try { AppCheckCauHinh.caiDat(this) } catch (_: Exception) { }

        mon = KhoMonAn.tim(intent.getStringExtra("ma_mon")) ?: run {
            Toast.makeText(this, "Món chưa tải được hoặc đã ẩn", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        DuLieuCaNhan.batDauNau(this, mon.ma)
        buocHienTai = tienDoPrefs.getInt("buoc_${mon.ma}", 0)
            .coerceIn(0, mon.cacBuoc.lastIndex)

        tenBuoc = findViewById(R.id.tenBuoc)
        moTaBuoc = findViewById(R.id.moTaBuoc)
        chiSoBuoc = findViewById(R.id.chiSoBuoc)
        thanhTienDo = findViewById(R.id.thanhTienDo)
        dongHo = findViewById(R.id.dongHo)
        nutTruoc = findViewById(R.id.btnBuocTruoc)
        nutSau = findViewById(R.id.btnBuocSau)
        nutHenGio = findViewById(R.id.btnHenGio)
        nutDoc = findViewById(R.id.btnDoc)
        nutNgheLenh = findViewById(R.id.btnNgheLenh)
        nguyenLieuBuoc = findViewById(R.id.danhSachNguyenLieuBuoc)
        trangThaiGiongNoi = findViewById(R.id.txtTrangThaiGiongNoi)

        findViewById<TextView>(R.id.tenMonDangNau).text = "${mon.ten} · ${MonAnCloud.thongTin(mon).khauPhan} người"
        findViewById<ImageView>(R.id.anhMonDangNau).apply {
            AnhMonOnline.hienThi(this, mon)
            clipToOutline = true
        }
        findViewById<View>(R.id.btnDong).setOnClickListener { finish() }
        nutTruoc.setOnClickListener { chuyenBuoc(-1) }
        nutSau.setOnClickListener { chuyenBuoc(1) }
        nutDoc.setOnClickListener { docHuongDan() }
        nutNgheLenh.setOnClickListener {
            if (dangNgheLenh) {
                trangThaiGiongNoi.text = "Đang xử lý câu nói..."
                nhanGiongNoi?.stopListening()
            } else ngheLenh()
        }
        // Giữ nút micro: dùng hộp thoại nhận diện của Google khi trình nhận diện trong app gặp lỗi.
        nutNgheLenh.setOnLongClickListener {
            moNhanDangGoogle()
            true
        }
        findViewById<Button>(R.id.btnHoiAI).setOnClickListener { moHoiTroLyAI() }
        findViewById<Button>(R.id.btnDoiGio).setOnClickListener { chonThoiGian() }
        nutHenGio.setOnClickListener { batHoacTamDungHenGio() }

        tts = GiongDoc(this) { trangThaiGiongNoi.text = it }
        hienThiBuoc()
        khoiPhucHenGio()
    }

    private fun hienThiBuoc() {
        val buoc = mon.cacBuoc[buocHienTai]
        val tong = mon.cacBuoc.size
        val soBuoc = buocHienTai + 1
        chiSoBuoc.text = "BƯỚC $soBuoc / $tong"
        findViewById<TextView>(R.id.txtBuocTop).text = "$soBuoc/$tong"
        findViewById<TextView>(R.id.txtSoBuocHoanThanh).text =
            "Đã hoàn thành $buocHienTai/$tong bước"
        findViewById<TextView>(R.id.txtTienDoPhanTram).text =
            "${buocHienTai * 100 / tong}%"
        tenBuoc.text = buoc.tieuDe
        moTaBuoc.text = buoc.huongDan
        thanhTienDo.max = tong
        thanhTienDo.progress = buocHienTai
        nutTruoc.isEnabled = buocHienTai > 0
        nutTruoc.alpha = if (nutTruoc.isEnabled) 1f else 0.45f
        nutSau.text = if (buocHienTai == mon.cacBuoc.lastIndex)
            "✓ Hoàn thành món" else "✓ Xong bước này  →"

        hienThiNguyenLieuCuaBuoc()
        tienDoPrefs.edit().putInt("buoc_${mon.ma}", buocHienTai).apply()
    }

    /** Chỉ gợi ý nguyên liệu xuất hiện trong mô tả bước; không tự bịa định lượng mới. */
    private fun nguyenLieuTrongBuoc(): List<String> {
        val buoc = mon.cacBuoc[buocHienTai]
        val vanBan = boDau("${buoc.tieuDe} ${buoc.huongDan}")
        val tuBoQua = setOf("chu", "mot", "canh", "dung", "nho", "vua", "sach", "da", "lam",
            "voi", "cai", "qua", "cho", "vao", "them", "khoang", "trong", "loai", "chut")
        return mon.nguyenLieu.filter { nguyenLieu ->
            val ten = nguyenLieu.substringBefore(':')
                .replace(Regex("\\d+.*$"), "")
            val tuKhoa = boDau(ten).split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && it !in tuBoQua }
            tuKhoa.any { tu -> Regex("(^|[^a-z])${Regex.escape(tu)}([^a-z]|$)").containsMatchIn(vanBan) }
        }
    }

    private fun hienThiNguyenLieuCuaBuoc() {
        nguyenLieuBuoc.removeAllViews()
        val ds = nguyenLieuTrongBuoc()
        findViewById<TextView>(R.id.txtGhiChuNguyenLieu).text = if (ds.isEmpty())
            "Bước này không ghi nguyên liệu mới riêng. Bạn có thể xem toàn bộ checklist ở Chi tiết món."
        else "Số lượng theo công thức gốc. Nếu thiếu, bấm Hỏi AI để được hướng dẫn."

        if (ds.isEmpty()) {
            val t = TextView(this).apply {
                text = "✓ Tiếp tục theo hướng dẫn bên trên"
                textSize = 14f
                setTextColor(Color.parseColor("#7C6254"))
            }
            nguyenLieuBuoc.addView(t)
            return
        }
        val daCo = DuLieuCaNhan.prefs(this, "cookbook_nguyenlieu")
            .getStringSet("nguyenlieu_${mon.ma}", emptySet()) ?: emptySet()
        ds.forEach { n ->
            val index = mon.nguyenLieu.indexOf(n)
            val daChuanBi = index.toString() in daCo
            val t = TextView(this).apply {
                text = "${if (daChuanBi) "✓" else "○"}  $n"
                textSize = 14f
                setTextColor(Color.parseColor(if (daChuanBi) "#24846F" else "#46372D"))
                setPadding(dp(10), dp(9), dp(10), dp(9))
                background = getDrawable(R.drawable.bg_nauan_ingredient)
            }
            nguyenLieuBuoc.addView(t, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(7)
            })
        }
    }

    private fun chuyenBuoc(chieu: Int) {
        if (chieu > 0 && buocHienTai == mon.cacBuoc.lastIndex) {
            AlertDialog.Builder(this)
                .setTitle("🎉 Hoàn thành món ăn!")
                .setMessage("Bạn đã đi hết ${mon.cacBuoc.size} bước nấu món ${mon.ten}.\n\n" +
                    "Hãy kiểm tra món đã chín và an toàn trước khi thưởng thức nhé.")
                .setPositiveButton("Hoàn tất") { _, _ ->
                    dungHenGio()
                    tienDoPrefs.edit().remove("buoc_${mon.ma}").apply()
                    DuLieuCaNhan.hoanThanhNau(this, mon.ma)
                    // Sau khi hoàn thành, mở trang Xếp hạng & Đánh giá cho đúng món vừa nấu.
                    startActivity(Intent(this, DanhGiaActivity::class.java).apply {
                        putExtra("ma_mon", mon.ma)
                    })
                    finish()
                }
                .setNegativeButton("Ở lại", null)
                .show()
            return
        }
        val chiSoMoi = (buocHienTai + chieu).coerceIn(0, mon.cacBuoc.lastIndex)
        if (chiSoMoi == buocHienTai) return
        boDem?.cancel()
        tts?.stop()
        buocHienTai = chiSoMoi
        dangDem = false
        mocKetThuc = 0L
        giayConLai = mon.cacBuoc[buocHienTai].soGiay.toLong()
        luuHenGio()
        hienThiDongHo()
        hienThiBuoc()
    }

    private fun noi(text: String) {
        if (isFinishing || isDestroyed || !dangHien) return
        huyPhienNghe()
        tts?.speak(text)
    }

    private fun docHuongDan() {
        val b = mon.cacBuoc[buocHienTai]
        noi("Bước ${buocHienTai + 1}. ${b.tieuDe}. ${b.huongDan}")
    }

    /** Mỗi lần nói tạo MỘT phiên nhận dạng mới. Dù thành công hay lỗi đều giải phóng phiên. */
    private fun ngheLenh() {
        tts?.stop()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 320)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            trangThaiGiongNoi.text = "Máy ảo chưa có dịch vụ nhận diện. Giữ nút micro để thử Google."
            return
        }

        // Không dùng lại recognizer có thể còn kẹt sau lệnh trước.
        huyPhienNghe()
        val sr = try {
            SpeechRecognizer.createSpeechRecognizer(this)
        } catch (e: Exception) {
            trangThaiGiongNoi.text = "Không mở được micro: ${e.localizedMessage.orEmpty()}"
            return
        }
        nhanGiongNoi = sr
        dangNgheLenh = true
        nutNgheLenh.text = "■  Dừng và nhận lệnh"
        trangThaiGiongNoi.text = "🎙 Chuẩn bị nghe... Hãy nói sau khi micro sẵn sàng"

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (nhanGiongNoi === sr) trangThaiGiongNoi.text = "🎙 Đang nghe tiếng Việt..."
            }
            override fun onBeginningOfSpeech() {
                if (nhanGiongNoi === sr) trangThaiGiongNoi.text = "🎙 Đã phát hiện tiếng nói, cứ nói tiếp nhé..."
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (nhanGiongNoi === sr) trangThaiGiongNoi.text = "Đã nghe xong, đang nhận dạng..."
            }
            override fun onError(error: Int) {
                if (nhanGiongNoi !== sr) return
                ketThucPhienNghe(sr)
                val thongBao = when (error) {
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Không nghe thấy tiếng nói. Kiểm tra Microphone của Emulator."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Không nghe rõ câu nói, hãy bấm micro và thử lại."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Micro đang bận. Bạn bấm lại hoặc giữ nút để dùng Google."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Bạn cần cấp quyền Microphone cho CookBook AI."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Nhận dạng giọng nói cần Internet. Hãy kiểm tra mạng."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "Chưa hỗ trợ nhận dạng tiếng Việt. Hãy cập nhật Speech Services by Google."
                    else -> "Nhận dạng bị lỗi (mã $error). Bạn có thể bấm micro thử lại."
                }
                trangThaiGiongNoi.text = thongBao
            }
            override fun onResults(results: Bundle?) {
                if (nhanGiongNoi !== sr) return
                val cau = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty().trim()
                ketThucPhienNghe(sr)
                if (cau.isEmpty()) {
                    trangThaiGiongNoi.text = "Chưa nghe rõ. Bấm micro lần nữa để nói lại."
                } else {
                    trangThaiGiongNoi.text = "✓ Đã nghe: $cau  •  Bấm micro để nói lệnh tiếp"
                    xuLyLenh(cau)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (nhanGiongNoi === sr) {
                    val nhap = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (nhap.isNotBlank()) trangThaiGiongNoi.text = "🎙 Đang nghe: $nhap"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            sr.startListening(i)
            // Phòng dịch vụ bị treo, không gọi onResults / onError.
            val hetHan = Runnable {
                if (nhanGiongNoi === sr) {
                    ketThucPhienNghe(sr)
                    trangThaiGiongNoi.text =
                        "Micro phản hồi quá lâu. Bấm lại hoặc giữ nút micro để nhận dạng bằng Google."
                }
            }
            tacVuHetHanNghe = hetHan
            handlerGiongNoi.postDelayed(hetHan, 20_000L)
        } catch (e: Exception) {
            ketThucPhienNghe(sr)
            trangThaiGiongNoi.text = "Chưa mở được micro. Bấm lại hoặc giữ nút để dùng Google."
        }
    }

    private fun ketThucPhienNghe(sr: SpeechRecognizer) {
        if (nhanGiongNoi !== sr) return
        nhanGiongNoi = null
        dangNgheLenh = false
        if (::nutNgheLenh.isInitialized) {
            nutNgheLenh.text = "🎙  Nói lệnh hoặc đặt câu hỏi"
            nutNgheLenh.isEnabled = true
        }
        tacVuHetHanNghe?.let { handlerGiongNoi.removeCallbacks(it) }
        tacVuHetHanNghe = null
        sr.destroy()
    }

    private fun huyPhienNghe() {
        val sr = nhanGiongNoi ?: return
        try { sr.cancel() } catch (_: Exception) {}
        ketThucPhienNghe(sr)
    }

    /** Cách dự phòng: giữ nút micro để mở giao diện nhận dạng giọng nói của Google. */
    private fun moNhanDangGoogle() {
        tts?.stop()
        huyPhienNghe()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói: Tiếp theo, Đọc lại, Hẹn giờ 5 phút...")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            startActivityForResult(intent, maNhanDangGoogle)
        } catch (_: Exception) {
            trangThaiGiongNoi.text = "Không tìm thấy Google Speech. Hãy cập nhật ứng dụng Google trên máy ảo."
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != maNhanDangGoogle) return
        val cau = if (resultCode == RESULT_OK)
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull().orEmpty().trim() else ""
        if (cau.isNotBlank()) {
            trangThaiGiongNoi.text = "✓ Đã nghe: $cau  •  Bấm micro để nói tiếp"
            xuLyLenh(cau)
        } else {
            trangThaiGiongNoi.text = "Chưa nhận được lệnh. Bấm micro để thử lại."
        }
    }

    private fun boDau(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace('đ', 'd')

    private fun xuLyLenh(cau: String) {
        val khongDau = boDau(cau)
        val thoiLuong = soGiayHenGio(khongDau)
        when {
            "hen gio" in khongDau && thoiLuong != null -> {
                giayConLai = thoiLuong
                batHenGio()
            }
            "tam dung" in khongDau || "dung gio" in khongDau -> tamDungHenGio()
            "tiep theo" in khongDau || "buoc sau" in khongDau || "chuyen buoc" in khongDau -> chuyenBuoc(1)
            "quay lai" in khongDau || "buoc truoc" in khongDau || "tro lai" in khongDau -> chuyenBuoc(-1)
            "doc lai" in khongDau || "nhac lai" in khongDau || "doc huong dan" in khongDau -> docHuongDan()
            "hen gio" in khongDau && ("phut" in khongDau || "giay" in khongDau) ->
                trangThaiGiongNoi.text = "Hãy nói thời lượng từ 1 giây đến 120 phút."
            "hen gio" in khongDau || "bat dong ho" in khongDau -> batHoacTamDungHenGio()
            khongDau == "hoi ai" || khongDau == "hoi gemini" -> moHoiTroLyAI()
            else -> moHoiTroLyAI(cau, tuDongHoi = true, docCauTraLoi = true)
        }
    }

    private fun hienThiDongHo() {
        dongHo.text = String.format(Locale.getDefault(), "%02d:%02d", giayConLai / 60, giayConLai % 60)
        nutHenGio.text = if (dangDem) "Ⅱ  Tạm dừng" else "▶  Bắt đầu hẹn giờ"
    }

    private fun luuHenGio() {
        timerPrefs.edit()
            .putInt("step_${mon.ma}", buocHienTai)
            .putLong("remain_${mon.ma}", giayConLai)
            .putLong("end_${mon.ma}", mocKetThuc)
            .putBoolean("running_${mon.ma}", dangDem)
            .apply()
    }

    private fun khoiPhucHenGio() {
        val sameStep = timerPrefs.getInt("step_${mon.ma}", -1) == buocHienTai
        giayConLai = if (sameStep) timerPrefs.getLong("remain_${mon.ma}", mon.cacBuoc[buocHienTai].soGiay.toLong())
            else mon.cacBuoc[buocHienTai].soGiay.toLong()
        dangDem = sameStep && timerPrefs.getBoolean("running_${mon.ma}", false)
        mocKetThuc = if (dangDem) timerPrefs.getLong("end_${mon.ma}", 0L) else 0L
        if (dangDem) lamMoiHenGio() else hienThiDongHo()
    }

    private fun lamMoiHenGio() {
        boDem?.cancel()
        if (!dangDem) { hienThiDongHo(); return }
        giayConLai = ((mocKetThuc - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
        if (giayConLai <= 0L) { ketThucHenGio(); return }
        hienThiDongHo()
        boDem = object : CountDownTimer(giayConLai * 1000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                giayConLai = ((mocKetThuc - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
                hienThiDongHo()
            }
            override fun onFinish() { ketThucHenGio() }
        }.start()
    }

    private fun ketThucHenGio() {
        boDem?.cancel()
        dangDem = false
        mocKetThuc = 0
        giayConLai = 0
        luuHenGio()
        hienThiDongHo()
        trangThaiGiongNoi.text = "⏰ Hết thời gian gợi ý! Hãy kiểm tra món đang nấu."
        noi("Đã hết giờ. Bạn hãy kiểm tra món ăn nhé. Đồng hồ không thay thế việc kiểm tra độ chín.")
        AlertDialog.Builder(this)
            .setTitle("⏰ Đã hết giờ!")
            .setMessage("Thời gian gợi ý đã hết. Hãy kiểm tra độ chín và an toàn của món trước khi chuyển bước.")
            .setPositiveButton("Đã hiểu", null)
            .show()
    }

    private fun batHenGio() {
        if (giayConLai <= 0) giayConLai = mon.cacBuoc[buocHienTai].soGiay.toLong()
        dangDem = true
        mocKetThuc = System.currentTimeMillis() + giayConLai * 1000
        luuHenGio()
        lamMoiHenGio()
    }

    private fun tamDungHenGio() {
        if (!dangDem) return
        giayConLai = ((mocKetThuc - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
        dangDem = false
        mocKetThuc = 0
        boDem?.cancel()
        luuHenGio()
        hienThiDongHo()
    }

    private fun dungHenGio() {
        boDem?.cancel()
        dangDem = false
        mocKetThuc = 0
        timerPrefs.edit()
            .remove("step_${mon.ma}").remove("remain_${mon.ma}")
            .remove("end_${mon.ma}").remove("running_${mon.ma}")
            .apply()
    }

    private fun batHoacTamDungHenGio() {
        if (dangDem) tamDungHenGio() else batHenGio()
    }

    private fun chonThoiGian() {
        val luaChon = arrayOf("Theo công thức (${mon.cacBuoc[buocHienTai].soGiay / 60} phút)",
            "1 phút", "3 phút", "5 phút", "10 phút", "15 phút", "30 phút")
        val giaTri = longArrayOf(mon.cacBuoc[buocHienTai].soGiay.toLong(), 60, 180, 300, 600, 900, 1800)
        AlertDialog.Builder(this)
            .setTitle("Chọn thời gian cho bước này")
            .setItems(luaChon) { _, viTri ->
                boDem?.cancel()
                dangDem = false
                mocKetThuc = 0
                giayConLai = giaTri[viTri]
                luuHenGio()
                hienThiDongHo()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    /** Khi được gọi bằng giọng nói, AI tự nhận câu hỏi và có thể đọc câu trả lời. */
    private fun moHoiTroLyAI(cauHoiBanDau: String = "", tuDongHoi: Boolean = false, docCauTraLoi: Boolean = false) {
        val khung = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(6), dp(18), dp(12))
        }
        val thongTin = TextView(this).apply {
            text = "✦ ${mon.ten}\nBước ${buocHienTai + 1}/${mon.cacBuoc.size}: ${mon.cacBuoc[buocHienTai].tieuDe}"
            setTextColor(Color.parseColor("#5B4031"))
            textSize = 14f
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = getDrawable(R.drawable.bg_nauan_soft)
        }
        khung.addView(thongTin)

        val cauHoi = EditText(this).apply {
            hint = "Ví dụ: Cá kho bị mặn thì làm sao?"
            setText(cauHoiBanDau)
            textSize = 14f
            minLines = 2
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = getDrawable(R.drawable.bg_nauan_outline)
        }
        khung.addView(cauHoi, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        val thongBao = TextView(this).apply {
            text = "Gemini sẽ nhận tên món, nguyên liệu và bước đang thực hiện."
            textSize = 12f
            setTextColor(Color.parseColor("#8B7262"))
        }
        khung.addView(thongBao, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val dangTai = ProgressBar(this).apply { visibility = View.GONE }
        khung.addView(dangTai, LinearLayout.LayoutParams(dp(30), dp(30)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(10)
        })
        val ketQua = TextView(this).apply {
            text = NangCapGemini.lamSach(aiPrefs.getString("last_${mon.ma}", "Câu trả lời của Gemini sẽ hiện ở đây.").orEmpty())
            textSize = 14f
            setTextColor(Color.parseColor("#46352D"))
            setTextIsSelectable(true)
            setPadding(dp(12), dp(14), dp(12), dp(14))
            background = getDrawable(R.drawable.bg_nauan_soft)
        }
        khung.addView(ketQua, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        val nutLuu = Button(this).apply {
            text = "Lưu câu trả lời"
            isEnabled = false
            setAllCaps(false)
        }
        khung.addView(nutLuu)
        val cuon = ScrollView(this).apply { addView(khung) }
        val hop = AlertDialog.Builder(this)
            .setTitle("✦ Hỏi đầu bếp Gemini")
            .setView(cuon)
            .setPositiveButton("Hỏi Gemini", null)
            .setNegativeButton("Đóng", null)
            .create()
        var traLoiGanNhat = ""
        var tacVuAI: Job? = null
        hop.setOnDismissListener { tacVuAI?.cancel() }
        nutLuu.setOnClickListener {
            if (traLoiGanNhat.isNotBlank()) {
                aiPrefs.edit().putString("last_${mon.ma}", traLoiGanNhat).apply()
                Toast.makeText(this, "Đã lưu câu trả lời cho ${mon.ten}", Toast.LENGTH_SHORT).show()
            }
        }
        hop.setOnShowListener {
            val nutHoi = hop.getButton(AlertDialog.BUTTON_POSITIVE)
            nutHoi.setOnClickListener {
                val cau = cauHoi.text.toString().trim()
                if (cau.isBlank()) { cauHoi.error = "Bạn nhập hoặc nói câu hỏi trước nhé"; return@setOnClickListener }
                nutHoi.isEnabled = false
                nutLuu.isEnabled = false
                dangTai.visibility = View.VISIBLE
                thongBao.text = "Đang hỏi Gemini..."
                tacVuAI = aiScope.launch {
                    val batDau = SystemClock.elapsedRealtime()
                    Log.i("CookBookGemini", "NauAn: bat dau goi model cho cau hoi nau an")
                    try {
                        if (FirebaseApp.getApps(this@NauAnActivity).isEmpty()) {
                            throw IllegalStateException("Chưa cấu hình Firebase. Kiểm tra google-services.json.")
                        }
                        val buocLucHoi = buocHienTai
                        val daChon = DuLieuCaNhan.prefs(this@NauAnActivity, "cookbook_nguyenlieu")
                            .getStringSet("nguyenlieu_${mon.ma}", emptySet()).orEmpty()
                        val traLoi = TroLyNauAnAI.hoi(mon, buocLucHoi, nguyenLieuTrongBuoc(), cau,
                            lichSuAI.noiDung(), NangCapGemini.nguyenLieuDaChon(mon.nguyenLieu, daChon))
                        if (!hop.isShowing) return@launch
                        Log.i("CookBookGemini", "NauAn: thanh cong sau ${SystemClock.elapsedRealtime() - batDau} ms")
                        traLoiGanNhat = traLoi
                        ketQua.text = traLoi
                        lichSuAI.ghiNhan("Bước ${buocLucHoi + 1}: $cau", traLoi)
                        nutLuu.isEnabled = true
                        cauHoi.setText("")
                        thongBao.text = "Có thể hỏi tiếp hoặc lưu câu trả lời."
                        cuon.post { cuon.fullScroll(View.FOCUS_DOWN) }
                        if (docCauTraLoi) noi(traLoi.take(1500))
                    } catch (e: Exception) {
                        if (e is CancellationException && e !is TimeoutCancellationException) throw e
                        if (!hop.isShowing) return@launch
                        // Khong ghi noi dung hoi, email hay token vao Logcat.
                        Log.e("CookBookGemini", "NauAn: that bai sau ${SystemClock.elapsedRealtime() - batDau} ms; loai loi: ${e.javaClass.simpleName}", e)
                        ketQua.text = LoiGemini.giaiThich(e)
                        thongBao.text = "Bạn có thể thử lại."
                    } finally {
                        dangTai.visibility = View.GONE
                        nutHoi.isEnabled = true
                    }
                }
            }
            if (tuDongHoi && cauHoiBanDau.isNotBlank()) nutHoi.performClick()
        }
        hop.show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 320) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) ngheLenh()
            else Toast.makeText(this, "Cần quyền micro để điều khiển bằng giọng nói", Toast.LENGTH_LONG).show()
        }
    }

    private var dangHien = false
    override fun onResume() {
        dangHien = true
        super.onResume()
        if (::mon.isInitialized && ::dongHo.isInitialized && dangDem) lamMoiHenGio()
    }

    override fun onPause() {
        dangHien = false
        // Không phát thông báo khi app đang nền. Đồng hồ vẫn tính đúng khi quay lại.
        boDem?.cancel()
        tts?.stop()
        huyPhienNghe()
        if (::mon.isInitialized) luuHenGio()
        super.onPause()
    }

    override fun onDestroy() {
        boDem?.cancel()
        huyPhienNghe()
        tts?.close()
        aiScope.cancel()
        super.onDestroy()
    }
}

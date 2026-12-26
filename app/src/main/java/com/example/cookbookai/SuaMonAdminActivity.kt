package com.example.cookbookai

import android.app.Activity
import android.content.res.ColorStateList
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source

/** Biểu mẫu tạo và sửa món; mỗi dòng bước: Tên bước | Hướng dẫn | Số phút. */
class SuaMonAdminActivity : CookBookActivity() {
    private val loaiMon = LoaiMonCloud.danhSach().toMutableList()
    private lateinit var ten: EditText
    private lateinit var loai: Spinner
    private lateinit var moTa: EditText
    private lateinit var anhUrl: EditText
    private lateinit var nguyenLieu: EditText
    private lateinit var buoc: EditText
    private lateinit var thoiGian: EditText
    private lateinit var khauPhan: EditText
    private lateinit var doKho: Spinner
    private lateinit var noiBat: Switch
    private lateinit var luu: Button
    private var ma: String? = null
    private var coQuyen = false


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sua_mon_admin)
        ma = intent.getStringExtra("ma_mon_admin")
        ten = findViewById(R.id.edtTenMonAdmin)
        loai = findViewById(R.id.spinnerLoaiMonAdmin)
        moTa = findViewById(R.id.edtMoTaMonAdmin)
        anhUrl = findViewById(R.id.edtUrlAnhAdmin)
        nguyenLieu = findViewById(R.id.edtNguyenLieuAdmin)
        buoc = findViewById(R.id.edtCacBuocAdmin)
        luu = findViewById(R.id.btnLuuCongThucAdmin)
        thoiGian = findViewById(R.id.edtThoiGianPhutAdmin)
        khauPhan = findViewById(R.id.edtKhauPhanAdmin)
        doKho = findViewById(R.id.spinnerDoKhoAdmin)
        noiBat = findViewById(R.id.switchMonNoiBatAdmin)
        doKho.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Dễ", "Trung bình", "Khó"))
        thoiGian.setText("30")
        khauPhan.setText("2")
        val loaiAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, loaiMon)
        loai.adapter = loaiAdapter
        findViewById<View>(R.id.btnQuayLaiSuaMon).setOnClickListener { finish() }
        findViewById<View>(R.id.btnXemAnhAdmin).setOnClickListener { xemAnh() }
        luu.setOnClickListener { if (coQuyen) luuCongThuc() }
        luu.isEnabled = false
        findViewById<TextView>(R.id.tieuDeSuaMon).text =
            if (ma == null) "Thêm công thức mới" else "Sửa công thức món ăn"
        if (ma == null && savedInstanceState == null && intent.hasExtra("deXuat")) {
            ten.setText(intent.getStringExtra("tenMon"))
            nguyenLieu.setText(intent.getStringExtra("nguyenLieu"))
            intent.getStringExtra("theLoai")?.takeIf { it.isNotBlank() && it != "Khác" }?.let(::chonLoai)
        }
        ma?.let { maMon ->
            KhoMonAn.danhSachQuanTri.firstOrNull { it.ma == maMon }?.let { dienDuLieu(it) }
        }
        kiemTraAdmin()
    }

    private val capNhatLoai: () -> Unit = {
        val chon = loai.selectedItem?.toString()
        loaiMon.clear()
        loaiMon.addAll(LoaiMonCloud.danhSach())
        (loai.adapter as ArrayAdapter<*>).notifyDataSetChanged()
        if (chon != null && chon in loaiMon) chonLoai(chon)
        else if (chon != null && (ma != null || intent.hasExtra("deXuat"))) chonLoai(chon)
        else loai.setSelection(0)
    }

    override fun onResume() {
        super.onResume()
        LoaiMonCloud.dangKy(capNhatLoai)
        MonAnCloud.dangKy(capNhatLoai)
        capNhatLoai()
    }

    override fun onPause() {
        LoaiMonCloud.huyDangKy(capNhatLoai)
        MonAnCloud.huyDangKy(capNhatLoai)
        super.onPause()
    }

    private var banGoc: DocumentSnapshot? = null
    private var buocGoc = emptyList<BuocNau>()

    private fun kiemTraAdmin() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) { finish(); return }
        FirebaseFirestore.getInstance().collection("admins").document(uid).get(Source.SERVER)
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (FirebaseAuth.getInstance().currentUser?.uid != uid || doc.getString("role") != "admin") {
                    Toast.makeText(this, "Không có quyền Admin", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }
                coQuyen = true
                val idMon = ma
                if (idMon == null) {
                    luu.isEnabled = true
                } else {
                    // Đọc từ SERVER trước khi cho phép lưu; tránh ghi mất metadata món cũ.
                    FirebaseFirestore.getInstance().collection("mon_an")
                        .document(idMon).get(Source.SERVER)
                        .addOnSuccessListener { data ->
                            if (isFinishing || isDestroyed) return@addOnSuccessListener
                            banGoc = data
                            if (data.exists()) {
                                // Khi sửa, ưu tiên dữ liệu mới nhất từ Firestore, không lấy bản cũ trong RAM.
                                dienDuLieuTuFirestore(data)
                                (data.getLong("thoiGian") ?: data.getLong("thoiGianPhut"))?.toInt()?.takeIf { it in 1..1440 }
                                    ?.let { thoiGian.setText(it.toString()) }
                                data.getLong("khauPhan")?.toInt()?.takeIf { it in 1..100 }
                                    ?.let { khauPhan.setText(it.toString()) }
                                val kho = listOf("Dễ", "Trung bình", "Khó")
                                val index = kho.indexOf(data.getString("doKho"))
                                if (index >= 0) doKho.setSelection(index)
                                noiBat.isChecked = data.getBoolean("noiBat") == true
                            }
                            luu.isEnabled = true
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Chưa tải được thông tin món. Kiểm tra mạng rồi mở lại.", Toast.LENGTH_LONG).show()
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Không xác minh được quyền Admin, kiểm tra kết nối.", Toast.LENGTH_LONG).show()
            }
    }

    private fun dienDuLieu(mon: MonAn) {
        buocGoc = mon.cacBuoc
        ten.setText(mon.ten)
        chonLoai(mon.loai)
        moTa.setText(mon.moTa)
        anhUrl.setText(mon.anhUrl)
        nguyenLieu.setText(mon.nguyenLieu.joinToString("\n"))
        buoc.setText(mon.cacBuoc.joinToString("\n") {
            "${it.tieuDe} | ${it.huongDan} | ${(it.soGiay + 59) / 60}"
        })
        val meta = MonAnCloud.thongTin(mon)
        thoiGian.setText(meta.thoiGianPhut.toString())
        khauPhan.setText(meta.khauPhan.toString())
        doKho.setSelection(listOf("Dễ", "Trung bình", "Khó").indexOf(meta.doKho).coerceAtLeast(0))
        noiBat.isChecked = meta.noiBat
        xemAnh()
    }

    /** Đặt tên loại để xử lý được cả danh mục tải về chậm từ Firestore. */
    private fun chonLoai(tenLoai: String) {
        if (tenLoai !in loaiMon) {
            loaiMon.add(tenLoai)
            (loai.adapter as? ArrayAdapter<*>)?.notifyDataSetChanged()
        }
        val viTri = loaiMon.indexOf(tenLoai)
        if (viTri >= 0) loai.setSelection(viTri)
    }

    /** Đọc đủ tên, ảnh, nguyên liệu, bước và metadata trực tiếp từ máy chủ. */
    private fun dienDuLieuTuFirestore(doc: DocumentSnapshot) {
        doc.getString("ten")?.let { ten.setText(it) }
        doc.getString("loai")?.let { chonLoai(it) }
        doc.getString("moTa")?.let { moTa.setText(it) }
        doc.getString("anhUrl")?.let { anhUrl.setText(it) }
        val nguyenLieuMoi = (doc.get("nguyenLieu") as? List<*>)
            ?.mapNotNull { it as? String }
        if (nguyenLieuMoi != null) nguyenLieu.setText(nguyenLieuMoi.joinToString("\n"))
        val buocMoi = (doc.get("cacBuoc") as? List<*>)?.mapNotNull { item ->
            val row = item as? Map<*, *> ?: return@mapNotNull null
            val tieuDe = row["tieuDe"] as? String ?: return@mapNotNull null
            val huongDan = row["huongDan"] as? String ?: return@mapNotNull null
            BuocNau(tieuDe, huongDan, (row["soGiay"] as? Number)?.toInt() ?: 180)
        }
        if (buocMoi != null) {
            buocGoc = buocMoi
            buoc.setText(buocMoi.joinToString("\n") {
                "${it.tieuDe} | ${it.huongDan} | ${(it.soGiay + 59) / 60}"
            })
        }
        xemAnh()
    }

    private fun xemAnh() {
        val selectedLoai = loai.selectedItem?.toString() ?: "Món Kho"
        val mon = MonAn("", ten.text.toString(), selectedLoai, "",
            MonAnCloud.anhTheoLoai(selectedLoai), emptyList(), emptyList(), anhUrl.text.toString().trim())
        AnhMonOnline.hienThi(findViewById<ImageView>(R.id.anhPreviewAdmin), mon)
    }

    private fun luuCongThuc() {
        val tenMon = ten.text.toString().trim()
        val moTaMon = moTa.text.toString().trim()
        if (tenMon.isBlank()){
            ten.error = "Khong duoc de trong ten mon"
            ten.requestFocus()
            return
        }
        if(buoc.text .toString().isBlank()){
            buoc.error="Khong duoc de trong huong dan"
            buoc.requestFocus()
            return
        }
        val linkAnh = anhUrl.text.toString().trim()
        val phutNau = thoiGian.text.toString().trim().toIntOrNull()
        val soNguoi = khauPhan.text.toString().trim().toIntOrNull()
        if (phutNau == null || phutNau !in 1..1440) {
            thoiGian.error = "Nhập thời gian nấu từ 1 đến 1440 phút"; thoiGian.requestFocus(); return
        }
        if (soNguoi == null || soNguoi !in 1..100) {
            khauPhan.error = "Nhập khẩu phần từ 1 đến 100 người"; khauPhan.requestFocus(); return
        }
        val meta = ThongTinMonAdmin(phutNau, doKho.selectedItem.toString(), soNguoi, noiBat.isChecked)
        val dsNguyenLieu = nguyenLieu.text.toString().lines().map { it.trim() }.filter { it.isNotBlank() }
        val dsBuoc = mutableListOf<BuocNau>()
        if (tenMon.length !in 3..100) { ten.error = "Tên món từ 3 đến 100 ký tự"; return }
        if (moTaMon.length > 800) { moTa.error = "Mô tả tối đa 800 ký tự"; return }
        if (linkAnh.isNotEmpty() && (!linkAnh.startsWith("https://") || linkAnh.length > 1500)) {
            anhUrl.error = "Chỉ dùng đường dẫn ảnh HTTPS (tối đa 1500 ký tự)"; return
        }
        if (dsNguyenLieu.isEmpty() || dsNguyenLieu.size > 40 || dsNguyenLieu.any { it.length > 120 }) {
            nguyenLieu.error = "Nhập từ 1 đến 40 nguyên liệu, mỗi dòng tối đa 120 ký tự"; return
        }
        val dongBuoc = buoc.text.toString().lines().map { it.trim() }.filter { it.isNotBlank() }
        if (dongBuoc.isEmpty() || dongBuoc.size > 30) {
            buoc.error = "Nhập từ 1 đến 30 bước nấu"; return
        }
        for ((i, dong) in dongBuoc.withIndex()) {
            val parts = dong.split('|').map { it.trim() }
            val title = if (parts.size >= 2) parts[0] else "Bước ${i + 1}"
            val guide = if (parts.size >= 2) parts[1] else parts[0]
            val phut = if (parts.size < 3) 3 else parts[2].toIntOrNull() ?: 0
            if (title.isBlank() || guide.isBlank() || title.length > 100 || guide.length > 800 || phut !in 1..240) {
                buoc.error = "Sai bước ${i + 1}. Dạng: Tên bước | Nội dung | Số phút (1–240)"
                return
            }
            val goc = buocGoc.getOrNull(i)
            val giay = if (goc != null && goc.tieuDe == title && goc.huongDan == guide &&
                (goc.soGiay + 59) / 60 == phut) goc.soGiay else phut * 60
            dsBuoc.add(BuocNau(title, guide, giay))
        }
        val selectedLoai = loai.selectedItem?.toString() ?: loaiMon.first()
        val mon = MonAn(ma ?: "", tenMon, selectedLoai, moTaMon,
            MonAnCloud.anhTheoLoai(selectedLoai), dsNguyenLieu, dsBuoc, linkAnh)
        luu.isEnabled = false
        luu.text = "Đang lưu lên Firebase..."
        MonAnCloud.luuMon(ma, mon, meta, intent.getStringExtra("deXuat"), banGoc) { ok, msg ->
            if (isFinishing || isDestroyed) return@luuMon
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            luu.isEnabled = true
            luu.text = "Lưu công thức"
            if (ok) finish()
        }
    }
}

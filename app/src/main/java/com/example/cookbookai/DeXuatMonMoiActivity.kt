package com.example.cookbookai

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale

/** Người dùng đề xuất món mới; đề xuất gửi lên Firestore, chỉ Admin được duyệt. */
class DeXuatMonMoiActivity : CookBookActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var tenMon: EditText
    private lateinit var nguyenLieu: EditText
    private lateinit var lyDo: EditText
    private lateinit var loai: Spinner
    private lateinit var gui: Button
    private lateinit var dangNhap: Button
    private lateinit var quanLyAdmin: Button
    private lateinit var trangThai: TextView
    private lateinit var danhSach: LinearLayout
    private var cacLoai = (LoaiMonCloud.danhSach() + "Khác").distinct()
    private val capNhatLoai: () -> Unit = {
        val selected = loai.selectedItem
        cacLoai = (LoaiMonCloud.danhSach() + "Khác").distinct()
        loai.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cacLoai)
        loai.setSelection(cacLoai.indexOf(selected).coerceAtLeast(0))
    }

    private var lichSu: com.google.firebase.firestore.ListenerRegistration? = null
    override fun onPause() {
        lichSu?.remove()
        LoaiMonCloud.huyDangKy(capNhatLoai)
        MonAnCloud.huyDangKy(capNhatLoai)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_de_xuat_mon_moi)
        findViewById<View>(R.id.btnQuayLaiDeXuatMoi).setOnClickListener { finish() }
        tenMon = findViewById(R.id.edtTenMonYeuCau)
        nguyenLieu = findViewById(R.id.edtNguyenLieuYeuCau)
        lyDo = findViewById(R.id.edtLyDoYeuCau)
        loai = findViewById(R.id.spLoaiYeuCau)
        gui = findViewById(R.id.btnGuiYeuCauMon)
        dangNhap = findViewById(R.id.btnDangNhapDeXuatMoi)
        quanLyAdmin = findViewById(R.id.btnVaoDuyetMon)
        trangThai = findViewById(R.id.txtTaiKhoanDeXuat)
        danhSach = findViewById(R.id.dsDeXuatCuaToi)
        loai.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cacLoai)
        gui.setOnClickListener { guiYeuCau() }
        dangNhap.setOnClickListener { startActivity(Intent(this, TaiKhoanActivity::class.java)) }
        quanLyAdmin.setOnClickListener { startActivity(Intent(this, DuyetDeXuatActivity::class.java)) }
    }

    override fun onResume() {
        super.onResume()
        LoaiMonCloud.dangKy(capNhatLoai)
        MonAnCloud.dangKy(capNhatLoai)
        capNhatLoai()
        val user = auth.currentUser
        gui.isEnabled = user != null
        dangNhap.visibility = if (user == null) View.VISIBLE else View.GONE
        quanLyAdmin.visibility = View.GONE
        trangThai.text = if (user == null)
            "Bạn cần đăng nhập để gửi yêu cầu và theo dõi kết quả từ Admin."
        else "Đang gửi với tài khoản: ${user.email ?: "Đã đăng nhập"}"
        if (user == null) {
            danhSach.removeAllViews()
            themThongBao("Đăng nhập để xem những món bạn đã đề xuất.")
        } else {
            taiLichSu(user.uid)
            kiemTraAdmin(user.uid)
        }
    }

    private fun kiemTraAdmin(uid: String) {
        db.collection("admins").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!isFinishing && auth.currentUser?.uid == uid)
                    quanLyAdmin.visibility = if (doc.getString("role") == "admin") View.VISIBLE else View.GONE
            }
            .addOnFailureListener { quanLyAdmin.visibility = View.GONE }
    }

    private fun guiYeuCau() {
        val user = auth.currentUser ?: run {
            thongBao("Hãy đăng nhập trước khi gửi đề xuất.")
            return
        }
        val ten = tenMon.text.toString().trim()
        val nl = nguyenLieu.text.toString().trim()
        val ly = lyDo.text.toString().trim()
        if (ten.length !in 3..100) {
            tenMon.error = "Tên món cần từ 3 đến 100 ký tự"; tenMon.requestFocus(); return
        }
        if (nl.length > 500) {
            nguyenLieu.error = "Tối đa 500 ký tự"; return
        }
        if (ly.length !in 10..700) {
            lyDo.error = "Hãy ghi lý do từ 10 đến 700 ký tự"; lyDo.requestFocus(); return
        }
        val (nhom, ghiChu) = NhomDeXuat.tao(loai.selectedItem.toString(), ly)
        if (ghiChu.length > 700) {
            lyDo.error = "Với nhóm này, lý do tối đa ${700 - ghiChu.length + ly.length} ký tự"
            return
        }
        gui.isEnabled = false
        gui.text = "Đang gửi yêu cầu..."
        val duLieu = hashMapOf<String, Any>(
            "tenMon" to ten,
            "theLoai" to nhom,
            "nguyenLieu" to nl,
            "lyDo" to ghiChu,
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "trangThai" to "Cho duyet",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("de_xuat_mon_an").add(duLieu)
            .addOnSuccessListener {
                gui.isEnabled = true
                gui.text = "Gửi đề xuất đến Admin"
                tenMon.text.clear(); nguyenLieu.text.clear(); lyDo.text.clear()
                trangThai.text = "✓ Đã gửi yêu cầu. Admin có thể xem và duyệt trong hệ thống."
                thongBao("Gửi đề xuất thành công!")
            }.addOnFailureListener { loi ->
                gui.isEnabled = true
                gui.text = "Gửi đề xuất đến Admin"
                trangThai.text = "Chưa gửi được: ${loi.localizedMessage ?: "Kiểm tra Firestore và kết nối Internet"}"
            }
    }

    private fun taiLichSu(uid: String) {
        danhSach.removeAllViews()
        themThongBao("Đang tải đề xuất của bạn...")
        lichSu?.remove()
        lichSu = db.collection("de_xuat_mon_an").whereEqualTo("uid", uid)
            .addSnapshotListener { ketQua, loi ->
                if (isFinishing || auth.currentUser?.uid != uid) return@addSnapshotListener
                danhSach.removeAllViews()
                if (ketQua == null) {
                    themThongBao("Không tải được danh sách: ${loi?.localizedMessage}")
                    return@addSnapshotListener
                }
                val ds = ketQua.documents.sortedByDescending { it.getTimestamp("createdAt")?.seconds ?: 0 }
                if (ds.isEmpty()) themThongBao("Chưa có yêu cầu nào. Hãy đề xuất món bạn muốn CookBook AI bổ sung nhé!")
                ds.forEach { themTheYeuCau(it) }
            }
    }

    private fun themTheYeuCau(doc: DocumentSnapshot) {
        val khung = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(12), dp(15), dp(12))
            setBackgroundResource(R.drawable.bg_de_xuat_the)
        }
        danhSach.addView(khung, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        val ten = doc.getString("tenMon").orEmpty()
        val tt = doc.getString("trangThai") ?: "Cho duyet"
        val (nhan, mau) = mauTrangThai(tt)
        val ngay = doc.getTimestamp("createdAt")?.toDate()?.let {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(it)
        } ?: "Vừa gửi"
        val dong = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        khung.addView(dong)
        dong.addView(TextView(this).apply {
            text = ten
            setTextColor(Color.parseColor("#38271D")); textSize = 15f
            setTypeface(null, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        dong.addView(TextView(this).apply {
            text = nhan; setTextColor(mau); textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(7), dp(5), dp(7), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFF4EE")); cornerRadius = dp(8).toFloat()
            }
        })
        khung.addView(TextView(this).apply {
            text = "${doc.nhomDeXuat()}  •  $ngay"
            setTextColor(Color.parseColor("#938075")); textSize = 12f
            setPadding(0, dp(6), 0, 0)
        })
        khung.addView(TextView(this).apply {
            text = doc.getString("lyDo").orEmpty()
            setTextColor(Color.parseColor("#6C5347")); textSize = 12f
            setPadding(0, dp(7), 0, 0)
            maxLines = 3
        })
    }

    private fun mauTrangThai(tt: String): Pair<String, Int> = when (tt) {
        "Da duyet" -> "✓ Đã duyệt" to Color.parseColor("#238456")
        "Tu choi" -> "× Từ chối" to Color.parseColor("#B74438")
        else -> "◷ Chờ duyệt" to Color.parseColor("#AE6D1E")
    }

    private fun themThongBao(noiDung: String) {
        danhSach.addView(TextView(this).apply {
            text = noiDung
            textSize = 13f
            setTextColor(Color.parseColor("#85736A"))
            setPadding(dp(4), dp(10), dp(4), dp(12))
        })
    }
    private fun thongBao(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
}

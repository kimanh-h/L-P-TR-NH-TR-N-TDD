package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.widget.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*

internal fun Activity.xemMonAdmin(ma: String) {
    val mon = KhoMonAn.danhSachQuanTri.firstOrNull { it.ma == ma } ?: return
    val info = MonAnCloud.thongTin(mon)
    val hidden = MonAnCloud.daAn(ma)
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = AdminUi.dp(context, 18)
        setPadding(pad, pad, pad, pad)
    }
    fun line(value: String, header: Boolean = false): TextView {
        val label = AdminUi.text(this, value, if (header) 16f else 14f,
            if (header) "#A4422D" else "#493128", header)
        label.setPadding(0, AdminUi.dp(this, if (header) 14 else 6), 0, 0)
        panel.addView(label)
        return label
    }
    val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = mon.ten }
    panel.addView(image, LinearLayout.LayoutParams(-1, AdminUi.dp(this, 185)))
    AnhMonOnline.hienThi(image, mon)
    line("${mon.loai} · ${if (hidden) "Đã ẩn" else "Công khai"}", true)
    line("${info.thoiGianPhut} phút · ${info.khauPhan} người · ${info.doKho}" + if (info.noiBat) " · Nổi bật" else "")
    if (mon.moTa.isNotBlank()) line(mon.moTa)
    line("Nguyên liệu", true)
    mon.nguyenLieu.forEach { line("• $it") }
    mon.cacBuoc.forEachIndexed { i, step ->
        line("Bước ${i + 1} · ${step.tieuDe}", true)
        line("${step.huongDan}\n${step.soGiay / 60} phút ${step.soGiay % 60} giây")
    }
    val summary = line("Đang tải đánh giá…", true)
    val reviews = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    panel.addView(reviews)
    val dlg = AlertDialog.Builder(this).setTitle(mon.ten).setView(ScrollView(this).apply { addView(panel) })
        .setNegativeButton("Đóng", null)
        .setPositiveButton("Sửa") { _, _ ->
            startActivity(Intent(this, SuaMonAdminActivity::class.java).putExtra("ma_mon_admin", ma))
        }
    if (hidden && ma.matches(Regex("cloud_[a-zA-Z0-9]{20}")) && !KhoMonAn.laMonMau(ma)) {
        dlg.setNeutralButton("Xóa vĩnh viễn") { _, _ -> kiemTraXoa(mon) }
    }
    val dialog = dlg.show()
    val reg = FirebaseFirestore.getInstance().collection("danh_gia_cong_thuc").document(ma)
        .collection("nguoi_dung").addSnapshotListener { snap, _ ->
            if (!dialog.isShowing) return@addSnapshotListener
            reviews.removeAllViews()
            if (snap == null) {
                summary.text = "Không tải được đánh giá"
                return@addSnapshotListener
            }
            val scores = snap.documents.mapNotNull { (it.get("diem") as? Number)?.toInt() }.filter { it in 1..5 }
            summary.text = "${diemCongDong(scores)} · ${scores.size} đánh giá"
            snap.documents.forEach { d ->
                val score = (d.get("diem") as? Number)?.toInt() ?: return@forEach
                if (score in 1..5) reviews.addView(AdminUi.text(this,
                    "${d.getString("tenHienThi").orEmpty()} · $score/5\n${d.getString("nhanXet").orEmpty()}\n", 14f))
            }
        }
    dialog.setOnDismissListener { reg.remove() }
}

internal fun Activity.kiemTraXoa(mon: MonAn, db: FirebaseFirestore = FirebaseFirestore.getInstance(),
                                 auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    val uid = auth.currentUser?.uid ?: return
    fun coLichSu() = mon.ma in DuLieuCaNhan.prefs(this).getStringSet("history", emptySet()).orEmpty() ||
            DuLieuCaNhan.thoiGianXem(this, mon.ma) > 0 ||
            DuLieuCaNhan.prefs(this).getBoolean("completed_${mon.ma}", false)
    fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    val dish = db.collection("mon_an").document(mon.ma)
    val dishRead = dish.get(Source.SERVER)
    val reviewsRead = db.collection("danh_gia_cong_thuc").document(mon.ma)
        .collection("nguoi_dung").get(Source.SERVER)
    com.google.android.gms.tasks.Tasks.whenAll(dishRead, reviewsRead)
        .addOnSuccessListener(this) {
            val snapshot = reviewsRead.result
            val before = dishRead.result
            val version = before.getTimestamp("updatedAt")
            if (version == null || before.getBoolean("daXoa") != true ||
                before.getString("ten") != mon.ten || before.getString("loai") != mon.loai ||
                auth.currentUser?.uid != uid) {
                message("Món hoặc phiên đăng nhập đã thay đổi. Hãy mở lại chi tiết.")
                return@addOnSuccessListener
            }
            val saved = mon.ma in DuLieuCaNhan.yeuThich(this)
            val seen = coLichSu()
            val comments = snapshot.documents.count { !(it.get("nhanXet") as? String).isNullOrBlank() }
            val details = "Trên tài khoản và máy này, " +
                    "yêu thích ${if (saved) "có" else "không"}, lịch sử ${if (seen) "có" else "không"}. " +
                    "Không thể kiểm tra bộ nhớ riêng trên các máy khác."
            val dlg = AlertDialog.Builder(this).setTitle("Xóa vĩnh viễn ${mon.ten}?")
                .setNegativeButton("Hủy", null)
            val warning = if (snapshot.isEmpty) "Món sẽ bị xóa ngay và không thể khôi phục."
            else "Xóa món cùng ${snapshot.size()} đánh giá, trong đó có $comments bình luận? " +
                    "Không thể khôi phục món, điểm số hoặc bình luận sau khi xóa."
            dlg.setMessage("$warning\n\n$details")
                .setPositiveButton(if (snapshot.isEmpty) "Xóa vĩnh viễn" else "Xóa tất cả") { _, _ ->
                    if (auth.currentUser?.uid != uid || saved != (mon.ma in DuLieuCaNhan.yeuThich(this)) ||
                        seen != coLichSu()) {
                        message("Dữ liệu đã thay đổi. Hãy mở lại chi tiết.")
                        return@setPositiveButton
                    }
                    SparkAdmin.xoaMon(db, uid, mon.ma, mon.ten, version)
                        .addOnSuccessListener(this) {
                            val result = if (snapshot.isEmpty) "Đã xóa vĩnh viễn công thức."
                            else "Đã xóa món cùng ${snapshot.size()} đánh giá và $comments bình luận."
                            AlertDialog.Builder(this).setMessage(result)
                                .setPositiveButton("Đóng", null).show()
                        }.addOnFailureListener(this) { message(SparkAdmin.lyDo(it)) }
                }.show()
        }.addOnFailureListener(this) { message("Chưa kiểm tra được món và đánh giá. Không xóa món.") }
}

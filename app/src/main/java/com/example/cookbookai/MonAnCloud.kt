package com.example.cookbookai

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

/**
 * Một collection Firestore `mon_an` dùng để:
 *  - Thêm món mới (id: cloud_<Firestore Auto ID>)
 *  - Sửa món mẫu (document id trùng ma của món mẫu, ghi đè bản mẫu)
 *  - Ẩn/khôi phục (daXoa: true/false, không xóa vật lý)
 * Các màn hình người dùng vẫn dùng chung KhoMonAn.danhSach.
 */
/** Trường bổ sung cho trình biên tập Admin; món cũ được suy ra thời gian từ các bước nấu. */
data class ThongTinMonAdmin(
    val thoiGianPhut: Int = 0,
    val doKho: String = "Dễ",
    val khauPhan: Int = 2,
    val noiBat: Boolean = false
)

object MonAnCloud {
    private val db get() = FirebaseFirestore.getInstance()
    private var registration: ListenerRegistration? = null
    private val listeners = mutableSetOf<() -> Unit>()
    private var ghiDe = emptyMap<String, MonAn>()
    private var an = emptySet<String>()
    private var thongTin = emptyMap<String, ThongTinMonAdmin>()

    /** Dữ liệu cũ không có metadata: thời gian lấy từ các bước hiện có. */
    fun thongTin(mon: MonAn): ThongTinMonAdmin {
        val old = thongTin[mon.ma]
        val phut = (mon.cacBuoc.sumOf { it.soGiay }.coerceAtLeast(60) + 59) / 60
        val macDinh = if (mon.cacBuoc.size >= 5 || phut >= 45) "Trung bình" else "Dễ"
        return ThongTinMonAdmin(
            thoiGianPhut = old?.thoiGianPhut?.takeIf { it > 0 } ?: phut,
            doKho = old?.doKho ?: macDinh,
            khauPhan = old?.khauPhan ?: 2,
            noiBat = old?.noiBat == true
        )
    }

    /** Danh sách có cờ nổi bật; sẵn sàng cho phần Trang chủ đọc khi cần. */
    fun danhSachDanhDauNoiBat(): List<MonAn> = KhoMonAn.danhSach.filter { thongTin(it).noiBat }

    var loiGanNhat: String? = null
        private set

    fun batDau() {
        if (registration != null) return
        registration = db.collection("mon_an").addSnapshotListener { snapshot, error ->
            if (error != null) {
                registration = null
                loiGanNhat = error.localizedMessage
                Log.e("CookBookCloud", "Không đồng bộ được công thức", error)
                return@addSnapshotListener
            }
            loiGanNhat = null
            if (snapshot == null) return@addSnapshotListener
            val moi = linkedMapOf<String, MonAn>()
            val daAn = mutableSetOf<String>()
            val meta = linkedMapOf<String, ThongTinMonAdmin>()
            for (doc in snapshot.documents) {
                meta[doc.id] = ThongTinMonAdmin(
                    (doc.getLong("thoiGian") ?: doc.getLong("thoiGianPhut") ?: 0L).toInt().coerceIn(0, 1440),
                    doc.getString("doKho")?.takeIf { it in listOf("Dễ", "Trung bình", "Khó") } ?: "Dễ",
                    (doc.getLong("khauPhan") ?: 2L).toInt().coerceIn(1, 100),
                    doc.getBoolean("noiBat") == true
                )

                if (doc.getBoolean("daXoa") == true) daAn.add(doc.id)
                chuyenMon(doc)?.let { moi[doc.id] = it }
            }
            ghiDe = moi
            an = daAn
            thongTin = meta
            listeners.toList().forEach { cb ->
                try { cb() } catch (e: Exception) { Log.e("CookBookCloud", "UI listener", e) }
            }
        }
    }

    fun dangKy(callback: () -> Unit) { listeners.add(callback); batDau() }
    fun huyDangKy(callback: () -> Unit) { listeners.remove(callback) }
    fun daAn(ma: String): Boolean = ma in an

    fun ghepDanhSach(mau: List<MonAn>): List<MonAn> {
        val idsMau = mau.mapTo(hashSetOf()) { it.ma }
        val merged = mau.map { goc ->
            ghiDe[goc.ma]?.let { ghi ->
                if (ghi.anhUrl.isBlank()) ghi.copy(anh = goc.anh) else ghi
            } ?: goc
        } + ghiDe.values.filter { it.ma !in idsMau }
        // Giữ thứ tự tương đối, chỉ đưa các món Admin đánh dấu nổi bật lên đầu.
        // Màn hình Trang chủ hiện tại lấy sáu món đầu khi khởi tạo.
        return merged.sortedWith(compareByDescending<MonAn> { thongTin[it.ma]?.noiBat == true })
    }

    fun anhTheoLoai(loai: String): Int = when (loai) {
        "Món Gỏi" -> R.drawable.goi_muc
        "Món Kho" -> R.drawable.ca_kho
        "Món Chiên" -> R.drawable.tom_chien
        "Món Nướng" -> R.drawable.pizza_chao
        "Món Canh" -> R.drawable.canh_chua
        else -> R.drawable.bo_xao
    }

    private fun chuyenMon(doc: DocumentSnapshot): MonAn? {
        val ten = doc.getString("ten")?.trim().orEmpty()
        val loai = doc.getString("loai").orEmpty()
        if (ten.isBlank() || loai.isBlank()) return null
        val dsNguyenLieu = (doc.get("nguyenLieu") as? List<*>)
            ?.mapNotNull { it as? String } ?: emptyList()
        val dsBuoc = (doc.get("cacBuoc") as? List<*>)?.mapNotNull { row ->
            val m = row as? Map<*, *> ?: return@mapNotNull null
            val title = m["tieuDe"] as? String ?: return@mapNotNull null
            val desc = m["huongDan"] as? String ?: return@mapNotNull null
            BuocNau(title, desc, (m["soGiay"] as? Number)?.toInt()?.coerceIn(30, 14400) ?: 180)
        } ?: emptyList()
        if (dsBuoc.isEmpty()) return null
        return MonAn(doc.id, ten, loai, doc.getString("moTa").orEmpty(),
            anhTheoLoai(loai), dsNguyenLieu, dsBuoc, doc.getString("anhUrl").orEmpty())
    }

    internal fun truongBoSung(meta: ThongTinMonAdmin): Map<String, Any> = mapOf(
        "thoiGian" to meta.thoiGianPhut.coerceIn(1, 1440),
        "doKho" to meta.doKho,
        "khauPhan" to meta.khauPhan.coerceIn(1, 100),
        "noiBat" to meta.noiBat
    )

    fun luuMon(
        maHienTai: String?, mon: MonAn,
        metadata: ThongTinMonAdmin = ThongTinMonAdmin(),
        deXuat: String? = null,
        banGoc: DocumentSnapshot? = null,
        khiXong: (Boolean, String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) { khiXong(false, "Bạn chưa đăng nhập Admin"); return }
        val reference = if (maHienTai == null)
            db.collection("mon_an").document("cloud_${db.collection("mon_an").document().id}")
        else db.collection("mon_an").document(maHienTai)
        val data = mutableMapOf<String, Any>(
            "ten" to mon.ten,
            "loai" to mon.loai,
            "moTa" to mon.moTa,
            "anhUrl" to mon.anhUrl,
            "nguyenLieu" to mon.nguyenLieu,
            "cacBuoc" to mon.cacBuoc.map {
                mapOf("tieuDe" to it.tieuDe, "huongDan" to it.huongDan, "soGiay" to it.soGiay)
            },
            "updatedBy" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        data.putAll(truongBoSung(metadata))
        if (banGoc?.getString("loai") != mon.loai) {
            if (mon.loai !in LoaiMonCloud.macDinh) {
                val id = LoaiMonCloud.maCua(mon.loai)
                if (id == null) { khiXong(false, "Nhóm chưa tải, không tồn tại hoặc trùng tên. Hãy chọn lại."); return }
                data["loaiId"] = id
            } else if (banGoc?.contains("loaiId") == true) data["loaiId"] = FieldValue.delete()
        }
        if (maHienTai == null) {
            data["createdAt"] = FieldValue.serverTimestamp()
            data["daXoa"] = false
        } else if (banGoc?.exists() == false) data["daXoa"] = false
        // Update the destination version atomically to guard a concurrent group deletion.
        val category = (data["loaiId"] as? String)?.let { db.collection("the_loai").document(it) }
        val task = if (deXuat == null) db.runBatch { batch ->
            batch.set(reference, data, SetOptions.merge())
            if (category != null) batch.update(category, "updatedAt", FieldValue.serverTimestamp())
        }
        else {
            val request = db.collection("de_xuat_mon_an").document(deXuat)
            db.runTransaction { tx ->
                check(tx.get(request).getString("trangThai") == "Cho duyet") {
                    "Đề xuất đã được xử lý hoặc không còn tồn tại"
                }
                tx.set(reference, data)
                if (category != null) tx.update(category, "updatedAt", FieldValue.serverTimestamp())
                tx.update(request, mapOf("trangThai" to "Da duyet",
                    "updatedAt" to FieldValue.serverTimestamp()))
                null
            }
        }
        task
            .addOnSuccessListener { khiXong(true, "Đã lưu món ăn lên Firebase") }
            .addOnFailureListener { error ->
                val code = (error as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
                Log.w("CookBookCloud", "Lưu công thức thất bại: ${code ?: error.javaClass.simpleName}")
                val msg = if (code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                    "Firestore từ chối lưu công thức. Kiểm tra quyền Admin và các trường được phép ghi. Dữ liệu nhập vẫn còn trên màn hình."
                else error.localizedMessage ?: "Không lưu được Firestore"
                khiXong(false, msg)
            }
    }

    fun anHoacKhoiPhuc(mon: MonAn, anMon: Boolean, khiXong: (Boolean, String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) { khiXong(false, "Bạn chưa đăng nhập Admin"); return }
        val data: Map<String, Any> = mapOf(
            "ten" to mon.ten, "loai" to mon.loai, "moTa" to mon.moTa,
            "anhUrl" to mon.anhUrl, "nguyenLieu" to mon.nguyenLieu,
            "cacBuoc" to mon.cacBuoc.map {
                mapOf("tieuDe" to it.tieuDe, "huongDan" to it.huongDan, "soGiay" to it.soGiay)
            }, "daXoa" to anMon, "updatedBy" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val ref = db.collection("mon_an").document(mon.ma)
        // Chỉ tạo đủ công thức khi ẩn món mẫu lần đầu. Không ghi đè
        // công thức mà Admin khác vừa sửa bằng dữ liệu trong danh sách cũ.
        db.runTransaction { tx ->
            if (tx.get(ref).exists()) {
                tx.update(ref, mapOf("daXoa" to anMon, "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()))
            } else {
                check(KhoMonAn.laMonMau(mon.ma)) { "Không tìm thấy món trên máy chủ" }
                tx.set(ref, data)
            }
            null
        }
            .addOnSuccessListener {
                khiXong(true, if (anMon) "Đã ẩn món khỏi ứng dụng" else "Đã khôi phục món")
            }
            .addOnFailureListener { khiXong(false, it.localizedMessage ?: "Lỗi Firestore") }
    }
}

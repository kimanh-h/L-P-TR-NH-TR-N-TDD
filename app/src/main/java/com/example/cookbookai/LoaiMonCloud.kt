package com.example.cookbookai

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/** Danh mục Admin thêm trong Firestore được chia sẻ cho Trang chủ/Tìm kiếm/Thể loại. */
object LoaiMonCloud {
    internal val macDinh = listOf("Món Gỏi", "Món Kho", "Món Chiên", "Món Nướng", "Món Canh", "Món Xào")
    private var theoMa = emptyMap<String, String>()
    fun maCua(ten: String): String? = theoMa.entries.singleOrNull { it.value == ten }?.key
    private val theoDoi = mutableSetOf<() -> Unit>()
    private var dangNghe: ListenerRegistration? = null

    fun danhSach(): List<String> = (macDinh + theoMa.values +
        KhoMonAn.danhSach.map { it.loai }).filter { it.isNotBlank() }.distinct()

    fun dangKy(hienThi: () -> Unit) {
        theoDoi.add(hienThi)
        if (dangNghe != null) return
        dangNghe = FirebaseFirestore.getInstance().collection("the_loai")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    dangNghe = null
                    Log.w("CookBookLoai", "Không tải được danh mục từ Firestore", err)
                    return@addSnapshotListener
                }
                theoMa = snap?.documents.orEmpty().mapNotNull { doc ->
                    doc.getString("ten")?.trim()?.takeIf { it.length in 3..60 }?.let { doc.id to it }
                }.toMap()
                theoDoi.toList().forEach { it() }
            }
    }
    fun huyDangKy(hienThi: () -> Unit) { theoDoi.remove(hienThi) }
}

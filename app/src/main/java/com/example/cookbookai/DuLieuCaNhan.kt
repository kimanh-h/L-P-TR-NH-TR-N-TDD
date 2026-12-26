package com.example.cookbookai

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import java.text.Normalizer

/** Lưu dữ liệu demo trên thiết bị, dùng chung với Home/Thể loại/Tìm kiếm/Chi tiết. */
object DuLieuCaNhan {
    /** Dữ liệu riêng theo tài khoản. Không tự nhập dữ liệu cũ dùng chung để tránh lộ giữa UID. */
    fun prefs(c: Context, ten: String = "cookbook_home"): SharedPreferences {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: "khach"
        return c.getSharedPreferences("${ten}_$uid", Context.MODE_PRIVATE)
    }

    fun yeuThich(c: Context): Set<String> =
        (prefs(c).getStringSet("favorite", emptySet()) ?: emptySet()).toSet()

    fun daoYeuThich(c: Context, ma: String): Boolean {
        val moi = yeuThich(c).toMutableSet()
        val daThich = if (ma in moi) { moi.remove(ma); false } else { moi.add(ma); true }
        prefs(c).edit().putStringSet("favorite", moi).apply()
        return daThich
    }

    fun daXem(c: Context, ma: String) {
        val ds = (prefs(c).getStringSet("history", emptySet()) ?: emptySet()).toMutableSet()
        ds.add(ma)
        prefs(c).edit().putStringSet("history", ds)
            .putLong("view_time_$ma", System.currentTimeMillis()).apply()
    }

    fun batDauNau(c: Context, ma: String) {
        daXem(c, ma)
        prefs(c).edit().putLong("cook_time_$ma", System.currentTimeMillis()).apply()
    }

    fun hoanThanhNau(c: Context, ma: String) {
        daXem(c, ma)
        prefs(c).edit().putBoolean("completed_$ma", true)
            .putLong("cook_time_$ma", System.currentTimeMillis()).apply()
    }

    fun daHoanThanh(c: Context, ma: String): Boolean =
        prefs(c).getBoolean("completed_$ma", false)

    fun datHoanThanh(c: Context, ma: String, hoanThanh: Boolean) {
        if (hoanThanh) hoanThanhNau(c, ma)
        else prefs(c).edit().remove("completed_$ma").remove("cook_time_$ma").apply()
    }

    fun soDaXem(c: Context): Int =
        prefs(c).getStringSet("history", emptySet())?.size ?: 0

    fun danhSachLichSu(c: Context): List<MonAn> {
        val ds = prefs(c).getStringSet("history", emptySet()) ?: emptySet()
        return KhoMonAn.danhSach.filter { it.ma in ds }.sortedWith(
            compareByDescending<MonAn> {
                maxOf(prefs(c).getLong("view_time_${it.ma}", 0), prefs(c).getLong("cook_time_${it.ma}", 0))
            }.thenBy { it.ten }
        )
    }

    fun thoiGianXem(c: Context, ma: String): Long =
        maxOf(prefs(c).getLong("view_time_$ma", 0L), prefs(c).getLong("cook_time_$ma", 0L))

    fun trangThai(c: Context, ma: String): String = when {
        daHoanThanh(c, ma) -> "Đã nấu"
        prefs(c).getLong("cook_time_$ma", 0L) > 0L -> "Đang nấu"
        else -> "Đã xem"
    }

    fun xoaLichSu(c: Context, ma: String) {
        val ds = (prefs(c).getStringSet("history", emptySet()) ?: emptySet()).toMutableSet()
        ds.remove(ma)
        prefs(c).edit().putStringSet("history", ds).remove("view_time_$ma")
            .remove("cook_time_$ma").remove("completed_$ma").apply()
    }

    fun xoaTatCaLichSu(c: Context) {
        danhSachLichSu(c).forEach { xoaLichSu(c, it.ma) }
    }

    fun boDau(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
        .trim()
}

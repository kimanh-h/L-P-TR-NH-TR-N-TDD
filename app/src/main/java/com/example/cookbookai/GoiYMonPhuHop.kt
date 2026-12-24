package com.example.cookbookai

import java.text.Normalizer

/**
 * Bộ lọc OFFLINE ưu tiên nguyên liệu chính, tránh gợi ý sai vì trùng gia vị.
 * Chỉ trả về món thực sự nằm trong KhoMonAn; không tạo công thức mới.
 */
object GoiYMonPhuHop {
    data class KetQua(
        val mon: MonAn,
        val diem: Int,
        val soTrung: Int,
        val soNhap: Int,
        val ghiChu: String
    )

    private fun chuan(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace('đ', 'd')
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun tachNguyenLieu(s: String): List<String> = s.split(',', ';', '\n')
        .map(::chuan).filter { it.length >= 2 }.distinct()

    private fun coCum(noiDung: String, cum: String): Boolean {
        if (cum.isEmpty()) return false
        return Regex("(^| )${Regex.escape(cum)}($| )").containsMatchIn(noiDung)
    }

    private fun nhomDam(s: String): String? {
        val x = chuan(s)
        return when {
            coCum(x, "muc") -> "muc"
            coCum(x, "tom") -> "tom"
            coCum(x, "ga") -> "ga"
            coCum(x, "bo") && !s.lowercase().contains("bó") && !s.lowercase().contains("bơ") -> "bo"
            coCum(x, "heo") || coCum(x, "lon") || coCum(x, "suon") ||
                coCum(x, "ba chi") -> "heo"
            (coCum(x, "ca") && !coCum(x, "ca chua") && !coCum(x, "ca rot")) ||
                x.startsWith("ca ") && !x.startsWith("ca chua") && !x.startsWith("ca rot") -> "ca"
            else -> null
        }
    }

    /** Chỉ lấy đạm chính từ tên món hoặc hai nhóm nguyên liệu đầu tiên. */
    private fun damCuaMon(mon: MonAn): Set<String> {
        val nguon = listOf(mon.ten) + mon.nguyenLieu.take(2)
        return nguon.mapNotNull(::nhomDam).toSet()
    }

    /** Cá có tên loài cụ thể sẽ không bị xem như cá ngừ chỉ vì đều là "cá". */
    private fun loaiCaCuThe(s: String): String? {
        val x = chuan(s)
        return listOf("ca ngu", "ca bong", "ca sac", "ca loc", "ca thu", "ca hoi",
            "ca chep", "ca dieu hong", "ca basa", "ca basa", "ca ro", "ca tre")
            .firstOrNull { coCum(x, it) }
    }

    private fun trungNguyenLieu(nhap: String, danhSach: List<String>, mon: MonAn): Int {
        val nguon = danhSach.map(::chuan)
        val tu = when (nhap) {
            "thom", "dua", "dua thom", "trai thom" -> listOf("dua", "thom")
            "thit heo", "thit lon", "heo", "lon" -> listOf("heo", "lon", "ba chi", "suon")
            "tom" -> listOf("tom")
            "nghe", "bot nghe" -> listOf("nghe")
            else -> listOf(nhap)
        }
        if (nguon.any { dong -> tu.any { tuKhoa ->
            coCum(dong, tuKhoa) && !(tuKhoa == "sa" && coCum(dong, "sa te"))
        } }) return 3
        val damNhap = nhomDam(nhap)
        val damMon = damCuaMon(mon)
        if (damNhap != null && damNhap in damMon) {
            if (damNhap == "ca") {
                val caNhap = loaiCaCuThe(nhap)
                val caMon = loaiCaCuThe(mon.ten + " " + mon.nguyenLieu.take(2).joinToString(" "))
                if (caNhap != null && caMon != null && caNhap != caMon) return 0
            }
            // Ví dụ cá ngừ có thể dùng trong món ghi chung "cá" (cần điều chỉnh khi nấu).
            return 2
        }
        return 0
    }

    private fun laGiaVi(nhap: String) = nhap in setOf(
        "muoi", "tieu", "duong", "dau an", "gia vi", "nuoc mam", "bot ngot", "nuoc", "hanh", "toi"
    )

    fun tim(cauNhap: String, kho: List<MonAn> = KhoMonAn.danhSach): List<KetQua> {
        val cacTu = tachNguyenLieu(cauNhap)
        if (cacTu.isEmpty()) return emptyList()
        val damNguoiDung = cacTu.mapNotNull(::nhomDam).toSet()
        val itNhat = if (cacTu.size >= 2) 2 else 1
        return kho.mapNotNull { mon ->
            val damMon = damCuaMon(mon)
            if (damNguoiDung.isNotEmpty() && damMon.intersect(damNguoiDung).isEmpty()) {
                return@mapNotNull null
            }
            // Khi đã có loài cá cụ thể, không tự đánh đồng với loài cá cụ thể khác.
            if ("ca" in damNguoiDung) {
                val caNhap = cacTu.mapNotNull(::loaiCaCuThe).firstOrNull()
                val caMon = loaiCaCuThe(mon.ten + " " + mon.nguyenLieu.take(2).joinToString(" "))
                if (caNhap != null && caMon != null && caNhap != caMon) return@mapNotNull null
            }
            var soTrung = 0
            var diem = 0
            var coDam = false
            cacTu.forEach { nguyenLieu ->
                val muc = trungNguyenLieu(nguyenLieu, mon.nguyenLieu, mon)
                if (muc > 0) {
                    soTrung++
                    val laDam = nhomDam(nguyenLieu) != null
                    if (laDam) coDam = true
                    diem += when {
                        laDam && muc == 3 -> 12
                        laDam -> 8
                        laGiaVi(nguyenLieu) -> 1
                        else -> 4
                    }
                }
            }
            if (soTrung < itNhat || diem < 4) return@mapNotNull null
            // Nếu có nguyên liệu đạm chính, kết quả phải khớp nó, không chỉ trùng rau/gia vị.
            if (damNguoiDung.isNotEmpty() && !coDam) return@mapNotNull null
            val ghiChu = when {
                "ca" in damNguoiDung && cacTu.any { loaiCaCuThe(it) != null } &&
                    loaiCaCuThe(mon.ten + " " + mon.nguyenLieu.take(2).joinToString(" ")) == null ->
                        "Có thể điều chỉnh món cá với loại cá bạn có"
                soTrung == cacTu.size -> "Khớp toàn bộ nguyên liệu đã nhập"
                else -> "Ưu tiên nguyên liệu chính; có thể cần thêm nguyên liệu"
            }
            KetQua(mon, diem, soTrung, cacTu.size, ghiChu)
        }.sortedWith(compareByDescending<KetQua> { it.soTrung }
            .thenByDescending { it.diem }.thenBy { it.mon.ten }).take(6)
    }
}

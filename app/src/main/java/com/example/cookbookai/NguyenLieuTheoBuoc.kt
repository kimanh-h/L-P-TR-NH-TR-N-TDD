package com.example.cookbookai

import java.text.Normalizer
import java.util.Locale

private val luongDau = Regex("""^\d+(?:[.,/]\d+)?\s*(?:(?:kg|mg|g|ml|l|qua|cu|tep|cai|muong|thia|chen|goi)\b\s*)?""")
private val luongSau = Regex("""\s+\d.*$""")
private val dauTiengViet = Regex("\\p{M}+")
private val kyTuPhanCach = Regex("[^a-z0-9]+")

private fun chuanHoa(text: String) =
    Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(dauTiengViet, "").replace('đ', 'd').trim()

private fun cumTu(text: String) = text.replace(kyTuPhanCach, " ").trim()

/** Dùng tên nguyên liệu để đối chiếu, giữ nguyên định lượng của công thức khi hiển thị. */
internal fun nguyenLieuTheoHuongDan(nguyenLieu: List<String>, huongDan: String): List<String> {
    val buoc = " " + cumTu(chuanHoa(huongDan)) + " "
    return nguyenLieu.filter { dong ->
        val ten = cumTu(chuanHoa(dong.substringBefore(':'))
            .replace(luongDau, "").replace(luongSau, ""))
        ten.isNotEmpty() && " $ten " in buoc
    }
}

package com.example.cookbookai

// Nhận lệnh đã bỏ dấu từ cả hai phương thức nhận dạng giọng nói.
internal fun soGiayHenGio(lenh: String): Long? {
    val so = listOf("khong", "mot", "hai", "ba", "bon", "nam", "sau", "bay", "tam", "chin", "muoi")
    val chuSo = so.joinToString("|") + "|lam|tu"
    val mau = Regex("""\b(\d+|(?:(?:$chuSo)\s+)?muoi(?:\s+(?:$chuSo))?|$chuSo)\s*(phut|giay)\b""")
    var tong = 0L
    for (match in mau.findAll(lenh)) {
        val (chu, donVi) = match.destructured
        val tu = chu.split(Regex("""\s+"""))
        val hangChuc = tu.indexOf("muoi")
        val chuc = when (hangChuc) {
            1 -> so.indexOf(tu.first()) * 10
            0 -> 10
            else -> 0
        }
        val le = when (tu.last()) {
            "tu" -> 4
            "lam" -> 5
            "muoi" -> 0
            else -> so.indexOf(tu.last())
        }
        val n = chu.toLongOrNull() ?: (chuc + le).toLong()
        if (n !in 0L..7200L) return null
        tong += if (donVi == "phut") n * 60 else n
    }
    return tong.takeIf { it in 1L..7200L }
}

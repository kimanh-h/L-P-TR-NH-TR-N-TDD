package com.example.cookbookai

import org.junit.Assert.assertEquals
import org.junit.Test

class NguyenLieuTheoBuocTest {
    @Test fun nhanRaDinhLuongDauVaCuoi() {
        val ds = listOf("300 g cà chua", "2 quả trứng", "Cá: 500 g", "Hành lá 20 g")
        assertEquals(ds, nguyenLieuTheoHuongDan(ds, "Cắt cà chua, rửa cá. Thêm trứng và hành lá."))
    }

    @Test fun doiChieuCaCumTu() {
        val ds = listOf("Cà chua", "1/2 kg cải chua", "Cá")
        assertEquals(listOf(ds[1]), nguyenLieuTheoHuongDan(ds, "Rửa cải chua, để ráo."))
        assertEquals(emptyList<String>(), nguyenLieuTheoHuongDan(ds, "Cắt dưa leo."))
    }
}

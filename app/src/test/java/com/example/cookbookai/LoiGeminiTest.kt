package com.example.cookbookai

import java.net.UnknownHostException
import org.junit.Assert.*
import org.junit.Test

class LoiGeminiTest {
    @Test fun nhanRaLoiAppCheckTrongNguyenNhanLongNhau() {
        val error = IllegalStateException("503", IllegalStateException("INVALID_ATTESTATION"))
        assertEquals(LoiGemini.Loai.APP_CHECK, LoiGemini.phanLoai(error))
        assertFalse(NangCapGemini.coTheThuLai(error))
    }

    @Test fun phanBietQuyenQuotaVaMatMang() {
        assertEquals(LoiGemini.Loai.QUYEN, LoiGemini.phanLoai(Exception("PERMISSION_DENIED")))
        assertEquals(LoiGemini.Loai.HET_LUOT, LoiGemini.phanLoai(Exception("RESOURCE_EXHAUSTED")))
        assertFalse(NangCapGemini.coTheThuLai(Exception("RESOURCE_EXHAUSTED")))
        assertEquals(LoiGemini.Loai.MANG, LoiGemini.phanLoai(UnknownHostException()))
        assertTrue(NangCapGemini.coTheThuLai(UnknownHostException()))
    }
}

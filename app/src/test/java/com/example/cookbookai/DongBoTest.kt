package com.example.cookbookai

import org.junit.Assert.*
import org.junit.Test

class DongBoTest {
    @Test fun truongCongThucTheoRules() {
        val data = MonAnCloud.truongBoSung(ThongTinMonAdmin(7, "Trung bình", 3, true))
        assertEquals(mapOf("thoiGian" to 7, "doKho" to "Trung bình", "khauPhan" to 3, "noiBat" to true), data)
        assertEquals(100, MonAnCloud.truongBoSung(ThongTinMonAdmin(khauPhan = 100))["khauPhan"])
    }

    @Test fun nhomMoRong() {
        val (loai, lyDo) = NhomDeXuat.tao("Món hấp", "Đề xuất món hấp")
        assertEquals("Khác", loai)
        assertEquals("Món hấp", NhomDeXuat.ten(loai, lyDo))
        assertEquals("Món Gỏi" to "Lý do", NhomDeXuat.tao("Món Gỏi","Lý do"))
    }

    @Test fun henGioBangGiongNoi() {
        assertEquals(90L, soGiayHenGio("hen gio 1 phut 30 giay"))
        assertEquals(90L, soGiayHenGio("hen gio mot phut ba muoi giay"))
        assertEquals(300L, soGiayHenGio("hen gio nam phut"))
        assertNull(soGiayHenGio("hen gio 0 giay"))
        assertNull(soGiayHenGio("hen gio 121 phut"))
    }

    @Test fun trungBinhChiTinhDiemHopLe() {
        assertEquals("★ 3.5", diemCongDong(listOf(0, 2, 5, 6)))
        assertEquals("★ —", diemCongDong(emptyList()))
        assertEquals("★ —", diemCongDong(listOf(-1, 9)))
    }

    @Test fun trangThaiPhanHoi() {
        assertEquals("Chờ xử lý", nhanPhanHoi(null))
        assertEquals("Chờ xử lý", nhanPhanHoi("Moi"))
        assertEquals("Đã xử lý", nhanPhanHoi("Da xu ly"))
        assertEquals("Đã ẩn", nhanPhanHoi("An"))
    }

    @Test fun khongThayTheMonBiThieu() {
        assertNull(KhoMonAn.tim("khong_ton_tai"))
        assertNull(KhoMonAn.tim(null))
    }

    @Test fun congThucMau() {
        val ds = KhoMonAn.danhSach
        assertTrue(ds.isNotEmpty())
        assertEquals(ds.size, ds.distinctBy { it.ma }.size)
        ds.forEach {
            assertTrue(it.nguyenLieu.isNotEmpty() && it.cacBuoc.isNotEmpty())
            assertTrue(it.loai in LoaiMonCloud.danhSach())
            assertTrue(MonAnCloud.thongTin(it).khauPhan in 1..30)
            assertEquals(it, KhoMonAn.tim(it.ma))
        }
    }
}

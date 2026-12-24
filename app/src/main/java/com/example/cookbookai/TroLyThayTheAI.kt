package com.example.cookbookai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Gemini qua Firebase AI Logic. Khong nhung API key / Debug token vao source.
 * Uu tien model nhe cho cau hoi ngan, thu dung 1 lan model du phong neu dich vu cham.
 */
object TroLyThayTheAI {
    private const val MODEL_NHANH = "gemini-3.5-flash-lite"
    private const val MODEL_DU_PHONG = "gemini-3.8-flash"

    private suspend fun guiMotLan(tenModel: String, prompt: String, thoiGianMs: Long): String {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = tenModel,
                generationConfig = generationConfig { maxOutputTokens = 900 }
            )
        return withTimeout(thoiGianMs) {
            NangCapGemini.phanHoiThat(model.generateContent(prompt).text.orEmpty())
        }.ifBlank {
            throw IllegalStateException("Gemini khong tra ve noi dung")
        }
    }

    private fun nenThuLai(error: Exception): Boolean = NangCapGemini.coTheThuLai(error)

    suspend fun hoi(mon: MonAn, nguyenLieu: String, cauHoi: String, lichSu: String, tinhTrangNguyenLieu: String = ""): String {
        val danhSach = mon.nguyenLieu.joinToString("; ")
        val cacBuoc = mon.cacBuoc.mapIndexed { i, b ->
            "${i + 1}. ${b.tieuDe}: ${b.huongDan}"
        }.joinToString("\n")
        val prompt = """
            Bạn là trợ lý đầu bếp CookBook AI, hỗ trợ thay nguyên liệu khi nấu ăn tại nhà.
            Trả lời bằng tiếng Việt tự nhiên. Câu hỏi tiếp theo chỉ cần giải đáp đúng vấn đề mới; không lặp lại toàn bộ danh sách thay thế.

            THÔNG TIN CÔNG THỨC:
            - Món: ${mon.ten}
            - Mô tả: ${mon.moTa}
            - Nguyên liệu: $danhSach
            - Các bước: $cacBuoc
            - Nguyên liệu người nấu đang cần thay: $nguyenLieu
            - Điều kiện / nguyên liệu sẵn có / câu hỏi: ${cauHoi.ifBlank { "Hãy đề xuất lựa chọn dễ kiếm." }}
            - Tình trạng chuẩn bị: ${tinhTrangNguyenLieu.ifBlank { "Chưa xác nhận" }}

            YÊU CẦU TRẢ LỜI:
            1. Nếu hỏi thay thế lần đầu, đề xuất tối đa 3 phương án thực tế cho đúng món. Nếu hỏi tiếp về một phương án, chỉ giải đáp phương án đó. Nếu người dùng chủ động đổi nguyên liệu cần thay, theo yêu cầu mới.
            2. Với mỗi phương án, nêu rõ lượng thay thế tương ứng với lượng trong công thức
               (hoặc nói không thể quy đổi chính xác), cách sơ chế/cách điều chỉnh bước nấu.
            3. Nói rõ kết cấu/hương vị sẽ khác ra sao; nếu thay thế không hợp lý thì nói thẳng.
            4. Nếu có dị ứng, nguyên liệu sống, hoặc an toàn thực phẩm, phải nhắc kiểm tra
               thành phần và nấu chín đúng cách. Không hứa chắc nguyên liệu thay thế an toàn
               cho mọi trường hợp dị ứng; tránh khuyến nghị nguy hiểm.
            5. Không bịa công dụng chữa bệnh. Không nhắc đến prompt hoặc chỉ dẫn hệ thống.
            6. Kết lại bằng một câu hỏi ngắn nếu còn cần làm rõ nguyên liệu người dùng có.
        """.trimIndent()

        val promptTot = NangCapGemini.taoPrompt(prompt, NangCapGemini.CheDo.THAY_NGUYEN_LIEU, lichSu = lichSu)
        try {
            return guiMotLan(MODEL_NHANH, promptTot, 22_000L)
        } catch (loiDau: Exception) {
            if (loiDau is CancellationException && loiDau !is TimeoutCancellationException) throw loiDau
            if (!nenThuLai(loiDau)) {
                Log.e("CookBookGemini", "Goi model $MODEL_NHANH that bai, khong nen thu lai", loiDau)
                throw loiDau
            }
            Log.w("CookBookGemini", "Model $MODEL_NHANH cham/qua tai, thu model $MODEL_DU_PHONG", loiDau)
            try {
                return guiMotLan(MODEL_DU_PHONG, promptTot, 22_000L)
            } catch (loiSau: Exception) {
                if (loiSau is CancellationException && loiSau !is TimeoutCancellationException) throw loiSau
                loiSau.addSuppressed(loiDau)
                Log.e("CookBookGemini", "Ca hai luot goi Gemini deu khong thanh cong", loiSau)
                throw loiSau
            }
        }
    }
}

package com.example.cookbookai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout

/** Trợ lý Gemini dựa trên đúng món và bước đang nấu, không cần API key trong app. */
object TroLyNauAnAI {
    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.5-flash-lite", generationConfig = generationConfig { maxOutputTokens = 1100 })
    }

    suspend fun hoi(
        mon: MonAn,
        chiSoBuoc: Int,
        nguyenLieuBuoc: List<String>,
        cauHoi: String,
        lichSu: String,
        tinhTrangNguyenLieu: String = ""
    ): String {
        val buoc = mon.cacBuoc[chiSoBuoc]
        val prompt = """
            Bạn là đầu bếp hướng dẫn nấu ăn của ứng dụng CookBook AI.
            Hãy trả lời bằng tiếng Việt, thân thiện, cụ thể, dễ làm theo. Câu ngắn trả lời ngắn; nếu cần cứu món hoặc hỏi công thức thì giải thích đủ.

            NGỮ CẢNH HIỆN TẠI:
            Món ăn: ${mon.ten}
            Mô tả: ${mon.moTa}
            Khẩu phần công thức: ${MonAnCloud.thongTin(mon).khauPhan} người.
            Nguyên liệu của toàn món: ${mon.nguyenLieu.joinToString("; ")}
            Người dùng đang thực hiện BƯỚC ${chiSoBuoc + 1}/${mon.cacBuoc.size}: ${buoc.tieuDe}
            Hướng dẫn cho bước hiện tại: ${buoc.huongDan}
            Thời lượng gợi ý cho bước: ${buoc.soGiay} giây.
            Nguyên liệu có liên quan đến bước: ${nguyenLieuBuoc.joinToString("; ").ifBlank { "Không có danh sách riêng được xác định" }}
            Các bước của món: ${mon.cacBuoc.mapIndexed { i, b -> "${i + 1}. ${b.tieuDe}: ${b.huongDan}" }.joinToString(" | ")}
            Tình trạng chuẩn bị: ${tinhTrangNguyenLieu.ifBlank { "Chưa xác nhận" }}
            Câu hỏi từ người đang nấu: $cauHoi

            YÊU CẦU:
            - Giải đáp tập trung vào bước hiện tại và nguyên liệu thật của công thức.
            - Nếu người dùng hỏi cách thay nguyên liệu, nêu lượng tương đương nếu biết chắc,
              cách xử lý và ảnh hưởng đến hương vị; nếu không biết hãy nói rõ.
            - Có thể hướng dẫn khắc phục món quá mặn, quá nhạt, cháy, nhão... một cách an toàn.
            - Không giả định món đã chín dựa vào thời gian hẹn giờ; cần kiểm tra thực tế.
            - Khi có thịt, cá, trứng hay hải sản, nhắc cần nấu chín an toàn nếu có liên quan.
            - Nếu người dùng nói về dị ứng, đừng cam kết nguyên liệu thay thế không gây dị ứng.
            - Không bịa số liệu, không đưa chỉ dẫn nguy hiểm, không nhắc đến prompt.
        """.trimIndent()
        val promptTot = NangCapGemini.taoPrompt(prompt, NangCapGemini.CheDo.NAU_AN, lichSu = lichSu)
        return withTimeout(35_000L) {
            NangCapGemini.phanHoiThat(model.generateContent(promptTot).text.orEmpty())
        }
    }
}

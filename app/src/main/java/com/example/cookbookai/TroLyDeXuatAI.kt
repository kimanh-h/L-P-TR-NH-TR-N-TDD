package com.example.cookbookai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/**
 * Thu model nhe truoc, fallback sang model Flash-Lite khac neu model dang qua tai.
 * Khong tu nhan loi cua dich vu la loi cau hinh Firebase.
 */
object TroLyDeXuatAI {
    private val ai by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }
    private val modelNhanh by lazy {
        ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig { maxOutputTokens = 900 }
        )
    }
    private val modelDuPhong by lazy {
        ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig { maxOutputTokens = 900 }
        )
    }

    private fun tamThoi(e: Exception): Boolean = NangCapGemini.coTheThuLai(e)

    suspend fun tuVan(
        nguyenLieu: String,
        danhSachMon: List<MonAn>,
        monBienTau: GoiYMonBienTau.GoiY? = null
    ): String {
        val ds = danhSachMon.take(3).joinToString("\n") { mon ->
            "- ${mon.ten}: ${mon.nguyenLieu.take(5).joinToString(", ")}"
        }.ifBlank { "Chua co cong thuc trung khop trong kho app." }
        val bienTau = monBienTau?.let {
            "Mon co the bien tau (KHONG co san trong app): ${it.tenMon}. ${it.giaiThich}"
        }.orEmpty()
        val prompt = """
            Bạn là đầu bếp CookBook AI. Trả lời tiếng Việt, rõ ràng, ngắn gọn.
            Nguyên liệu người dùng ĐANG CÓ: ${nguyenLieu.take(350)}
            Công thức thực sự có trong app:
            $ds
            $bienTau
            Hãy ưu tiên nguyên liệu chính. Phân biệt rõ món CÓ trong app và món BIẾN TẤU.
            Đề xuất một món phù hợp nhất, nói ngắn gọn nên dùng nguyên liệu nào, thiếu gì,
            và mẹo xử lý củ cứng, thịt sống an toàn. Không khẳng định người dùng có
            gia vị mà họ chưa nêu. Không tự tạo món rồi nói nó có trong app.
        """.trimIndent()

        val promptTot = NangCapGemini.taoPrompt(prompt, NangCapGemini.CheDo.GOI_Y_MON)
        val models = listOf(modelNhanh, modelDuPhong)
        for ((i, model) in models.withIndex()) {
            try {
                val traLoi = withTimeout(22_000L) {
                    NangCapGemini.lamSach(model.generateContent(promptTot).text.orEmpty())
                }
                if (traLoi.isNotBlank()) return traLoi
                if (i == models.lastIndex) break
            } catch (e: Exception) {
                // Nguoi dung thoat man hinh thi phai dung request ngay.
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                if (!tamThoi(e)) throw e  // Sai App Check, 403, 404... khong thu lai vo ich.
                if (i < models.lastIndex) delay(650L)
            }
        }
        val offline = monBienTau?.let {
            "\n\nGợi ý dự phòng từ dữ liệu trên máy (không phải phản hồi Gemini):\n" +
                "${it.tenMon}: ${it.giaiThich}"
        } ?: "\n\nBạn vẫn có thể chọn công thức phù hợp trong danh sách phía dưới."
        return "Gemini đang quá tải hoặc chưa kịp phản hồi. App đã thử model dự phòng." +
            offline + "\n\nBạn có thể thử hỏi lại sau."
    }
}

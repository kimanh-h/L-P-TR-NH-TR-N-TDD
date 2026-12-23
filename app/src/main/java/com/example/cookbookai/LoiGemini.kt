
package com.example.cookbookai

object LoiGemini {
    fun giaiThich(error: Throwable): String {
        val details = generateSequence(error) { it.cause }
            .take(5)
            .joinToString(" ") { it.message.orEmpty() }
            .lowercase()

        return when {
            "app check" in details ||
                    "appcheck" in details ||
                    "token is invalid" in details ||
                    "invalid attestation" in details ->
                "Ứng dụng chưa xác thực được thiết bị.\n\n" +
                        "Hãy kiểm tra kết nối Internet, cập nhật " +
                        "Google Play Services và sử dụng bản CookBookAI " +
                        "Release chính thức.\n\n" +
                        "Nếu vẫn gặp lỗi, vui lòng liên hệ quản trị viên."

            "429" in details ||
                    "quota" in details ||
                    "resource exhausted" in details ->
                "Gemini đã đạt giới hạn lượt gọi. Hãy thử lại sau."

            "404" in details ||
                    "model not found" in details ->
                "Dịch vụ AI hiện không khả dụng. Vui lòng thử lại sau."

            "403" in details ||
                    "permission denied" in details ->
                "Dịch vụ AI từ chối truy cập. Vui lòng liên hệ quản trị viên."

            "503" in details ||
                    "overload" in details ||
                    "high demand" in details ->
                "Gemini đang quá tải. Bạn có thể thử lại sau."

            "timeout" in details ||
                    "timed out" in details ||
                    "deadline" in details ->
                "Gemini phản hồi quá lâu. Hãy kiểm tra Internet và thử lại."

            else ->
                "Chưa kết nối được Gemini. Vui lòng thử lại sau."
        }
    }
}

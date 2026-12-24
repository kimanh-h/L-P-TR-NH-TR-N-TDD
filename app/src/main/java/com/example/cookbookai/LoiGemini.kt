
package com.example.cookbookai

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import kotlinx.coroutines.TimeoutCancellationException

object LoiGemini {
    internal enum class Loai { APP_CHECK, HET_LUOT, KHONG_CO_MODEL, QUYEN, YEU_CAU, QUA_TAI, HET_GIO, MANG, KHAC }

    internal fun phanLoai(error: Throwable): Loai {
        val causes = generateSequence(error) { it.cause }.take(6).toList()
        val details = causes.joinToString(" ") { it.message.orEmpty() }
            .lowercase(Locale.ROOT).replace(Regex("[_-]+"), " ")
        fun coMotTrong(vararg terms: String) = terms.any { it in details }
        fun ma(code: Int) = Regex("(?<![0-9])$code(?![0-9])").containsMatchIn(details)

        return when {
            coMotTrong("app check", "appcheck", "token is invalid", "invalid attestation") -> Loai.APP_CHECK
            ma(429) || coMotTrong("quota", "resource exhausted") -> Loai.HET_LUOT
            ma(404) || coMotTrong("model not found") -> Loai.KHONG_CO_MODEL
            ma(401) || ma(403) || coMotTrong("permission denied", "unauthenticated") -> Loai.QUYEN
            ma(400) || coMotTrong("invalid argument") -> Loai.YEU_CAU
            causes.any { it is SocketTimeoutException || it is TimeoutCancellationException } ||
                coMotTrong("timeout", "timed out", "deadline") -> Loai.HET_GIO
            causes.any { it is UnknownHostException || it is ConnectException } ||
                coMotTrong("unable to resolve host", "connection reset") -> Loai.MANG
            ma(502) || ma(503) || ma(504) ||
                coMotTrong("overload", "high demand", "unavailable", "temporarily") -> Loai.QUA_TAI
            else -> Loai.KHAC
        }
    }

    fun giaiThich(error: Throwable): String =
        when (phanLoai(error)) {
            Loai.APP_CHECK ->
                "Ứng dụng chưa xác thực được thiết bị.\n\n" +
                        "Hãy kiểm tra kết nối Internet, cập nhật " +
                        "Google Play Services và sử dụng bản CookBookAI " +
                        "Release chính thức.\n\n" +
                        "Nếu vẫn gặp lỗi, vui lòng liên hệ quản trị viên."

            Loai.HET_LUOT ->
                "Gemini đã đạt giới hạn lượt gọi. Hãy thử lại sau."

            Loai.KHONG_CO_MODEL ->
                "Dịch vụ AI hiện không khả dụng. Vui lòng thử lại sau."

            Loai.QUYEN ->
                "Dịch vụ AI từ chối truy cập. Vui lòng liên hệ quản trị viên."

            Loai.YEU_CAU ->
                "Gemini không xử lý được yêu cầu này. Hãy thử diễn đạt lại câu hỏi."

            Loai.QUA_TAI ->
                "Gemini đang quá tải. Bạn có thể thử lại sau."

            Loai.HET_GIO ->
                "Gemini phản hồi quá lâu. Hãy kiểm tra Internet và thử lại."

            Loai.MANG ->
                "Không kết nối được với Gemini. Hãy kiểm tra Wi-Fi hoặc dữ liệu di động rồi thử lại."

            Loai.KHAC ->
                "Chưa kết nối được Gemini. Vui lòng thử lại sau."
        }
}

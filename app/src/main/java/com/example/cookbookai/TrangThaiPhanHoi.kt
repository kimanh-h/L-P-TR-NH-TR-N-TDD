package com.example.cookbookai

internal fun nhanPhanHoi(status: String?) = when (status) {
    "Da xu ly" -> "Đã xử lý"
    "An" -> "Đã ẩn"
    "Moi", null -> "Chờ xử lý"
    else -> "Chưa rõ trạng thái"
}

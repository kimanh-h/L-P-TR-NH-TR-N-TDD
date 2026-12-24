package com.example.cookbookai

import com.google.firebase.firestore.DocumentSnapshot

// Rules chỉ nhận sáu nhóm gốc hoặc "Khác". Giữ tên nhóm mở rộng trong lời đề xuất.
internal object NhomDeXuat {
    private const val PREFIX = "Thể loại đề xuất: "
    fun tao(ten: String, lyDo: String): Pair<String,String> {
        return if (ten in LoaiMonCloud.macDinh || ten == "Khác") ten to lyDo
        else "Khác" to "$PREFIX$ten\n$lyDo"
    }

    fun ten(nhom: String?, lyDo: String): String {
        if (nhom != "Khác" || !lyDo.startsWith(PREFIX) || '\n' !in lyDo) return nhom ?: "Khác"
        return lyDo.substringBefore('\n').removePrefix(PREFIX).trim().takeIf { it.length in 3..60 } ?: "Khác"
    }
}

internal fun DocumentSnapshot.nhomDeXuat() =
    NhomDeXuat.ten(getString("theLoai"), getString("lyDo").orEmpty())

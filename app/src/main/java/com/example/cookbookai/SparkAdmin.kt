package com.example.cookbookai

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.*

/** An online query checks links before rechecking the version in a transaction.
 * Rules block ratings while hidden and require assignments to bump the group version.
 */
internal object SparkAdmin {
    private class BiChan(message: String) : IllegalStateException(message)

    fun lyDo(error: Exception): String {
        val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
        causes.filterIsInstance<BiChan>().firstOrNull()?.message?.let { return it }
        return when (causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Firestore từ chối. Kiểm tra quyền Admin và dữ liệu liên quan."
            FirebaseFirestoreException.Code.UNAVAILABLE -> "Mất kết nối. Hãy kiểm tra lại danh sách khi có mạng."
            else -> "Chưa xác nhận được kết quả. Hãy tải lại danh sách."
        }
    }

    fun xoaMon(db: FirebaseFirestore, uid: String, id: String, name: String, version: Timestamp,
               confirmed: QuerySnapshot): Task<Boolean> {
        val reviews = db.collection("danh_gia_cong_thuc").document(id).collection("nguoi_dung")
        return reviews.get(Source.SERVER).onSuccessTask { current ->
            // Compare both the paths and the content the dialog counted. Never accept
            // a path from the UI as a deletion target. Use this recipe's fresh query.
            fun records(s: QuerySnapshot) = s.documents.associate { it.reference.path to it.data }
            if (confirmed.metadata.hasPendingWrites() || current.metadata.hasPendingWrites() ||
                records(current) != records(confirmed)) {
                throw BiChan("Đánh giá đã thay đổi. Hãy mở lại chi tiết để xác nhận.")
            }
            thayDoi(db, uid, id, name, version, true, null, "", current.documents)
        }
    }

    fun suaNhomRong(db: FirebaseFirestore, uid: String, id: String, name: String, version: Timestamp,
                    newName: String? = null, note: String = ""): Task<Boolean> {
        val dishes = db.collection("mon_an")
        val byName = dishes.whereEqualTo("loai", name).limit(1).get(Source.SERVER)
        val byId = dishes.whereEqualTo("loaiId", id).limit(1).get(Source.SERVER)
        val categories = db.collection("the_loai")
        val same = categories.whereEqualTo("ten", name).limit(2).get(Source.SERVER)
        val next = newName?.let { categories.whereEqualTo("ten", it).limit(1).get(Source.SERVER) }
        val existing = newName?.let { dishes.whereEqualTo("loai", it).limit(1).get(Source.SERVER) }
        return Tasks.whenAll(listOfNotNull(byName, byId, same, next, existing)).onSuccessTask {
            if (!byName.result.isEmpty || !byId.result.isEmpty) throw BiChan("Cần chuyển hết món công khai và món ẩn trước.")
            if (same.result.documents.singleOrNull()?.id != id) throw BiChan("Nhóm đã thay đổi hoặc trùng tên. Hãy tải lại.")
            if (next?.result?.isEmpty == false || existing?.result?.isEmpty == false) throw BiChan("Tên nhóm đã được sử dụng.")
            thayDoi(db, uid, id, name, version, false, newName, note)
        }
    }

    private fun thayDoi(db: FirebaseFirestore, uid: String, id: String, name: String, version: Timestamp,
                        dish: Boolean, newName: String?, note: String,
                        reviews: List<DocumentSnapshot> = emptyList()): Task<Boolean> {
        val item = db.collection(if (dish) "mon_an" else "the_loai").document(id)
        return db.runTransaction { tx ->
            val admin = tx.get(db.collection("admins").document(uid))
            if (admin.getString("role") != "admin") throw BiChan("Tài khoản không còn quyền Admin.")
            val current = tx.get(item)
            if (!current.exists() || current.getString("ten") != name || current.getTimestamp("updatedAt") != version)
                throw BiChan("Dữ liệu đã thay đổi. Hãy mở lại chi tiết.")
            if (dish) {
                if (current.getBoolean("daXoa") != true || !id.matches(Regex("cloud_[A-Za-z0-9]{20}")) ||
                    KhoMonAn.laMonMau(id)) throw BiChan("Chỉ xóa được món đã ẩn do Admin thêm.")
            } else if (name in LoaiMonCloud.macDinh || (newName != null && newName in LoaiMonCloud.macDinh)) {
                throw BiChan("Không thay đổi thể loại mặc định.")
            }
            if (newName == null) {
                val mark = db.collection(if (dish) "mon_da_xoa" else "loai_da_xoa").document(id)
                // No new ratings while hidden. A restore and re-hide changes the
                // version checked above. The comment is part of the rating document.
                if (dish) reviews.forEach { tx.delete(it.reference) }
                tx.set(mark, mapOf("uid" to uid, "version" to version, "deletedAt" to FieldValue.serverTimestamp()))
                tx.delete(item)
            } else {
                tx.update(item, mapOf("ten" to newName, "moTa" to note, "updatedAt" to FieldValue.serverTimestamp()))
            }
            true
        }
    }
}

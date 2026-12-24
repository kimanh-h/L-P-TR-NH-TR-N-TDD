package com.example.cookbookai

import android.view.View
import android.widget.TextView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

internal fun diemCongDong(scores: List<Int>): String {
    val valid = scores.filter { it in 1..5 }
    return if (valid.isEmpty()) "★ —" else String.format(Locale.US, "★ %.1f", valid.average())
}

internal fun TextView.hienDiem(ma: String, duoi: String = "") {
    val old = getTag(id) as? TheoDoiDiem
    if (old?.ma == ma && old.duoi == duoi && old.active) return
    old?.onViewDetachedFromWindow(this)
    old?.let { removeOnAttachStateChangeListener(it) }
    val listener = TheoDoiDiem(ma, duoi)
    setTag(id, listener)
    text = "★ —$duoi"
    addOnAttachStateChangeListener(listener)
    if (isAttachedToWindow) listener.onViewAttachedToWindow(this)
}

private class TheoDoiDiem(val ma: String, val duoi: String) : View.OnAttachStateChangeListener {
    private var registration: ListenerRegistration? = null
    val active get() = registration != null
    override fun onViewAttachedToWindow(v: View) {
        registration = FirebaseFirestore.getInstance().collection("danh_gia_cong_thuc")
            .document(ma).collection("nguoi_dung").addSnapshotListener { snap, error ->
                if (v.getTag(v.id) !== this || !v.isAttachedToWindow) return@addSnapshotListener
                val scores = snap?.documents.orEmpty().mapNotNull { (it.get("diem") as? Number)?.toInt() }
                (v as TextView).text = diemCongDong(scores) + duoi
                if (error != null) registration = null
            }
    }
    override fun onViewDetachedFromWindow(v: View) {
        registration?.remove()
        registration = null
    }
}

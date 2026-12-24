package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Locale

class QuanLyPhanHoiAdminActivity : CookBookActivity() {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var list: LinearLayout
    private lateinit var info: TextView
    private var filter = 0
    private var verified = false
    private var documents = emptyList<DocumentSnapshot>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quan_ly_phan_hoi_admin)
        AdminNav.bind(this, 4)
        findViewById<View>(R.id.btnBackV2).setOnClickListener { finish() }
        list = findViewById(R.id.dsPhanHoiAdmin)
        info = findViewById(R.id.txtPhanHoiStatusAdmin)
        listOf(R.id.tabPhanHoiTatCa, R.id.tabPhanHoiCho, R.id.tabPhanHoiDaXuLy).forEachIndexed { n, id ->
            findViewById<View>(id).setOnClickListener { filter = n; render() }
        }
        check()
    }
    override fun onResume() { super.onResume(); if (verified) load() }
    private fun check() {
        val uid = auth.currentUser?.uid ?: run { finish(); return }
        db.collection("admins").document(uid).get(Source.SERVER).addOnSuccessListener {
            if (auth.currentUser?.uid == uid && it.getString("role") == "admin") { verified = true; load() }
            else finish()
        }?.addOnFailureListener { info.text = "Không xác minh được quyền quản trị" }
    }
    private var listener: com.google.firebase.firestore.ListenerRegistration? = null
    override fun onPause() {
        listener?.remove()
        super.onPause()
    }

    private fun load() {
        listener?.remove()
        info.text = "Đang tải phản hồi từ Firestore..."
        listener = db.collection("phan_hoi").addSnapshotListener { snap, error ->
            if (snap == null) {
                info.text = "Không đọc được phản hồi: ${error?.localizedMessage}"
                return@addSnapshotListener
            }
            documents = snap.documents.sortedByDescending { it.getTimestamp("createdAt")?.seconds ?: 0L }
            render()
        }
    }
    private fun render() {
        if (!verified) return
        val filtered = documents.filter {
            filter == 0 || (filter == 1 && (it.getString("trangThai") ?: "Moi") == "Moi") ||
                    (filter == 2 && (it.getString("trangThai") ?: "Moi") != "Moi")
        }
        val names = listOf("Tất cả", "Chưa xử lý", "Đã xử lý")
        listOf(R.id.tabPhanHoiTatCa, R.id.tabPhanHoiCho, R.id.tabPhanHoiDaXuLy).forEachIndexed { index, id ->
            findViewById<TextView>(id).apply {
                setTextColor(android.graphics.Color.parseColor(if (index == filter) "#C24F32" else "#997A6B"))
                text = names[index]
            }
        }
        info.text = "${filtered.size} phản hồi · ${documents.count { (it.getString("trangThai") ?: "Moi") == "Moi" }} chưa xử lý"
        list.removeAllViews()
        if (filtered.isEmpty()) AdminUi.addRow(list, AdminUi.text(this, "Chưa có phản hồi trong mục này.", 14f), this)
        filtered.forEach { doc ->
            val card = AdminUi.card(this)
            val status = doc.getString("trangThai") ?: "Moi"
            card.addView(AdminUi.text(this, "◉  ${doc.getString("email")?.take(38) ?: "Người dùng CookBook"}", 14f, "#493128", true))
            val time = doc.getTimestamp("createdAt")?.toDate()?.let {
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(it)
            } ?: "Vừa gửi"
            card.addView(AdminUi.text(this, "$time   •   ${doc.getLong("sao") ?: "—"} ★   •   ${nhanPhanHoi(status)}", 12f, "#A77A54"))
            card.addView(AdminUi.text(this, doc.getString("noiDung") ?: "", 14f).apply {
                setPadding(0, AdminUi.dp(this@QuanLyPhanHoiAdminActivity, 10), 0, AdminUi.dp(this@QuanLyPhanHoiAdminActivity, 8))
            })
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            if (status == "Moi") actions.addView(AdminUi.action(this, "✓  Đã xử lý", true) { change(doc, "Da xu ly") })
            if (status != "An") actions.addView(AdminUi.action(this, "Ẩn", false) { change(doc, "An") })
            if (status == "An") actions.addView(AdminUi.action(this, "Khôi phục", true) { change(doc, "Da xu ly") })
            card.addView(actions)
            AdminUi.addRow(list, card, this)
        }
    }
    private fun change(doc: DocumentSnapshot, status: String) {
        val action = if (status == "An") "Ẩn" else "Cập nhật"
        AlertDialog.Builder(this).setTitle("$action phản hồi?")
            .setNegativeButton("Hủy", null).setPositiveButton("Đồng ý") { _, _ ->
                db.collection("phan_hoi").document(doc.id)
                    .update(mapOf("trangThai" to status, "updatedAt" to FieldValue.serverTimestamp()))
                    .addOnFailureListener { Toast.makeText(this, it.localizedMessage, Toast.LENGTH_LONG).show() }
            }.show()
    }
}

package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source

/** Quản lý metadata thể loại trong Firestore; 6 thể loại lõi không thể xóa. */
class QuanLyTheLoaiAdminActivity : CookBookActivity() {
    companion object {
        val MAC_DINH = LoaiMonCloud.macDinh
    }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var ds: LinearLayout
    private lateinit var status: TextView
    private var verified = false
    private var versions = emptyMap<String, com.google.firebase.Timestamp>()
    private var custom = emptyMap<String, Pair<String, String>>()
    private val monChange: () -> Unit = { if (verified) render() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quan_ly_the_loai_admin)
        AdminNav.bind(this, 2)
        findViewById<View>(R.id.btnBackV2).setOnClickListener { finish() }
        findViewById<View>(R.id.btnThemLoaiAdmin).setOnClickListener { if (verified) edit(null, "", "") }
        ds = findViewById(R.id.dsLoaiAdmin)
        status = findViewById(R.id.txtStatusLoaiAdmin)
        findViewById<View>(R.id.btnThemLoaiAdmin).isEnabled = false
        check()
    }
    override fun onResume() { super.onResume(); MonAnCloud.dangKy(monChange); if (verified) load() }
    override fun onPause() { listener?.remove(); MonAnCloud.huyDangKy(monChange); super.onPause() }
    private fun check() {
        val uid = auth.currentUser?.uid ?: run { finish(); return }
        db.collection("admins").document(uid).get(Source.SERVER).addOnSuccessListener {
            if (auth.currentUser?.uid == uid && it.getString("role") == "admin") {
                verified = true
                findViewById<View>(R.id.btnThemLoaiAdmin).isEnabled = true
                load()
            } else finish()
        }.addOnFailureListener { status.text = "Không thể xác minh quyền Admin" }
    }
    private var listener: com.google.firebase.firestore.ListenerRegistration? = null
    private fun load() {
        listener?.remove()
        listener = db.collection("the_loai").addSnapshotListener { snap, error ->
            if (isFinishing) return@addSnapshotListener
            if (snap == null) {
                status.text = "Không tải được thể loại: ${error?.localizedMessage}"
                return@addSnapshotListener
            }
            versions = snap.documents.mapNotNull { doc ->
                doc.getTimestamp("updatedAt")?.let { doc.id to it }
            }.toMap()
            custom = snap.documents.mapNotNull { doc ->
                val name = doc.getString("ten")?.trim()?.takeIf { it.length in 3..60 } ?: return@mapNotNull null
                doc.id to (name to (doc.getString("moTa") ?: ""))
            }.toMap()
            status.text = "${MAC_DINH.size} nhóm gốc · ${custom.values.count { it.first !in MAC_DINH }} nhóm mở rộng"
            render()
        }
    }
    private fun render() {
        ds.removeAllViews()
        val items = MAC_DINH.map { name -> (custom.entries.find { it.value.first == name }?.key ?: "base_${MAC_DINH.indexOf(name)}") to name }
        // Pair the fixed categories and any other Firestore categories, without duplicating names.
        val list = items.map { (id, name) -> Triple(id, name, custom[id]?.second ?: "Nhóm món truyền thống") } +
                custom.filter { it.value.first !in MAC_DINH }.map { (id, v) -> Triple(id, v.first, v.second) }
        list.forEach { (id, name, desc) ->
            val core = name in MAC_DINH
            val count = KhoMonAn.danhSachQuanTri.count { it.loai == name }
            val card = AdminUi.card(this)
            val bieuTuong = when (name) {
                "Món Gỏi" -> "🥗"
                "Món Kho" -> "🍲"
                "Món Chiên" -> "🍤"
                "Món Nướng" -> "🍗"
                "Món Canh" -> "🥣"
                "Món Xào" -> "🥘"
                else -> "🍽"
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            val icon = AdminUi.text(this, bieuTuong, 27f).apply {
                gravity = android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.bg_admin_v3_soft)
                layoutParams = LinearLayout.LayoutParams(AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 58), AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 58))
            }
            row.addView(icon)
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 13), 0, 0, 0)
            }
            content.addView(AdminUi.text(this, name, 16f, "#43291E", true))
            content.addView(AdminUi.text(this, "$count món · ${if (core) "Thể loại mặc định" else "Thể loại mở rộng"}", 12f, "#9B7562"))
            row.addView(content, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
            if (desc.isNotBlank()) {
                val description = AdminUi.text(this, desc, 12f, "#8A7064").apply {
                    setPadding(0, AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 10), 0, AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 8))
                }
                card.addView(description)
            }
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val edit = AdminUi.action(this, "✎  Sửa", true) { edit(id, name, desc) }
            actions.addView(edit)
            if (!core) {
                val del = AdminUi.action(this, "Xóa", false) { delete(id, name) }
                actions.addView(del, LinearLayout.LayoutParams(-2, -2).apply { marginStart = AdminUi.dp(this@QuanLyTheLoaiAdminActivity, 10) })
            }
            card.addView(actions)
            card.setOnClickListener { chiTietLoai(id, name, desc) }
            AdminUi.addRow(ds, card, this)
        }
    }
    private fun edit(id: String?, old: String, desc: String) {
        val version = id?.let { versions[it] }
        val uid = auth.currentUser?.uid ?: return
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 0) }
        val name = EditText(this).apply {
            hint = "Tên thể loại"; setText(old); isEnabled = old !in MAC_DINH
            setSingleLine(true)
        }
        val note = EditText(this).apply { hint = "Mô tả ngắn"; setText(desc); setSingleLine(false); minLines = 2 }
        form.addView(name); form.addView(note)
        AlertDialog.Builder(this).setTitle(if (old.isBlank()) "Thêm thể loại" else "Cập nhật thể loại")
            .setView(form).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                val ten = name.text.toString().trim()
                val moTa = note.text.toString().trim()
                if (ten.length !in 3..60 || moTa.length > 250) { toast("Tên 3–60 ký tự, mô tả ≤250 ký tự"); return@setPositiveButton }
                if (ten != old && (KhoMonAn.danhSachQuanTri.any { it.loai == old } ||
                            MAC_DINH.contains(ten) || custom.values.any { it.first == ten })) {
                    toast("Tên trùng hoặc thể loại cũ đang có món. Không thể đổi tên."); return@setPositiveButton
                }
                val docId = id ?: if (old in MAC_DINH) "base_${MAC_DINH.indexOf(old)}" else db.collection("the_loai").document().id
                val target = db.collection("the_loai").document(docId)
                val values = mapOf("ten" to ten, "moTa" to moTa, "updatedAt" to FieldValue.serverTimestamp())
                fun save() {
                    db.runTransaction { tx ->
                        check(tx.get(db.collection("admins").document(uid)).getString("role") == "admin")
                        val current = tx.get(target)
                        check(current.getTimestamp("updatedAt") == version) { "Dữ liệu đã thay đổi." }
                        check(if (current.exists()) current.getString("ten") == old
                        else old.isEmpty() || old in MAC_DINH) { "Thể loại đã thay đổi. Hãy tải lại." }
                        tx.set(target, values)
                    }.addOnSuccessListener(this) { toast("Đã lưu thể loại") }
                        .addOnFailureListener(this) { toast("Không lưu được: ${it.localizedMessage}") }
                }
                if (old.isBlank() || old == ten) save()
                else db.collection("mon_an").whereEqualTo("loai",old).limit(1).get(Source.SERVER)
                    .addOnSuccessListener(this) { result ->
                        if (!result.isEmpty) toast("Cần chuyển hết món trước khi đổi tên.")
                        else if (version == null) toast("Không xác định được phiên bản thể loại.")
                        else SparkAdmin.suaNhomRong(db, uid, docId, old, version, ten, moTa)
                            .addOnSuccessListener(this) { toast("Đã đổi tên thể loại") }
                            .addOnFailureListener(this) { toast(SparkAdmin.lyDo(it)) }
                    }.addOnFailureListener(this) { toast("Chưa kiểm tra được các món trong nhóm.") }
            }.show()
    }
    private fun delete(id: String, name: String) {
        if (KhoMonAn.danhSachQuanTri.any { it.loai == name }) {
            chiTietLoai(id, name, custom[id]?.second.orEmpty())
            return
        }
        val version = versions[id] ?: run { toast("Không xác định được phiên bản thể loại."); return }
        val uid = auth.currentUser?.uid ?: return
        AlertDialog.Builder(this).setTitle("Xóa thể loại $name?")
            .setMessage("Chỉ xóa thể loại trống. Thao tác này không thể hoàn tác.")
            .setNegativeButton("Hủy", null).setPositiveButton("Xóa") { _, _ ->
                xoaNhomRong(id, name, uid, version)
            }.show()
    }
    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_LONG).show() }
    private fun chiTietLoai(id: String, name: String, desc: String) {
        val dishes = KhoMonAn.danhSachQuanTri.filter { it.loai == name }
        val hidden = dishes.count { MonAnCloud.daAn(it.ma) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = AdminUi.dp(context, 18)
            setPadding(pad, pad, pad, pad)
        }
        if (desc.isNotBlank()) panel.addView(AdminUi.text(this, desc, 14f))
        panel.addView(AdminUi.text(this, "${dishes.size - hidden} công khai · $hidden đã ẩn", 14f, "#A4422D", true))
        val selected = mutableSetOf<String>()
        if (dishes.isNotEmpty()) panel.addView(AdminUi.text(this,
            "Chạm tên để xem công thức. Đánh dấu món muốn chuyển trước khi xóa nhóm.", 13f))
        dishes.forEach { m ->
            val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(android.widget.CheckBox(this).apply {
                contentDescription = "Chuyển ${m.ten}"
                setOnCheckedChangeListener { _, checked -> if (checked) selected.add(m.ma) else selected.remove(m.ma) }
            })
            row.addView(AdminUi.text(this, m.ten + if (MonAnCloud.daAn(m.ma)) " · Đã ẩn" else "", 15f).apply {
                setOnClickListener { xemMonAdmin(m.ma) }
            }, LinearLayout.LayoutParams(0,-2,1f))
            panel.addView(row)
        }
        val builder = AlertDialog.Builder(this).setTitle(name)
            .setView(android.widget.ScrollView(this).apply { addView(panel) })
            .setNegativeButton("Đóng", null)
        if (dishes.isNotEmpty()) builder.setPositiveButton("Chuyển món", null)
        else if (name !in MAC_DINH) builder.setPositiveButton("Xóa thể loại") { _, _ -> delete(id,name) }
        val dialog = builder.show()
        if (dishes.isEmpty()) return
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val picked = dishes.filter { it.ma in selected }
            if (picked.isEmpty()) { toast("Hãy chọn món muốn chuyển."); return@setOnClickListener }
            val names = (MAC_DINH + custom.values.map { it.first }).distinct().filter { it != name }
            AlertDialog.Builder(this).setTitle("Chuyển tới thể loại")
                .setItems(names.toTypedArray()) { _, index ->
                    val dest = names[index]
                    AlertDialog.Builder(this).setTitle("Chuyển ${picked.size} món sang $dest?")
                        .setMessage("Giữ nguyên trạng thái công khai hoặc ẩn. Thể loại cũ vẫn được giữ lại.")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Chuyển") { _, _ ->
                            dialog.dismiss()
                            chuyenNhom(id, name, dest, picked)
                        }.show()
                }.show()
        }
    }

    private fun chuyenNhom(id: String, from: String, to: String, picked: List<MonAn>) {
        val uid = auth.currentUser?.uid ?: return
        val target = custom.entries.firstOrNull { it.value.first == to }?.key
        if (to !in MAC_DINH && target == null) { toast("Không tìm thấy nhóm đích."); return }
        val refs = picked.map { db.collection("mon_an").document(it.ma) }
        db.runTransaction { tx ->
            if (from !in MAC_DINH) check(tx.get(db.collection("the_loai").document(id)).getString("ten") == from)
            if (to !in MAC_DINH) check(tx.get(db.collection("the_loai").document(target!!)).getString("ten") == to)
            val before = refs.map { tx.get(it) }
            if (to !in MAC_DINH) tx.update(db.collection("the_loai").document(requireNotNull(target)),
                "updatedAt", FieldValue.serverTimestamp())
            picked.forEachIndexed { i, m ->
                val old = before[i]
                val change = mutableMapOf<String,Any>("loai" to to, "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp())
                if (to !in MAC_DINH) change["loaiId"] = requireNotNull(target)
                else if (old.contains("loaiId")) change["loaiId"] = FieldValue.delete()
                if (old.exists()) {
                    check(old.getString("loai") == from) { "Món đã đổi nhóm. Hãy tải lại." }
                    tx.update(refs[i], change)
                } else {
                    check(KhoMonAn.laMonMau(m.ma))
                    change.putAll(mapOf("ten" to m.ten, "moTa" to m.moTa, "anhUrl" to m.anhUrl,
                        "nguyenLieu" to m.nguyenLieu, "daXoa" to false,
                        "cacBuoc" to m.cacBuoc.map { mapOf("tieuDe" to it.tieuDe,
                            "huongDan" to it.huongDan, "soGiay" to it.soGiay) }))
                    tx.set(refs[i], change)
                }
            }
            true
        }.addOnSuccessListener(this) { toast("Đã chuyển ${picked.size} món sang $to") }
            .addOnFailureListener(this) { toast("Chưa chuyển món. ${it.localizedMessage}") }
    }

    private fun xoaNhomRong(id: String, name: String, uid: String, version: com.google.firebase.Timestamp) {
        if (name in MAC_DINH || !verified) return
        if (auth.currentUser?.uid != uid) return
        SparkAdmin.suaNhomRong(db, uid, id, name, version)
            .addOnSuccessListener(this) { toast("Đã xóa thể loại") }
            .addOnFailureListener(this) {
                toast(SparkAdmin.lyDo(it))
                if (KhoMonAn.danhSachQuanTri.any { m -> m.loai == name }) {
                    chiTietLoai(id, name, custom[id]?.second.orEmpty())
                }
            }
    }
}

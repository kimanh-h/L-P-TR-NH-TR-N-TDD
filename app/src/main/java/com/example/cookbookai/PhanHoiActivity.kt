package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ghép phản hồi của tài khoản với bản lưu riêng trên máy. */
class PhanHoiActivity : CookBookActivity() {
    private lateinit var noiDung: EditText
    private lateinit var sao: RatingBar
    private lateinit var danhSach: LinearLayout
    private val luu by lazy { DuLieuCaNhan.prefs(this, "cookbook_phanhoi") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_phan_hoi)
        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        noiDung = findViewById(R.id.edtPhanHoi)
        sao = findViewById(R.id.ratingPhanHoi)
        danhSach = findViewById(R.id.danhSachPhanHoi)
        findViewById<Button>(R.id.btnLuuPhanHoi).setOnClickListener { luuPhanHoi() }
        findViewById<Button>(R.id.btnChiaSePhanHoi).setOnClickListener { chiaSe() }
        hienThiDaLuu()
    }

    private var dangNghe: com.google.firebase.firestore.ListenerRegistration? = null
    private var online = emptyMap<String, com.google.firebase.firestore.DocumentSnapshot>()

    override fun onStart() {
        super.onStart()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        dangNghe = FirebaseFirestore.getInstance().collection("phan_hoi")
            .whereEqualTo("uid", uid).addSnapshotListener { snap, _ ->
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@addSnapshotListener
                online = snap?.documents.orEmpty().associateBy { it.id }
                hienThiDaLuu()
            }
    }

    override fun onStop() {
        dangNghe?.remove()
        online = emptyMap()
        super.onStop()
    }

    private fun layDuLieu(): JSONArray = try {
        JSONArray(luu.getString("items", "[]") ?: "[]")
    } catch (_: Exception) { JSONArray() }

    private fun luuPhanHoi() {
        val text = noiDung.text.toString().trim()
        if (text.length !in 10..2000) {
            noiDung.error = "Vui lòng nhập từ 10 đến 2000 ký tự"
            return
        }
        val ds = layDuLieu()
        val ref = FirebaseAuth.getInstance().currentUser?.let {
            FirebaseFirestore.getInstance().collection("phan_hoi").document()
        }
        ds.put(JSONObject().put("id", ref?.id.orEmpty()).put("noiDung", text)
            .put("sao", sao.rating.toInt().coerceIn(1, 5))
            .put("thoiGian", System.currentTimeMillis()))
        luu.edit().putString("items", ds.toString()).apply()
        // Giữ bản lưu cục bộ như phiên bản trước, đồng thời gửi bản mới lên Admin.
        FirebaseAuth.getInstance().currentUser?.let { nguoiDung ->
            val payload = mapOf(
                "uid" to nguoiDung.uid,
                "email" to (nguoiDung.email ?: ""),
                "noiDung" to text,
                "sao" to sao.rating.toInt().coerceIn(1, 5),
                "trangThai" to "Moi",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref?.set(payload)?.addOnSuccessListener {
                    Toast.makeText(this, "Đã gửi phản hồi đến Quản trị viên", Toast.LENGTH_SHORT).show()
                }?.addOnFailureListener {
                    Toast.makeText(this, "Đã lưu trên máy nhưng chưa gửi Admin: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
                }
        }
        Toast.makeText(this, "Đã lưu phản hồi trên thiết bị", Toast.LENGTH_SHORT).show()
        noiDung.text.clear()
        hienThiDaLuu()
    }

    private fun chiaSe() {
        val text = noiDung.text.toString().trim()
        if (text.isBlank()) {
            noiDung.error = "Nhập phản hồi trước khi chia sẻ"
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Phản hồi CookBook AI")
            putExtra(Intent.EXTRA_TEXT, "Đánh giá: ${sao.rating.toInt()}/5 sao\n\n$text")
        }
        try {
            startActivity(Intent.createChooser(intent, "Chia sẻ phản hồi qua..."))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Không tìm thấy ứng dụng để chia sẻ", Toast.LENGTH_LONG).show()
        }
    }

    private fun hienThiDaLuu() {
        danhSach.removeAllViews()
        val ds = layDuLieu()
        val localCount = ds.length()
        val hidden = luu.getStringSet("hiddenIds", emptySet()).orEmpty()
        val used = mutableSetOf<String>()
        for (i in 0 until localCount) {
            val item = ds.optJSONObject(i) ?: continue
            if (item.optString("id").isBlank()) {
                val match = online.values.singleOrNull {
                    it.getString("noiDung") == item.optString("noiDung") &&
                        it.getLong("sao") == item.optLong("sao") &&
                        kotlin.math.abs((it.getTimestamp("createdAt")?.toDate()?.time ?: 0L) - item.optLong("thoiGian")) < 60000
                }
                if (match != null) item.put("id", match.id)
            }
            used.add(item.optString("id"))
        }
        online.values.filter { it.id !in used && it.id !in hidden }
            .sortedBy { it.getTimestamp("createdAt")?.seconds }.forEach { doc ->
                ds.put(JSONObject().put("id", doc.id).put("noiDung", doc.getString("noiDung"))
                    .put("sao", doc.getLong("sao") ?: 0)
                    .put("thoiGian", doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()))
            }
        if (ds.length() == 0) {
            danhSach.addView(TextView(this).apply {
                text = "Bạn chưa lưu phản hồi nào."
                textSize = 13f
                setTextColor(Color.parseColor("#958176"))
                setPadding(10, 12, 10, 14)
            })
            return
        }
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN"))
        for (i in ds.length() - 1 downTo 0) {
            val item = ds.optJSONObject(i) ?: continue
            val id = item.optString("id")
            val doc = online[id]
            val label = when {
                doc == null -> "Đã lưu trên máy"
                doc.metadata.hasPendingWrites() -> "Đang gửi"
                else -> nhanPhanHoi(doc.getString("trangThai"))
            }
            val hang = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setBackgroundResource(R.drawable.bg_bep_card)
            }
            val phanLoai = TextView(this).apply {
                text = "★".repeat(item.optInt("sao", 0).coerceIn(0, 5)) + "   ·   " +
                    fmt.format(Date(item.optLong("thoiGian", System.currentTimeMillis()))) + " · $label"
                textSize = 12f
                setTextColor(Color.parseColor("#B77319"))
            }
            hang.addView(phanLoai)
            hang.addView(TextView(this).apply {
                text = item.optString("noiDung")
                textSize = 14f
                setTextColor(Color.parseColor("#4B3429"))
                setPadding(0, dp(7), 0, 0)
            })
            hang.setOnLongClickListener {
                AlertDialog.Builder(this).setTitle("Xóa phản hồi khỏi máy này?")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xóa") { _, _ ->
                        val old = layDuLieu()
                        val updated = JSONArray()
                        for (j in 0 until old.length()) if (j != i) updated.put(old.get(j))
                        val edit = luu.edit()
                        if (i < localCount) edit.putString("items", updated.toString())
                        if (id.isNotBlank()) edit.putStringSet("hiddenIds", hidden + id)
                        edit.apply()
                        hienThiDaLuu()
                    }.show()
                true
            }
            danhSach.addView(hang, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
}

package com.example.cookbookai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class LienHeActivity : CookBookActivity() {
    private lateinit var nhap: EditText
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lien_he)
        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        nhap = findViewById(R.id.edtLienHe)
        findViewById<Button>(R.id.btnGuiLienHe).setOnClickListener {
            val text = layNoiDung() ?: return@setOnClickListener
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Cần hỗ trợ CookBook AI")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            try {
                startActivity(Intent.createChooser(share, "Chọn ứng dụng liên hệ"))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "Chưa có ứng dụng chia sẻ phù hợp", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<Button>(R.id.btnSaoChepLienHe).setOnClickListener {
            val text = layNoiDung() ?: return@setOnClickListener
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Liên hệ CookBook AI", text))
            Toast.makeText(this, "Đã sao chép nội dung", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnMoPhanHoi).setOnClickListener {
            startActivity(Intent(this, PhanHoiActivity::class.java))
        }
    }

    private fun layNoiDung(): String? {
        val text = nhap.text.toString().trim()
        if (text.isBlank()) { nhap.error = "Nhập nội dung cần hỗ trợ"; return null }
        return "Xin chào nhóm phát triển CookBook AI,\n\n$text"
    }
}

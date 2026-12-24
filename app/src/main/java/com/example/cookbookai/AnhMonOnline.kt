package com.example.cookbookai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Không thêm thư viện ảnh: ảnh HTTPS trực tiếp; mặc định ảnh theo loại món. */
object AnhMonOnline {
    private val executor = Executors.newFixedThreadPool(2)
    private val cache = LruCache<String, Bitmap>(12)

    fun hienThi(view: ImageView, mon: MonAn, anhDuPhong: Int = mon.anh) {
        val url = mon.anhUrl.trim()
        view.setImageResource(anhDuPhong)
        view.tag = url
        if (!url.startsWith("https://", ignoreCase = true)) return
        val daTai = synchronized(cache) { cache.get(url) }
        if (daTai != null) { view.setImageBitmap(daTai); return }
        executor.execute {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 7000
                connection.readTimeout = 7000
                connection.instanceFollowRedirects = true
                try {
                    if (connection.responseCode !in 200..299) return@execute
                    if (connection.contentLength > 4_000_000) return@execute
                    val bytes = connection.inputStream.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            if (output.size() > 4_000_000) return@execute
                        }
                        output.toByteArray()
                    }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@execute
                    synchronized(cache) { cache.put(url, bmp) }
                    view.post { if (view.tag == url) view.setImageBitmap(bmp) }
                } finally { connection.disconnect() }
            } catch (_: Exception) { /* giữ ảnh minh họa nếu link lỗi */ }
        }
    }
}

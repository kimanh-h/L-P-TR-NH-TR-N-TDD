package com.example.cookbookai

import android.app.Application
import android.util.Log

/** App Check cần được cài trước khi bất cứ Activity nào dùng Firebase AI Logic. */
class CookBookApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            AppCheckCauHinh.caiDat(this)
        } catch (e: Exception) {
            // Không chặn toàn bộ ứng dụng khi chưa cấu hình App Check.
            Log.e("CookBookAppCheck", "Không khởi tạo được App Check", e)
        }
    }
}

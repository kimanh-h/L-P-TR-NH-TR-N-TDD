package com.example.cookbookai

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.widget.TextView

/** Thanh điều hướng chung, chỉ dùng trong khu vực đã đăng nhập Admin. */
object AdminNav {
    fun bind(a: Activity, active: Int) {
        val ids = intArrayOf(R.id.navAdminTongQuan, R.id.navAdminMon, R.id.navAdminLoai,
            R.id.navAdminYeuCau, R.id.navAdminKhac)
        val screens = arrayOf(TrangQuanTriActivity::class.java, QuanLyMonAnActivity::class.java,
            QuanLyTheLoaiAdminActivity::class.java, DuyetDeXuatActivity::class.java,
            TaiKhoanAdminActivity::class.java)
        ids.forEachIndexed { index, id ->
            a.findViewById<TextView>(id)?.apply {
                setTextColor(Color.parseColor(if (index == active) "#FFE1AA" else "#E5CCB9"))
                setBackgroundResource(if (index == active) R.drawable.bg_admin_v5_nav_selected else android.R.color.transparent)
                setOnClickListener {
                    if (a.javaClass != screens[index]) {
                        a.startActivity(Intent(a, screens[index]).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                        a.finish()
                    }
                }
            }
        }
    }
}

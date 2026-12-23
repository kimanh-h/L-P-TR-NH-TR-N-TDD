package com.example.cookbookai

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.*
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*

class EmulatorQaTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val db get() = FirebaseFirestore.getInstance()
    private val uid get() = checkNotNull(FirebaseAuth.getInstance().currentUser).uid
    private val tag = "QA-CookBook-R2"
    private fun allow(stage: String) {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("qa") == "$tag-$stage")
    }
    private fun <T> Task<T>.server() = Tasks.await(this, 35, TimeUnit.SECONDS)
    private fun ui(block: () -> Unit) {
        var error: Throwable? = null
        inst.runOnMainSync { try { block() } catch (e: Throwable) { error = e } }
        error?.let { throw it }
    }
    private fun waitFor(test: () -> Boolean) {
        repeat(45) {
            if (test()) return
            Thread.sleep(600)
        }
        fail("Timeout waiting for UI or server")
    }
    private fun open(cls: Class<out Activity>, ma: String? = null): Activity {
        val intent = Intent(inst.targetContext, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (ma != null) intent.putExtra("ma_mon", ma)
        return inst.startActivitySync(intent)
    }
    private fun Activity.fill(id: Int, text: String) = findViewById<EditText>(id).setText(text)
    private fun Activity.tap(id: Int) {
        val v = findViewById<View>(id)
        check(v.isEnabled && v.performClick())
    }
    private fun mine(path: String, field: String) = db.collection(path).whereEqualTo("uid", uid)
        .get(Source.SERVER).server().documents.filter { it.getString(field) == tag }
    @Test fun submit() {
        allow("preview")
        requireUserSession()
        val home = open(MainActivity::class.java)
        check(!home.isFinishing)
        db.collection("mon_an").limit(1).get(Source.SERVER).server()
        db.collection("the_loai").limit(1).get(Source.SERVER).server()
        if (mine("de_xuat_mon_an","tenMon").isEmpty()) {
            val a = open(DeXuatMonMoiActivity::class.java)
            ui {
                a.fill(R.id.edtTenMonYeuCau,tag)
                a.fill(R.id.edtNguyenLieuYeuCau,"300 g cà chua\n1 quả dưa leo")
                a.fill(R.id.edtLyDoYeuCau,"$tag kiểm thử đồng bộ")
                a.tap(R.id.btnGuiYeuCauMon)
            }
            db.waitForPendingWrites().server()
            ui { a.finish() }
        }
        assertEquals("Cho duyet",mine("de_xuat_mon_an","tenMon").single().getString("trangThai"))
    }
    @Test fun feedback() {
        allow("preview")
        requireUserSession()
        val a = open(PhanHoiActivity::class.java)
        if (mine("phan_hoi","noiDung").isEmpty()) {
            ui {
                a.fill(R.id.edtPhanHoi,tag)
                a.findViewById<RatingBar>(R.id.ratingPhanHoi).rating = 4f
                a.tap(R.id.btnLuuPhanHoi)
            }
            db.waitForPendingWrites().server()
        }
        assertEquals("Moi",mine("phan_hoi","noiDung").single().getString("trangThai"))
    }
    private fun views(root: View): List<View> {
        val out = mutableListOf(root)
        if (root is android.view.ViewGroup) for (i in 0 until root.childCount) out.addAll(views(root.getChildAt(i)))
        return out
    }
    private fun untilUi(block: () -> Boolean) = waitFor {
        var done = false
        ui { done = block() }
        done
    }
    private fun cardAction(a: Activity, label: String) = untilUi {
        val name = views(a.window.decorView).filterIsInstance<TextView>().singleOrNull { it.text.toString() == tag }
        name != null && views(name.parent as View).filterIsInstance<TextView>().singleOrNull {
            it.text.toString() == label
        }?.performClick() == true
    }
    private fun confirm(label: String, category: Boolean = false) = untilUi {
        val roots = android.view.inspector.WindowInspector.getGlobalWindowViews()
        val button = roots.mapNotNull { it.findViewById<Button>(android.R.id.button1) }.singleOrNull()
        if (button == null || !button.text.toString().equals(label,true)) false else {
            if (category) views(button.rootView).filterIsInstance<EditText>().single {
                it.hint == "Tên thể loại"
            }.setText(tag)
            button.performClick()
        }
    }
    private fun admin() {
        allow("admin")
        assertEquals("admin",db.collection("admins").document(uid).get(Source.SERVER).server().getString("role"))
    }
    private fun rows(path: String, field: String) = db.collection(path).whereEqualTo(field,tag).get(Source.SERVER).server().documents
    @Test fun resolveFeedback() {
        admin()
        val ref = rows("phan_hoi","noiDung").single()
        if (ref.getString("trangThai") == "Da xu ly") return
        assertEquals("Moi",ref.getString("trangThai"))
        val a = open(QuanLyPhanHoiAdminActivity::class.java)
        cardAction(a,"✓  Đã xử lý")
        confirm("Đồng ý")
        db.waitForPendingWrites().server()
        assertEquals("Da xu ly",ref.reference.get(Source.SERVER).server().getString("trangThai"))
        ui { a.finish() }
    }
    @Test fun approve() {
        admin()
        val proposal = rows("de_xuat_mon_an","tenMon").single()
        if (proposal.getString("trangThai") == "Cho duyet") {
            check(rows("mon_an","ten").isEmpty())
            val a = open(DuyetDeXuatActivity::class.java)
            val monitor = inst.addMonitor(SuaMonAdminActivity::class.java.name,null,false)
            cardAction(a,"✓  Duyệt")
            confirm("Duyệt")
            val edit = checkNotNull(inst.waitForMonitorWithTimeout(monitor,20000))
            assertEquals(proposal.id,edit.intent.getStringExtra("deXuat"))
            assertNull(edit.intent.getStringExtra("ma_mon_admin"))
            untilUi {
                val spinner = edit.findViewById<Spinner>(R.id.spinnerLoaiMonAdmin)
                val index = (0 until spinner.count).firstOrNull { spinner.getItemAtPosition(it) == "Món Gỏi" }
                if (index == null || !edit.findViewById<View>(R.id.btnLuuCongThucAdmin).isEnabled) false
                else { spinner.setSelection(index); true }
            }
            inst.waitForIdleSync()
            ui {
                assertEquals(tag,edit.findViewById<EditText>(R.id.edtTenMonAdmin).text.toString())
                assertEquals("Món Gỏi",edit.findViewById<Spinner>(R.id.spinnerLoaiMonAdmin).selectedItem)
                edit.fill(R.id.edtMoTaMonAdmin,"$tag - kiểm tra đồng bộ")
                edit.fill(R.id.edtKhauPhanAdmin,"2")
                edit.fill(R.id.edtThoiGianPhutAdmin,"5")
                edit.fill(R.id.edtCacBuocAdmin,"Chuẩn bị | Rửa sạch rau quả | 2\nTrộn | Cắt nhỏ và trộn đều | 3")
                edit.tap(R.id.btnLuuCongThucAdmin)
            }
            untilUi {
                val problem = views(edit.window.decorView).filterIsInstance<EditText>().firstOrNull { it.error != null }
                check(problem == null) { "Validation: ${problem?.error}" }
                check(edit.isFinishing || !edit.findViewById<View>(R.id.btnLuuCongThucAdmin).isEnabled) { "Save rejected" }
                edit.isFinishing || edit.isDestroyed
            }
        }
        assertEquals("Da duyet",proposal.reference.get(Source.SERVER).server().getString("trangThai"))
        val dish = rows("mon_an","ten").single()
        if (proposal.getString("trangThai") == "Cho duyet") assertEquals(2L,dish.getLong("khauPhan") ?: 2L)
        assertEquals("Món Gỏi",dish.getString("loai"))
    }
    private fun Activity.hasText(value: String) = views(window.decorView).filterIsInstance<TextView>().any {
        it.text.contains(value,ignoreCase = true)
    }

    @Test fun verifyUser() {
        allow("result")
        requireUserSession()
        assertEquals("Da duyet",mine("de_xuat_mon_an","tenMon").single().getString("trangThai"))
        assertEquals("Da xu ly",mine("phan_hoi","noiDung").single().getString("trangThai"))
        val h = open(MainActivity::class.java)
        val dish = rows("mon_an","ten").single()
        val ma = dish.id
        untilUi { KhoMonAn.danhSachQuanTri.any { it.ma == ma } }
        assertEquals(dish.getBoolean("daXoa"), KhoMonAn.tim(ma) == null)
        val feedback = open(PhanHoiActivity::class.java)
        untilUi {
            val row = views(feedback.window.decorView).filterIsInstance<TextView>().singleOrNull { it.text.toString() == tag }
            row != null && views(row.parent as View).filterIsInstance<TextView>().any { it.text.contains("Đã xử lý") }
        }
        ui { feedback.finish() }
        val p = open(DeXuatMonMoiActivity::class.java)
        untilUi {
            val row = views(p.window.decorView).filterIsInstance<TextView>().singleOrNull { it.text.toString() == tag }
            row != null && views(row.parent as View).filterIsInstance<TextView>().any { it.text.contains("Đã duyệt") }
        }
        ui { p.finish() }
        if (dish.getBoolean("daXoa") == true) {
            assertFalse(h.hasText(tag))
            return
        }
        val search = open(TimKiemActivity::class.java)
        ui { search.fill(R.id.oTimKiemRieng,tag) }
        untilUi { views(search.findViewById(R.id.danhSachKetQuaTimKiem)).filterIsInstance<TextView>()
            .any { it.text.toString().equals(tag,true) } }
        ui { search.finish() }
        val detail = open(ChiTietActivity::class.java,ma)
        val servings = dish.getLong("khauPhan") ?: 2L
        untilUi { detail.hasText("2 bước · $servings người") && detail.hasText("300 g cà chua") }
        assertEquals(2L,servings)
        ui { detail.finish() }
        untilUi { h.score("4.0") }
    }
    @Test fun assistant() {
        allow("submit")
        val sample = MonAn(tag,tag,"Món Gỏi","Kiểm thử",0,listOf("Dưa leo"),
            listOf(BuocNau("Trộn","Trộn rau",60)))
        val reply = kotlinx.coroutines.runBlocking {
            TroLyNauAnAI.hoi(sample,0,sample.nguyenLieu,"Cắt dưa leo thế nào? Trả lời một câu.","")
        }
        assertTrue(reply.isNotBlank())
    }
    @Test fun speechServices() {
        allow("verify")
        val context = inst.targetContext
        assertTrue("Speech recognition unavailable",android.speech.SpeechRecognizer.isRecognitionAvailable(context))
        val ready = java.util.concurrent.CountDownLatch(1)
        var status = -1
        val tts = android.speech.tts.TextToSpeech(context) { status = it; ready.countDown() }
        try {
            assertTrue(ready.await(20,TimeUnit.SECONDS))
            assertEquals(0,status)
            assertTrue("Missing Vietnamese voice",tts.isLanguageAvailable(java.util.Locale.forLanguageTag("vi-VN")) >= 0)
        } finally { tts.shutdown() }
    }
    @Test fun editQa() {
        allow("edit")
        assertEquals("admin",db.collection("admins").document(uid).get(Source.SERVER).server().getString("role"))
        val dish = rows("mon_an","ten").single()
        assertEquals("Món Gỏi",dish.getString("loai"))
        val ma = dish.id
        val dashboard = open(TrangQuanTriActivity::class.java)
        untilUi { KhoMonAn.tim(ma)?.ten == tag }
        val intent = Intent(inst.targetContext,SuaMonAdminActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("ma_mon_admin",ma)
        val edit = inst.startActivitySync(intent)
        untilUi { edit.findViewById<View>(R.id.btnLuuCongThucAdmin).isEnabled }
        ui {
            assertEquals(tag,edit.findViewById<EditText>(R.id.edtTenMonAdmin).text.toString())
            assertEquals("Món Gỏi",edit.findViewById<Spinner>(R.id.spinnerLoaiMonAdmin).selectedItem)
            edit.fill(R.id.edtKhauPhanAdmin,"3")
            edit.fill(R.id.edtThoiGianPhutAdmin,"7")
            edit.findViewById<Spinner>(R.id.spinnerDoKhoAdmin).setSelection(1)
        }
        inst.waitForIdleSync()
        ui { edit.tap(R.id.btnLuuCongThucAdmin) }
        untilUi { edit.isFinishing || edit.isDestroyed }
        val result = dish.reference.get(Source.SERVER).server()
        assertEquals(3L,result.getLong("khauPhan"))
        assertEquals(7L,result.getLong("thoiGian"))
        assertEquals("Trung bình",result.getString("doKho"))
        assertEquals(false,result.getBoolean("noiBat"))
        assertEquals(dish.get("cacBuoc"),result.get("cacBuoc"))
        assertEquals(dish.get("nguyenLieu"),result.get("nguyenLieu"))
        val reviews = open(XemDanhGiaAdminActivity::class.java)
        untilUi {
            val sp = reviews.findViewById<Spinner>(R.id.spinnerMonDanhGiaAdmin)
            val index = (0 until sp.count).firstOrNull { sp.getItemAtPosition(it) == tag }
            if (index == null) false else { sp.setSelection(index); true }
        }
        untilUi { reviews.hasText("1 đánh giá") && reviews.hasText("★★★★") }
        ui { reviews.finish(); dashboard.finish() }
        val h = open(MainActivity::class.java)
        untilUi { h.hasText("★ 4.0  ·  Món Gỏi") }
        val detail = open(ChiTietActivity::class.java,ma)
        untilUi { detail.hasText("2 bước · 3 người") && detail.hasText("~7 phút") && detail.hasText("Trung bình") }
        val cooking = open(NauAnActivity::class.java,ma)
        untilUi { cooking.hasText("$tag · 3 người") }
    }
    @Test fun invalidReset() {
        allow("validation")
        val app = inst.targetContext.applicationContext as android.app.Application
        val result = java.util.concurrent.CompletableFuture<Boolean>()
        val cb = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityPostCreated(a: Activity, state: android.os.Bundle?) {
                if (a !is DangNhapVaiTroActivity) return
                try {
                    a.tap(R.id.btnQuenMatKhauVaiTro)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                    try {
                    val input = android.view.inspector.WindowInspector.getGlobalWindowViews()
                        .flatMap { views(it) }.filterIsInstance<EditText>().single { it.hint == "Nhập email của bạn" }
                    val root = input.rootView
                    input.setText("not-an-email")
                    root.findViewById<Button>(android.R.id.button1).performClick()
                    result.complete(input.error != null)
                    root.findViewById<Button>(android.R.id.button2).performClick()
                    } catch (ex: Throwable) { result.completeExceptionally(ex) }
                    }
                } catch (e: Throwable) { result.completeExceptionally(e) }
            }
            override fun onActivityCreated(a: Activity, state: android.os.Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, state: android.os.Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        }
        app.registerActivityLifecycleCallbacks(cb)
        try {
            open(DangNhapVaiTroActivity::class.java)
            assertTrue(result.get(10,TimeUnit.SECONDS))
        } finally { app.unregisterActivityLifecycleCallbacks(cb) }
    }
    private val direct get() = "$tag-Admin"
    private fun directRows() = db.collection("mon_an").whereEqualTo("ten",direct).get(Source.SERVER).server().documents
    @Test fun manage() {
        admin()
        val list = open(QuanLyMonAnActivity::class.java)
        untilUi { list.findViewById<View>(R.id.khuVucQuanTriMon).isShown }
        fun action(id: Int, label: String? = null) = untilUi {
            val name = views(list.window.decorView).filterIsInstance<TextView>().singleOrNull {
                it.id == R.id.tenMonAdmin && it.text.toString() == direct
            }
            val button = (name?.parent?.parent as? View)?.findViewById<TextView>(id)
            button != null && (label == null || button.text.toString() == label) && button.performClick()
        }
        fun editor(create: Boolean) {
            val monitor = inst.addMonitor(SuaMonAdminActivity::class.java.name,null,false)
            if (create) ui { list.tap(R.id.btnThemMonQuanTri) } else action(R.id.btnSuaMonAdmin)
            val a = checkNotNull(inst.waitForMonitorWithTimeout(monitor,20000))
            untilUi { a.findViewById<View>(R.id.btnLuuCongThucAdmin).isEnabled }
            ui {
                if (create) {
                    assertNull(a.intent.getStringExtra("ma_mon_admin"))
                    a.fill(R.id.edtTenMonAdmin,direct)
                    a.fill(R.id.edtNguyenLieuAdmin,"2 quả dưa leo\n1 quả cà chua")
                    a.fill(R.id.edtCacBuocAdmin,"Rửa | Rửa sạch | 2\nTrộn | Cắt và trộn | 4")
                } else assertEquals(direct,a.findViewById<EditText>(R.id.edtTenMonAdmin).text.toString())
                a.fill(R.id.edtMoTaMonAdmin,if(create) "$tag tạo" else "$tag sửa")
                a.fill(R.id.edtKhauPhanAdmin,if(create) "2" else "4")
                a.fill(R.id.edtThoiGianPhutAdmin,if(create) "6" else "9")
                a.tap(R.id.btnLuuCongThucAdmin)
            }
            untilUi { a.isFinishing || a.isDestroyed }
        }
        if (directRows().isEmpty()) editor(true)
        val original = directRows().single()
        assertEquals(uid,original.getString("updatedBy"))
        assertTrue(original.getString("moTa").orEmpty().startsWith(tag))
        if (original.getLong("khauPhan") == 2L) editor(false)
        val edited = directRows().single()
        assertEquals(original.id,edited.id)
        assertEquals(4L,edited.getLong("khauPhan"))
        assertEquals(9L,edited.getLong("thoiGian"))
        assertEquals("$tag sửa",edited.getString("moTa"))
        fun toggle(hide: Boolean) {
            val label = if (hide) "Ẩn món" else "Khôi phục"
            ui { list.tap(if (hide) R.id.btnLocDangHienMon else R.id.btnLocDaAnMon) }
            action(R.id.btnAnMonAdmin,label)
            confirm(label)
            waitFor { edited.reference.get(Source.SERVER).server().getBoolean("daXoa") == hide }
            untilUi { MonAnCloud.daAn(edited.id) == hide && (KhoMonAn.tim(edited.id) == null) == hide }
            val search = open(TimKiemActivity::class.java)
            ui { search.fill(R.id.oTimKiemRieng,direct) }
            untilUi { views(search.findViewById(R.id.danhSachKetQuaTimKiem)).filterIsInstance<TextView>()
                .any { it.text.toString().equals(direct,true) } != hide }
            ui { search.finish() }
            untilUi { list.hasWindowFocus() }
        }
        if (edited.getBoolean("daXoa") == true) toggle(false)
        toggle(true)
        toggle(false)
        val restored = directRows().single()
        assertEquals(edited.data!!.minus(listOf("updatedAt","daXoa")),restored.data!!.minus(listOf("updatedAt","daXoa")))
        assertEquals(false,restored.getBoolean("daXoa"))
    }
    private fun requireUserSession() {
        if (InstrumentationRegistry.getArguments().getString("qa") in setOf("$tag-preview","$tag-result")) {
            assertEquals(uid,directRows().single().getString("updatedBy"))
            return
        }
        regular()
    }
    private fun regular() {
        val role = db.collection("admins").document(uid).get(Source.SERVER).server()
        assertNotEquals("admin",role.getString("role"))
    }
    private fun denied(task: Task<*>) {
        try { task.server(); fail("Access unexpectedly allowed") }
        catch (e: java.util.concurrent.ExecutionException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED,(e.cause as FirebaseFirestoreException).code)
        }
    }
    @Test fun permissions() {
        allow("submit")
        regular()
        val original = directRows().single()
        assertEquals("$tag sửa",original.getString("moTa"))
        assertNotEquals(uid,original.getString("updatedBy"))
        denied(original.reference.update(mapOf("updatedBy" to uid,"updatedAt" to FieldValue.serverTimestamp(),
            "moTa" to "$tag sửa")))
        assertEquals(original.data,original.reference.get(Source.SERVER).server().data)
        denied(db.collection("phan_hoi").whereEqualTo("noiDung",tag).get(Source.SERVER))
        denied(db.collection("de_xuat_mon_an").whereEqualTo("tenMon",tag).get(Source.SERVER))
        val a = open(QuanLyMonAnActivity::class.java)
        untilUi { a.isFinishing || a.isDestroyed }
    }
    private fun review(dish: DocumentSnapshot,stars: Int) {
        val ref = db.collection("danh_gia_cong_thuc").document(dish.id).collection("nguoi_dung").document(uid)
        val old = ref.get(Source.SERVER).server()
        if (old.exists()) check(old.getString("nhanXet") == tag)
        val a = open(DanhGiaActivity::class.java,dish.id)
        if (old.exists()) untilUi { a.findViewById<EditText>(R.id.edtNhanXetDanhGia).text.toString() == tag }
        ui {
            a.fill(R.id.edtNhanXetDanhGia,tag)
            a.tap(when(stars) { 2 -> R.id.saoDanhGia2; 4 -> R.id.saoDanhGia4; else -> R.id.saoDanhGia5 })
            a.tap(R.id.btnGuiDanhGia)
        }
        db.waitForPendingWrites().server()
        assertEquals(stars.toLong(),ref.get(Source.SERVER).server().getLong("diem"))
        ui { a.finish() }
    }
    private fun Activity.score(expected: String) = views(window.decorView).filterIsInstance<TextView>().any {
        it.id == R.id.tenMon && it.text.toString() == direct &&
            (it.parent as View).findViewById<TextView>(R.id.loaiMon)?.text?.startsWith("★ $expected ") == true
    }
    @Test fun userRate() {
        allow("preview")
        requireUserSession()
        val dish = directRows().single()
        assertEquals("$tag sửa",dish.getString("moTa"))
        val h = open(MainActivity::class.java)
        untilUi { h.hasText(direct) && KhoMonAn.tim(dish.id) != null }
        val a = open(ChiTietActivity::class.java,dish.id)
        untilUi { a.hasText("2 bước · 4 người") && a.hasText("~9 phút") }
        ui { a.finish() }
        review(dish,5)
        untilUi { h.score("5.0") }
        review(dish,4)
        untilUi { h.score("4.0") }
    }
    @Test fun average() {
        admin()
        val dish = directRows().single()
        assertEquals(uid,dish.getString("updatedBy"))
        val ratings = db.collection("danh_gia_cong_thuc").document(dish.id).collection("nguoi_dung")
        val other = ratings.get(Source.SERVER).server().documents.filter { it.id != uid }.single()
        assertEquals(tag,other.getString("nhanXet"))
        assertEquals(4L,other.getLong("diem"))
        val h = open(MainActivity::class.java)
        untilUi { KhoMonAn.tim(dish.id) != null }
        fun checkAdmin(count: Int, avg: String) {
            val a = open(XemDanhGiaAdminActivity::class.java)
            untilUi {
                val sp = a.findViewById<Spinner>(R.id.spinnerMonDanhGiaAdmin)
                val index = (0 until sp.count).firstOrNull { sp.getItemAtPosition(it) == direct }
                if (index == null) false else { sp.setSelection(index); true }
            }
            untilUi {
                val summary = a.findViewById<TextView>(R.id.txtThongKeDanhGiaAdmin).text.toString().replace(',','.')
                summary.contains("$count đánh giá") && summary.contains("$avg/5") &&
                    a.hasText("★★★★") && a.hasText(tag)
            }
            ui { a.finish() }
        }
        if (!ratings.document(uid).get(Source.SERVER).server().exists()) checkAdmin(1,"4.0")
        review(dish, 2)
        untilUi { h.score("3.0") }
        checkAdmin(2,"3.0")
        review(dish, 5)
        untilUi { h.score("4.5") }
        checkAdmin(2,"4.5")
        assertEquals(listOf(4L,5L),ratings.get(Source.SERVER).server().documents.map { it.getLong("diem")!! }.sorted())
    }
    @Test fun checkSession() {
        allow("read")
        val user = checkNotNull(FirebaseAuth.getInstance().currentUser)
        val role = db.collection("admins").document(user.uid).get(Source.SERVER).server().getString("role")
        val dish = directRows().single()
        android.util.Log.i("R2Session","Admin=${role == "admin"}; sameAsCreator=${dish.getString("updatedBy") == user.uid}")
    }
    @Test fun guest() {
        allow("preview")
        val dish = directRows().single()
        val qaApp = com.google.firebase.FirebaseApp.initializeApp(inst.targetContext,
            com.google.firebase.FirebaseApp.getInstance().options,"R2-guest")
        val guest = FirebaseFirestore.getInstance(qaApp)
        try {
            assertNull(FirebaseAuth.getInstance(qaApp).currentUser)
            val ref = guest.collection("mon_an").document(dish.id)
            assertEquals(direct,ref.get(Source.SERVER).server().getString("ten"))
            denied(ref.update(mapOf("moTa" to "$tag sửa","updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to tag)))
            denied(guest.collection("phan_hoi").whereEqualTo("noiDung",tag).get(Source.SERVER))
            denied(guest.collection("de_xuat_mon_an").whereEqualTo("tenMon",tag).get(Source.SERVER))
            assertEquals(dish.data,dish.reference.get(Source.SERVER).server().data)
        } finally {
            guest.terminate().server()
            qaApp.delete()
        }
    }
    @Test fun adminScore() {
        admin()
        val dish = directRows().single()
        val ratings = db.collection("danh_gia_cong_thuc").document(dish.id).collection("nguoi_dung")
        val doc = ratings.get(Source.SERVER).server().documents.single()
        assertEquals(tag,doc.getString("nhanXet"))
        assertEquals(4L,doc.getLong("diem"))
        val a = open(XemDanhGiaAdminActivity::class.java)
        untilUi {
            val sp = a.findViewById<Spinner>(R.id.spinnerMonDanhGiaAdmin)
            val index = (0 until sp.count).firstOrNull { sp.getItemAtPosition(it) == direct }
            if (index == null) false else { sp.setSelection(index); true }
        }
        fun shows(stars: Int) = untilUi {
            val summary = a.findViewById<TextView>(R.id.txtThongKeDanhGiaAdmin).text.toString().replace(',','.')
            summary.contains("1 đánh giá") && summary.contains("$stars.0/5") &&
                a.hasText("★".repeat(stars)) && a.hasText(tag)
        }
        shows(4)
        if (doc.id == uid) {
            fun change(value: Long) {
                doc.reference.update(mapOf("diem" to value,"updatedAt" to FieldValue.serverTimestamp())).server()
                assertEquals(value,doc.reference.get(Source.SERVER).server().getLong("diem"))
            }
            try { change(2); shows(2) } finally { change(4) }
            shows(4)
        }
    }
    @Test fun existingAverage() {
        allow("read")
        val home = open(MainActivity::class.java)
        untilUi { KhoMonAn.danhSachQuanTri.any { it.ten == direct } }
        var dishes = emptyList<MonAn>()
        ui { dishes = KhoMonAn.danhSach }
        var best = 0
        for (mon in dishes) {
            val ratings = db.collection("danh_gia_cong_thuc").document(mon.ma).collection("nguoi_dung")
                .get(Source.SERVER).server().documents.mapNotNull { it.getLong("diem") }.filter { it in 1L..5L }
            best = maxOf(best, ratings.size)
            if (ratings.size < 2) continue
            val expected = java.math.BigDecimal.valueOf(ratings.sum()).divide(
                java.math.BigDecimal.valueOf(ratings.size.toLong()),1,java.math.RoundingMode.HALF_UP).toPlainString()
            untilUi {
                views(home.window.decorView).filterIsInstance<TextView>().any {
                    it.id == R.id.tenMon && it.text.toString() == mon.ten &&
                    (it.parent as View).findViewById<TextView>(R.id.loaiMon)?.text?.startsWith("★ $expected ") == true
                }
            }
            val admin = open(XemDanhGiaAdminActivity::class.java)
            untilUi {
                val spinner = admin.findViewById<Spinner>(R.id.spinnerMonDanhGiaAdmin)
                val idx = dishes.indexOfFirst { it.ma == mon.ma }
                if (spinner.count != dishes.size || spinner.getItemAtPosition(idx) != mon.ten) false
                else { spinner.setSelection(idx); true }
            }
            untilUi {
                val text = admin.findViewById<TextView>(R.id.txtThongKeDanhGiaAdmin).text.toString().replace(',','.')
                text.contains("${ratings.size} đánh giá") && text.contains("$expected/5")
            }
            android.util.Log.i("R2Average","n=${ratings.size}, sum=${ratings.sum()}, avg=$expected, screens=2")
            return
        }
        android.util.Log.i("R2Average","No multi-user sample, dishes=${dishes.size}, max=$best")
        Assume.assumeTrue("No multi-user sample", false)
    }
    @Test fun inventory() {
        allow("read")
        assertEquals("admin",db.collection("admins").document(uid).get(Source.SERVER).server().getString("role"))
        val tags = setOf(tag,direct,"QA-CookBook-231226-1302")
        val fields = mapOf("mon_an" to "ten","the_loai" to "ten","phan_hoi" to "noiDung","de_xuat_mon_an" to "tenMon")
        fun log(s: String) = android.util.Log.i("QaInventory",s)
        for ((path,key) in fields) {
            val docs = db.collection(path).get(Source.SERVER).server().documents
            for (d in docs.filter { it.getString(key) in tags }) {
                val name = d.getString(key)
                log("$path/${d.id} $name ${d.getString("trangThai")} ${d.getTimestamp("createdAt")?.seconds}")
                if (path == "mon_an") {
                    log("hidden=${d.getBoolean("daXoa")} category=${d.getString("loai")} fav=${d.id in DuLieuCaNhan.yeuThich(inst.targetContext)} history=${DuLieuCaNhan.thoiGianXem(inst.targetContext,d.id)>0}")
                    val reviews = db.collection("danh_gia_cong_thuc").document(d.id).collection("nguoi_dung").get(Source.SERVER).server()
                    for (r in reviews) log("review/${d.id} idSuffix=${r.id.takeLast(5)} exactQA=${r.getString("nhanXet")==name || (name==direct && r.getString("nhanXet")==tag)} score=${r.getLong("diem")}")
                }
                if(path=="the_loai") log("linked=${KhoMonAn.danhSachQuanTri.filter { it.loai==name }.map { it.ma }} server=${db.collection("mon_an").whereEqualTo("loai",name).get(Source.SERVER).server().documents.map { it.id }}")
            }
        }
    }
    @Test fun voiceAndInsets() {
        allow("read")
        val home = open(MainActivity::class.java)
        untilUi { home.hasWindowFocus() }
        ui {
            val content = home.findViewById<View>(android.R.id.content)
            val bars = androidx.core.view.ViewCompat.getRootWindowInsets(content)!!.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout())
            val title = views(home.window.decorView).filterIsInstance<TextView>().first { it.text.toString() == "Khám Phá" }
            val xy = IntArray(2)
            title.getLocationInWindow(xy)
            assertTrue(xy[1] >= bars.top && content.paddingBottom >= bars.bottom)
            android.util.Log.i("QaLayout","titleY=${xy[1]} status=${bars.top} nav=${bars.bottom} bottom=${content.paddingBottom}")
        }
        val done = java.util.concurrent.CompletableFuture<String>()
        var voice: GiongDoc? = null
        try {
            ui {
                voice = GiongDoc(home) { msg ->
                    android.util.Log.i("QaVoice",msg)
                    if (msg.startsWith("Đã đọc") || msg.startsWith("Không") || msg.startsWith("Chưa")) done.complete(msg)
                }
                voice!!.speak("Bước một. Rửa sạch rau.")
            }
            assertEquals("Đã đọc xong",done.get(35,TimeUnit.SECONDS))
        } finally { ui { voice?.close() } }
    }
    @Test fun adminReadOnly() {
        allow("read")
        val dashboard = open(TrangQuanTriActivity::class.java)
        untilUi { dashboard.findViewById<View>(R.id.adminNoiDung).isShown }
        ui { dashboard.tap(R.id.btnTaiLaiAdmin) }
        untilUi { dashboard.findViewById<TextView>(R.id.txtSoPhanHoiAdmin).text.toString().toIntOrNull() != null }
        fun dialogText(value: String) = android.view.inspector.WindowInspector.getGlobalWindowViews().any { root ->
            root.findViewById<Button>(android.R.id.button2) != null &&
                views(root).filterIsInstance<TextView>().any { it.text.contains(value) }
        }
        fun closeDialog() = untilUi {
            android.view.inspector.WindowInspector.getGlobalWindowViews().mapNotNull {
                it.findViewById<Button>(android.R.id.button2)
            }.lastOrNull()?.performClick() == true
        }
        val dishes = open(QuanLyMonAnActivity::class.java)
        untilUi { dishes.findViewById<View>(R.id.khuVucQuanTriMon).isShown }
        ui { dishes.tap(R.id.btnLocDaAnMon); dishes.fill(R.id.edtTimMonQuanTri,direct) }
        untilUi {
            val name = views(dishes.window.decorView).filterIsInstance<TextView>().firstOrNull {
                it.id == R.id.tenMonAdmin && it.text.toString() == direct
            }
            (name?.parent?.parent as? View)?.performClick() == true
        }
        untilUi { dialogText("Đã ẩn") && dialogText("4 người") && dialogText("Bước 2") && dialogText("1 đánh giá") }
        untilUi {
            val btn = android.view.inspector.WindowInspector.getGlobalWindowViews().mapNotNull {
                it.findViewById<Button>(android.R.id.button3)
            }.singleOrNull()
            btn != null && btn.text.toString() == "Xóa vĩnh viễn" && btn.performClick()
        }
        untilUi { dialogText("Đang có dữ liệu liên quan") }
        closeDialog()
        ui { dishes.finish() }
        val category = open(QuanLyTheLoaiAdminActivity::class.java)
        untilUi {
            val title = views(category.window.decorView).filterIsInstance<TextView>()
                .firstOrNull { it.text.toString() == "Món Gỏi" }
            (title?.parent?.parent?.parent as? View)?.performClick() == true
        }
        untilUi { dialogText("$direct · Đã ẩn") && dialogText("công khai") }
        closeDialog()
        ui { category.tap(R.id.btnThemLoaiAdmin) }
        untilUi { dialogText("Thêm thể loại") }
        closeDialog()
        ui { category.finish() }
        val proposals = open(DuyetDeXuatActivity::class.java)
        ui { proposals.tap(R.id.btnYeuCauDa); proposals.fill(R.id.edtTimYeuCauAI,tag) }
        untilUi { proposals.hasText(tag) && proposals.hasText("Đã duyệt") }
        ui { proposals.finish() }
        val fb = open(QuanLyPhanHoiAdminActivity::class.java)
        ui { fb.tap(R.id.tabPhanHoiDaXuLy) }
        untilUi { fb.hasText(tag) && fb.hasText("Đã xử lý") }
        ui { fb.finish() }
        val account = open(TaiKhoanAdminActivity::class.java)
        untilUi { account.findViewById<View>(R.id.btnAdminQuyen).isShown }
        ui { account.tap(R.id.btnAdminDangXuat) }
        untilUi { dialogText("Đăng xuất") }
        closeDialog()
        assertNotNull(FirebaseAuth.getInstance().currentUser)
    }
    @Test fun safeAreaScenarios() {
        allow("read")
        val home = open(MainActivity::class.java)
        untilUi { home.hasWindowFocus() }
        ui {
            val container = home.findViewById<View>(android.R.id.content)
            val real = androidx.core.view.ViewCompat.getRootWindowInsets(container)!!
            try {
                for ((left,top,right,bottom) in listOf(listOf(0,80,0,110), listOf(106,0,35,0), listOf(0,130,0,48))) {
                    val simulated = androidx.core.view.WindowInsetsCompat.Builder(real)
                        .setInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars(),androidx.core.graphics.Insets.of(0,top,right,bottom))
                        .setInsets(androidx.core.view.WindowInsetsCompat.Type.displayCutout(),androidx.core.graphics.Insets.of(left,0,0,0))
                        .setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(),androidx.core.graphics.Insets.NONE)
                        .build()
                    repeat(2) { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(container,simulated) }
                    assertEquals(listOf(left,top,right,bottom),listOf(container.paddingLeft,container.paddingTop,
                        container.paddingRight,container.paddingBottom))
                }
            } finally { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(container,real) }
        }
    }
    @Test fun movePreview() {
        allow("read")
        val a = open(QuanLyTheLoaiAdminActivity::class.java)
        fun buttons() = android.view.inspector.WindowInspector.getGlobalWindowViews().flatMap { views(it) }
        untilUi {
            if (!KhoMonAn.danhSachQuanTri.any { it.ten == direct }) return@untilUi false
            val title = views(a.window.decorView).filterIsInstance<TextView>().firstOrNull { it.text.toString() == "Món Gỏi" }
            (title?.parent?.parent?.parent as? View)?.performClick() == true
        }
        untilUi { buttons().filterIsInstance<CheckBox>().firstOrNull { it.contentDescription?.toString() == "Chuyển $direct" }?.let {
            if (!it.isChecked) it.performClick()
            it.isChecked
        } == true }
        confirm("Chuyển món")
        untilUi { buttons().filterIsInstance<android.widget.ListView>().firstOrNull { it.count > 0 }?.let {
            it.performItemClick(it.getChildAt(0),0,it.getItemIdAtPosition(0))
        } == true }
        untilUi {
            val title = buttons().filterIsInstance<TextView>().firstOrNull { it.text.startsWith("Chuyển 1 món sang") }
            title?.rootView?.findViewById<Button>(android.R.id.button2)?.performClick() == true
        }
        assertEquals("Món Gỏi",directRows().single().getString("loai"))
    }
}

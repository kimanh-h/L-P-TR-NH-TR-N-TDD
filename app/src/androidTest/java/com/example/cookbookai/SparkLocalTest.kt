package com.example.cookbookai

import android.app.Activity
import android.content.Intent
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*

/** Local-only, isolated app. Never use the project's default Firestore for fixtures. */
class SparkLocalTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun <T> Task<T>.await() = Tasks.await(this, 25, TimeUnit.SECONDS)
    private fun dialog(text: String, tap: Boolean = false) {
        repeat(80) {
            var found = false
            inst.runOnMainSync {
                val root = WindowInspector.getGlobalWindowViews().firstOrNull {
                    it.findViewById<TextView>(android.R.id.message)?.text?.contains(text) == true
                }
                found = root != null
                if (tap) root?.findViewById<Button>(android.R.id.button1)?.performClick()
            }
            if (found) return
            Thread.sleep(250)
        }
        fail("Missing dialog: $text")
    }
    @Test fun deleteHidden() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("spark") == "demo-only")
        val ctx = inst.targetContext
        val app = FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder()
            .setProjectId("demo-cookbook-test").setApplicationId("1:123456789:android:abcdef123456")
            .setApiKey("fake-emulator-only-key").build(), "spark-demo")
        val auth = FirebaseAuth.getInstance(app)
        auth.useEmulator("127.0.0.1",9099)
        val db = FirebaseFirestore.getInstance(app)
        db.useEmulator("127.0.0.1",8787)
        var activity: Activity? = null
        try {
            auth.signInWithEmailAndPassword("chef@example.com","demo-android-pass").await()
            val id = "cloud_AndroidDemo123456789"
            val ref = db.collection("mon_an").document(id)
            assertTrue(ref.get(Source.SERVER).await().getBoolean("daXoa") == true)
            val a = inst.startActivitySync(Intent(ctx,LienHeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            activity = a
            val dish = MonAn(id,"Món Android","Món Gỏi","",0,emptyList(),emptyList())
            inst.runOnMainSync { a.kiemTraXoa(dish,db,auth) }
            dialog("không thể khôi phục",true)
            dialog("Đã xóa vĩnh viễn")
            assertFalse(ref.get(Source.SERVER).await().exists())

            val uid = auth.currentUser!!.uid
            val cat = db.collection("the_loai").document("AndroidDemo123456789")
            val group = cat.get(Source.SERVER).await()
            val version = group.getTimestamp("updatedAt")!!
            val keep = db.collection("mon_an").document("cloud_KeepAndroid123456789")
            fun denied(task: Task<Boolean>) {
                try { task.await(); fail("Unexpected deletion") }
                catch (_: java.util.concurrent.ExecutionException) { }
            }
            denied(SparkAdmin.suaNhomRong(db,uid,cat.id,"Nhóm thử",version))
            val linked = keep.get(Source.SERVER).await()
            denied(SparkAdmin.xoaMon(db,uid,keep.id,"Món giữ",linked.getTimestamp("updatedAt")!!))
            assertTrue(cat.get(Source.SERVER).await().exists())
            keep.update(mapOf("loai" to "Món Xào", "loaiId" to FieldValue.delete(),
                "updatedBy" to uid,"updatedAt" to FieldValue.serverTimestamp())).await()
            SparkAdmin.suaNhomRong(db,uid,cat.id,"Nhóm thử",version,"Nhóm mới","").await()
            denied(SparkAdmin.suaNhomRong(db,uid,cat.id,"Nhóm thử",version))
            val changed = cat.get(Source.SERVER).await()
            SparkAdmin.suaNhomRong(db,uid,cat.id,"Nhóm mới",changed.getTimestamp("updatedAt")!!).await()
            assertFalse(cat.get(Source.SERVER).await().exists())
            assertTrue(keep.get(Source.SERVER).await().getBoolean("daXoa") == true)
        } finally {
            inst.runOnMainSync { activity?.finish() }
            db.terminate().await()
            app.delete()
        }
    }
}

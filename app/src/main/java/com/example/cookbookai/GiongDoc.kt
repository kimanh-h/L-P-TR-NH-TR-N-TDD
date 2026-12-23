package com.example.cookbookai

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Giữ yêu cầu đọc gần nhất trong khi Android kết nối bộ tổng hợp tiếng nói. */
internal class GiongDoc(context: Context, private val status: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var closed = false
    private var ready: Boolean? = null
    private var pending: String? = null
    private var current: String? = null
    private val tts = TextToSpeech(context.applicationContext) { code ->
        main.post { if (!closed) initVoice(code) }
    }

    private fun initVoice(code: Int) {
        val vi = Locale.forLanguageTag("vi-VN")
        ready = code == TextToSpeech.SUCCESS && tts.setLanguage(vi) >= TextToSpeech.LANG_AVAILABLE
        if (ready != true) {
            pending = null
            status("Chưa có giọng đọc tiếng Việt. Kiểm tra cài đặt chuyển văn bản thành giọng nói.")
            return
        }
        val local = tts.voices.orEmpty().filter {
            it.locale.language == "vi" && !it.isNetworkConnectionRequired &&
                "notInstalled" !in it.features.orEmpty()
        }.maxByOrNull { it.quality }
        if (local != null) tts.voice = local
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun show(id: String?, msg: String) {
                main.post { if (!closed && id != null && id == current) status(msg) }
            }
            override fun onStart(id: String?) = show(id, "Đang đọc hướng dẫn…")
            override fun onDone(id: String?) = show(id, "Đã đọc xong")
            @Deprecated("Android TTS")
            override fun onError(id: String?) = show(id, "Không đọc được. Hãy kiểm tra giọng tiếng Việt trên thiết bị.")
            override fun onError(id: String?, errorCode: Int) = show(id, "Không đọc được. Kiểm tra dữ liệu giọng nói và kết nối ($errorCode).")
        })
        pending?.let { pending = null; speak(it) }
    }

    fun speak(text: String) {
        if (closed || text.isBlank()) return
        when (ready) {
            null -> { pending = text; status("Đang chuẩn bị giọng đọc…") }
            false -> status("Cần cài giọng đọc tiếng Việt trong cài đặt Android.")
            true -> {
                val id = "cookbook_${System.nanoTime()}"
                current = id
                if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) {
                    status("Không khởi động được giọng đọc. Hãy kiểm tra cài đặt Android.")
                }
            }
        }
    }
    fun stop() {
        pending = null
        current = null
        if (ready == true) tts.stop()
    }
    fun close() {
        closed = true
        stop()
        main.removeCallbacksAndMessages(null)
        tts.shutdown()
    }
}

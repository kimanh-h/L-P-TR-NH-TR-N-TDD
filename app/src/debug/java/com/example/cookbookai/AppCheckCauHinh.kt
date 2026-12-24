package com.example.cookbookai

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

object AppCheckCauHinh {
    @Volatile private var daCai = false

    @Synchronized fun caiDat(context: Context) {
        if (daCai) return
        FirebaseApp.initializeApp(context.applicationContext)

        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )

        daCai = true
        Log.i("CookBookAppCheck", "DEBUG App Check")

        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnFailureListener {
                Log.w("CookBookAppCheck", "App Check error", it)
            }
    }
}

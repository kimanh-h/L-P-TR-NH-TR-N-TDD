package com.example.cookbookai

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

object AppCheckCauHinh {
    @Volatile private var daCai = false

    @Synchronized fun caiDat(context: Context) {
        if (daCai) return
        FirebaseApp.initializeApp(context.applicationContext)

        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )

        daCai = true
        Log.i("CookBookAppCheck", "RELEASE Play Integrity")
    }
}

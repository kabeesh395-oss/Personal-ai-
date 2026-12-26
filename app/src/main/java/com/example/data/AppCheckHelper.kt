package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

/** The public CI build intentionally has no default Firebase app. */
fun cloudConfigured(): Boolean = runCatching { FirebaseApp.getInstance() }.isSuccess

/** Signed, sideloaded builds use the provider registered for this Android app. */
@Synchronized
fun configureAppCheck(context: Context) {
    if (installed) return
    try {
        val app = if (cloudConfigured()) FirebaseApp.getInstance()
            else FirebaseApp.initializeApp(context.applicationContext) ?: return
        val siteKey = context.getString(R.string.recaptcha_site_key).trim()
        require(siteKey.isNotEmpty())
        FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        installed = true
    } catch (e: Exception) {
        Log.w("AppCheckInit", "App verification unavailable (${e.javaClass.simpleName})")
    }
}

private var installed = false

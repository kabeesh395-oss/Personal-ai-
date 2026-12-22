package com.example.ui.screens

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges

// The v1 IDs are append-only. Each flag has its own document so unrelated
// offline answers from two devices never replace each other.
internal class PracticeProgress(context: Context, private val uid: String?) {
    private val prefs = context.getSharedPreferences(
        "practice_v1_" + (uid?.let { "account_$it" } ?: "local"), Context.MODE_PRIVATE
    )
    private val flags = mutableStateMapOf<String, Boolean>()
    private val remote = uid?.let {
        runCatching {
            FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                .collection("users").document(it).collection("practiceV1")
        }.getOrNull()
    }
    var status by mutableStateOf(if (uid == null) "Saved on device" else "Waiting for sync")
        private set
    private var connected = false
    private val pending = mutableSetOf<String>()
    private val uploading = mutableSetOf<String>()

    init {
        prefs.all.forEach { (key, value) ->
            if (value is Boolean) flags[key] = value
            if (key.startsWith("pending_")) pending.add(key.removePrefix("pending_"))
        }
    }

    fun has(key: String) = flags[key] == true
    fun save(key: String, value: Boolean = true) {
        if (flags[key] == value) return
        flags[key] = value
        val edit = prefs.edit().putBoolean(key, value)
        if (uid != null) {
            pending.add(key)
            edit.putString("pending_$key", java.util.UUID.randomUUID().toString())
        }
        edit.apply()
        if (uid != null) upload(key)
    }

    private fun refresh() {
        status = when {
            !connected -> "Saved on device · sync unavailable"
            pending.isNotEmpty() -> "Saved on device · sync pending"
            else -> "Synced"
        }
    }

    private fun upload(key: String) {
        val collection = remote ?: return refresh()
        val token = prefs.getString("pending_$key", null) ?: return
        if (!uploading.add(key)) return
        refresh()
        collection.document(key).set(mapOf("value" to has(key))).addOnCompleteListener { task ->
            uploading.remove(key)
            if (prefs.getString("pending_$key", null) != token) {
                // A later edit may belong to another screen instance.
                if (prefs.getBoolean(key, false) == has(key)) upload(key)
            } else if (task.isSuccessful) {
                prefs.edit().remove("pending_$key").apply()
                pending.remove(key)
            } else connected = false
            refresh()
        }
    }

    fun listen(): () -> Unit {
        if (uid == null) return {}
        pending.toList().forEach { upload(it) }
        val registration = remote?.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            connected = error == null && snapshot != null && !snapshot.metadata.isFromCache
            if (snapshot != null && connected) {
                val edit = prefs.edit()
                for (doc in snapshot.documents) {
                    if (doc.id in pending || doc.metadata.hasPendingWrites()) continue
                    val value = doc.getBoolean("value") ?: continue
                    flags[doc.id] = value
                    edit.putBoolean(doc.id, value)
                }
                edit.apply()
            }
            refresh()
        }
        if (registration == null) refresh()
        return { registration?.remove() }
    }
}

@Composable
internal fun rememberPracticeProgress(uid: String?): PracticeProgress {
    val context = LocalContext.current.applicationContext
    val progress = remember(context, uid) { PracticeProgress(context, uid) }
    DisposableEffect(progress) {
        val stop = progress.listen()
        onDispose { stop() }
    }
    return progress
}

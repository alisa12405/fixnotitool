package com.hangn05.fixximitool.worker

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Watches Settings.System.MILLET_NO_RESTRICT_APP for silent removals by Xiaomi PowerKeeper
 * and triggers debounced recovery.
 */
class MilletContentObserver(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onMilletChanged: suspend () -> Unit
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private var debounceJob: Job? = null
    private var registered = false

    fun register() {
        if (registered) return
        val uri: Uri = Settings.System.getUriFor("MILLET_NO_RESTRICT_APP")
        context.contentResolver.registerContentObserver(uri, false, this)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        context.contentResolver.unregisterContentObserver(this)
        debounceJob?.cancel()
        registered = false
    }

    override fun onChange(selfChange: Boolean) {
        onChange(selfChange, null)
    }

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(3_000L)
            onMilletChanged()
        }
    }
}

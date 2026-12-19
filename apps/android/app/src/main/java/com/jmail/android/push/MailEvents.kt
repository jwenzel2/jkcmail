package com.jmail.android.push

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-process signal that new mail arrived, sent by the push service so an open
 * mail list reloads at once instead of waiting for a manual refresh.
 */
object MailEvents {
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Folder paths that just received mail. */
    val newMail: SharedFlow<String> = events.asSharedFlow()

    fun notifyNewMail(folder: String) {
        events.tryEmit(folder)
    }
}

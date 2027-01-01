package com.jmail.android.push

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-process signals that new mail arrived or the calendar changed, sent by the
 * push service so an open list reloads at once instead of waiting for a manual
 * refresh.
 */
object MailEvents {
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 8)

    /** Folder paths that just received mail. */
    val newMail: SharedFlow<String> = events.asSharedFlow()

    private val calendarEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The calendar changed, possibly in the web app. */
    val calendarChanged: SharedFlow<Unit> = calendarEvents.asSharedFlow()

    fun notifyCalendarChanged() {
        calendarEvents.tryEmit(Unit)
    }

    fun notifyNewMail(folder: String) {
        events.tryEmit(folder)
    }
}

package com.jmail.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Account settings the mail screens follow, observable so they react to a change. */
object MailSettings {
    var groupConversations by mutableStateOf(true)

    /** The signed-in user's address, to show their own messages as "me". Blank until known. */
    var selfEmail by mutableStateOf("")
}

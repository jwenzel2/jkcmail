package com.jmail.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The user's clock preference, observable so every shown time follows a change. */
object TimeFormat {
    var use24Hour by mutableStateOf(false)
}

package com.jmail.android.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Account settings the calendar follows, observable so it reacts to a change. */
object CalendarSettings {
    /** The first day of the week; 0 is Sunday. */
    var weekStart by mutableIntStateOf(0)
}

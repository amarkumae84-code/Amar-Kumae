package com.example.network

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateTimeProvider {
    fun currentDateTimeSummary(hindi: Boolean = true): String {
        val now = Date()
        return if (hindi) {
            val locale = Locale.forLanguageTag("hi-IN")
            val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
            val timeFmt = SimpleDateFormat("hh:mm a", locale)
            "आज ${dateFmt.format(now)} है और समय ${timeFmt.format(now)} है।"
        } else {
            val dateFmt = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US)
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
            "Today is ${dateFmt.format(now)} and the time is ${timeFmt.format(now)}."
        }
    }

    fun formattedShortTime(millis: Long): String {
        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formattedDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return fmt.format(Date(millis))
    }
}

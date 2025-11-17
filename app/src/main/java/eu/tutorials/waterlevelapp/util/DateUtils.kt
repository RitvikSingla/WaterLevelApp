package eu.tutorials.waterlevelapp.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun getFormattedTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

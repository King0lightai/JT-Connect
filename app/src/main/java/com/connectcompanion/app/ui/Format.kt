package com.connectcompanion.app.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val time = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val dayShort = DateTimeFormatter.ofPattern("EEE", Locale.US)
private val dayFull = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
private val stamp = DateTimeFormatter.ofPattern("MMM d · h:mm a", Locale.US)

fun LocalTime.label(): String = format(time)
fun LocalDate.short(): String = format(dayShort)
fun LocalDate.full(): String = format(dayFull)
fun timeRange(a: LocalTime, b: LocalTime) = "${a.label()} – ${b.label()}"

fun Long.duration(): String {
    val s = this / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun Long.stamp(): String = java.time.Instant.ofEpochMilli(this).atZone(java.time.ZoneId.systemDefault()).format(stamp)

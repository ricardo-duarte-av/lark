package pt.aguiarvieira.lark.ui.components

import android.icu.text.CompactDecimalFormat
import android.text.format.DateUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 12345 -> 12K */
fun formatCount(count: Long, locale: Locale = Locale.getDefault()): String =
    CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(count)

fun formatRelative(seconds: Long, now: Long = System.currentTimeMillis()): String =
    DateUtils.getRelativeTimeSpanString(
        seconds * 1000,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_ALL,
    ).toString()

fun formatDate(seconds: Long): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    .format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()))

fun formatDateTime(seconds: Long): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .format(Instant.ofEpochSecond(seconds).atZone(ZoneId.systemDefault()))

/** 65000 -> 1:05 */
fun formatDuration(milliseconds: Long): String = DateUtils.formatElapsedTime(milliseconds / 1000).removePrefix("0")

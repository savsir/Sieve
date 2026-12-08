package com.savsir.sieve.ui.components

/** Formats minutes since midnight as `HH:mm`. */
internal fun formatMinute(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

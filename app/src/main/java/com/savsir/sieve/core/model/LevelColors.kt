package com.savsir.sieve.core.model

object LevelColors {
    val DEFAULT: Map<Level, Int> = mapOf(
        Level.CRITICAL to 0xFFC62828.toInt(),
        Level.HIGH to 0xFFEF6C00.toInt(),
        Level.NORMAL to 0xFF1565C0.toInt(),
    )
}

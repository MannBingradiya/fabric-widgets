package com.widgets.widgetsapp

object CoverageProbe {
    fun classify(n: Int): String =
        when {
            n > 0 -> "positive"
            n < 0 -> "negative"
            else -> "zero"
        }
}

package com.widgets.widgetsapp

import android.content.Intent
import java.util.*

fun qualityProbe(intent: Intent): String? {
    val list: List<String> = ArrayList()
    return intent.getParcelableExtra("k", String::class.java)?.plus(list.size)
}

package com.mynasmah.mykamus.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * The [Activity] behind a context, or null. A view inflated by a Hilt fragment gets a wrapper around
 * the activity (not the activity itself), so `context as Activity` is not safe there.
 */
fun Context.findActivity(): Activity? {

    var current: Context? = this

    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }

    return current as? Activity
}

package com.mynasmah.mykamus.ui.view.home

import android.content.Intent

/** What another screen can ask of the home screen through the intent of MainActivity (both home screens, the View one and the Compose one, answer it). */
interface HomeRequests {
    fun handleRequests(intent: Intent?)
}

package com.mynasmah.mykamus.ui.view.intro

import android.os.Bundle
import androidx.fragment.app.Fragment

import com.github.appintro.AppIntro
import com.mynasmah.mykamus.R


/**
 * Created by anasa on 12/19/2017.
 */

class Intro : AppIntro() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addSlide(IntroSlider.newInstance(R.layout.intro_1))
        addSlide(IntroSlider.newInstance(R.layout.intro_2))
        addSlide(IntroSlider.newInstance(R.layout.intro_3))
        addSlide(IntroSlider.newInstance(R.layout.intro_4))

    }

    override fun onSkipPressed(currentFragment: Fragment?) {
        super.onSkipPressed(currentFragment)
        finish()
    }

    override fun onDonePressed(currentFragment: Fragment?) {
        super.onDonePressed(currentFragment)
        finish()
    }

}

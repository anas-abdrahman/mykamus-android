package com.mynasmah.mykamus.ui.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.mynasmah.mykamus.ui.view.home.FragmentKamus
import com.mynasmah.mykamus.utils.LANGUAGE

/**
 * Created by NASMAH on 8/16/2017.
 *
 * One dictionary page per language, in [LANGUAGE] order (Arab, Melayu, English).
 */
class PagerAdapter(fragmentManager: FragmentManager, lifecycle: Lifecycle) :
        FragmentStateAdapter(fragmentManager, lifecycle) {

    override fun getItemCount(): Int = LANGUAGE.values().size

    override fun createFragment(position: Int): Fragment =
            FragmentKamus.newInstance(LANGUAGE.values()[position].text)

    fun getPageTitle(position: Int): CharSequence = LANGUAGE.values()[position].text
}

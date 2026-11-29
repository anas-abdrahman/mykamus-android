package com.mynasmah.mykamus.ui.view.home


import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.navigation.NavigationView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.ui.adapter.PagerAdapter
import com.mynasmah.mykamus.ui.view.activity.ActivityBookmarks
import com.mynasmah.mykamus.ui.view.activity.ActivityHistory
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.ui.view.intro.Intro
import com.mynasmah.mykamus.ui.view.setting.ActivitySetting
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.DataSearch
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.searchView.FloatingSearchView
import com.mynasmah.mykamus.utils.searchView.suggestions.model.SearchSuggestion
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class FragmentHome : Fragment(), DataSearch, NavigationView.OnNavigationItemSelectedListener {

    private val viewModel: HomeViewModel by viewModels()

    /** The language of the page showing. Read from the pager, so it cannot disagree with it after a recreation. */
    val language: String
        get() = languageOf(if (this::viewPager.isInitialized) viewPager.currentItem else LANGUAGE.ARAB.code)

    private fun languageOf(page: Int): String = LANGUAGE.entries.firstOrNull { it.code == page }?.text ?: LANGUAGE.ARAB.text

    lateinit var et_search: FloatingSearchView
    lateinit var drawer_layout: DrawerLayout
    lateinit var nav_view: NavigationView
    lateinit var tabs: TabLayout
    lateinit var viewPager: ViewPager2

    private val historyLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            onHistorySelected(data)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // First run only: the intro is shown while the dictionary is copied (see HomeViewModel).
        if (viewModel.consumeIntro()) {
            startActivity(Intent(activity, Intro::class.java))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_kamus, container, false)
    }

    private fun setPage(num: Int) {
        if (viewPager.currentItem != num) {
            viewPager.setCurrentItem(num, false)
        }
    }

    private fun onHistorySelected(data: Intent) {

        val dataSearch = data.getStringExtra(Constants.EXTRA_HISTORY_TEXT) ?: return

        val page = when (data.getStringExtra(Constants.EXTRA_HISTORY_BAHASA)) {
            Constants.AR -> LANGUAGE.ARAB.code
            Constants.MY -> LANGUAGE.MELAYU.code
            Constants.EN -> LANGUAGE.ENGLISH.code
            else -> return
        }

        setPage(page)
        et_search.setSearchText(dataSearch)
        sendData(dataSearch)
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<FrameLayout>(R.id.adContainer_home)
                .loadAdaptiveBanner(viewLifecycleOwner, getString(R.string.app_ads_home))

        drawer_layout = view.findViewById(R.id.drawer_layout)
        viewPager = view.findViewById(R.id.viewPager)
        et_search = view.findViewById(R.id.et_search)
        nav_view = view.findViewById(R.id.nav_view)
        tabs = view.findViewById(R.id.tabs)

        et_search.setOnMenuItemClickListener {

            when (it.itemId) {
                R.id.menu_setting -> {
                    setActivity(ActivitySetting::class.java, Constants.RESULT_EMPTY)
                }
                R.id.menu_about -> {
                    onCreateDialog()
                }
            }
        }

        initDrawer(); initPager(); initViewListener(); setupSearchBar()
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)

        // The pager has its page back by now, but does not always announce it.
        viewPager.post { if (view != null) showPage(viewPager.currentItem) }
    }

    private fun setupSearchBar() {

        setupSuggestions()

        et_search.setDismissFocusOnItemSelection(true)

        et_search.setOnSearchListener(object : FloatingSearchView.OnSearchListener {
            override fun onSuggestionClicked(searchSuggestion: SearchSuggestion?) {
                if (searchSuggestion != null) {
                    sendData(searchSuggestion.body)
                }
            }

            override fun onSearchAction(currentQuery: String?) {
                if (currentQuery != null) {
                    sendData(currentQuery)
                }
            }
        })

        et_search.setOnBindSuggestionCallback { _, leftIcon, textView, item, _ ->

            val colorSuggestion = item as Suggestion

            // Read at bind time so the colors follow light/dark mode.
            val secondary = ContextCompat.getColor(requireContext(), R.color.text_secondary)
            val highlight = String.format("#%06X", 0xFFFFFF and ContextCompat.getColor(requireContext(), R.color.text_link))

            leftIcon.setImageDrawable(ResourcesCompat.getDrawable(resources, R.drawable.ic_search_black_24dp, null))
            leftIcon.setColorFilter(secondary)

            textView.setTextColor(secondary)
            val text = colorSuggestion.body.replace(et_search.query, "<font color='$highlight'>" + et_search.query + "</font>", true)

            textView.text = Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY)

        }

        et_search.attachNavigationDrawerToMenuButton(drawer_layout)

    }

    /** Autocomplete. The waiting and the lookup live in [HomeViewModel]; this only draws the list. */
    private fun setupSuggestions() {

        et_search.setOnQueryChangeListener { _, newQuery ->
            viewModel.onQueryChanged(newQuery, language)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.suggestions.collect { ui ->
                    when (ui) {
                        SuggestionsUi.Cleared -> {
                            et_search.swapSuggestions(emptyList())
                            et_search.hideProgress()
                        }
                        SuggestionsUi.Loading -> et_search.showProgress()
                        is SuggestionsUi.Loaded -> {
                            et_search.swapSuggestions(ui.items)
                            et_search.hideProgress()
                        }
                    }
                }
            }
        }
    }

    private fun initDrawer() {
        val toggle = ActionBarDrawerToggle(
                activity,
                drawer_layout,
                null,
                R.string.navigation_drawer_open,
                R.string.navigation_drawer_close
        )

        drawer_layout.addDrawerListener(toggle)
        nav_view.setNavigationItemSelectedListener(this)

        toggle.syncState()

        // Back closes an open drawer before it reaches the "Really Exit?" dialog in MainActivity.
        val closeDrawerOnBack = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                drawer_layout.closeDrawer(GravityCompat.START)
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, closeDrawerOnBack)
        drawer_layout.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                closeDrawerOnBack.isEnabled = true
            }

            override fun onDrawerClosed(drawerView: View) {
                closeDrawerOnBack.isEnabled = false
            }
        })

    }

    private fun initPager() {

        val adapter = PagerAdapter(childFragmentManager, viewLifecycleOwner.lifecycle)

        viewPager.adapter = adapter
        // Keep all three language pages alive so a search can be sent to any of them straight away.
        viewPager.offscreenPageLimit = adapter.itemCount - 1

        TabLayoutMediator(tabs, viewPager) { tab, position ->
            tab.text = adapter.getPageTitle(position)
        }.attach()

    }

    private fun initViewListener() {

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {

            override fun onPageSelected(position: Int) = showPage(position)

        })

    }

    /**
     * Points the search bar at the page showing: its hint, and the word that page last searched (so
     * the bar and the results agree, also after the screen was recreated).
     */
    private fun showPage(page: Int) {

        val language = languageOf(page)

        et_search.setSearchHint(getString(when (language) {
            LANGUAGE.ARAB.text -> R.string.label_ar
            LANGUAGE.MELAYU.text -> R.string.label_my
            else -> R.string.label_eg
        }))

        val query = childFragmentManager.fragments
                .filterIsInstance<FragmentKamus>()
                .firstOrNull { it.language == language }
                ?.query

        if (query != null) et_search.setSearchText(query) else et_search.clearQuery()
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {

        val id = item.itemId

        when (id) {
            R.id.nav_fav -> setActivity(ActivityBookmarks::class.java, Constants.RESULT_EMPTY)
            R.id.nav_history -> openHistory()
            R.id.nav_setting -> setActivity(ActivitySetting::class.java, Constants.RESULT_EMPTY)
            R.id.nav_about -> onCreateDialog()
            R.id.nav_exit -> (activity as? MainActivity)?.confirmExit()
            R.id.nav_web -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))
                startActivity(intent)
            }
        }

        drawer_layout.closeDrawer(GravityCompat.START)

        return true
    }

    override fun sendData(str: String) {

        // A late autocomplete list must not appear over the results of this search.
        viewModel.onSearchSubmitted(language)

        // The page for the current language; every language page is kept alive (see initPager).
        val page = childFragmentManager.fragments
                .filterIsInstance<FragmentKamus>()
                .firstOrNull { it.language == language }

        page?.searchKamus(str)
    }

    /** The history screen; a word picked there is searched again on this screen (see [onHistorySelected]). */
    fun openHistory() = setActivity(ActivityHistory::class.java, Constants.RESULT_HISTORY)

    fun setActivity(mClass: Class<*>, mResult: Int) {

        val intent = Intent(activity, mClass)

        if (mResult == Constants.RESULT_HISTORY) {
            historyLauncher.launch(intent)
        } else {
            startActivity(intent)
        }

    }

    internal fun onCreateDialog() {

        val builder = AlertDialog.Builder(requireContext())

        builder.setView(layoutInflater.inflate(R.layout.dialog_about, null))
                .setTitle(R.string.app_version)
                .setNegativeButton("Close") { dialog, _ -> dialog.dismiss() }

        builder.show()

    }

}

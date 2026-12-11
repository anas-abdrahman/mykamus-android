package com.mynasmah.mykamus.ui.view.home


import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.view.Gravity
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
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.ui.adapter.PagerAdapter
import com.mynasmah.mykamus.ui.widget.LanguageSelector
import com.mynasmah.mykamus.ui.widget.centerHint
import com.mynasmah.mykamus.ui.view.about.ActivityAbout
import com.mynasmah.mykamus.ui.view.offline.ActivityOfflinePack
import com.mynasmah.mykamus.ui.view.activity.ActivityBookmarks
import com.mynasmah.mykamus.ui.view.activity.ActivityDetails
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
class FragmentHome : Fragment(), DataSearch, HomeRequests, NavigationView.OnNavigationItemSelectedListener {

    private val viewModel: HomeViewModel by viewModels()

    /** The word of the "Discover a word" dialog (read from the database only when the dialog is first opened). */
    private val discoverViewModel: DiscoverViewModel by viewModels()

    /** The language of the page showing. Read from the pager, so it cannot disagree with it after a recreation. */
    val language: String
        get() = languageOf(if (this::viewPager.isInitialized) viewPager.currentItem else LANGUAGE.ARAB.code)

    private fun languageOf(page: Int): String = LANGUAGE.entries.firstOrNull { it.code == page }?.text ?: LANGUAGE.ARAB.text

    lateinit var et_search: FloatingSearchView
    lateinit var drawer_layout: DrawerLayout
    lateinit var nav_view: NavigationView
    lateinit var tabs: LanguageSelector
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
        val bahasa = data.getStringExtra(Constants.EXTRA_HISTORY_BAHASA) ?: return

        searchAgain(dataSearch, bahasa)
    }

    /** Searches [text] again on the page of [bahasa]: a word picked in the history or among the recent searches. */
    fun searchAgain(text: String, bahasa: String) {

        val page = when (bahasa) {
            Constants.AR -> LANGUAGE.ARAB.code
            Constants.MY -> LANGUAGE.MELAYU.code
            Constants.EN -> LANGUAGE.ENGLISH.code
            else -> return
        }

        setPage(page)
        et_search.setSearchText(text)
        sendData(text)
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

        view.findViewById<View>(R.id.btn_menu).setOnClickListener { drawer_layout.openDrawer(GravityCompat.START) }

        initDrawer(); initPager(); initViewListener(); setupSearchBar(); observeInstallFailure()

        view.findViewById<View>(R.id.btn_settings).setOnClickListener { startActivity(Intent(requireContext(), ActivitySetting::class.java)) }

        // Asked by another screen through the intent of MainActivity: the first start of this screen.
        handleRequests(requireActivity().intent)
    }

    /** The dictionary shortcut of the start page: put the cursor in the search field. */
    fun focusSearch() {
        et_search.setSearchFocused(true)
    }

    /**
     * What another screen can ask of the home screen through the intent of [MainActivity] (once: the request is removed
     * from the intent): put the cursor in the search field.
     */
    override fun handleRequests(intent: Intent?) {
        if (intent == null) return

        if (intent.getBooleanExtra(Constants.EXTRA_FOCUS_SEARCH, false)) {
            intent.removeExtra(Constants.EXTRA_FOCUS_SEARCH)
            view?.post { if (isAdded) focusSearch() }
        }
    }

    /** The dialog that says why the first-run copy of the dictionary failed. Retry runs the copy again. */
    private var installDialog: AlertDialog? = null

    private fun observeInstallFailure() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.installFailure.collect { kind ->
                    installDialog?.dismiss()
                    installDialog = null
                    if (kind != null) {
                        installDialog = AlertDialog.Builder(requireContext())
                                .setTitle(R.string.error_install_title)
                                .setMessage(kind.messageRes())
                                .setCancelable(false)
                                .setPositiveButton(R.string.error_retry) { _, _ -> viewModel.retryInstall() }
                                .setNegativeButton(R.string.error_close, null)
                                .show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        installDialog?.dismiss()
        installDialog = null
        super.onDestroyView()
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
            // The row is HTML: the word is escaped first, so a "<" or "&" in it is shown as it is and never read as markup.
            val typed = android.text.TextUtils.htmlEncode(et_search.query)
            val text = android.text.TextUtils.htmlEncode(colorSuggestion.body).replace(typed, "<font color='$highlight'>$typed</font>", true)

            textView.text = Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY)

        }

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

        // The pill under the language follows the pages, so it slides with a tap and with a swipe alike.
        tabs.attach(viewPager, (0 until adapter.itemCount).map { position ->
            when (position) {
                LANGUAGE.ARAB.code -> R.string.tab_arab
                LANGUAGE.MELAYU.code -> R.string.tab_melayu
                else -> R.string.tab_english
            }
        })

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

        alignSearchField(language == LANGUAGE.ARAB.text)

        restoreQuery(language)
    }

    /** The search bar shows what the page of [language] last searched, or nothing when it shows its start page. */
    private fun restoreQuery(language: String) {

        val query = childFragmentManager.fragments
                .filterIsInstance<FragmentKamus>()
                .firstOrNull { it.language == language }
                ?.query

        if (query != null) et_search.setSearchText(query) else et_search.clearQuery()
    }

    /** Whether the search field centres what is typed too (Arabic does; Latin text goes to the start), see [alignSearchField]. */
    private var arabicField = false

    /** Applies the gravity of the search field again after the language (and so [arabicField]) changed; set by [alignSearchField]. */
    private var applyFieldAlignment: (() -> Unit)? = null

    /**
     * The hint is in the middle of the search field in every language. Arabic is written right to left and stays centred while it
     * is typed; Malay and English go to the start of the field once typed. Only the alignment changes: the field's insets keep the
     * text clear of the search and clear icons, and what is typed, the caret and the keyboard behave as in any text field.
     */
    private fun alignSearchField(arabic: Boolean) {

        val input = et_search.findViewById<EditText>(R.id.search_bar_text) ?: return

        arabicField = arabic
        input.textDirection = if (arabic) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR

        if (applyFieldAlignment == null) applyFieldAlignment = input.centerHint { arabicField }

        applyFieldAlignment?.invoke()
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {

        val id = item.itemId

        when (id) {
            R.id.nav_fav -> openFavorites()
            R.id.nav_history -> openHistory()
            R.id.nav_discover -> showDiscover()
            R.id.nav_offline -> setActivity(ActivityOfflinePack::class.java, Constants.RESULT_EMPTY)
            R.id.nav_setting -> setActivity(ActivitySetting::class.java, Constants.RESULT_EMPTY)
            R.id.nav_about -> setActivity(ActivityAbout::class.java, Constants.RESULT_EMPTY)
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

        // Nothing typed is not a search: the bar goes back to what this page last searched (nothing is looked up or recorded).
        if (str.isBlank()) {
            restoreQuery(language)
            return
        }

        // A late autocomplete list must not appear over the results of this search.
        viewModel.onSearchSubmitted(language)

        // The page for the current language; every language page is kept alive (see initPager).
        val page = childFragmentManager.fragments
                .filterIsInstance<FragmentKamus>()
                .firstOrNull { it.language == language }

        page?.searchKamus(str)
    }

    /**
     * The history screen, on [forLanguage] (the language of the page showing by default); a word picked there is searched again
     * on this screen (see [onHistorySelected]).
     */
    fun openHistory(forLanguage: String = language) {
        historyLauncher.launch(Intent(requireContext(), ActivityHistory::class.java).putExtra(Constants.EXTRA_BAHASA, forLanguage))
    }

    /** The favorites screen, on [forLanguage] (the language of the page showing by default). */
    fun openFavorites(forLanguage: String = language) {
        startActivity(Intent(requireContext(), ActivityBookmarks::class.java).putExtra(Constants.EXTRA_BAHASA, forLanguage))
    }

    /** "Discover a word": one real entry of the dictionary in a dialog (it is read from the database, never invented). */
    private fun showDiscover() {

        val content = layoutInflater.inflate(R.layout.dialog_discover, null)

        val dialog = AlertDialog.Builder(requireContext())
                .setTitle(R.string.home_discover_title)
                .setView(content)
                .setNeutralButton(R.string.home_discover_another, null)
                .setPositiveButton(R.string.discover_open, null)
                .create()

        dialog.show()

        // The buttons that act without closing the dialog (a new word) are wired after show().
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { discoverViewModel.another() }

        val watching = viewLifecycleOwner.lifecycleScope.launch {
            discoverViewModel.entry.collect { entry ->

                val arabic = content.findViewById<TextView>(R.id.txt_discover_arabic)
                val sub = content.findViewById<TextView>(R.id.txt_discover_arabic_sub)
                val malay = content.findViewById<TextView>(R.id.txt_discover_malay)
                val english = content.findViewById<TextView>(R.id.txt_discover_english)

                val open = dialog.getButton(AlertDialog.BUTTON_POSITIVE)

                if (entry == null) {
                    arabic.text = ""
                    sub.visibility = View.GONE
                    malay.setText(R.string.discover_nothing)
                    english.text = ""
                    open.isEnabled = false
                } else {
                    val description = entry.arab_2.orEmpty().trim()
                    arabic.text = entry.arab_1.orEmpty()
                    sub.text = description
                    sub.visibility = if (description.isEmpty() || description == Constants.EXTRA_EMPTY.trim()) View.GONE else View.VISIBLE
                    malay.text = entry.melayu.orEmpty()
                    english.text = entry.english.orEmpty()
                    open.isEnabled = true
                    open.setOnClickListener {
                        startActivity(ActivityDetails.intent(requireContext(), language, entry))
                        dialog.dismiss()
                    }
                }
            }
        }

        // Nothing of the dialog outlives it.
        dialog.setOnDismissListener { watching.cancel() }
    }

    fun setActivity(mClass: Class<*>, mResult: Int) {

        val intent = Intent(activity, mClass)

        if (mResult == Constants.RESULT_HISTORY) {
            historyLauncher.launch(intent)
        } else {
            startActivity(intent)
        }

    }

}

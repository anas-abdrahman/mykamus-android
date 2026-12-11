package com.mynasmah.mykamus.ui.view.home


import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.adapter.KamusAdapter
import com.mynasmah.mykamus.ui.adapter.SuggestAdapter
import com.mynasmah.mykamus.ui.view.activity.ActivityDetails
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.ui.Motion
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.searchView.FloatingSearchView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch


/**
 * One language page (Arabic, Malay or English). It only draws the [SearchUi] its [KamusViewModel]
 * holds, so the results are still there after a rotation.
 *
 * Created by NASMAH on 8/16/2017.
 */
@AndroidEntryPoint
class FragmentKamus : Fragment() {

    companion object {

        /** How long a search may take before the page shows it is waiting. The dictionary usually answers in less. */
        private const val SKELETON_DELAY_MS = 150L

        fun newInstance(language: String): FragmentKamus {

            val bundle = Bundle()
            val fragment = FragmentKamus()

            bundle.putString(Constants.TAG_BAHASA, language)

            fragment.arguments = bundle

            return fragment
        }
    }

    private val viewModel: KamusViewModel by viewModels()
    private val recentViewModel: RecentSearchesViewModel by viewModels()

    /** The language this page searches (arab, melayu or english). */
    val language: String?
        get() = arguments?.getString(Constants.TAG_BAHASA)

    private lateinit var layoutDashboard: View
    private lateinit var layoutResult: LinearLayout
    private lateinit var layoutNoResult: View
    private lateinit var layoutSuggestion: LinearLayout
    private lateinit var layoutError: View
    private lateinit var txtErrorMessage: TextView
    private lateinit var txtRetry: TextView

    /** The word the Retry button searches again: the one whose search failed. */
    private var retryQuery: String? = null

    private lateinit var txtResult: TextView
    private lateinit var layoutSkeleton: View
    private lateinit var layoutRecent: LinearLayout
    private lateinit var txtRecentEmpty: View
    private lateinit var txtRecentSeeAll: View
    private lateinit var txtGreeting: View
    private lateinit var txtGreetingSub: View

    /** A search that has not answered within [SKELETON_DELAY_MS] shows the skeleton; an answer that comes sooner never does. */
    private val showSkeleton = Runnable { revealSkeleton() }

    private lateinit var progressBar: ProgressBar
    private lateinit var listResult: RecyclerView
    private lateinit var listSuggest: ListView

    /**
     * The state already on screen. A fragment that is stopped and started again (coming back from the
     * details screen) is handed the same state: skipping it keeps the list, and where the user had
     * scrolled to, untouched.
     */
    private var rendered: SearchUi? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.include_kamus_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        layoutDashboard = view.findViewById(R.id.layout_dashboard)
        layoutResult = view.findViewById(R.id.layout_result)
        layoutNoResult = view.findViewById(R.id.layout_no_result)
        layoutSuggestion = view.findViewById(R.id.layout_suggestion)
        layoutError = view.findViewById(R.id.layout_error)
        txtErrorMessage = view.findViewById(R.id.txt_error_message)
        txtRetry = view.findViewById(R.id.txt_retry)

        txtResult = view.findViewById(R.id.txt_result)
        listResult = view.findViewById(R.id.list_result)

        layoutSkeleton = view.findViewById(R.id.layout_skeleton)
        layoutRecent = view.findViewById(R.id.layout_recent)
        txtRecentEmpty = view.findViewById(R.id.txt_recent_empty)
        txtRecentSeeAll = view.findViewById(R.id.txt_recent_see_all)
        txtGreeting = view.findViewById(R.id.txt_utama)
        txtGreetingSub = view.findViewById(R.id.txt_greeting_sub)
        progressBar = view.findViewById(R.id.progressBar)
        listSuggest = view.findViewById(R.id.list_suggest)

        listResult.layoutManager = LinearLayoutManager(context, RecyclerView.VERTICAL, false)

        txtResult.setOnClickListener { viewModel.clear() }
        // A new search of the same word: the user's Retry starts a new incident (docs/architecture/SPRINT_4_PLAN.md, 6.1.3).
        txtRetry.setOnClickListener { retryQuery?.let { viewModel.search(it) } }
        // The shortcuts of the start page. The dictionary is the search field above; History goes through the home screen, which is
        // the one that searches the word picked there again. The offline pack is in Settings and the More menu.
        view.findViewById<View>(R.id.card_dictionary).setOnClickListener { (parentFragment as? FragmentHome)?.focusSearch() }
        // The favorites and the history are kept per language: they open on the language of this page.
        view.findViewById<View>(R.id.card_favorites).setOnClickListener { (parentFragment as? FragmentHome)?.openFavorites(language.orEmpty()) }
        txtRecentSeeAll.setOnClickListener { (parentFragment as? FragmentHome)?.openHistory(language.orEmpty()) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }
                // Only the searches made in this page's language (the Arabic page lists Arabic searches only).
                launch { recentViewModel.recent(language.orEmpty()).collect { showRecent(it) } }
                // The welcome is for a user who has not searched yet; once they have, the page is just their shortcuts and searches.
                launch {
                    recentViewModel.hasSearched().collect { searched ->
                        val visibility = if (searched) View.GONE else View.VISIBLE
                        txtGreeting.visibility = visibility
                        txtGreetingSub.visibility = visibility
                    }
                }

                // A star changed elsewhere (the details screen) shows here without redrawing the list.
                launch { viewModel.bookmarkedIds.collect { (listResult.adapter as? KamusAdapter)?.bookmarkedIds = it } }
            }
        }
    }

    override fun onDestroyView() {
        // Nothing animated or scheduled by this page outlives its view.
        view?.removeCallbacks(showSkeleton)
        layoutDashboard.animate().cancel()
        layoutResult.animate().cancel()
        layoutNoResult.animate().cancel()
        layoutError.animate().cancel()
        rendered = null
        super.onDestroyView()
    }

    /** The recent searches of this language on the start page: up to five rows, or the line that says there are none yet. */
    private fun showRecent(items: List<History>) {

        layoutRecent.removeAllViews()

        for (entry in items) {

            val row = layoutInflater.inflate(R.layout.item_recent_search, layoutRecent, false)

            row.findViewById<TextView>(R.id.txt_recent_word).text = entry.text
            row.setOnClickListener { (parentFragment as? FragmentHome)?.searchAgain(entry.text.orEmpty(), entry.bahasa.orEmpty()) }

            layoutRecent.addView(row)
        }

        layoutRecent.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        txtRecentEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        txtRecentSeeAll.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    /** Called [SKELETON_DELAY_MS] after a search started and only if it is still running: a real wait. */
    private fun revealSkeleton() {
        if (view == null || rendered !is SearchUi.Searching) return

        resetView()
        layoutSkeleton.visibility = View.VISIBLE
        progressBar.visibility = View.VISIBLE
        Motion.appear(layoutSkeleton, Motion.SHORT)
    }

    /** The word this page last searched, for the search bar; null while it shows the start page. */
    val query: String?
        get() = viewModel.state.value.queryOrNull

    /** Searches [query] on this page. Called by the home screen's search bar. */
    fun searchKamus(query: String) = viewModel.search(query)

    /** Back to the start page (the Home button of the bottom navigation). */
    fun showStart() = viewModel.clear()

    private fun render(state: SearchUi) {

        if (state === rendered) return

        val first = rendered == null
        rendered = state

        view?.removeCallbacks(showSkeleton)

        // A search that answers at once changes nothing on screen until it has the answer: no flash of loading.
        if (state is SearchUi.Searching) {
            view?.postDelayed(showSkeleton, SKELETON_DELAY_MS)
            return
        }

        resetView()

        when (state) {

            SearchUi.Idle -> {
                layoutDashboard.visibility = View.VISIBLE
                if (!first) Motion.appear(layoutDashboard)
            }

            is SearchUi.Searching -> Unit   // handled above

            is SearchUi.Results -> {
                layoutResult.visibility = View.VISIBLE
                // "30 results for water": what was found, not a count of searches.
                txtResult.text = resources.getQuantityString(R.plurals.search_results, state.items.size, state.items.size, state.query)

                val adapter = KamusAdapter(
                        language = language.orEmpty(),
                        query = state.query,
                        onBookmark = { view, kamus, bookmarked ->
                            viewModel.setBookmarked(kamus, bookmarked)
                            Snackbar.make(view, if (bookmarked) R.string.bookmark_added else R.string.bookmark_removed, Snackbar.LENGTH_SHORT)
                                    .show()
                        },
                        onOpen = ::openDetails
                )
                adapter.bookmarkedIds = viewModel.bookmarkedIds.value
                adapter.submitList(state.items)
                listResult.adapter = adapter

                // The rows of a new list appear one after the other; a list that is only redrawn (coming back) does not.
                Motion.staggerRows(listResult)
                Motion.appear(txtResult, Motion.SHORT)
            }

            is SearchUi.NoResult -> {
                layoutNoResult.visibility = View.VISIBLE
                Motion.appear(layoutNoResult)
                showSuggestions(state.suggestions)
            }

            // No "Did you mean" here: the dictionary could not be read, so nothing it holds is known.
            is SearchUi.Error -> {
                layoutError.visibility = View.VISIBLE
                txtErrorMessage.setText(state.kind.messageRes())
                retryQuery = state.query
                Motion.appear(layoutError)
            }
        }
    }

    private fun resetView() {

        layoutDashboard.visibility = View.GONE
        layoutResult.visibility = View.GONE
        layoutNoResult.visibility = View.GONE
        layoutSuggestion.visibility = View.GONE
        layoutError.visibility = View.GONE
        layoutSkeleton.visibility = View.GONE

        progressBar.visibility = View.GONE
    }

    /** The "Did you mean :" block. It stays hidden when there is nothing to suggest. */
    private fun showSuggestions(suggestions: List<String>) {

        if (suggestions.isEmpty()) return

        listSuggest.adapter = SuggestAdapter(requireContext(), suggestions)

        listSuggest.setOnItemClickListener { _, _, position, _ ->

            val word = suggestions[position]

            viewModel.search(word)

            requireActivity().findViewById<FloatingSearchView>(R.id.et_search).setSearchText(word)
        }

        layoutSuggestion.visibility = View.VISIBLE
    }

    private fun openDetails(kamus: Kamus): Unit = startActivity(ActivityDetails.intent(requireContext(), language, kamus))

}

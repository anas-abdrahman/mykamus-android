package com.mynasmah.mykamus.ui.view.home


import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.mynasmah.mykamus.ui.view.activity.ActivityBookmarks
import com.mynasmah.mykamus.ui.view.activity.ActivityDetails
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
        fun newInstance(language: String): FragmentKamus {

            val bundle = Bundle()
            val fragment = FragmentKamus()

            bundle.putString(Constants.TAG_BAHASA, language)

            fragment.arguments = bundle

            return fragment
        }
    }

    private val viewModel: KamusViewModel by viewModels()

    /** The language this page searches (arab, melayu or english). */
    val language: String?
        get() = arguments?.getString(Constants.TAG_BAHASA)

    private val description: String
        get() = getString(when (language) {
            Constants.AR -> R.string.bahasa_arab
            Constants.MY -> R.string.bahasa_melayu
            else -> R.string.bahasa_english
        })

    private val layoutResource: Int
        get() = when (language) {
            Constants.AR -> R.layout.listview_kamus_ar
            Constants.MY -> R.layout.listview_kamus_my
            else -> R.layout.listview_kamus_en
        }

    private lateinit var layoutDashboard: LinearLayout
    private lateinit var layoutResult: LinearLayout
    private lateinit var layoutNoResult: LinearLayout
    private lateinit var layoutSuggestion: LinearLayout

    private lateinit var txtResult: TextView
    private lateinit var txtQuestion: TextView
    private lateinit var txtLabel: TextView
    private lateinit var txtQuickHistory: TextView
    private lateinit var txtQuickBookmark: TextView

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

        txtLabel = view.findViewById(R.id.txt_utama)
        txtResult = view.findViewById(R.id.txt_result)
        listResult = view.findViewById(R.id.list_result)

        txtQuestion = view.findViewById(R.id.txt_question)
        progressBar = view.findViewById(R.id.progressBar)
        listSuggest = view.findViewById(R.id.list_suggest)

        txtQuickHistory = view.findViewById(R.id.txt_quick_history)
        txtQuickBookmark = view.findViewById(R.id.txt_quick_bookmark)

        listResult.layoutManager = LinearLayoutManager(context, RecyclerView.VERTICAL, false)

        txtResult.setOnClickListener { viewModel.clear() }
        // Through the home screen, which is the one that searches the word picked in the history again.
        txtQuickHistory.setOnClickListener { (parentFragment as? FragmentHome)?.openHistory() }
        txtQuickBookmark.setOnClickListener { startActivity(Intent(requireContext(), ActivityBookmarks::class.java)) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it) } }

                // A star changed elsewhere (the details screen) shows here without redrawing the list.
                launch { viewModel.bookmarkedIds.collect { (listResult.adapter as? KamusAdapter)?.bookmarkedIds = it } }
            }
        }
    }

    override fun onDestroyView() {
        rendered = null
        super.onDestroyView()
    }

    /** The word this page last searched, for the search bar; null while it shows the start page. */
    val query: String?
        get() = viewModel.state.value.queryOrNull

    /** Searches [query] on this page. Called by the home screen's search bar. */
    fun searchKamus(query: String) = viewModel.search(query)

    private fun render(state: SearchUi) {

        if (state === rendered) return
        rendered = state

        resetView()

        when (state) {

            SearchUi.Idle -> {
                layoutDashboard.visibility = View.VISIBLE
                txtLabel.text = description

                txtQuickBookmark.visibility = View.VISIBLE
                txtQuickHistory.visibility = View.VISIBLE
                txtQuestion.visibility = View.VISIBLE
            }

            is SearchUi.Searching -> {
                layoutDashboard.visibility = View.VISIBLE
                progressBar.visibility = View.VISIBLE
                txtLabel.setText(R.string.sedang_cari)
            }

            is SearchUi.Results -> {
                layoutResult.visibility = View.VISIBLE
                txtResult.text = getString(R.string.total_searches, state.items.size, state.query)

                val adapter = KamusAdapter(
                        language = language.orEmpty(),
                        layout = layoutResource,
                        onBookmark = { view, kamus, bookmarked ->
                            viewModel.setBookmarked(kamus, bookmarked)
                            Snackbar.make(view, if (bookmarked) R.string.bookmark_added else R.string.bookmark_removed, Snackbar.LENGTH_SHORT).show()
                        },
                        onOpen = ::openDetails
                )
                adapter.bookmarkedIds = viewModel.bookmarkedIds.value
                adapter.submitList(state.items)
                listResult.adapter = adapter
            }

            is SearchUi.NoResult -> {
                layoutNoResult.visibility = View.VISIBLE
                showSuggestions(state.suggestions)
            }
        }
    }

    private fun resetView() {

        layoutDashboard.visibility = View.GONE
        layoutResult.visibility = View.GONE
        layoutNoResult.visibility = View.GONE
        layoutSuggestion.visibility = View.GONE

        txtQuickBookmark.visibility = View.GONE
        txtQuickHistory.visibility = View.GONE
        txtQuestion.visibility = View.GONE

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

    private fun openDetails(kamus: Kamus) {

        val intent = Intent(requireContext(), ActivityDetails::class.java)

        intent.putExtra(Constants.EXTRA_BAHASA, language)
        intent.putExtra(Constants.EXTRA_ERTI_0, kamus.id)
        intent.putExtra(Constants.EXTRA_ERTI_1, kamus.arab_1)
        intent.putExtra(Constants.EXTRA_ERTI_2, kamus.arab_2)
        intent.putExtra(Constants.EXTRA_ERTI_3, kamus.melayu)
        intent.putExtra(Constants.EXTRA_ERTI_4, kamus.english)

        startActivity(intent)
    }

}

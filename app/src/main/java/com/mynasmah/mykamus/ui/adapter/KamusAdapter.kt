package com.mynasmah.mykamus.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.asArabic
import com.mynasmah.mykamus.utils.asLatin
import com.mynasmah.mykamus.ui.HighlightText
import com.mynasmah.mykamus.ui.widget.FavoriteButton
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import androidx.core.content.ContextCompat

/**
 * The word rows of the results and of the bookmarks screen: hand it the words with [submitList].
 *
 * The adapter holds no saved data of its own: which rows are starred comes from [bookmarkedIds],
 * which the screen keeps up to date from the bookmark repository, and a tap on a star is passed
 * to [onBookmark] together with what the star now shows.
 *
 * @param language the page the words belong to, or "favorite" on the favorites screen. It decides which language is
 *                 the headline of a row (the one that was searched) and how a word is shared.
 * @param query    what was searched: the part of the headline that matches it is shown in red (empty where nothing was searched)
 * @param onOpen   a tap on the row; null where the row is not tappable
 */
class KamusAdapter(
        language: String,
        @LayoutRes private val layout: Int = R.layout.item_entry,
        private val query: String = "",
        private val onBookmark: (view: View, kamus: Kamus, bookmarked: Boolean) -> Unit,
        private val onOpen: ((Kamus) -> Unit)? = null
) : ListAdapter<Kamus, KamusAdapter.Holder>(Diff) {

    /** The language of the words: the headline of a row is in it. The favorites screen changes it when the user picks another. */
    var language: String = language
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    /** The ids of the starred words. Setting it redraws the stars only, so the scroll position is kept. */
    var bookmarkedIds: Set<Int> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, STAR_CHANGED)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {

        val holder = Holder(LayoutInflater.from(parent.context).inflate(layout, parent, false))

        holder.btnFav.setOnClickListener { view ->
            // The heart has already flipped itself by the time this runs.
            itemOf(holder)?.let { onBookmark(view, it, holder.btnFav.isChecked) }
        }

        holder.btnShare.setOnClickListener {
            itemOf(holder)?.let {
                Constants.shareText(holder.itemView.context, language,
                        it.arab_1.orEmpty(), it.arab_2.orEmpty(), it.melayu.orEmpty(), it.english.orEmpty())
            }
        }

        onOpen?.let { open ->
            holder.itemView.setOnClickListener { itemOf(holder)?.let(open) }
        }

        // The "Details" link is part of the row: it opens the same screen as a tap on the row.
        holder.itemView.findViewById<View>(R.id.txt_open_details)?.visibility = if (onOpen == null) View.GONE else View.VISIBLE

        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {

        val kamus = getItem(position)

        holder.txt0.text = kamus.id.toString()

        bindWords(holder, kamus)
        showStar(holder, kamus)
    }

    /**
     * The headline is the language that was searched (Arabic on the Arabic page and in the favorites); the two other
     * languages follow as labelled sections. A field the dictionary leaves empty (" -- ") is not shown.
     */
    private fun bindWords(holder: Holder, kamus: Kamus) {

        val base = FontPrefs.baseSp(holder.itemView.context)
        val context = holder.itemView.context

        val arabic = kamus.arab_1.orEmpty()
        val derived = kamus.arab_2.orEmpty().takeUnless { it.isBlank() || it == Constants.EXTRA_EMPTY }
        val malay = kamus.melayu.orEmpty().takeUnless { it.isBlank() || it == Constants.EXTRA_EMPTY }
        val english = kamus.english.orEmpty().takeUnless { it.isBlank() || it == Constants.EXTRA_EMPTY }

        val labelArabic = context.getString(R.string.tab_arab)
        val labelMalay = context.getString(R.string.tab_melayu)
        val labelEnglish = context.getString(R.string.tab_english)

        when (language) {

            Constants.MY -> {
                latinHeadline(holder, malay.orEmpty(), base)
                section(holder.labelA, holder.txtA, labelArabic, listOfNotNull(arabic, derived).joinToString("  :  "), arabic = true, base = base)
                section(holder.labelB, holder.txtB, labelEnglish, english, arabic = false, base = base)
            }

            Constants.EN -> {
                latinHeadline(holder, english.orEmpty(), base)
                section(holder.labelA, holder.txtA, labelArabic, listOfNotNull(arabic, derived).joinToString("  :  "), arabic = true, base = base)
                section(holder.labelB, holder.txtB, labelMalay, malay, arabic = false, base = base)
            }

            else -> {
                arabicHeadline(holder, arabic, derived, base)
                section(holder.labelA, holder.txtA, labelMalay, malay, arabic = false, base = base)
                section(holder.labelB, holder.txtB, labelEnglish, english, arabic = false, base = base)
            }
        }
    }

    private fun matchColor(holder: Holder): Int = ContextCompat.getColor(holder.itemView.context, R.color.search_match)

    /** A Latin word: moderate and bold, in the brand navy. */
    private fun latinHeadline(holder: Holder, text: String, base: Float) {
        holder.txtHead.text = HighlightText.mark(text, query, matchColor(holder), arabic = false)
        holder.txtHead.asLatin(base + 4f)
    }

    /** The Arabic word and its other forms on ONE line (the forms after a colon, quieter); a very long one wraps rather than being cut. */
    private fun arabicHeadline(holder: Holder, word: String, derived: String?, base: Float) {

        val line = SpannableStringBuilder(HighlightText.mark(word, query, matchColor(holder), arabic = true))

        if (derived != null) {
            val start = line.length
            line.append("  :  ").append(derived)
            line.setSpan(ForegroundColorSpan(ContextCompat.getColor(holder.itemView.context, R.color.text_secondary)),
                    start, line.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        holder.txtHead.text = line
        holder.txtHead.asArabic(base, extra = -4f)
        holder.txtHead.setLineSpacing(holder.txtHead.resources.displayMetrics.density * 4f, 1f)
    }

    /**
     * One row of the meaning: a small tag with the language and the words beside it. A row with nothing to show is hidden.
     */
    private fun section(label: TextView, body: TextView, name: String, text: String?, arabic: Boolean, base: Float) {

        val row = label.parent as View
        val shown = !text.isNullOrBlank()

        row.visibility = if (shown) View.VISIBLE else View.GONE

        if (!shown) return

        label.text = name

        body.text = text
        body.setTextColor(ContextCompat.getColor(body.context, if (arabic) R.color.text_primary else R.color.text_link))
        if (arabic) body.asArabic(base, extra = -5f) else body.asLatin(base + 1f)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {

        if (payloads.contains(STAR_CHANGED)) {
            showStar(holder, getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun showStar(holder: Holder, kamus: Kamus) {

        val starred = kamus.id in bookmarkedIds

        if (holder.btnFav.isChecked != starred) holder.btnFav.isChecked = starred
    }

    private fun itemOf(holder: Holder): Kamus? =
            holder.bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION }?.let { getItem(it) }

    class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        val txt0: TextView = itemView.findViewById(R.id.txt_0)
        val txtHead: TextView = itemView.findViewById(R.id.txt_head)
        val labelA: TextView = itemView.findViewById(R.id.label_a)
        val txtA: TextView = itemView.findViewById(R.id.txt_a)
        val labelB: TextView = itemView.findViewById(R.id.label_b)
        val txtB: TextView = itemView.findViewById(R.id.txt_b)

        val btnFav: FavoriteButton = itemView.findViewById(R.id.btn_fav)
        val btnShare: View = itemView.findViewById(R.id.btn_share)
    }

    private object Diff : DiffUtil.ItemCallback<Kamus>() {

        override fun areItemsTheSame(old: Kamus, new: Kamus) = old.id == new.id

        override fun areContentsTheSame(old: Kamus, new: Kamus) =
                old.arab_1 == new.arab_1 && old.arab_2 == new.arab_2 && old.melayu == new.melayu && old.english == new.english
    }

    private companion object {
        const val STAR_CHANGED = "star"
    }
}

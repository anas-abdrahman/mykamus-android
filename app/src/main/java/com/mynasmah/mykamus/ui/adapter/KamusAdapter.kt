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
import com.mynasmah.mykamus.utils.findActivity
import com.sackcentury.shinebuttonlib.ShineButton

/**
 * The word rows of the results and of the bookmarks screen: hand it the words with [submitList].
 *
 * The adapter holds no saved data of its own: which rows are starred comes from [bookmarkedIds],
 * which the screen keeps up to date from the bookmark repository, and a tap on a star is passed
 * to [onBookmark] together with what the star now shows.
 *
 * @param language the page the words belong to, or "favorite" on the bookmarks screen (it only
 *                 changes how a word is shared)
 * @param onOpen   a tap on the row; null where the row is not tappable
 */
class KamusAdapter(
        private val language: String,
        @LayoutRes private val layout: Int,
        private val onBookmark: (view: View, kamus: Kamus, bookmarked: Boolean) -> Unit,
        private val onOpen: ((Kamus) -> Unit)? = null
) : ListAdapter<Kamus, KamusAdapter.Holder>(Diff) {

    /** The ids of the starred words. Setting it redraws the stars only, so the scroll position is kept. */
    var bookmarkedIds: Set<Int> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, STAR_CHANGED)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {

        // ShineButton (the star and the share button) only becomes clickable when it is inflated with an
        // Activity as its context. A Hilt fragment's context is a wrapper, not an Activity, which left
        // both buttons dead on the results page: inflate with the hosting activity instead.
        val inflaterContext = parent.context.findActivity() ?: parent.context

        val holder = Holder(LayoutInflater.from(inflaterContext).inflate(layout, parent, false))

        holder.btnFav.setOnClickListener { view ->
            // The star has already flipped itself by the time this runs.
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

        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {

        val kamus = getItem(position)

        holder.txt0.text = kamus.id.toString()
        holder.txt1.text = kamus.arab_1
        holder.txt2.text = kamus.arab_2
        holder.txt3.text = kamus.melayu
        holder.txt4.text = kamus.english

        showStar(holder, kamus)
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
        val txt1: TextView = itemView.findViewById(R.id.txt_1)
        val txt2: TextView = itemView.findViewById(R.id.txt_2)
        val txt3: TextView = itemView.findViewById(R.id.txt_3)
        val txt4: TextView = itemView.findViewById(R.id.txt_4)

        val btnFav: ShineButton = itemView.findViewById(R.id.btn_fav)
        val btnShare: ShineButton = itemView.findViewById(R.id.btn_share)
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

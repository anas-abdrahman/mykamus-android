package com.mynasmah.mykamus.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.utils.Constants

/**
 * The rows of the search history screen. It only draws what it is given: tapping the magnifier
 * ([onSearch]) or the cross ([onRemove]) is left to the screen.
 */
class HistoryAdapter(
        private val onSearch: (History) -> Unit,
        private val onRemove: (History) -> Unit
) : ListAdapter<History, HistoryAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {

        val holder = Holder(LayoutInflater.from(parent.context).inflate(R.layout.listview_kamus_history, parent, false))

        holder.search.setOnClickListener { entryOf(holder)?.let(onSearch) }
        holder.delete.setOnClickListener { entryOf(holder)?.let(onRemove) }

        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {

        val history = getItem(position)

        holder.type.text = history.type
        holder.text.text = history.text

        holder.type.setBackgroundResource(
                if (history.type == Constants.OFFLINE) R.drawable.radius_quick_dark else R.drawable.radius_quick_green
        )
    }

    private fun entryOf(holder: Holder): History? =
            holder.bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION }?.let { getItem(it) }

    class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val type: TextView = itemView.findViewById(R.id.txt_type)
        val text: TextView = itemView.findViewById(R.id.txt_history)
        val delete: ImageView = itemView.findViewById(R.id.ic_clear)
        val search: ImageView = itemView.findViewById(R.id.ic_search)
    }

    private object Diff : DiffUtil.ItemCallback<History>() {

        // The repository never keeps two entries with the same word and language.
        override fun areItemsTheSame(old: History, new: History) = old.text == new.text && old.bahasa == new.bahasa

        override fun areContentsTheSame(old: History, new: History) = old.type == new.type
    }
}

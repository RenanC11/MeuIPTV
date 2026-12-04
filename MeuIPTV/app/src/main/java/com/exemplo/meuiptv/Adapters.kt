package com.exemplo.meuiptv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class GroupAdapter(
    private val onFocus: (String) -> Unit,
) : RecyclerView.Adapter<GroupAdapter.VH>() {

    private var items: List<Pair<String, Int>> = emptyList()
    var selected: String = ""
        private set

    fun submit(list: List<Pair<String, Int>>, selectedGroup: String) {
        items = list
        selected = selectedGroup
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.groupTitle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_group, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val (name, count) = items[position]
        h.title.text = "$name  ($count)"
        h.itemView.isActivated = name == selected
        h.itemView.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus && selected != name) select(name)
        }
        h.itemView.setOnClickListener { select(name) }
    }

    private fun select(name: String) {
        val old = items.indexOfFirst { it.first == selected }
        selected = name
        if (old >= 0) notifyItemChanged(old)
        notifyItemChanged(items.indexOfFirst { it.first == name })
        onFocus(name)
    }
}

class ChannelAdapter(
    private val isFav: (Channel) -> Boolean,
    private val onClick: (Int) -> Unit,
    private val onLongClick: (Int) -> Unit,
) : RecyclerView.Adapter<ChannelAdapter.VH>() {

    var items: List<Channel> = emptyList()
        private set

    fun submit(list: List<Channel>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val logo: ImageView = v.findViewById(R.id.channelLogo)
        val name: TextView = v.findViewById(R.id.channelName)
        val star: TextView = v.findViewById(R.id.channelStar)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_channel, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val ch = items[position]
        h.name.text = ch.name
        h.star.visibility = if (isFav(ch)) View.VISIBLE else View.INVISIBLE
        if (ch.logo != null) {
            h.logo.load(ch.logo) {
                crossfade(false)
                placeholder(R.drawable.ic_tv)
                error(R.drawable.ic_tv)
            }
        } else {
            h.logo.setImageResource(R.drawable.ic_tv)
        }
        h.itemView.setOnClickListener { onClick(h.bindingAdapterPosition) }
        h.itemView.setOnLongClickListener { onLongClick(h.bindingAdapterPosition); true }
    }
}

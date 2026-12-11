package com.mplay.player.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mplay.player.databinding.ItemSongBinding
import com.mplay.player.library.ArtLoader
import com.mplay.player.library.Song

class SongAdapter(
    private val onClick: (Song, Int) -> Unit,
    private val onLongClick: (Song) -> Unit,
) : RecyclerView.Adapter<SongAdapter.Holder>() {
    private val items = ArrayList<Song>()

    fun submit(songs: List<Song>) {
        items.clear()
        items.addAll(songs)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val song = items[position]
        val context = holder.binding.root.context
        holder.binding.title.text = song.title
        val artist = artistOrUnknown(context, song.artist)
        val album = albumOrUnknown(context, song.album)
        holder.binding.subtitle.text = "$artist · $album"
        holder.binding.duration.text = formatTime(song.durationMs)
        val size = (48f * context.resources.displayMetrics.density).toInt()
        ArtLoader.load(context, song.contentUri, song.albumId, holder.binding.art, size)
        holder.binding.root.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onClick(items[index], index)
        }
        holder.binding.root.setOnLongClickListener {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onLongClick(items[index])
            true
        }
    }

    class Holder(val binding: ItemSongBinding) : RecyclerView.ViewHolder(binding.root)
}

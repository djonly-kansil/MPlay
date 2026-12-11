package com.mplay.player.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mplay.player.R
import com.mplay.player.databinding.ActivityPlaylistsBinding
import com.mplay.player.databinding.ItemPlaylistBinding
import com.mplay.player.playlist.Playlist
import com.mplay.player.playlist.PlaylistStore

class PlaylistsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPlaylistsBinding
    private val adapter = Adapter { playlist ->
        startActivity(
            Intent(this, PlaylistDetailActivity::class.java)
                .putExtra(PlaylistDetailActivity.EXTRA_ID, playlist.id),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlaylistsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.backButton.setOnClickListener { finish() }
        binding.addButton.setOnClickListener {
            promptName { name ->
                PlaylistStore.create(this, name)
                reload()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        reload()
    }

    private fun reload() {
        val lists = PlaylistStore.load(this)
        adapter.submit(lists)
        binding.emptyText.visibility = if (lists.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun promptName(onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setTextColor(0xFFF4F4F5.toInt())
            setHintTextColor(0xFF9A9AA3.toInt())
            hint = getString(R.string.playlist_name)
            setPadding(48, 32, 48, 16)
        }
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(R.string.create_playlist)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ -> onSave(input.text?.toString().orEmpty()) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private class Adapter(
        private val onClick: (Playlist) -> Unit,
    ) : RecyclerView.Adapter<Adapter.Holder>() {
        private val items = ArrayList<Playlist>()

        fun submit(lists: List<Playlist>) {
            items.clear()
            items.addAll(lists)
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemPlaylistBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.binding.name.text = item.name
            holder.binding.count.text = holder.binding.root.context.getString(R.string.playlist_count, item.songKeys.size)
            holder.binding.root.setOnClickListener { onClick(item) }
        }

        class Holder(val binding: ItemPlaylistBinding) : RecyclerView.ViewHolder(binding.root)
    }
}

package com.mplay.player.ui

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mplay.player.databinding.ItemLyricBinding
import com.mplay.player.lyrics.LyricLine

class LyricAdapter : RecyclerView.Adapter<LyricAdapter.Holder>() {
    private var lines: List<LyricLine> = emptyList()
    var active: Int = -1
        private set
    var synced: Boolean = false
        private set
    var fontSp: Float = 18f
        private set

    fun submit(next: List<LyricLine>, isSynced: Boolean, font: Float) {
        lines = next
        synced = isSynced
        fontSp = font
        active = -1
        notifyDataSetChanged()
    }

    fun setActive(index: Int): Boolean {
        if (index == active) return false
        val old = active
        active = index
        if (old in lines.indices) notifyItemChanged(old)
        if (index in lines.indices) notifyItemChanged(index)
        return true
    }

    fun setFont(font: Float) {
        fontSp = font
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = lines.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemLyricBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val line = lines[position]
        val view = holder.binding.line
        val text = line.text.ifBlank { if (synced) "·" else "" }
        view.text = text
        val on = synced && position == active
        view.setTextColor(if (on) 0xFFD6FF4A.toInt() else if (synced) 0xFF8E8E98.toInt() else 0xFFF4F4F5.toInt())
        view.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
        view.textSize = if (on) fontSp + 2f else fontSp
        val min = if (line.text.isBlank() && !synced) (fontSp * view.resources.displayMetrics.density).toInt() else 0
        view.minHeight = min
    }

    class Holder(val binding: ItemLyricBinding) : RecyclerView.ViewHolder(binding.root)
}

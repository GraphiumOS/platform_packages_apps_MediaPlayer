package com.graphium.mediaplayer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class ContinueWatchingAdapter(
    private val onClick: (VideoItem) -> Unit,
) : RecyclerView.Adapter<ContinueWatchingAdapter.VH>() {

    data class Entry(val video: VideoItem, val record: PlaybackStore.WatchRecord)

    private var entries: List<Entry> = emptyList()

    fun submit(list: List<Entry>) {
        entries = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_continue_card, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val e = entries[position]
        holder.tvTitle.text = e.video.title
        val leftMs = (e.video.durationMs - e.record.positionMs).coerceAtLeast(0L)
        holder.tvLeft.text = holder.itemView.context.getString(
            R.string.left_suffix,
            FormatUtils.formatDuration(leftMs),
        )
        holder.progress.progress = (e.record.progressFraction * 1000f).toInt().coerceIn(0, 1000)

        Glide.with(holder.ivThumb)
            .load(e.video.uri)
            .centerCrop()
            .into(holder.ivThumb)

        holder.itemView.setOnClickListener { onClick(e.video) }
    }

    override fun getItemCount(): Int = entries.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivThumb: ImageView = v.findViewById(R.id.ivThumb)
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val tvLeft: TextView = v.findViewById(R.id.tvLeft)
        val progress: ProgressBar = v.findViewById(R.id.progressWatch)
    }
}

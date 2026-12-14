package com.graphium.mediaplayer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class VideoAdapter(
    private var gridMode: Boolean,
    private val onPlay: (List<VideoItem>, Int) -> Unit,
    private val onToggleFavorite: (VideoItem) -> Unit,
    private val onMore: (VideoItem, View) -> Unit,
) : RecyclerView.Adapter<VideoAdapter.VH>() {

    private var items: List<VideoItem> = emptyList()

    fun setGridMode(grid: Boolean) {
        if (gridMode == grid) return
        gridMode = grid
        notifyDataSetChanged()
    }

    fun submit(list: List<VideoItem>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int = if (gridMode) TYPE_GRID else TYPE_LIST

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val layout = if (viewType == TYPE_GRID) R.layout.item_video_grid else R.layout.item_video_list
        return VH(LayoutInflater.from(parent.context).inflate(layout, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context

        holder.tvTitle.text = item.title
        holder.tvDuration.text = FormatUtils.formatDuration(item.durationMs)
        holder.tvMeta.text = "${item.folderName} · ${FormatUtils.formatSize(item.sizeBytes)}"

        val resTag = item.resolutionTag
        if (resTag.isNotEmpty()) {
            holder.tvResolution.visibility = View.VISIBLE
            holder.tvResolution.text = resTag
        } else {
            holder.tvResolution.visibility = View.GONE
        }

        val rec = PlaybackStore.getWatchRecord(ctx, item.uri)
        if (rec != null && rec.isInProgress) {
            holder.progress.visibility = View.VISIBLE
            holder.progress.progress = (rec.progressFraction * 1000f).toInt().coerceIn(0, 1000)
        } else {
            holder.progress.visibility = View.GONE
        }

        val fav = PlaybackStore.isFavorite(ctx, item.uri)
        holder.btnFavorite.setImageResource(if (fav) R.drawable.ic_star else R.drawable.ic_star_outline)
        holder.btnFavorite.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (fav) R.color.star_active else R.color.text_secondary)
        )

        Glide.with(holder.ivThumb)
            .load(item.uri)
            .centerCrop()
            .into(holder.ivThumb)

        holder.itemView.setOnClickListener { onPlay(items, position) }
        holder.btnFavorite.setOnClickListener { onToggleFavorite(item) }
        holder.btnMore.setOnClickListener { onMore(item, it) }
    }

    override fun getItemCount(): Int = items.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivThumb: ImageView = v.findViewById(R.id.ivThumb)
        val tvTitle: TextView = v.findViewById(R.id.tvTitle)
        val tvMeta: TextView = v.findViewById(R.id.tvMeta)
        val tvDuration: TextView = v.findViewById(R.id.tvDuration)
        val tvResolution: TextView = v.findViewById(R.id.tvResolution)
        val progress: ProgressBar = v.findViewById(R.id.progressWatch)
        val btnFavorite: ImageView = v.findViewById(R.id.btnFavorite)
        val btnMore: ImageView = v.findViewById(R.id.btnMore)
    }

    companion object {
        private const val TYPE_GRID = 1
        private const val TYPE_LIST = 2
    }
}

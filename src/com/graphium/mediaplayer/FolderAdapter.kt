package com.graphium.mediaplayer

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide

class FolderAdapter(
    private val onClick: (VideoFolder) -> Unit,
) : RecyclerView.Adapter<FolderAdapter.VH>() {

    private var folders: List<VideoFolder> = emptyList()

    fun submit(list: List<VideoFolder>) {
        folders = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_folder_card, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val folder = folders[position]
        holder.tvName.text = folder.name
        holder.tvInfo.text = holder.itemView.context.getString(
            R.string.folder_videos_count,
            folder.videos.size,
            FormatUtils.formatSize(folder.totalSizeBytes),
        )
        Glide.with(holder.ivThumb)
            .load(folder.coverUri)
            .centerCrop()
            .into(holder.ivThumb)
        holder.itemView.setOnClickListener { onClick(folder) }
    }

    override fun getItemCount(): Int = folders.size

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val ivThumb: ImageView = v.findViewById(R.id.ivFolderThumb)
        val tvName: TextView = v.findViewById(R.id.tvFolderName)
        val tvInfo: TextView = v.findViewById(R.id.tvFolderInfo)
    }
}

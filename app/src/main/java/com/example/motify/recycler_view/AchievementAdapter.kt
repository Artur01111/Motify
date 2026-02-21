package com.example.motify.recycler_view

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.motify.R

class AchievementAdapter(
    private val achievementList: List<AchievementItem>
) : RecyclerView.Adapter<AchievementAdapter.AchievementViewHolder>() {

    class AchievementViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icon: ImageView = itemView.findViewById(R.id.achievement_icon)
        val title: TextView = itemView.findViewById(R.id.achievement_title)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AchievementViewHolder {
        val itemView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_achievement, parent, false)
        return AchievementViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: AchievementViewHolder, position: Int) {
        val currentItem = achievementList[position]
        holder.icon.setImageResource(currentItem.icon)
        holder.title.text = currentItem.title
    }

    override fun getItemCount() = achievementList.size
}

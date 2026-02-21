package com.example.motify.recycler_view

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.motify.R

class HabitAdapter(
    private var habitList: MutableList<HabitItem>,
    private val listener: OnHabitClickListener
) : RecyclerView.Adapter<HabitAdapter.HabitViewHolder>() {

    private var isCustomListMode: Boolean = false

    interface OnHabitClickListener {
        fun onHabitClick(habit: HabitItem)
        fun onDeleteClick(habit: HabitItem)
    }

    class HabitViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val habitNumber: TextView = itemView.findViewById(R.id.habit_number)
        val habitTitle: TextView = itemView.findViewById(R.id.habit_title)
        val selectionButton: View = itemView.findViewById(R.id.btn_ok)
        val selectionMarker: ImageView = itemView.findViewById(R.id.imageLeft_marker)
        val deleteButton: ImageView = itemView.findViewById(R.id.delete_habit_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HabitViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.item_habits, parent, false)
        return HabitViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: HabitViewHolder, position: Int) {
        val currentItem = habitList[position]

        holder.habitTitle.text = currentItem.title
        holder.habitNumber.text = currentItem.number.toString()

        holder.selectionMarker.visibility = if (currentItem.isCompleted) View.VISIBLE else View.INVISIBLE

        holder.deleteButton.visibility = if (isCustomListMode) View.VISIBLE else View.GONE

        holder.selectionButton.setOnClickListener {
            listener.onHabitClick(currentItem)
        }
        holder.deleteButton.setOnClickListener {
            listener.onDeleteClick(currentItem)
        }
    }

    override fun getItemCount() = habitList.size

    fun updateList(newList: List<HabitItem>, isCustomMode: Boolean) {
        this.isCustomListMode = isCustomMode
        habitList.clear()
        habitList.addAll(newList)
        notifyDataSetChanged()
    }
}




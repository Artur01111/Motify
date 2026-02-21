package com.example.motify.recycler_view

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.motify.R

class TaskAdapter(
    private var taskList: MutableList<TaskItem>,
    private val listener: OnTaskItemClickListener
) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

    interface OnTaskItemClickListener {
        fun onTaskItemClick(task: TaskItem)
    }

    class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val taskNumber: TextView = itemView.findViewById(R.id.task_number)
        val taskText: TextView = itemView.findViewById(R.id.text_tasks)
        val imageCompleted: ImageView = itemView.findViewById(R.id.image_completed)
        val iconInProgress: ImageView = itemView.findViewById(R.id.icon_in_progress)
        val viewNotCompleted: View = itemView.findViewById(R.id.view_not_completed)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val itemView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_view, parent, false)
        return TaskViewHolder(itemView)
    }

    fun updateList(newList: List<TaskItem>) {
        val diffCallback = TaskDiffCallback(taskList, newList)
        val diffResult = DiffUtil.calculateDiff(diffCallback)
        taskList.clear()
        taskList.addAll(newList)
        diffResult.dispatchUpdatesTo(this)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val currentItem = taskList[position]
        holder.taskText.text = currentItem.text
        holder.taskNumber.text = (position + 1).toString()

        when {
            currentItem.isTimerActive -> {
                holder.iconInProgress.visibility = View.VISIBLE
                holder.imageCompleted.visibility = View.GONE
                holder.viewNotCompleted.visibility = View.GONE
            }
            currentItem.isCompletedToday -> {
                holder.iconInProgress.visibility = View.GONE
                holder.imageCompleted.visibility = View.VISIBLE
                holder.viewNotCompleted.visibility = View.GONE
            }
            else -> {
                holder.iconInProgress.visibility = View.GONE
                holder.imageCompleted.visibility = View.GONE
                holder.viewNotCompleted.visibility = View.VISIBLE
            }
        }
        holder.itemView.setOnClickListener {
            listener.onTaskItemClick(currentItem)
        }
    }

    override fun getItemCount() = taskList.size

    class TaskDiffCallback(
        private val oldList: List<TaskItem>,
        private val newList: List<TaskItem>
    ) : DiffUtil.Callback() {

        override fun getOldListSize(): Int = oldList.size

        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].id == newList[newItemPosition].id
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition] == newList[newItemPosition]
        }
    }
}

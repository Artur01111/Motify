package com.example.motify.recycler_view

data class TaskItem(
    val id: String,
    val text: String,
    val position: Int,
    val iconResId: Int,
    val isCompletedToday: Boolean,
    val isTimerActive: Boolean = false
)
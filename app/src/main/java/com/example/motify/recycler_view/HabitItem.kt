package com.example.motify.recycler_view

data class HabitItem(
    val id: String,
    val title: String,
    val number: Int,
    val completedIconResId: Int,
    var isCompleted: Boolean
)

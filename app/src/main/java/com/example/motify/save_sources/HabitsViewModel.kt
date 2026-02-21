package com.example.motify.save_sources

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import com.example.motify.R
import com.example.motify.recycler_view.HabitItem
import com.example.motify.recycler_view.TaskItem
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.edit
import java.time.LocalDate
import android.os.CountDownTimer

class HabitsViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val KEY_CURRENT_XP = "current_xp"
        const val KEY_CURRENT_LEVEL = "current_level"
        const val PREFS_NAME = "habits_prefs"
        const val KEY_ALL_HABITS = "all_habits_list"
        const val KEY_CUSTOM_HABITS = "custom_habits_list"
        const val KEY_COMPLETED_TODAY_IDS = "completed_today_ids"
        const val KEY_LAST_VISIT_DATE = "last_visit_date"
        const val KEY_CURRENT_STREAK = "current_streak"
        const val KEY_WEEKLY_STATS = "weekly_stats"
    }

    private val _currentXP = MutableLiveData<Int>()
    val currentXP: LiveData<Int> get() = _currentXP

    private val _currentLevel = MutableLiveData<Int>()
    val currentLevel: LiveData<Int> get() = _currentLevel

    private val levelThresholds = listOf(100, 250, 500, 1000, 2500, 5000, 10000, 25000, 50000, 100000)

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _weeklyProgress = MutableLiveData<Map<Int, Int>>()
    val weeklyProgress: LiveData<Map<Int, Int>> get() = _weeklyProgress

    private val _allHabits = MutableLiveData<MutableList<HabitItem>>()
    val allHabits: LiveData<MutableList<HabitItem>> get() = _allHabits

    private val _customHabits = MutableLiveData<MutableList<HabitItem>>()
    val customHabits: LiveData<MutableList<HabitItem>> get() = _customHabits

    private val _selectedTasks = MutableLiveData<MutableList<TaskItem>>()
    val selectedTasks: LiveData<MutableList<TaskItem>> get() = _selectedTasks

    private val _dailyStreak = MutableLiveData<Int>()
    val dailyStreak: LiveData<Int> get() = _dailyStreak

    enum class HabitListType { CUSTOM, GENERAL }
    private val _activeListType = MutableLiveData(HabitListType.CUSTOM)
    val activeListType: LiveData<HabitListType> get() = _activeListType

    private val _timerState = MutableLiveData<TimerState>()
    val timerState: LiveData<TimerState> get() = _timerState
    private var countDownTimer: CountDownTimer? = null

    val progressData: LiveData<Pair<Int, Int>> = MediatorLiveData<Pair<Int, Int>>().apply {
        addSource(selectedTasks) { tasks ->
            val completedCount = tasks?.count { it.isCompletedToday } ?: 0
            val totalCount = tasks?.size ?: 0
            value = Pair(completedCount, totalCount)
        }
    }

    init {
        _currentXP.value = prefs.getInt(KEY_CURRENT_XP, 0)
        _currentLevel.value = prefs.getInt(KEY_CURRENT_LEVEL, 1)
        _weeklyProgress.value = loadStats()
        loadHabits()
        updateSelectedTasks()
        _dailyStreak.value = prefs.getInt(KEY_CURRENT_STREAK, 0)
    }

    fun addExperience(minutes: Int) {
        val xpToAdd = minutes * 10
        var totalXp = (_currentXP.value ?: 0) + xpToAdd
        var level = _currentLevel.value ?: 1

        while (level <= levelThresholds.size && totalXp >= levelThresholds[level - 1]) {
            totalXp -= levelThresholds[level - 1]
            level++
        }

        _currentXP.value = totalXp
        _currentLevel.value = level

        prefs.edit {
            putInt(KEY_CURRENT_XP, totalXp)
            putInt(KEY_CURRENT_LEVEL, level)
            apply()
        }
    }

    fun getMaxXpForLevel(level: Int): Int {
        return if (level <= levelThresholds.size) levelThresholds[level - 1] else 100000
    }

    fun getRankName(level: Int): String {
        return when (level) {
            1 -> "Novice"
            2 -> "Beginner"
            3 -> "Apprentice"
            4 -> "Striver"
            5 -> "Specialist"
            6 -> "Professional"
            7 -> "Expert"
            8 -> "Master"
            9 -> "Elite"
            else -> "Legend"
        }
    }

    fun setActiveList(listType: HabitListType) {
        _activeListType.value = listType
    }

    fun saveTimeProgress(seconds: Int) {
        val today = java.time.LocalDate.now()
        val dayOfWeek = today.dayOfWeek.value // 1 (Mon) - 7 (Sun)

        val currentStats = loadStats().toMutableMap()
        val lastSavedDateStr = prefs.getString("last_stats_date", today.toString())
        val lastSavedDate = java.time.LocalDate.parse(lastSavedDateStr)

        val startOfCurrentWeek = today.with(java.time.DayOfWeek.MONDAY)
        if (lastSavedDate.isBefore(startOfCurrentWeek)) {
            currentStats.clear()
        }

        val totalSeconds = currentStats.getOrDefault(dayOfWeek, 0) + seconds
        currentStats[dayOfWeek] = totalSeconds

        saveStats(currentStats)
        prefs.edit().putString("last_stats_date", today.toString()).apply()
        _weeklyProgress.value = currentStats
    }

    private fun saveStats(stats: Map<Int, Int>) {
        val json = JSONObject()
        stats.forEach { (day, time) -> json.put(day.toString(), time) }
        prefs.edit().putString(KEY_WEEKLY_STATS, json.toString()).apply()
    }

    private fun loadStats(): Map<Int, Int> {
        val jsonString = prefs.getString(KEY_WEEKLY_STATS, null) ?: return emptyMap()
        val json = JSONObject(jsonString)
        val map = mutableMapOf<Int, Int>()
        json.keys().forEach { key -> map[key.toInt()] = json.getInt(key) }
        return map
    }

    fun startTimer(task: TaskItem, minutes: Int, seconds: Int) {
        val millisInFuture = (minutes * 60 + seconds) * 1000L
        if (millisInFuture <= 0) {
            return
        }

        countDownTimer?.cancel()

        updateTaskTimerState(task, true)

        _timerState.value = TimerState.Running(task, millisInFuture, true)

        countDownTimer = object : CountDownTimer(millisInFuture, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                if (_timerState.value is TimerState.Running) {
                    _timerState.value = TimerState.Running(task, millisUntilFinished, true)
                }
            }

            override fun onFinish() {
                val totalMinutes = minutes
                completeTask(task)

                updateTaskTimerState(task, false)

                saveTimeProgress(totalMinutes * 60)
                addExperience(totalMinutes)

                _timerState.value = TimerState.Finished(task)
            }
        }.start()
    }

    private fun completeTask(task: TaskItem) {
        val currentTasks = _selectedTasks.value ?: return
        val taskIndex = currentTasks.indexOfFirst { it.id == task.id }
        if (taskIndex != -1) {
            val updatedTasks = currentTasks.toMutableList()
            updatedTasks[taskIndex] = task.copy(
                isCompletedToday = true,
                isTimerActive = false
            )
            _selectedTasks.value = updatedTasks
            saveCompletedTodayState(task.id, true)
        }
    }

    sealed class TimerState {
        object Idle : TimerState()
        data class Setup(val task: TaskItem) : TimerState()
        data class Running(val task: TaskItem, val millisLeft: Long, val isTicking: Boolean) : TimerState()
        data class Finished(val task: TaskItem) : TimerState()
    }

    private fun updateTaskTimerState(task: TaskItem, isTimerActive: Boolean) {
        val currentTasks = _selectedTasks.value ?: return
        val taskIndex = currentTasks.indexOfFirst { it.id == task.id }
        if (taskIndex != -1) {
            val updatedTasks = currentTasks.toMutableList()
            if (updatedTasks[taskIndex].isTimerActive != isTimerActive) {
                updatedTasks[taskIndex] = updatedTasks[taskIndex].copy(isTimerActive = isTimerActive)
                _selectedTasks.value = updatedTasks
            }
        }
    }

    fun pauseOrResumeTimer() {
        val currentState = _timerState.value
        if (currentState !is TimerState.Running) return

        countDownTimer?.cancel()

        if (currentState.isTicking) {
            _timerState.value = currentState.copy(isTicking = false)
        } else {
            val millisLeft = currentState.millisLeft
            val minutesLeft = (millisLeft / 60000).toInt()
            val secondsLeft = ((millisLeft % 60000) / 1000).toInt()
            startTimer(currentState.task, minutesLeft, secondsLeft)
        }
    }

    fun closeTimer(taskBeingTimed: TaskItem?) {
        countDownTimer?.cancel()
        _timerState.value = TimerState.Idle
        if (taskBeingTimed != null) {
            updateTaskTimerState(taskBeingTimed, false)
        }
    }

    fun onTaskClicked(task: TaskItem) {
        if (_timerState.value is TimerState.Running || _timerState.value is TimerState.Setup) return

        if (task.isCompletedToday) {
            toggleTaskCompletedToday(task)
        } else {
            _timerState.value = TimerState.Setup(task)
        }
    }

    fun deleteCustomHabit(habit: HabitItem) {
        val currentList = _customHabits.value ?: return
        currentList.remove(habit)
        currentList.forEachIndexed { index, item ->
            currentList[index] = item.copy(number = index + 1)
        }
        _customHabits.value = currentList
        saveHabits()
    }

    fun checkDailyStreak() {
        val today = LocalDate.now()
        val lastVisitString = prefs.getString(KEY_LAST_VISIT_DATE, null)
        var currentStreak = prefs.getInt(KEY_CURRENT_STREAK, 0)

        if (lastVisitString != null) {
            val lastVisitDate = LocalDate.parse(lastVisitString)

            when {
                today.isEqual(lastVisitDate) -> {
                }

                today.isEqual(lastVisitDate.plusDays(1)) -> {
                    currentStreak++
                }

                else -> {
                    currentStreak = 1
                }
            }
        } else {
            currentStreak = 1
        }

        prefs.edit {
            putString(KEY_LAST_VISIT_DATE, today.toString())
            putInt(KEY_CURRENT_STREAK, currentStreak)
            apply()
        }

        _dailyStreak.postValue(currentStreak)
    }

    fun addCustomHabit(title: String) {
        val currentList = _customHabits.value ?: mutableListOf()
        val newHabit = HabitItem(
            id = "c_${System.currentTimeMillis()}",
            title = title,
            number = currentList.size + 1,
            completedIconResId = R.drawable.marker,
            isCompleted = true
        )
        currentList.add(newHabit)
        _customHabits.value = currentList
        saveHabitsToJson(KEY_CUSTOM_HABITS, currentList)
    }

    fun onHabitToggled(habit: HabitItem) {
        val isCustom = habit.id.startsWith("c_")
        val listToUpdate = if (isCustom) _customHabits else _allHabits
        val currentList = listToUpdate.value ?: return
        val index = currentList.indexOfFirst { it.id == habit.id }

        if (index != -1) {
            currentList[index] = habit.copy(isCompleted = !habit.isCompleted)
            listToUpdate.value = currentList
        }
    }

    fun saveChoiceAndPrepareTasks() {
        saveHabits()
        updateSelectedTasks()
    }

    fun toggleTaskCompletedToday(task: TaskItem) {
        val currentTasks = _selectedTasks.value ?: return
        val taskIndex = currentTasks.indexOfFirst { it.id == task.id }
        if (taskIndex != -1) {
            val oldTask = currentTasks[taskIndex]
            val isNowCompleted = !oldTask.isCompletedToday
            currentTasks[taskIndex] = oldTask.copy(isCompletedToday = isNowCompleted)
            saveCompletedTodayState(task.id, isNowCompleted)
            _selectedTasks.value = currentTasks
        }
    }

    private fun loadHabits() {
        _customHabits.value = loadHabitsFromJson(KEY_CUSTOM_HABITS) ?: mutableListOf()
        _allHabits.value = loadHabitsFromJson(KEY_ALL_HABITS) ?: getDefaultHabitList()
    }

    private fun saveHabits() {
        _customHabits.value?.let { saveHabitsToJson(KEY_CUSTOM_HABITS, it) }
        _allHabits.value?.let { saveHabitsToJson(KEY_ALL_HABITS, it) }
    }

    private fun updateSelectedTasks() {
        val completedTodayIds = prefs.getStringSet(KEY_COMPLETED_TODAY_IDS, emptySet()) ?: emptySet()

        val activeTaskId = when (val state = _timerState.value) {
            is TimerState.Running -> state.task.id
            is TimerState.Setup -> state.task.id
            is TimerState.Finished -> state.task.id
            else -> null
        }

        val generalSelected = _allHabits.value?.filter { it.isCompleted } ?: emptyList()
        val customSelected = _customHabits.value?.filter { it.isCompleted } ?: emptyList()
        val allSelectedHabits = customSelected + generalSelected

        val tasks = allSelectedHabits.mapIndexed { index, habit ->
            TaskItem(
                id = habit.id,
                text = habit.title,
                position = index + 1,
                iconResId = habit.completedIconResId,
                isCompletedToday = completedTodayIds.contains(habit.id),
                isTimerActive = habit.id == activeTaskId
            )
        }.toMutableList()

        _selectedTasks.value = tasks
    }

    private fun saveCompletedTodayState(taskId: String, isCompleted: Boolean) {
        val completedIds = prefs.getStringSet(KEY_COMPLETED_TODAY_IDS, mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        if (isCompleted) {
            completedIds.add(taskId)
        } else {
            completedIds.remove(taskId)
        }
        prefs.edit { putStringSet(KEY_COMPLETED_TODAY_IDS, completedIds) }
    }

    private fun saveHabitsToJson(key: String, habits: List<HabitItem>) {
        val jsonArray = JSONArray()
        habits.forEach { habit ->
            val jsonObject = JSONObject().apply {
                put("id", habit.id)
                put("title", habit.title)
                put("number", habit.number)
                put("completedIconResId", habit.completedIconResId)
                put("isCompleted", habit.isCompleted)
            }
            jsonArray.put(jsonObject)
        }
        prefs.edit().putString(key, jsonArray.toString()).apply()
    }

    private fun loadHabitsFromJson(key: String): MutableList<HabitItem>? {
        val jsonString = prefs.getString(key, null)
        if (jsonString.isNullOrEmpty()) return null

        return try {
            val jsonArray = JSONArray(jsonString)
            val habits = mutableListOf<HabitItem>()
            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)
                habits.add(
                    HabitItem(
                        id = jsonObject.getString("id"),
                        title = jsonObject.getString("title"),
                        number = jsonObject.getInt("number"),
                        completedIconResId = jsonObject.getInt("completedIconResId"),
                        isCompleted = jsonObject.getBoolean("isCompleted")
                    )
                )
            }
            habits
        } catch (e: Exception) {
            null
        }
    }

    private fun getDefaultHabitList(): MutableList<HabitItem> {
        return mutableListOf(
            HabitItem(id = "h1", title = "Meditate for 10 minutes", number = 1, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h2", title = "Skill training session", number = 2, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h3", title = "Morning workout", number = 3, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h4", title = "Minimize visual clutter", number = 4, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h5", title = "Breathing exercises for stress", number = 5, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h6", title = "Plan the day in the morning", number = 6, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h7", title = "Wash hands before meals", number = 7, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h8", title = "30-minute walk", number = 8, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h9", title = "Maintain good posture", number = 9, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h10", title = "Stretch after waking up", number = 10, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h11", title = "Journal your thoughts", number = 11, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h12", title = "No food 2–3 hours before bed", number = 12, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h13", title = "No screens 1 hour before bed", number = 13, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h14", title = "Drink water after waking up", number = 14, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h15", title = "Watch your speech", number = 15, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h16", title = "Avoid sugary drinks", number = 16, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h17", title = "Limit caffeine intake", number = 17, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h18", title = "Apply sunscreen", number = 18, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h19", title = "Break every 50 mins of work", number = 19, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h20", title = "Limit fast food", number = 20, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h21", title = "Drink 2 liters of water", number = 21, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h22", title = "Full body workout", number = 22, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h23", title = "List 3 things you're grateful for", number = 23, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h24", title = "Be on time", number = 24, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h25", title = "Practice clear diction", number = 25, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h26", title = "Keep a diary", number = 26, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h27", title = "No complaining", number = 27, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h28", title = "Smile at yourself in the mirror", number = 28, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h29", title = "Tech-free silence break", number = 29, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h30", title = "Visualize goals in the morning", number = 30, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h31", title = "Make a daily to-do list", number = 31, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h32", title = "Plan the week on Sundays", number = 32, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h33", title = "Do difficult tasks first", number = 33, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h34", title = "Work with Pomodoro method", number = 34, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h35", title = "Review goals monthly", number = 35, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h36", title = "Read 10 pages", number = 36, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h37", title = "Listen to educational podcasts", number = 37, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h38", title = "Learn something new", number = 38, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h39", title = "Learn 10 English words", number = 39, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h40", title = "Talk to a stranger", number = 40, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h41", title = "Say thank you daily", number = 41, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h42", title = "Talk to your family", number = 42, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h43", title = "Give compliments", number = 43, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h44", title = "Listen without interrupting", number = 44, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h45", title = "Help someone selflessly", number = 45, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h46", title = "Apologize when wrong", number = 46, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h47", title = "Engage in a hobby", number = 47, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h48", title = "Smile at strangers", number = 48, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h49", title = "Meet up with friends", number = 49, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h50", title = "Text loved ones 'just because'", number = 50, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h51", title = "Make your bed every morning", number = 51, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h52", title = "Clean workspace before bed", number = 52, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h53", title = "Daily 10-minute cleanup", number = 53, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h54", title = "Make a new friend", number = 54, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h55", title = "Plan purchases in advance", number = 55, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h56", title = "Wash dishes after eating", number = 56, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h57", title = "Check budget balance", number = 57, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h58", title = "Sort clothes by season", number = 58, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h59", title = "Observe your emotions", number = 59, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h60", title = "Sleep 7–8 hours", number = 60, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h61", title = "Read non-fiction for 15 mins", number = 61, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h62", title = "Set SMART goals", number = 62, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h63", title = "Take a cold shower", number = 63, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h64", title = "Keep a success journal", number = 64, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h65", title = "Celebrate small wins", number = 65, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h66", title = "Learn to say 'no'", number = 66, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h67", title = "Have a no-spend day", number = 67, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h68", title = "Practice gratitude before bed", number = 68, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h69", title = "Develop emotional intelligence", number = 69, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h70", title = "Volunteer", number = 70, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h71", title = "Track expenses", number = 71, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h72", title = "Save 10% of income", number = 72, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h73", title = "No impulsive purchases", number = 73, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h74", title = "Plan major expenses", number = 74, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h75", title = "Build an emergency fund", number = 75, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h76", title = "Pay bills on time", number = 76, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h77", title = "Review bank transactions", number = 77, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h78", title = "Learn investing basics", number = 78, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h79", title = "Use cashback and bonuses", number = 79, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h80", title = "Chew food slowly", number = 80, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h81", title = "Go to bed by 10 PM", number = 81, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h82", title = "Spend time in nature", number = 82, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h83", title = "Take photos for memories", number = 83, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h84", title = "Unplug from gadgets", number = 84, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h85", title = "Visit a museum or exhibition", number = 85, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h86", title = "Try new dishes", number = 86, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h87", title = "Listen to live music", number = 87, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h88", title = "Dance for no reason", number = 88, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h89", title = "Wake up at 5 AM", number = 89, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h90", title = "Hug your loved ones", number = 90, completedIconResId = R.drawable.marker, isCompleted = false),
            HabitItem(id = "h91", title = "Check habit tracker", number = 91, completedIconResId = R.drawable.marker, isCompleted = false)
        )
    }
}



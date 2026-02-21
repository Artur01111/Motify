package com.example.motify

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import com.example.motify.databinding.FragmentMainBinding
import com.example.motify.recycler_view.AchievementAdapter
import com.example.motify.recycler_view.AchievementItem
import com.example.motify.recycler_view.TaskAdapter
import com.example.motify.recycler_view.TaskItem
import com.example.motify.save_sources.HabitsViewModel
import java.util.Calendar


class MainFragment : Fragment(), TaskAdapter.OnTaskItemClickListener {

    private var _binding: FragmentMainBinding? = null
    private val binding get() = _binding!!

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri?.let {
                requireActivity().contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                binding.imageAvatar.setImageURI(it)
                saveAvatarUri(it)
            }
        }

    private val viewModel: HabitsViewModel by activityViewModels()
    private lateinit var taskAdapter: TaskAdapter
    private lateinit var achievementAdapter: AchievementAdapter
    private lateinit var achievementList: ArrayList<AchievementItem>


    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMainBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.checkDailyStreak()
        setupUI()
        observeViewModel()
    }

    private fun setupUI() {
        loadAvatar()
        setupAvatarClickListener()
        setupTasksRecyclerView()
        setupAchievementsRecyclerView()
        loadAchievements()
        binding.bottomSheet.numberPickerMinutes.apply {
            minValue = 0
            maxValue = 59
            value = 5
            setFormatter { String.format("%02d", it) }
        }
        binding.bottomSheet.numberPickerSeconds.apply {
            minValue = 0
            maxValue = 59
            value = 0
            setFormatter { String.format("%02d", it) }
        }
    }

    private fun observeViewModel() {
        viewModel.dailyStreak.observe(viewLifecycleOwner) { streak ->
            binding.txtDays.text = "$streak days"
        }

        viewModel.currentLevel.observe(viewLifecycleOwner) { level ->
            val rank = viewModel.getRankName(level)
            binding.txtCalled.text = "$rank (Lvl $level)"

            val maxXP = viewModel.getMaxXpForLevel(level)
            binding.progressBarXp.max = maxXP
            binding.txtXp2.text = maxXP.toString()
        }

        viewModel.currentXP.observe(viewLifecycleOwner) { xp ->
            binding.progressBarXp.progress = xp
            binding.txtXp1.text = "$xp/"
        }

        viewModel.weeklyProgress.observe(viewLifecycleOwner) { stats ->
            updateStatisticsBars(stats)
        }

        viewModel.selectedTasks.observe(viewLifecycleOwner) { tasks ->
            binding.emptyView.visibility = if (tasks.isNullOrEmpty()) View.VISIBLE else View.GONE
            taskAdapter.updateList(tasks)
        }

        viewModel.timerState.observe(viewLifecycleOwner) { state ->
            state?.let { handleTimerState(it) }
        }
    }

    private fun handleTimerState(state: HabitsViewModel.TimerState) {
        with(binding.bottomSheet) {
            when (state) {
                is HabitsViewModel.TimerState.Idle -> {
                    hideBottomSheet()
                }
                is HabitsViewModel.TimerState.Setup -> {
                    showBottomSheet(state)
                }
                is HabitsViewModel.TimerState.Running -> {
                    if (binding.scrimView.visibility == View.GONE) {
                        showBottomSheet(null)
                    }
                    groupSetupTimer.visibility = View.GONE
                    groupRunningTimer.visibility = View.VISIBLE
                    groupFinishedTimer.visibility = View.GONE

                    val minutes = state.millisLeft / 1000 / 60
                    val seconds = (state.millisLeft / 1000) % 60
                    txtTimerDisplay.text = String.format("%02d:%02d", minutes, seconds)

                    btnPauseResumeTimer.text = if (state.isTicking) "PAUSE" else "RESUME"
                    btnPauseResumeTimer.setOnClickListener { viewModel.pauseOrResumeTimer() }
                }
                is HabitsViewModel.TimerState.Finished -> {
                    groupSetupTimer.visibility = View.GONE
                    groupRunningTimer.visibility = View.GONE
                    groupFinishedTimer.visibility = View.VISIBLE

                    btnFinishTimer.setOnClickListener { viewModel.closeTimer(state.task) }
                }
            }
        }
    }

    private fun updateStatisticsBars(stats: Map<Int, Int>) {
        val maxBarHeightDp = 80
        val timeGoalSeconds = 3600

        val bars = mapOf(
            1 to binding.barM,
            2 to binding.barT,
            3 to binding.barW,
            4 to binding.barTh,
            5 to binding.barF,
            6 to binding.barSt,
            7 to binding.barSn
        )

        bars.forEach { (day, view) ->
            val secondsSpent = stats.getOrDefault(day, 0)

            val ratio = secondsSpent.toFloat() / timeGoalSeconds
            val heightInDp = (ratio * maxBarHeightDp).coerceIn(5f, maxBarHeightDp.toFloat()) // минимум 5dp чтобы было видно

            val params = view.layoutParams
            params.height = dpToPx(heightInDp.toInt())
            view.layoutParams = params
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun showBottomSheet(state: HabitsViewModel.TimerState.Setup?) {
        binding.scrimView.visibility = View.VISIBLE

        if (state != null) {
            binding.bottomSheet.groupSetupTimer.visibility = View.VISIBLE
            binding.bottomSheet.groupRunningTimer.visibility = View.GONE
            binding.bottomSheet.groupFinishedTimer.visibility = View.GONE

            binding.bottomSheet.btnStartTimer.setOnClickListener {
                val minutes = binding.bottomSheet.numberPickerMinutes.value
                val seconds = binding.bottomSheet.numberPickerSeconds.value
                viewModel.startTimer(state.task, minutes, seconds)
            }
        }

        binding.bottomSheet.bottomSheetContainer.animate()
            .translationY(0f)
            .setDuration(300)
            .start()

        binding.scrimView.setOnClickListener {
            val currentState = viewModel.timerState.value
            if (currentState is HabitsViewModel.TimerState.Setup || currentState is HabitsViewModel.TimerState.Idle) {
                viewModel.closeTimer(null)
            }
        }
    }

    private fun hideBottomSheet() {
        binding.scrimView.visibility = View.GONE
        val sheetHeight = binding.bottomSheet.bottomSheetContainer.height.toFloat()
        val translationY = if (sheetHeight > 0) sheetHeight else 1000f
        binding.bottomSheet.bottomSheetContainer.animate().translationY(translationY).setDuration(300).start()
    }

    private fun loadAvatar() {
        val prefs = requireActivity().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        val uriString = prefs.getString("avatar_uri", null)
        if (uriString != null) {
            val uri = Uri.parse(uriString)
            try {
                requireContext().contentResolver.openInputStream(uri)?.close()
                binding.imageAvatar.setImageURI(uri)
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load avatar. Please try again.", Toast.LENGTH_LONG).show()
                clearAvatarUri()
            }
        }
    }

    private fun setupAvatarClickListener() {
        binding.imageAvatar.setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }
    }

    private fun saveAvatarUri(uri: Uri) {
        val prefs = requireActivity().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("avatar_uri", uri.toString()).apply()
    }

    private fun clearAvatarUri() {
        val prefs = requireActivity().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        prefs.edit().remove("avatar_uri").apply()
        binding.imageAvatar.setImageResource(R.drawable.ic_avatar_placeholder)
    }

    private fun setupTasksRecyclerView() {
        taskAdapter = TaskAdapter(mutableListOf(), this)
        binding.recyclerViewTasks.adapter = taskAdapter
        binding.recyclerViewTasks.layoutManager = LinearLayoutManager(context)
    }

    override fun onTaskItemClick(task: TaskItem) {
        viewModel.onTaskClicked(task)
    }

    private fun setupAchievementsRecyclerView() {
        val achievementsLayoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerViewAchievements.layoutManager = achievementsLayoutManager

        achievementList = ArrayList()
        achievementAdapter = AchievementAdapter(achievementList)
        binding.recyclerViewAchievements.adapter = achievementAdapter

        val snapHelper = LinearSnapHelper()
        binding.recyclerViewAchievements.onFlingListener = null
        snapHelper.attachToRecyclerView(binding.recyclerViewAchievements)
    }

    private fun loadAchievements() {
        val streak = viewModel.dailyStreak.value ?: 0
        val level = viewModel.currentLevel.value ?: 1
        val xp = viewModel.currentXP.value ?: 0
        val stats = viewModel.weeklyProgress.value ?: emptyMap()
        val totalSeconds = stats.values.sum()
        val progress = viewModel.progressData.value
        val completedTasks = progress?.first ?: 0
        val isTodayAllFinished = progress != null && progress.first == progress.second && progress.second > 0

        val currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

        achievementList.clear()

        achievementList.add(AchievementItem("a1", "Fresh Blood", R.drawable.ic_drop, true))
        if (streak >= 3) achievementList.add(AchievementItem("a2", "Consistent", R.drawable.ic_fire, true))
        if (streak >= 7) achievementList.add(AchievementItem("a3", "Week Warrior", R.drawable.ic_sword, true))
        if (streak >= 30) achievementList.add(AchievementItem("a4", "Unstoppable", R.drawable.ic_shield, true))
        if (streak >= 100) achievementList.add(AchievementItem("a5", "Legendary", R.drawable.ic_crown, true))
        if (level >= 3) achievementList.add(AchievementItem("a6", "Apprentice", R.drawable.ic_book, true))
        if (level >= 5) achievementList.add(AchievementItem("a7", "Specialist", R.drawable.ic_medal, true))
        if (level >= 10) achievementList.add(AchievementItem("a8", "Titan", R.drawable.ic_mountain, true))
        if (xp >= 100) achievementList.add(AchievementItem("a9", "First Hundred", R.drawable.ic_xp, true))
        if (xp >= 500) achievementList.add(AchievementItem("a10", "XP Collector", R.drawable.ic_storage, true))
        if (completedTasks >= 1) achievementList.add(AchievementItem("a11", "First Step", R.drawable.ic_check, true))
        if (isTodayAllFinished) achievementList.add(AchievementItem("a12", "Perfect Day", R.drawable.ic_done_all, true))
        if (completedTasks >= 5) achievementList.add(AchievementItem("a13", "Task Master", R.drawable.ic_star, true))
        if (completedTasks >= 1 && currentHour in 5..10) {
            achievementList.add(AchievementItem("a14", "Productive Morning", R.drawable.ic_sun, true))
        }
        if (completedTasks >= 1 && (currentHour >= 22 || currentHour < 4)) {
            achievementList.add(AchievementItem("a15", "Night Owl", R.drawable.ic_moon, true))
        }

        if (totalSeconds >= 1500) achievementList.add(AchievementItem("a16", "Focus Initiate", R.drawable.ic_timer, true))
        if (totalSeconds >= 3600) achievementList.add(AchievementItem("a17", "Deep Work", R.drawable.ic_brain, true))
        if (totalSeconds >= 36000) achievementList.add(AchievementItem("a18", "Time Lord", R.drawable.ic_clock, true))
        if (totalSeconds >= 7200) achievementList.add(AchievementItem("a19", "Marathoner", R.drawable.ic_run, true))

        val customHabitsCount = viewModel.customHabits.value?.size ?: 0
        if (customHabitsCount >= 3) achievementList.add(AchievementItem("a20", "Self-Improver", R.drawable.ic_person, true))

        achievementAdapter.notifyDataSetChanged()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
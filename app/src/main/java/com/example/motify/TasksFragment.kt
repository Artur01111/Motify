package com.example.motify

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.motify.databinding.FragmentTasksBinding
import com.example.motify.recycler_view.HabitAdapter
import com.example.motify.recycler_view.HabitItem
import com.example.motify.save_sources.HabitsViewModel
import com.google.android.material.bottomnavigation.BottomNavigationView

class TasksFragment : Fragment(), HabitAdapter.OnHabitClickListener {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HabitsViewModel by activityViewModels()
    private lateinit var habitAdapter: HabitAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupClickListeners()
        setupAddButtonStateListener()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        habitAdapter = HabitAdapter(mutableListOf(), this)
        binding.habitsRecyclerView.adapter = habitAdapter
        binding.habitsRecyclerView.layoutManager = LinearLayoutManager(requireContext())
    }

    private fun observeViewModel() {
        viewModel.progressData.observe(viewLifecycleOwner) { progressPair ->
            val completedCount = progressPair.first
            val totalCount = progressPair.second
            binding.tasksCompleted.text = "$completedCount/$totalCount tasks completed"
            binding.progressBarXp.max = totalCount
            binding.progressBarXp.progress = completedCount
        }

        viewModel.activeListType.observe(viewLifecycleOwner) { type ->
            binding.btnSaveChoice.visibility = View.VISIBLE
            when (type) {
                HabitsViewModel.HabitListType.CUSTOM -> {
                    binding.btnCustomHabits.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.yellow)
                    binding.btnGeneralHabits.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.gray)
                    binding.etNewHabit.visibility = View.VISIBLE
                    binding.btnAddHabit.visibility = View.VISIBLE
                    viewModel.customHabits.value?.let { habitAdapter.updateList(it, true) }
                }
                HabitsViewModel.HabitListType.GENERAL -> {
                    binding.btnCustomHabits.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.gray)
                    binding.btnGeneralHabits.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.yellow)
                    binding.etNewHabit.visibility = View.GONE
                    binding.btnAddHabit.visibility = View.GONE
                    viewModel.allHabits.value?.let { habitAdapter.updateList(it, false) }
                }
                null -> {}
            }
        }

        viewModel.customHabits.observe(viewLifecycleOwner) { habits ->
            if (viewModel.activeListType.value == HabitsViewModel.HabitListType.CUSTOM) {
                habitAdapter.updateList(habits, true)
            }
        }

        viewModel.allHabits.observe(viewLifecycleOwner) { habits ->
            if (viewModel.activeListType.value == HabitsViewModel.HabitListType.GENERAL) {
                habitAdapter.updateList(habits, false)
            }
        }
    }

    override fun onHabitClick(habit: HabitItem) {
        viewModel.onHabitToggled(habit)
    }

    override fun onDeleteClick(habit: HabitItem) {
        viewModel.deleteCustomHabit(habit)
    }

    private fun setupClickListeners() {
        binding.btnSaveChoice.setOnClickListener {
            viewModel.saveChoiceAndPrepareTasks()
            val bottomNav = requireActivity().findViewById<BottomNavigationView>(R.id.bottom_navigation)
            bottomNav.selectedItemId = R.id.mainFragment
        }
        binding.btnCustomHabits.setOnClickListener {
            viewModel.setActiveList(HabitsViewModel.HabitListType.CUSTOM)
        }
        binding.btnGeneralHabits.setOnClickListener {
            viewModel.setActiveList(HabitsViewModel.HabitListType.GENERAL)
        }
        binding.btnAddHabit.setOnClickListener { view ->
            val newHabitTitle = binding.etNewHabit.text.toString().trim()
            if (newHabitTitle.isNotEmpty()) {
                viewModel.addCustomHabit(newHabitTitle)
                binding.etNewHabit.text.clear()
                binding.btnSaveChoice.visibility = View.VISIBLE
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(view.windowToken, 0)
                // ----------------------------------------------
            }
        }
    }

    private fun setupAddButtonStateListener() {
        binding.etNewHabit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val isTextNotEmpty = s?.isNotBlank() == true
                binding.btnAddHabit.isEnabled = isTextNotEmpty
                val colorId = if (isTextNotEmpty) R.color.yellow else R.color.gray
                binding.btnAddHabit.backgroundTintList = ContextCompat.getColorStateList(requireContext(), colorId)
                binding.btnSaveChoice.visibility = if (isTextNotEmpty) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}





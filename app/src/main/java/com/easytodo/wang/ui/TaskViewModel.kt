package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.data.ai.AiGenerationResult
import com.easytodo.wang.data.ai.AiTaskGenerator
import com.easytodo.wang.data.TaskFilter
import com.easytodo.wang.data.RecurrenceRule
import com.easytodo.wang.data.ReminderRule
import com.easytodo.wang.data.TaskQueries
import com.easytodo.wang.data.TaskListPresentation
import com.easytodo.wang.data.TaskRelations
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TaskUiState(
    val tasks: List<TodoTask> = emptyList(),
    val allTasks: List<TodoTask> = emptyList(),
    val filter: TaskFilter = TaskFilter.TODAY,
    val query: String = "",
    val view: PaperView = PaperView.TODAY,
    val counts: Map<PaperView, Int> = emptyMap(),
)

class TaskViewModel(
    private val repository: TaskRepository,
    private val aiTaskGenerator: AiTaskGenerator? = null,
) : ViewModel() {
    private val selectedView = MutableStateFlow(PaperView.TODAY)
    private val selectedFilter = MutableStateFlow(TaskFilter.TODAY)
    private val searchQuery = MutableStateFlow("")
    private val mutableAiGenerating = MutableStateFlow(false)
    val aiGenerating: StateFlow<Boolean> = mutableAiGenerating.asStateFlow()

    val uiState: StateFlow<TaskUiState> = combine(
        repository.tasks,
        selectedView,
        selectedFilter,
        searchQuery,
    ) { tasks, view, filter, query ->
        val visibleTasks = if (view == PaperView.CALENDAR) {
            val today = LocalDate.now()
            TaskQueries.expandCalendarTasks(
                tasks = tasks,
                startDate = today.minusMonths(1),
                endDate = today.plusMonths(12),
                query = query,
                holidayCalendar = repository.holidayCalendar,
            )
        } else {
            TaskQueries.filterTasks(
                tasks = tasks,
                filter = filter,
                query = query,
                holidayCalendar = repository.holidayCalendar,
            ).filterNot { TaskRelations.isBlocked(it, tasks) }
        }
        TaskUiState(
            tasks = visibleTasks,
            allTasks = tasks,
            filter = filter,
            query = query,
            view = view,
            counts = PaperView.entries.associateWith { paper -> paper.count(tasks) },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskUiState(),
    )

    init {
        viewModelScope.launch { repository.load() }
    }

    fun setView(view: PaperView) {
        selectedView.value = view
        selectedFilter.value = view.filter ?: TaskFilter.ALL
    }

    fun setFilter(filter: TaskFilter) {
        setView(PaperView.fromFilter(filter))
    }

    fun setQuery(query: String) {
        searchQuery.value = query
    }

    fun findTask(id: String): TodoTask? = repository.tasks.value.firstOrNull { it.id == id }

    fun addTask(
        title: String,
        note: String,
        dueAtMillis: Long?,
        reminder: ReminderRule = ReminderRule(),
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
        onAdded: (TodoTask) -> Unit = {},
    ) {
        viewModelScope.launch { onAdded(repository.addTask(title, note, dueAtMillis, reminder, recurrence)) }
    }

    fun addPrerequisite(id: String, prerequisiteId: String, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.addPrerequisite(id, prerequisiteId)
            } catch (error: IllegalArgumentException) {
                onError(error.message ?: "连线无效")
            }
        }
    }

    fun removePrerequisite(id: String, prerequisiteId: String) {
        viewModelScope.launch { repository.removePrerequisite(id, prerequisiteId) }
    }

    fun setPrerequisites(id: String, prerequisiteIds: List<String>, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.setPrerequisites(id, prerequisiteIds)
            } catch (error: IllegalArgumentException) {
                onError(error.message ?: "连线无效")
            }
        }
    }

    fun updateTask(
        id: String,
        title: String,
        note: String,
        dueAtMillis: Long?,
        reminder: ReminderRule = ReminderRule(),
        recurrence: RecurrenceRule = RecurrenceRule.NONE,
    ) {
        viewModelScope.launch { repository.updateTask(id, title, note, dueAtMillis, reminder, recurrence) }
    }

    fun setParent(id: String, parentId: String?, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.setParent(id, parentId)
            } catch (error: IllegalArgumentException) {
                onError(error.message ?: "父子关系无效")
            }
        }
    }

    fun removeCanvasRelations(id: String, remainingCardIds: Set<String>) {
        viewModelScope.launch { repository.removeCanvasRelations(id, remainingCardIds) }
    }

    fun setCompleted(id: String, completed: Boolean) {
        viewModelScope.launch { repository.setCompleted(id, completed) }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    fun deleteTaskWithFollowingSteps(id: String) {
        viewModelScope.launch { repository.deleteTaskWithFollowingSteps(id) }
    }

    fun skipOccurrence(id: String) {
        viewModelScope.launch { repository.skipOccurrence(id) }
    }

    fun stopRecurrence(id: String) {
        viewModelScope.launch { repository.stopRecurrence(id) }
    }

    fun restoreTask(id: String) {
        viewModelScope.launch { repository.restoreTask(id) }
    }

    fun generateWithAi(title: String, note: String, onResult: (AiGenerationResult) -> Unit) {
        val generator = aiTaskGenerator ?: return
        if (mutableAiGenerating.value) return
        viewModelScope.launch {
            mutableAiGenerating.value = true
            try {
                onResult(generator.generate(title, note))
            } catch (error: Exception) {
                onResult(AiGenerationResult(false, 0, error.message ?: "AI 生成失败"))
            } finally {
                mutableAiGenerating.value = false
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch { repository.emptyTrash() }
    }

    companion object {
        fun factory(repository: TaskRepository, aiTaskGenerator: AiTaskGenerator? = null) = viewModelFactory {
            initializer { TaskViewModel(repository, aiTaskGenerator) }
        }
    }
}

private fun PaperView.count(tasks: List<TodoTask>): Int = when (this) {
    PaperView.CALENDAR -> tasks.count { task ->
        !task.isDeleted && !task.isCompleted && task.kind == com.easytodo.wang.data.TaskKind.TASK && task.dueAtMillis != null
    }
    PaperView.CANVAS -> tasks.count { !it.isDeleted && !it.isCompleted }
    else -> TaskListPresentation.build(tasks, requireNotNull(filter)).items.count { it is com.easytodo.wang.data.TaskListItem.Task }
}

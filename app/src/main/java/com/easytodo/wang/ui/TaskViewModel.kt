package com.easytodo.wang.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.easytodo.wang.data.TaskFilter
import com.easytodo.wang.data.TaskQueries
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

data class TaskUiState(
    val tasks: List<TodoTask> = emptyList(),
    val filter: TaskFilter = TaskFilter.TODAY,
    val query: String = "",
    val view: PaperView = PaperView.TODAY,
    val counts: Map<PaperView, Int> = emptyMap(),
)

class TaskViewModel(private val repository: TaskRepository) : ViewModel() {
    private val selectedView = MutableStateFlow(PaperView.TODAY)
    private val selectedFilter = MutableStateFlow(TaskFilter.TODAY)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<TaskUiState> = combine(
        repository.tasks,
        selectedView,
        selectedFilter,
        searchQuery,
    ) { tasks, view, filter, query ->
        TaskUiState(
            tasks = TaskQueries.filterTasks(
                tasks = tasks,
                filter = filter,
                query = query,
            ),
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

    fun addTask(title: String, note: String, dueAtMillis: Long?) {
        viewModelScope.launch { repository.addTask(title, note, dueAtMillis) }
    }

    fun updateTask(id: String, title: String, note: String, dueAtMillis: Long?) {
        viewModelScope.launch { repository.updateTask(id, title, note, dueAtMillis) }
    }

    fun setCompleted(id: String, completed: Boolean) {
        viewModelScope.launch { repository.setCompleted(id, completed) }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    fun restoreTask(id: String) {
        viewModelScope.launch { repository.restoreTask(id) }
    }

    fun emptyTrash() {
        viewModelScope.launch { repository.emptyTrash() }
    }

    companion object {
        fun factory(repository: TaskRepository) = viewModelFactory {
            initializer { TaskViewModel(repository) }
        }
    }
}

private fun PaperView.count(tasks: List<TodoTask>): Int = when (this) {
    PaperView.CALENDAR -> tasks.count { task ->
        !task.isDeleted && !task.isCompleted && task.dueAtMillis != null
    }
    PaperView.CANVAS -> tasks.count { !it.isDeleted && !it.isCompleted }
    else -> TaskQueries.filterTasks(tasks, requireNotNull(filter)).size
}

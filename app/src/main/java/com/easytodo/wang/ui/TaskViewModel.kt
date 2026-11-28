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

data class TaskUiState(
    val tasks: List<TodoTask> = emptyList(),
    val filter: TaskFilter = TaskFilter.ALL,
    val query: String = "",
)

class TaskViewModel(private val repository: TaskRepository) : ViewModel() {
    private val selectedFilter = MutableStateFlow(TaskFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<TaskUiState> = combine(
        repository.tasks,
        selectedFilter,
        searchQuery,
    ) { tasks, filter, query ->
        TaskUiState(
            tasks = TaskQueries.filterTasks(
                tasks = tasks,
                filter = filter,
                query = query,
            ),
            filter = filter,
            query = query,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TaskUiState(),
    )

    init {
        viewModelScope.launch { repository.load() }
    }

    fun setFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun setQuery(query: String) {
        searchQuery.value = query
    }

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

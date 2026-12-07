package com.easytodo.wang.data

object TaskRelations {
    fun isBlocked(task: TodoTask, tasks: List<TodoTask>): Boolean =
        incompletePrerequisiteCount(task, tasks) > 0

    fun incompletePrerequisiteCount(task: TodoTask, tasks: List<TodoTask>): Int {
        val byId = tasks.filterNot { it.isDeleted }.associateBy { it.id }
        val ids = mutableSetOf<String>()
        var parentId = task.parentId
        while (parentId != null && ids.add(parentId)) {
            parentId = byId[parentId]?.parentId
        }
        ids += task.prerequisiteIds
        return ids.count { byId[it]?.isCompleted == false }
    }

    /** 待完成的阻塞项：当前任务的未完成前置（含传递前置）与未完成父任务链。 */
    fun incompleteBlockers(task: TodoTask, tasks: List<TodoTask>): List<String> {
        val byId = tasks.filterNot { it.isDeleted }.associateBy { it.id }
        val ids = LinkedHashSet<String>()
        fun addPrerequisites(current: TodoTask) {
            current.prerequisiteIds.forEach { id ->
                val prerequisite = byId[id] ?: return@forEach
                if (ids.add(id)) addPrerequisites(prerequisite)
            }
        }
        addPrerequisites(task)
        var cursor = task.parentId
        val visited = mutableSetOf<String>()
        while (cursor != null && visited.add(cursor)) {
            val parent = byId[cursor] ?: break
            ids += parent.id
            cursor = parent.parentId
        }
        return ids.filter { byId[it]?.isCompleted == false }
    }

    /** 当前任务之后的分步节点：同父级的后续步骤，以及沿前置链可达的全部后置任务。 */
    fun followingSteps(step: TodoTask, tasks: List<TodoTask>): List<String> {
        val active = tasks.filterNot { it.isDeleted }
        val result = LinkedHashSet<String>()
        if (step.kind == TaskKind.STEP && step.parentId != null) {
            val siblings = active
                .filter { it.parentId == step.parentId && it.kind == TaskKind.STEP }
                .sortedWith(activeTaskOrder())
            val index = siblings.indexOfFirst { it.id == step.id }
            if (index >= 0) result += siblings.drop(index + 1).map { it.id }
        }
        val queue = ArrayDeque<String>()
        queue.add(step.id)
        val visited = mutableSetOf(step.id)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            active.filter { current in it.prerequisiteIds }.forEach { dependent ->
                if (visited.add(dependent.id)) {
                    result += dependent.id
                    queue.add(dependent.id)
                }
            }
        }
        return result.toList()
    }

    fun unlockedCount(task: TodoTask, tasks: List<TodoTask>): Int {
        val active = tasks.filterNot { it.isDeleted }
        val byId = active.associateBy { it.id }
        val children = active.filter { it.parentId == task.id }.map { it.id }.toSet()
        val dependents = active.filter { task.id in it.prerequisiteIds }.map { it.id }.toSet()
        return (children + dependents).count { byId[it]?.isCompleted == false }
    }

    fun connectedComponent(id: String, tasks: List<TodoTask>): Set<String> {
        val active = tasks.filterNot { it.isDeleted }.associateBy { it.id }
        if (id !in active) return emptySet()
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(id)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            val currentTask = active[current]
            active.values.forEach { candidate ->
                if (candidate.id !in visited &&
                    (candidate.parentId == current || current in candidate.prerequisiteIds ||
                        currentTask?.parentId == candidate.id || candidate.id in (currentTask?.prerequisiteIds ?: emptyList()))
                ) {
                    queue.add(candidate.id)
                }
            }
        }
        return visited
    }

    fun stepFamily(id: String, tasks: List<TodoTask>): List<String> =
        layeredOrder(connectedComponent(id, tasks), tasks)

    /**
     * 时间线行序：父任务在前，前置任务先于后置任务。
     * [layeredOrder] 把子步骤当作父任务的阻塞项，父任务会被排到末尾，时间线里的父→子边全部变成反向边，
     * RailLayout 因而退化成一条直线。时间线单独使用本函数，保持与电脑端「父任务在前」一致。
     */
    fun timelineFamily(id: String, tasks: List<TodoTask>): List<String> =
        timelineOrder(connectedComponent(id, tasks), tasks)

    fun timelineOrder(ids: Set<String>, tasks: List<TodoTask>): List<String> {
        val byId = tasks.filterNot { it.isDeleted && it.id !in ids }.associateBy { it.id }
        val remaining = ids.toMutableSet()
        val result = mutableListOf<String>()
        while (remaining.isNotEmpty()) {
            val ready = remaining.filter { id ->
                val task = byId[id] ?: return@filter true
                task.prerequisiteIds.none { it in remaining } &&
                    (task.parentId == null || task.parentId !in remaining)
            }.sortedWith(compareBy<String> { byId[it]?.dueAtMillis ?: Long.MAX_VALUE }.thenBy { byId[it]?.updatedAtMillis ?: 0L }.thenBy { it })
            val layer = ready
            if (layer.isEmpty()) {
                result += remaining.sortedWith(compareBy({ byId[it]?.dueAtMillis ?: Long.MAX_VALUE }, { it }))
                break
            }
            result += layer
            remaining -= layer.toSet()
        }
        return result
    }

    fun stepPosition(task: TodoTask, tasks: List<TodoTask>): Pair<Int, Int>? {
        if (task.kind != TaskKind.STEP && task.prerequisiteIds.isEmpty() && tasks.none { task.id in it.prerequisiteIds }) return null
        val family = if (task.kind == TaskKind.STEP) {
            tasks.filter { it.parentId == task.parentId && !it.isDeleted }.map { it.id }
        } else {
            layeredOrder(connectedComponent(task.id, tasks), tasks)
        }
        if (family.isEmpty()) return null
        val index = family.indexOf(task.id)
        if (index < 0) return null
        return index + 1 to family.size
    }

    fun layeredOrder(ids: Set<String>, tasks: List<TodoTask>): List<String> {
        val byId = tasks.filterNot { it.isDeleted && it.id !in ids }.associateBy { it.id }
        val remaining = ids.toMutableSet()
        val result = mutableListOf<String>()
        while (remaining.isNotEmpty()) {
            val ready = remaining.filter { id ->
                val task = byId[id] ?: return@filter true
                task.prerequisiteIds.none { it in remaining } &&
                    tasks.none { it.id in remaining && it.parentId == id }
            }.sortedWith(compareBy<String> { byId[it]?.dueAtMillis ?: Long.MAX_VALUE }.thenBy { byId[it]?.updatedAtMillis ?: 0L }.thenBy { it })
            val layer = ready
            if (layer.isEmpty()) {
                result += remaining.sortedWith(compareBy({ byId[it]?.dueAtMillis ?: Long.MAX_VALUE }, { it }))
                break
            }
            result += layer
            remaining -= layer.toSet()
        }
        return result
    }

    fun validatePrerequisites(id: String, prerequisiteIds: List<String>, tasks: List<TodoTask>): List<String> {
        if (id in prerequisiteIds) return listOf("不能把自己设为前置任务")
        if (prerequisiteIds.distinct().size != prerequisiteIds.size) return listOf("这条前置连线已存在")
        val byId = tasks.associateBy { it.id }
        if (prerequisiteIds.any { it !in byId || byId[it]?.isDeleted == true }) return listOf("前置任务不存在或已删除")
        val candidate = (byId[id] ?: return listOf("任务不存在")).copy(prerequisiteIds = prerequisiteIds)
        val updated = tasks.map { if (it.id == id) candidate else it }
        val reachable = mutableSetOf<String>()
        fun walk(current: String) {
            if (!reachable.add(current)) return
            updated.firstOrNull { it.id == current }?.prerequisiteIds?.forEach(::walk)
        }
        prerequisiteIds.forEach(::walk)
        if (id in reachable) return listOf("连线会形成循环依赖")
        return emptyList()
    }

    fun timeUpdateConflicts(id: String, dueAtMillis: Long?, tasks: List<TodoTask>): List<String> {
        val current = tasks.firstOrNull { it.id == id } ?: return emptyList()
        if (current.dueAtMillis == dueAtMillis) return emptyList()
        val candidate = current.copy(dueAtMillis = dueAtMillis)
        val updated = tasks.map { if (it.id == id) candidate else it }
        val conflicts = timeOrderConflicts(id, candidate.prerequisiteIds, updated).toMutableList()
        updated.filterNot { it.isDeleted }.forEach { dependent ->
            if (id in dependent.prerequisiteIds) {
                conflicts += timeOrderConflicts(dependent.id, listOf(id), updated)
            }
        }
        return conflicts.distinct()
    }

    fun timeOrderConflicts(id: String, prerequisiteIds: List<String>, tasks: List<TodoTask>): List<String> {
        val byId = tasks.associateBy { it.id }
        val due = byId[id]?.dueAtMillis ?: return emptyList()
        return prerequisiteIds.mapNotNull { byId[it] }.filter { it.dueAtMillis != null && it.dueAtMillis > due }
            .map { "「${it.title}」的时间不早于「${byId[id]?.title.orEmpty()}」" }
    }
}

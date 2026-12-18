package com.emathias.bulb.ui.todoitem

import com.emathias.bulb.db.entities.TodoItem

sealed interface TodoItemEvent {
    data class Check(val todoItem: TodoItem) : TodoItemEvent
    data class Add(val title: String, val dueDate: java.time.LocalDate) : TodoItemEvent
}

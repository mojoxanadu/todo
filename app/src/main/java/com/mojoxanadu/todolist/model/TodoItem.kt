package com.mojoxanadu.todolist.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    var text: String = "",
    var checked: Boolean = false,
    val children: MutableList<TodoItem> = mutableListOf(),
)

@Serializable
data class TodoList(
    val items: MutableList<TodoItem> = mutableListOf(),
)

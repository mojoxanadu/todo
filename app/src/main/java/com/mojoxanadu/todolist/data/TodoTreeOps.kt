package com.mojoxanadu.todolist.data

import com.mojoxanadu.todolist.model.TodoItem

/**
 * Pure tree operations on TodoItem trees. Returning new lists keeps Compose state-diffing happy.
 */
object TodoTreeOps {

    data class FlatRow(val item: TodoItem, val depth: Int, val parent: TodoItem?, val index: Int)

    fun flatten(roots: List<TodoItem>): List<FlatRow> {
        val out = mutableListOf<FlatRow>()
        fun walk(items: List<TodoItem>, depth: Int, parent: TodoItem?) {
            items.forEachIndexed { i, it ->
                out += FlatRow(it, depth, parent, i)
                if (it.children.isNotEmpty()) walk(it.children, depth + 1, it)
            }
        }
        walk(roots, 0, null)
        return out
    }

    /** Append at the end of root-level. */
    fun add(roots: MutableList<TodoItem>, item: TodoItem) {
        roots += item
    }

    fun delete(roots: MutableList<TodoItem>, target: TodoItem): Boolean {
        val it = roots.iterator()
        while (it.hasNext()) {
            val n = it.next()
            if (n.id == target.id) { it.remove(); return true }
            if (delete(n.children, target)) return true
        }
        return false
    }

    fun findParent(roots: List<TodoItem>, target: TodoItem): Pair<MutableList<TodoItem>, Int>? {
        roots.forEachIndexed { i, n ->
            if (n.id == target.id) {
                // Caller wants the *containing* list; we don't know it from here, so search again.
            }
        }
        // Search with parent context.
        fun rec(list: MutableList<TodoItem>): Pair<MutableList<TodoItem>, Int>? {
            list.forEachIndexed { i, n ->
                if (n.id == target.id) return list to i
                val r = rec(n.children); if (r != null) return r
            }
            return null
        }
        @Suppress("UNCHECKED_CAST")
        return rec(roots as MutableList<TodoItem>)
    }

    /** Indent = make `target` a child of its previous sibling. */
    fun indent(roots: MutableList<TodoItem>, target: TodoItem): Boolean {
        val (list, idx) = findParent(roots, target) ?: return false
        if (idx == 0) return false
        val prev = list[idx - 1]
        list.removeAt(idx)
        prev.children += target
        return true
    }

    /** Unindent = move `target` to become the next sibling of its parent. */
    fun unindent(roots: MutableList<TodoItem>, target: TodoItem): Boolean {
        // Find the parent item (not the containing list) by walking with breadcrumbs.
        fun walk(
            current: MutableList<TodoItem>,
            grand: MutableList<TodoItem>?,
            parentItem: TodoItem?,
        ): Boolean {
            val idx = current.indexOfFirst { it.id == target.id }
            if (idx >= 0) {
                if (grand == null || parentItem == null) return false // already at root
                current.removeAt(idx)
                val parentIdx = grand.indexOfFirst { it.id == parentItem.id }
                grand.add(parentIdx + 1, target)
                return true
            }
            for (child in current) {
                if (walk(child.children, current, child)) return true
            }
            return false
        }
        return walk(roots, null, null)
    }
}

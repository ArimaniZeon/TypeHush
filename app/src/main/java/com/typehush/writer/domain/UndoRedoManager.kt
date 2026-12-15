package com.typehush.writer.domain

data class TextSnapshot(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int
)

/**
 * Lightweight bounded undo/redo stack for long-form novel editing.
 */
class UndoRedoManager(
    private val maxHistory: Int = 100
) {
    private val undoStack = ArrayDeque<TextSnapshot>()
    private val redoStack = ArrayDeque<TextSnapshot>()
    private var current: TextSnapshot = TextSnapshot("", 0, 0)

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun reset(initialText: String, cursor: Int = initialText.length) {
        undoStack.clear()
        redoStack.clear()
        val safeCursor = cursor.coerceIn(0, initialText.length)
        current = TextSnapshot(initialText, safeCursor, safeCursor)
    }

    fun record(snapshot: TextSnapshot) {
        if (snapshot.text == current.text) {
            current = snapshot
            return
        }
        undoStack.addLast(current)
        while (undoStack.size > maxHistory) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        current = snapshot
    }

    fun undo(): TextSnapshot? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): TextSnapshot? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }
}

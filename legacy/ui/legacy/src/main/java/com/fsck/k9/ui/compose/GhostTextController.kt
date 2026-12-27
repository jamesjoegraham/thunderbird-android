package com.fsck.k9.ui.compose

import android.graphics.Typeface
import android.text.Editable
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.MotionEvent
import android.widget.EditText

/**
 * Shows a suggested reply as "ghost text" at the end of the compose body.
 *
 * The ghost text is never part of the message: it is visual only, is left out of everything that
 * is sent or saved as a draft, and disappears as soon as the user starts typing. Tapping the
 * ghost text turns it into real draft text.
 */
class GhostTextController(
    private val editText: EditText,
    private val ghostTextColor: Int,
) {
    private var ghostStart = 0
    private var ghostEnd = 0
    private var applyingGhost = false

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit

        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) = Unit

        override fun afterTextChanged(s: Editable) {
            if (!applyingGhost) {
                clearGhost(s)
            }
        }
    }

    fun install() {
        editText.addTextChangedListener(watcher)
        editText.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP && isShowing() && isTouchOnGhost(event.x, event.y)) {
                editText.post { commit() }
            }
            false
        }
    }

    fun show(suggestion: String) {
        if (suggestion.isBlank() || isShowing()) return

        val editable = editText.text ?: return
        applyingGhost = true
        try {
            ghostStart = editable.length
            val prefix = if (ghostStart == 0) "" else "\n\n"
            editable.append(prefix + suggestion)
            ghostEnd = editable.length
            editable.setSpan(
                ForegroundColorSpan(ghostTextColor),
                ghostStart,
                ghostEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            editable.setSpan(
                StyleSpan(Typeface.ITALIC),
                ghostStart,
                ghostEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        } finally {
            applyingGhost = false
        }
    }

    fun isShowing(): Boolean = ghostEnd > ghostStart && editText.text.length >= ghostEnd

    /**
     * The text that belongs to the message: the editor content with the ghost suggestion removed.
     * Use this (not the editor content directly) for saving drafts and building the outgoing mail.
     */
    fun textWithoutGhost(): CharSequence {
        val editable = editText.text ?: return ""
        return if (isShowing()) {
            StringBuilder(editable.subSequence(0, ghostStart))
                .append(editable.subSequence(ghostEnd, editable.length))
        } else {
            editable
        }
    }

    /** Removes the ghost text without committing it. */
    fun discard() {
        clearGhost(editText.text ?: return)
    }

    /** Turns the ghost text into regular message text and returns `true` when there was one. */
    fun commit(): Boolean {
        val editable = editText.text
        if (editable == null || !isShowing()) return false

        removeGhostSpans(editable)
        ghostStart = 0
        ghostEnd = 0
        return true
    }

    private fun isTouchOnGhost(x: Float, y: Float): Boolean {
        val layout = editText.layout ?: return false
        val offset = layout.getOffsetForHorizontal(layout.getLineForVertical(y.toInt()), x)
        return offset in ghostStart until ghostEnd
    }

    private fun clearGhost(editable: Editable) {
        if (ghostEnd <= ghostStart) return

        if (editable.length < ghostEnd) {
            ghostStart = 0
            ghostEnd = 0
            return
        }

        removeGhostSpans(editable)
        editable.delete(ghostStart, ghostEnd)
        ghostStart = 0
        ghostEnd = 0
    }

    private fun removeGhostSpans(editable: Editable) {
        editable.getSpans(ghostStart, ghostEnd, ForegroundColorSpan::class.java).forEach {
            editable.removeSpan(it)
        }
        editable.getSpans(ghostStart, ghostEnd, StyleSpan::class.java).forEach {
            editable.removeSpan(it)
        }
    }
}

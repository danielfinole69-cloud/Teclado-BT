package com.example.tecladomousebt

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.widget.EditText

// Campo de texto que não guarda nada: tudo que o teclado do Android digita
// é repassado para os callbacks (e depois enviado ao PC por Bluetooth).
class KbdEditText(
    context: Context,
    private val onText: (String) -> Unit,
    private val onBackspaces: (Int) -> Unit,
    private val onKey: (KeyEvent) -> Boolean
) : EditText(context) {

    private var composing = ""

    init {
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        imeOptions = EditorInfo.IME_ACTION_NONE
    }

    private fun diffTo(newText: String) {
        var p = 0
        val max = minOf(composing.length, newText.length)
        while (p < max && composing[p] == newText[p]) p++
        val back = composing.length - p
        if (back > 0) onBackspaces(back)
        if (newText.length > p) onText(newText.substring(p))
        composing = newText
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val base = super.onCreateInputConnection(outAttrs) ?: return null
        outAttrs.imeOptions = outAttrs.imeOptions or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        return object : InputConnectionWrapper(base, false) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                diffTo(text?.toString() ?: "")
                composing = ""
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                diffTo(text?.toString() ?: "")
                return true
            }

            override fun finishComposingText(): Boolean {
                composing = ""
                return true
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (beforeLength > 0) onBackspaces(beforeLength)
                composing = if (beforeLength >= composing.length) "" else composing.substring(0, composing.length - beforeLength)
                return true
            }

            override fun sendKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && event.action == KeyEvent.ACTION_DOWN) onKey(event)
                return true
            }

            override fun performEditorAction(editorAction: Int): Boolean {
                onText("\n")
                return true
            }
        }
    }
}

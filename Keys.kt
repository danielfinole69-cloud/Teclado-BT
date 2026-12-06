package com.example.tecladomousebt

import android.view.KeyEvent

object Keys {
    const val CTRL = 0x01
    const val SHIFT = 0x02
    const val ALT = 0x04
    const val GUI = 0x08

    class Stroke(val usage: Int, val mod: Int = 0)

    private val accentTable = listOf(
        Triple('\u00B4', "áéíóúÁÉÍÓÚ", "aeiouAEIOU"),
        Triple('`', "àèìòùÀÈÌÒÙ", "aeiouAEIOU"),
        Triple('^', "âêîôûÂÊÎÔÛ", "aeiouAEIOU"),
        Triple('~', "ãõñÃÕÑ", "aonAON"),
        Triple('\u00A8', "äëïöüÄËÏÖÜ", "aeiouAEIOU")
    )

    // Teclas mortas do layout ABNT2
    private fun deadKey(c: Char): Stroke? = when (c) {
        '\u00B4' -> Stroke(0x2F)
        '`' -> Stroke(0x2F, SHIFT)
        '~' -> Stroke(0x34)
        '^' -> Stroke(0x34, SHIFT)
        '\u00A8' -> Stroke(0x23, SHIFT)
        else -> null
    }

    // Teclas iguais em US e ABNT2
    private fun common(c: Char): Stroke? = when (c) {
        in 'a'..'z' -> Stroke(0x04 + (c - 'a'))
        in 'A'..'Z' -> Stroke(0x04 + (c - 'A'), SHIFT)
        in '1'..'9' -> Stroke(0x1E + (c - '1'))
        '0' -> Stroke(0x27)
        '\n' -> Stroke(0x28)
        '\t' -> Stroke(0x2B)
        ' ' -> Stroke(0x2C)
        '!' -> Stroke(0x1E, SHIFT)
        '@' -> Stroke(0x1F, SHIFT)
        '#' -> Stroke(0x20, SHIFT)
        '$' -> Stroke(0x21, SHIFT)
        '%' -> Stroke(0x22, SHIFT)
        '&' -> Stroke(0x24, SHIFT)
        '*' -> Stroke(0x25, SHIFT)
        '(' -> Stroke(0x26, SHIFT)
        ')' -> Stroke(0x27, SHIFT)
        '-' -> Stroke(0x2D)
        '_' -> Stroke(0x2D, SHIFT)
        '=' -> Stroke(0x2E)
        '+' -> Stroke(0x2E, SHIFT)
        ',' -> Stroke(0x36)
        '<' -> Stroke(0x36, SHIFT)
        '.' -> Stroke(0x37)
        '>' -> Stroke(0x37, SHIFT)
        else -> null
    }

    private fun usOnly(c: Char): Stroke? = when (c) {
        '^' -> Stroke(0x23, SHIFT)
        '[' -> Stroke(0x2F)
        '{' -> Stroke(0x2F, SHIFT)
        ']' -> Stroke(0x30)
        '}' -> Stroke(0x30, SHIFT)
        '\\' -> Stroke(0x31)
        '|' -> Stroke(0x31, SHIFT)
        ';' -> Stroke(0x33)
        ':' -> Stroke(0x33, SHIFT)
        '\'' -> Stroke(0x34)
        '"' -> Stroke(0x34, SHIFT)
        '`' -> Stroke(0x35)
        '~' -> Stroke(0x35, SHIFT)
        '/' -> Stroke(0x38)
        '?' -> Stroke(0x38, SHIFT)
        else -> null
    }

    private fun abntOnly(c: Char): Stroke? = when (c) {
        '\'' -> Stroke(0x35)
        '"' -> Stroke(0x35, SHIFT)
        '[' -> Stroke(0x30)
        '{' -> Stroke(0x30, SHIFT)
        ']' -> Stroke(0x32)
        '}' -> Stroke(0x32, SHIFT)
        '\\' -> Stroke(0x64)
        '|' -> Stroke(0x64, SHIFT)
        ';' -> Stroke(0x38)
        ':' -> Stroke(0x38, SHIFT)
        '/' -> Stroke(0x87)
        '?' -> Stroke(0x87, SHIFT)
        '\u00E7' -> Stroke(0x33)
        '\u00C7' -> Stroke(0x33, SHIFT)
        else -> null
    }

    fun strokes(c: Char, abnt2: Boolean): List<Stroke> {
        val cm = common(c)
        if (cm != null) return listOf(cm)
        if (!abnt2) {
            val u = usOnly(c)
            return if (u != null) listOf(u) else emptyList()
        }
        val a = abntOnly(c)
        if (a != null) return listOf(a)
        val d = deadKey(c)
        if (d != null) return listOf(d, Stroke(0x2C))
        for ((dead, accented, base) in accentTable) {
            val i = accented.indexOf(c)
            if (i >= 0) {
                val dk = deadKey(dead) ?: return emptyList()
                val b = common(base[i]) ?: return emptyList()
                return listOf(dk, b)
            }
        }
        return emptyList()
    }

    fun usageForKeyCode(k: Int): Int? = when (k) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 0x04 + (k - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 0x1E + (k - KeyEvent.KEYCODE_1)
        KeyEvent.KEYCODE_0 -> 0x27
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x28
        KeyEvent.KEYCODE_ESCAPE -> 0x29
        KeyEvent.KEYCODE_DEL -> 0x2A
        KeyEvent.KEYCODE_TAB -> 0x2B
        KeyEvent.KEYCODE_SPACE -> 0x2C
        KeyEvent.KEYCODE_MINUS -> 0x2D
        KeyEvent.KEYCODE_EQUALS -> 0x2E
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x2F
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x30
        KeyEvent.KEYCODE_BACKSLASH -> 0x31
        KeyEvent.KEYCODE_SEMICOLON -> 0x33
        KeyEvent.KEYCODE_APOSTROPHE -> 0x34
        KeyEvent.KEYCODE_GRAVE -> 0x35
        KeyEvent.KEYCODE_COMMA -> 0x36
        KeyEvent.KEYCODE_PERIOD -> 0x37
        KeyEvent.KEYCODE_SLASH -> 0x38
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x39
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> 0x3A + (k - KeyEvent.KEYCODE_F1)
        KeyEvent.KEYCODE_SYSRQ -> 0x46
        KeyEvent.KEYCODE_INSERT -> 0x49
        KeyEvent.KEYCODE_MOVE_HOME -> 0x4A
        KeyEvent.KEYCODE_PAGE_UP -> 0x4B
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x4C
        KeyEvent.KEYCODE_MOVE_END -> 0x4D
        KeyEvent.KEYCODE_PAGE_DOWN -> 0x4E
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0x4F
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x50
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x51
        KeyEvent.KEYCODE_DPAD_UP -> 0x52
        else -> null
    }

    fun modsFromMeta(m: Int): Int {
        var r = 0
        if ((m and KeyEvent.META_CTRL_ON) != 0) r = r or CTRL
        if ((m and KeyEvent.META_SHIFT_ON) != 0) r = r or SHIFT
        if ((m and KeyEvent.META_ALT_ON) != 0) r = r or ALT
        if ((m and KeyEvent.META_META_ON) != 0) r = r or GUI
        return r
    }
}

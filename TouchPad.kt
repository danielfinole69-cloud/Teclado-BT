package com.example.tecladomousebt

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class TouchPad(
    context: Context,
    private val onMove: (Int, Int) -> Unit,
    private val onScroll: (Int) -> Unit,
    private val onTap: (Int) -> Unit
) : View(context) {

    private val density = context.resources.displayMetrics.density
    var sensitivity = 1.8f

    private var lastX = 0f
    private var lastY = 0f
    private var remX = 0f
    private var remY = 0f
    private var scrollAcc = 0f
    private var travel = 0f
    private var downTime = 0L
    private var maxPointers = 0

    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF718096.toInt()
        textSize = 15f * density
        textAlign = Paint.Align.CENTER
    }

    init {
        val bg = GradientDrawable()
        bg.setColor(0xFF1A202C.toInt())
        bg.cornerRadius = 16f * density
        bg.setStroke((2 * density).toInt(), 0xFF2D3748.toInt())
        background = bg
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawText("Deslize para mover o cursor", cx, cy - 24f * density, hint)
        canvas.drawText("Toque = clique esquerdo", cx, cy, hint)
        canvas.drawText("2 dedos: toque = clique direito", cx, cy + 24f * density, hint)
        canvas.drawText("2 dedos deslizando = rolar", cx, cy + 48f * density, hint)
    }

    private fun avgX(e: MotionEvent, skip: Int = -1): Float {
        var s = 0f
        var n = 0
        for (i in 0 until e.pointerCount) {
            if (i == skip) continue
            s += e.getX(i)
            n++
        }
        return if (n == 0) 0f else s / n
    }

    private fun avgY(e: MotionEvent, skip: Int = -1): Float {
        var s = 0f
        var n = 0
        for (i in 0 until e.pointerCount) {
            if (i == skip) continue
            s += e.getY(i)
            n++
        }
        return if (n == 0) 0f else s / n
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downTime = e.eventTime
                travel = 0f
                maxPointers = 1
                lastX = e.x
                lastY = e.y
                remX = 0f
                remY = 0f
                scrollAcc = 0f
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointers = maxOf(maxPointers, e.pointerCount)
                lastX = avgX(e)
                lastY = avgY(e)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                lastX = avgX(e, e.actionIndex)
                lastY = avgY(e, e.actionIndex)
            }
            MotionEvent.ACTION_MOVE -> {
                val x = avgX(e)
                val y = avgY(e)
                val dx = x - lastX
                val dy = y - lastY
                lastX = x
                lastY = y
                travel += abs(dx) + abs(dy)
                if (e.pointerCount == 1) {
                    remX += dx * sensitivity
                    remY += dy * sensitivity
                    val ix = remX.toInt()
                    val iy = remY.toInt()
                    if (ix != 0 || iy != 0) {
                        remX -= ix
                        remY -= iy
                        onMove(ix, iy)
                    }
                } else {
                    scrollAcc += dy
                    val step = 14f * density
                    val ticks = (scrollAcc / step).toInt()
                    if (ticks != 0) {
                        scrollAcc -= ticks * step
                        onScroll(-ticks)
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (travel < 10f * density && e.eventTime - downTime < 250) {
                    onTap(if (maxPointers >= 2) 2 else 1)
                }
            }
        }
        return true
    }
}

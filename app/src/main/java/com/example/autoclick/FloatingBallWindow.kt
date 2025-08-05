package com.example.autoclick

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.Toast
import androidx.core.content.getSystemService

class FloatingBallWindow(private val context: Context) {
    private var windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var ballView: View? = null
    private var params: WindowManager.LayoutParams? = null

    private var lastX = 0f
    private var lastY = 0f
    private var startRawX = 0f
    private var startRawY = 0f

    // 保存锁定的坐标
    private var lockedX: Int = 0
    private var lockedY: Int = 0

    // 连点定时器
    private var isClicking = false
    private val handler = Handler(Looper.getMainLooper())

    // 连点间隔(ms)
    var clickInterval: Long = 1000

    fun show() {
        if (ballView != null) return
        ballView = LayoutInflater.from(context).inflate(R.layout.floating_ball, null)
        params = WindowManager.LayoutParams().apply {
            width = dp2px(context, 60f)
            height = dp2px(context, 60f)
            format = PixelFormat.TRANSLUCENT
            type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE
            flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            gravity = Gravity.START or Gravity.TOP
            x = 300
            y = 600
        }
        windowManager.addView(ballView, params)

        // 拖动&点击事件
        ballView?.setOnTouchListener(object : View.OnTouchListener {
            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.rawX
                        lastY = event.rawY
                        startRawX = event.rawX
                        startRawY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - lastX
                        val dy = event.rawY - lastY
                        params?.let {
                            it.x += dx.toInt()
                            it.y += dy.toInt()
                            windowManager.updateViewLayout(ballView, it)
                        }
                        lastX = event.rawX
                        lastY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        // 判断点击还是拖动
                        if (Math.abs(event.rawX - startRawX) < 10 && Math.abs(event.rawY - startRawY) < 10) {
                            // “锁定”当前位置为目标点
                            lockTarget()
                        }
                        return true
                    }
                }
                return false
            }
        })

        // 长按悬浮球停止连点
        ballView?.setOnLongClickListener {
            stopClick()
            Toast.makeText(context, "已停止自动点击", Toast.LENGTH_SHORT).show()
            true
        }
    }

    fun hide() {
        if (ballView != null) {
            windowManager.removeView(ballView)
            ballView = null
        }
        stopClick()
    }

    // 锁定目标点并弹窗提示
    private fun lockTarget() {
        params?.let {
            val ballW = ballView?.width ?: 0
            val ballH = ballView?.height ?: 0
            lockedX = it.x + ballW / 2
            lockedY = it.y + ballH / 2
            Toast.makeText(
                context,
                "已锁定坐标: ($lockedX, $lockedY)\n单击悬浮球再次开始自动点击，长按悬浮球停止",
                Toast.LENGTH_SHORT
            ).show()
            startClick()
        }
    }

    // 开始自动点击
    private fun startClick() {
        if (lockedX == 0 && lockedY == 0) {
            Toast.makeText(context, "请先拖动悬浮球到目标位置并点击锁定", Toast.LENGTH_SHORT).show()
            return
        }
        if (isClicking) return
        isClicking = true
        clickNext()
        Toast.makeText(context, "开始自动点击", Toast.LENGTH_SHORT).show()
    }

    private fun clickNext() {
        if (!isClicking) return
        // 调用无障碍服务自动点击
        AutoClickAccessibilityService.service?.performClick(lockedX.toFloat(), lockedY.toFloat())
        handler.postDelayed({ clickNext() }, clickInterval)
    }

    fun stopClick() {
        isClicking = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun dp2px(context: Context, dp: Float): Int {
        return (dp * context.resources.displayMetrics.density + 0.5f).toInt()
    }
}
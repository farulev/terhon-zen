package com.phoneuse.overlay

import android.app.KeyguardManager
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import com.phoneuse.R
import com.phoneuse.service.PhoneUseAccessibilityService
import com.phoneuse.widget.QuickAskMode
import com.phoneuse.widget.WidgetLinks
import kotlin.math.roundToInt

/** Small non-focusable, user-dismissible shortcut after a verified app handoff.
 * No global touch interception, no screen capture, no background task execution. Main thread only.
 */
internal class FloatingShortcut(private val service:PhoneUseAccessibilityService) {
    private val wm=service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view:ImageView?=null
    fun show(id:Long) {
        hide()
        if(service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked!=false)return
        val size=(48*service.resources.displayMetrics.density).roundToInt()
        val button=ImageView(service).apply {
            setImageResource(R.drawable.terhon_logo)
            scaleType=ImageView.ScaleType.FIT_CENTER
            contentDescription="Terhon quick command. Long press to dismiss."

            setOnClickListener {
                hide()
                runCatching { service.startActivity(WidgetLinks.quickAsk(service,QuickAskMode.FOLLOW_UP,id)) }
            }
            setOnLongClickListener { hide();true }
        }
        val params=WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT).apply {
            gravity=Gravity.END or Gravity.CENTER_VERTICAL
            x=(8*service.resources.displayMetrics.density).roundToInt()
            title="Terhon quick command"
        }
        try {
            wm.addView(button,params)
            view=button
        } catch (_:RuntimeException) {
            runCatching{wm.removeView(button)}
        }
    }
    fun hide() {
        val old=view ?: return
        view=null
        runCatching { wm.removeView(old) }
    }
}

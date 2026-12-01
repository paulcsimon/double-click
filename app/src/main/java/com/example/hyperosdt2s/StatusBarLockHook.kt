package com.example.hyperosdt2s

import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class StatusBarLockHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.android.systemui") return

        val targetClasses = listOf(
            "com.android.systemui.statusbar.phone.MiuiPhoneStatusBarView",
            "com.android.systemui.statusbar.phone.PhoneStatusBarView"
        )

        for (className in targetClasses) {
            val clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader) ?: continue

            XposedHelpers.findAndHookMethod(
                clazz,
                "onFinishInflate",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val statusBarView = param.thisObject as View
                        attachDoubleTapDetector(statusBarView)
                    }
                }
            )
        }
    }

    private fun attachDoubleTapDetector(view: View) {
        if (view.getTag(TAG_ATTACHED) == true) return
        view.setTag(TAG_ATTACHED, true)

        val context = view.context
        val gestureDetector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDoubleTap(e: MotionEvent): Boolean {
                    lockScreen(context)
                    return true
                }
            }
        )

        XposedHelpers.findAndHookMethod(
            view.javaClass,
            "dispatchTouchEvent",
            MotionEvent::class.java,
            object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    if (param.thisObject === view) {
                        val event = param.args[0] as MotionEvent
                        gestureDetector.onTouchEvent(event)
                    }
                }
            }
        )
    }

    private fun lockScreen(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            XposedHelpers.callMethod(
                pm,
                "goToSleep",
                SystemClock.uptimeMillis(),
                4, // GO_TO_SLEEP_REASON_POWER_BUTTON
                0
            )
        } catch (t: Throwable) {
            XposedBridge.log("HyperOS-DT2S failed to lock: ${t.message}")
        }
    }

    companion object {
        private const val TAG_ATTACHED = 0x5A110C4B
    }
}

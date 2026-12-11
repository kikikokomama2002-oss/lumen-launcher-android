package com.lumen.launcher.util

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

object ReducedMotionHelper {
    fun isReducedMotion(context: Context): Boolean {
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: SecurityException) {
            1f
        }
        return scale <= 0f
    }

    fun observeReducedMotion(context: Context): Flow<Boolean> = callbackFlow {
        val resolver = context.contentResolver
        trySend(isReducedMotion(context))
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(isReducedMotion(context))
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()
}

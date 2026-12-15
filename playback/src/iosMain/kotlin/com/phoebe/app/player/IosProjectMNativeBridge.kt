package com.phoebe.app.player

import platform.UIKit.UIView

interface IosProjectMNativeViewFactory {
    fun create(
        presetPath: String?,
        presetData: String?,
        locked: Boolean,
        playing: Boolean,
        suspended: Boolean,
    ): UIView

    fun update(
        view: UIView,
        presetPath: String?,
        presetData: String?,
        locked: Boolean,
        playing: Boolean,
        suspended: Boolean,
    )

    fun addPcm(view: UIView, samples: FloatArray, channels: Int)

    fun setSuspended(view: UIView, suspended: Boolean)

    /**
     * Stop the render loop and free the GL context + projectM instance for [view].
     * Must be called when the host leaves composition: the native view can outlive
     * its Kotlin reference, and dropping the reference alone leaves projectM
     * rendering on the main thread.
     */
    fun teardown(view: UIView)

    fun isNativeReady(view: UIView): Boolean
}

object IosProjectMNativeBridge {
    var factory: IosProjectMNativeViewFactory? = null
}

package com.example.engine

import android.util.Log
import org.opencv.android.OpenCVLoader

object OpenCvInitializer {
    private const val TAG = "OpenCvInitializer"

    @Volatile
    var isInitialized: Boolean = false
        private set

    fun ensureInitialized(): Boolean {
        if (isInitialized) return true
        return synchronized(this) {
            if (!isInitialized) {
                isInitialized = try {
                    val loaded = OpenCVLoader.initLocal()
                    if (loaded) {
                        Log.i(TAG, "OpenCV initialized successfully")
                    } else {
                        Log.w(TAG, "OpenCVLoader.initLocal() returned false")
                    }
                    loaded
                } catch (e: UnsatisfiedLinkError) {
                    Log.w(TAG, "OpenCV native library unavailable in current runtime: ${e.message}")
                    false
                } catch (t: Throwable) {
                    Log.w(TAG, "OpenCV initialization failed: ${t.message}")
                    false
                }
            }
            isInitialized
        }
    }
}

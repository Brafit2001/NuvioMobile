package com.brafit.tailnet

import androidx.activity.ComponentActivity
import okhttp3.OkHttpClient

// Standalone builds use the system network without an embedded tunnel.
@Suppress("UNUSED_PARAMETER")
internal object Tailnet {
    fun attach(activity: ComponentActivity) = Unit
    fun configure(builder: OkHttpClient.Builder, useSystemProxy: Boolean = true) = Unit
}

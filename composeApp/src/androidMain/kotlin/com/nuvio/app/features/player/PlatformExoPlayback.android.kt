package com.nuvio.app.features.player

import android.os.Build

internal actual fun applyExoPlayerNativeMemory(enabled: Boolean) {
    NuvioExoPlayerPerformanceHelper.enabled = enabled && isExoNativeMemorySupported()
}

internal actual fun isExoNativeMemorySupported(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

internal actual fun exoNativeMemoryInfo(): ExoNativeMemoryInfo? {
    if (!isExoNativeMemorySupported()) return null
    val context = PlayerSettingsStorage.applicationContext() ?: return null
    return ExoNativeMemoryInfo(
        ramLabel = NuvioExoPlayerPerformanceHelper.getFriendlyRamLabel(context),
        safeLimitMb = NuvioExoPlayerPerformanceHelper.getSafeNativeMemoryLimitMb(context),
        warningLimitMb = NuvioExoPlayerPerformanceHelper.getWarningNativeMemoryLimitMb(context),
    )
}

internal actual fun playbackHeapBufferMaxMb(): Int {
    val maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L)
    val lowRam = maxHeapMb < 512L
    val raw = (maxHeapMb * if (lowRam) 0.65 else 0.85).toInt()
    val budget = if (lowRam) {
        raw.coerceAtMost((maxHeapMb - 210L).toInt()).coerceAtLeast(100)
    } else {
        raw
    }
    return (budget / PlaybackBufferSettings.TARGET_STEP_MB * PlaybackBufferSettings.TARGET_STEP_MB)
        .coerceIn(PlaybackBufferSettings.MIN_TARGET_MB, 4_096)
}

internal actual fun playbackCacheUsableSpaceBytes(): Long {
    val context = PlayerSettingsStorage.applicationContext() ?: return 0L
    return context.cacheDir.usableSpace.coerceAtLeast(0L)
}

internal fun movieAudioLanguageTags(language: String): List<String> = when (language.trim().lowercase(java.util.Locale.US)) {
    "es-419" -> listOf("es-419", "es-mx", "es-la", "es", "spa")
    "es" -> listOf("es-es", "es", "spa")
    "pt-br" -> listOf("pt-br", "pt", "por")
    "pt" -> listOf("pt-pt", "pt", "por")
    "zh-tw" -> listOf("zh-tw", "zh-hant", "zh", "zho", "chi")
    "zh", "zh-cn" -> listOf("zh-cn", "zh-hans", "zh", "zho", "chi")
    else -> {
        val normalized = language.trim().lowercase(java.util.Locale.US)
        val iso3 = runCatching { java.util.Locale.forLanguageTag(normalized).isO3Language }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != normalized }
        listOfNotNull(normalized.takeIf { it.isNotBlank() }, iso3).distinct()
    }
}

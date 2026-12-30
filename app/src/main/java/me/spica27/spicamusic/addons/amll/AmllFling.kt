// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.pow

private const val FRAME_MS = 1000f / 60f
private const val MAX_FRAME_MS = 100f

/** AMLL's inertia: by default the speed drops by 5% every 60th of a second. Speeds are in dp per millisecond. */
internal class AmllFling(
    private val density: Float,
    private val friction: Float,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        var speed = initialVelocity / 1000f
        if (abs(speed) < 0.1f * density) return 0f
        var last = withFrameNanos { it }
        while (abs(speed) > 0.05f * density) {
            withFrameNanos { now ->
                val elapsed = (now - last) / 1_000_000f
                last = now
                if (elapsed > 0f && elapsed <= MAX_FRAME_MS) {
                    scrollBy(speed * elapsed)
                    speed *= friction.pow(elapsed / FRAME_MS)
                }
            }
        }
        return 0f
    }
}

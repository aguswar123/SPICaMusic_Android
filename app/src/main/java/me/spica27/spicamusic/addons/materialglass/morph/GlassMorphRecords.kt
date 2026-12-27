package me.spica27.spicamusic.addons.materialglass.morph

/** How the button shrinks as the window leaves it. Null keeps the original default. */
internal class GlassShrinkRecord(val duration: Float? = null, val damping: Float? = null, val scale: Float? = null)

/** How the window is absorbed back into the button. */
internal class GlassAbsorbRecord(val duration: Float? = null, val damping: Float? = null)

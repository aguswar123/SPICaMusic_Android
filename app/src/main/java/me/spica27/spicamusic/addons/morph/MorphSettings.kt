package me.spica27.spicamusic.addons.morph

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.mainscreen.GlassGroup
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMorphTuning
import me.spica27.spicamusic.addons.morph.engine.records.GlassAbsorbRecord
import me.spica27.spicamusic.addons.morph.engine.records.GlassShrinkRecord
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/*
 * Liquid Morph settings. The options are GlassOpt entries (Liquid glass v2 -> Liquid Morph).
 * The values are stored as percent or milliseconds and turned into the original Morph units here.
 */

/** The menu grows out of the whole button (the original "trigger"). */
internal const val MorphOriginTrigger = "trigger"

/** The menu grows out of the finger (the original "press"). */
internal const val MorphOriginPress = "press"

/** The menu grows out of the icon inside the button (the "through" rectangle of the original). */
internal const val MorphOriginIcon = "icon"

internal val MorphOriginKey = stringPreferencesKey("liquid_morph_origin")

@Immutable
internal class MorphSettings(
    val origin: String,
    /** 1 = the original speed. Multiplies the time given to GlassMotion. */
    val speed: Float,
    /** 1 = the original jelly. */
    val jelly: Float,
    /** Strength of the press highlight plate, 1 = original. */
    val plate: Float,
    val tuning: GlassMorphTuning,
) {
    /** The original flag of GlassMotion.initialize(fromPress). */
    val followsPress: Boolean get() = origin == MorphOriginPress
}

private val MorphOpts: List<GlassOpt> =
    GlassOpt.entries.filter { it.group == GlassGroup.MorphGeneral || it.group == GlassGroup.MorphOpen || it.group == GlassGroup.MorphClose }

/** Current Liquid Morph settings. Cheap to call: values are cached and the tuning is rebuilt only on change. */
@Composable
internal fun rememberMorphSettings(): MorphSettings {
    val prefs = koinInject<PreferencesManager>()
    val v = rememberGlassValues(MorphOpts)
    val origin by remember { prefs.getString(MorphOriginKey, MorphOriginTrigger) }
        .collectWarm(MorphOriginKey.name, MorphOriginTrigger)
    fun value(opt: GlassOpt) = v[opt] ?: opt.default
    val shrinkScale = value(GlassOpt.MorphShrinkScale)
    val shrinkDuration = value(GlassOpt.MorphShrinkDuration)
    val shrinkDamping = value(GlassOpt.MorphShrinkDamping)
    val absorbDuration = value(GlassOpt.MorphAbsorbDuration)
    val absorbDamping = value(GlassOpt.MorphAbsorbDamping)
    val tuning = remember(shrinkScale, shrinkDuration, shrinkDamping, absorbDuration, absorbDamping) {
        GlassMorphTuning(
            GlassShrinkRecord(
                duration = shrinkDuration / 1000f,
                damping = if (shrinkDamping <= 0f) null else shrinkDamping / 100f,
                scale = shrinkScale / 100f,
            ),
            GlassAbsorbRecord(
                duration = absorbDuration / 1000f,
                damping = absorbDamping / 100f,
            ),
        )
    }
    val speed = value(GlassOpt.MorphSpeed) / 100f
    val jelly = value(GlassOpt.MorphJelly) / 100f
    val plate = value(GlassOpt.MorphPlate) / 100f
    return remember(origin, speed, jelly, plate, tuning) { MorphSettings(origin, speed, jelly, plate, tuning) }
}

/** The origin choice, shown at the top of the Liquid Morph settings page. */
@Composable
internal fun MorphOriginChips() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val origin by remember { prefs.getString(MorphOriginKey, MorphOriginTrigger) }
        .collectWarm(MorphOriginKey.name, MorphOriginTrigger)
    Text(stringResource(R.string.lm_origin), Modifier.padding(top = 8.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            MorphOriginTrigger to R.string.lm_origin_trigger,
            MorphOriginPress to R.string.lm_origin_press,
            MorphOriginIcon to R.string.lm_origin_icon,
        ).forEach { (id, res) ->
            FilterChip(
                selected = origin == id,
                onClick = { scope.launch { prefs.setString(MorphOriginKey, id) } },
                label = { Text(stringResource(res)) },
            )
        }
    }
    Text(
        text = stringResource(R.string.lm_origin_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

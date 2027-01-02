package me.spica27.spicamusic.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.ArtistCredit
import me.spica27.spicamusic.common.entity.Playlist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.dialog.SortMenuOption

sealed interface Route

@Serializable
sealed interface ScreenRoute :
    Route,
    NavKey

sealed interface DialogRoute : Route

/** 触发控件在应用窗口中的像素区域。 */
data class PopupAnchor(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

/** 可携带弹出菜单锚点的对话框路由。 */
interface AnchoredPopupRoute {
    val anchor: PopupAnchor?
}

// ──────────────────────────────────────────────────────────────────────────
// Stack Routes（全屏页面）
// ──────────────────────────────────────────────────────────────────────────

@Serializable
data object HomeRoute : ScreenRoute

@Serializable
data class AlbumDetailRoute(
    val album: Album,
) : ScreenRoute

@Serializable
data class ArtistDetailRoute(
    val artist: Artist,
) : ScreenRoute

@Serializable
data class PlaylistDetailRoute(
    val playlist: Playlist,
) : ScreenRoute

@Serializable
data object AllPlaylistsRoute : ScreenRoute

@Serializable
data object PlaylistCreatorRoute : ScreenRoute

@Serializable
data object SearchRoute : ScreenRoute

@Serializable
data object ListeningStatsRoute : ScreenRoute

@Serializable
data object SettingsRoute : ScreenRoute

@Serializable
data object AboutRoute : ScreenRoute

@Serializable
data object AddonsRoute : ScreenRoute

@Serializable
data object StorageRoute : ScreenRoute

@Serializable
data object AiRoute : ScreenRoute

@Serializable
data object AutoMixRoute : ScreenRoute

@Serializable
data object AutoMixTestRoute : ScreenRoute

@Serializable
data object AppStorageRoute : ScreenRoute

@Serializable
data object ExternalStorageRoute : ScreenRoute

@Serializable
data object AudioFeaturesRoute : ScreenRoute

@Serializable
data object MaterialGlassRoute : ScreenRoute

@Serializable
data object MaterialGlassMergeRoute : ScreenRoute

@Serializable
data object MaterialGlassFabRoute : ScreenRoute

@Serializable
data object MainScreenUiRoute : ScreenRoute

@Serializable
data object IconsRoute : ScreenRoute

@Serializable
data object LibraryRoute : ScreenRoute

@Serializable
data object SongsViewRoute : ScreenRoute

@Serializable
data object AlbumsViewRoute : ScreenRoute

@Serializable
data object AlbumPageViewRoute : ScreenRoute

@Serializable
data object ArtistPageViewRoute : ScreenRoute

@Serializable
data object ArtistsViewRoute : ScreenRoute

@Serializable
data object ThumbnailsRoute : ScreenRoute

@Serializable
data object FontsRoute : ScreenRoute

@Serializable
data object ArtistSeparatorRoute : ScreenRoute

@Serializable
data object AmllSettingsRoute : ScreenRoute

@Serializable
data object MorphletRoute : ScreenRoute

@Serializable
data object ColorDodgeRoute : ScreenRoute

@Serializable
data object ColorDodgeSettingsRoute : ScreenRoute

@Serializable
data object ColorDodgeSupportRoute : ScreenRoute

@Serializable
data object ColorfulXRoute : ScreenRoute

@Serializable
data object ColorfulXArtworkRoute : ScreenRoute

@Serializable
data object ArtworkFlowRoute : ScreenRoute

@Serializable
data object DebugHistoryRoute : ScreenRoute

@Serializable
data object AnimationRoute : ScreenRoute

@Serializable
data object TabsAnimationRoute : ScreenRoute

@Serializable
data object RowsAnimationRoute : ScreenRoute

@Serializable
data object OldEngineRoute : ScreenRoute

@Serializable
data object CircleOpenRoute : ScreenRoute

@Serializable
data object PageAnimationRoute : ScreenRoute

@Serializable
data object LiquidGlassV2Route : ScreenRoute

@Serializable
data class LiquidGlassV2PageRoute(
    val page: String,
) : ScreenRoute

@Serializable
data object AppLicenseRoute : ScreenRoute

@Serializable
data object OpenSourceLicensesRoute : ScreenRoute

@Serializable
data object PrivacyPolicyRoute : ScreenRoute

@Serializable
data object AudioEffectsRoute : ScreenRoute

@Serializable
data object FavoriteRoute : ScreenRoute

@Serializable
data object IgnoredSongsRoute : ScreenRoute

@Serializable
data object ScannerRoute : ScreenRoute

// ──────────────────────────────────────────────────────────────────────────
// Dialog Routes（对话框 / 菜单）
// ──────────────────────────────────────────────────────────────────────────

data object CurrentListRoute : DialogRoute

data object SleepTimerRoute : DialogRoute

data object ScanFoldersRoute : DialogRoute

data object ScanRulesRoute : DialogRoute

data object LyricsSourceRoute : DialogRoute

data class SongMenuRoute(
    val song: Song,
) : DialogRoute

data class SongInfoRoute(
    val song: Song,
) : DialogRoute

data class AlbumMenuRoute(
    val album: Album,
) : DialogRoute

/** 一首歌有多位署名时选择要查看的艺人 */
data class ArtistPickerRoute(
    val credits: List<ArtistCredit>,
) : DialogRoute

data class PlaylistPickerRoute(
    val song: Song,
) : DialogRoute

data class CreatePlaylistForSongRoute(
    val song: Song,
) : DialogRoute

data class SongPickerRoute(
    val playlistId: Long,
) : DialogRoute

class PlaylistOptionsRoute(
    val playlistName: String,
    val isMultiSelectMode: Boolean,
    val isPlaylistEmpty: Boolean,
    val playlistId: Long,
    val onSelectAll: () -> Unit,
    val onDeselectAll: () -> Unit,
    val onEnterSortMode: () -> Unit,
    val onToggleMultiSelectMode: () -> Unit,
    val onRename: (String, onSuccess: () -> Unit) -> Unit,
    val onDelete: (onSuccess: () -> Unit) -> Unit,
    override val anchor: PopupAnchor? = null,
) : DialogRoute,
    AnchoredPopupRoute

class SortMenuDialogRoute(
    val anchorIcon: ImageVector,
    val options: List<SortMenuOption>,
    val selectedId: String,
    val onSelect: (String) -> Unit,
    override val anchor: PopupAnchor? = null,
) : DialogRoute,
    AnchoredPopupRoute

/** Add-on hook (Music sort): a popup menu whose content is built by the add-on. */
class AddonSortMenuRoute(
    val content: @Composable () -> Unit,
    override val anchor: PopupAnchor? = null,
) : DialogRoute,
    AnchoredPopupRoute

class TextInputDialogRoute(
    val title: String,
    val initialValue: String,
    val label: String,
    val confirmLabel: String,
    val dismissLabel: String,
    val onConfirm: (String, dismiss: () -> Unit) -> Unit,
) : DialogRoute

class ConfirmationDialogRoute(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val dismissLabel: String? = null,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val onConfirm: (dismiss: () -> Unit) -> Unit = { dismiss -> dismiss() },
) : DialogRoute

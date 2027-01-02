package me.spica27.spicamusic.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.DialogProperties
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.DialogSceneStrategy
import me.spica27.spicamusic.addons.ai.AiScreen
import me.spica27.spicamusic.addons.ai.AutoMixScreen
import me.spica27.spicamusic.addons.ai.AutoMixTestScreen
import me.spica27.spicamusic.addons.amll.AmllSettingsScreen
import me.spica27.spicamusic.addons.animation.CircleOpenScreen
import me.spica27.spicamusic.addons.animation.OldEngineScreen
import me.spica27.spicamusic.addons.animation.PageAnimationScreen
import me.spica27.spicamusic.addons.artistpage.ArtistPageOrOriginal
import me.spica27.spicamusic.addons.artistpage.ArtistPageSettingsScreen
import me.spica27.spicamusic.addons.artistsep.ArtistSeparatorScreen
import me.spica27.spicamusic.addons.artworkflow.ArtworkFlowSettingsScreen
import me.spica27.spicamusic.addons.colordodge.ColorDodgeHubScreen
import me.spica27.spicamusic.addons.morphlet.MorphletScreen
import me.spica27.spicamusic.addons.colordodge.ColorDodgeScreen
import me.spica27.spicamusic.addons.colordodge.ColorDodgeSupportScreen
import me.spica27.spicamusic.addons.colorfulx.ColorfulXArtworkScreen
import me.spica27.spicamusic.addons.colorfulx.ColorfulXSettingsScreen
import me.spica27.spicamusic.addons.audio.AudioFeaturesScreen
import me.spica27.spicamusic.addons.albumpage.AlbumPageOrOriginal
import me.spica27.spicamusic.addons.albumpage.AlbumPageSettingsScreen
import me.spica27.spicamusic.addons.library.AlbumsSettingsScreen
import me.spica27.spicamusic.addons.library.ArtistsSettingsScreen
import me.spica27.spicamusic.addons.library.LibraryScreen
import me.spica27.spicamusic.addons.fonts.FontsScreen
import me.spica27.spicamusic.addons.storage.AppStorageScreen
import me.spica27.spicamusic.addons.storage.ExternalStorageScreen
import me.spica27.spicamusic.addons.storage.StorageScreen
import me.spica27.spicamusic.addons.thumbnails.ThumbnailsScreen
import me.spica27.spicamusic.addons.debug.DebugHistoryScreen
import me.spica27.spicamusic.addons.library.SongsSettingsScreen
import me.spica27.spicamusic.addons.mainscreen.LiquidGlassV2PageScreen
import me.spica27.spicamusic.addons.mainscreen.LiquidGlassV2Screen
import me.spica27.spicamusic.addons.icons.IconsScreen
import me.spica27.spicamusic.addons.animation.AnimationScreen
import me.spica27.spicamusic.addons.animation.RowsAnimationScreen
import me.spica27.spicamusic.addons.animation.TabsAnimationScreen
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiScreen
import me.spica27.spicamusic.addons.materialglass.MaterialGlassCompareScreen
import me.spica27.spicamusic.addons.materialglass.MaterialGlassFabScreen
import me.spica27.spicamusic.addons.materialglass.MaterialGlassScreen
import me.spica27.spicamusic.addons.ui.AddonsScreen
import me.spica27.spicamusic.ui.about.AboutScreen
import me.spica27.spicamusic.ui.about.AppLicenseScreen
import me.spica27.spicamusic.ui.about.OpenSourceLicensesScreen
import me.spica27.spicamusic.ui.about.PrivacyPolicyScreen
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailScreen
import me.spica27.spicamusic.ui.albumdetail.AlbumMenuDialogContent
import me.spica27.spicamusic.ui.audioeffects.AudioEffectsScreen
import me.spica27.spicamusic.ui.dialog.ArtistPickerDialogContent
import me.spica27.spicamusic.ui.dialog.ConfirmationDialogContent
import me.spica27.spicamusic.ui.dialog.CreatePlaylistForSongDialogContent
import me.spica27.spicamusic.ui.dialog.PlaylistPickerDialogContent
import me.spica27.spicamusic.ui.dialog.SongInfoDialogContent
import me.spica27.spicamusic.ui.dialog.SongMenuDialogContent
import me.spica27.spicamusic.ui.dialog.SortMenuDialogContent
import me.spica27.spicamusic.ui.dialog.TextInputDialogContent
import me.spica27.spicamusic.ui.favorite.FavoriteScreen
import me.spica27.spicamusic.ui.home.HomeScreen
import me.spica27.spicamusic.ui.ignoredsongs.IgnoredSongsScreen
import me.spica27.spicamusic.ui.listeningstats.ListeningStatsScreen
import me.spica27.spicamusic.ui.player.SleepTimerDialogContent
import me.spica27.spicamusic.ui.player.scene.CurrentListDialogContent
import me.spica27.spicamusic.ui.playlist.AllPlaylistsScreen
import me.spica27.spicamusic.ui.playlist.PlaylistCreatorScreen
import me.spica27.spicamusic.ui.playlistdetail.PlaylistDetailScreen
import me.spica27.spicamusic.ui.playlistdetail.PlaylistOptionsDialogContent
import me.spica27.spicamusic.ui.playlistdetail.SongPickerDialogContent
import me.spica27.spicamusic.ui.scan.ScanFoldersDialogContent
import me.spica27.spicamusic.ui.scan.ScanRulesDialogContent
import me.spica27.spicamusic.ui.scan.ScannerScreen
import me.spica27.spicamusic.ui.search.SearchScreen
import me.spica27.spicamusic.ui.settings.SettingsScreen
import me.spica27.spicamusic.ui.widget.LyricsSourceDialogContent

private val dialogMetadata =
    DialogSceneStrategy.dialog(
        DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    )

/** 对话框锚点的导航元数据键。 */
const val PopupAnchorMetadataKey: String = "me.spica27.spicamusic.PopupAnchor"

private fun dialogMetadataWith(anchor: PopupAnchor?): Map<String, Any> =
    if (anchor == null) {
        dialogMetadata
    } else {
        dialogMetadata + (PopupAnchorMetadataKey to anchor)
    }

@Composable
fun appEntryProvider(): (Route) -> NavEntry<Route> =
    remember {
        { key: Route ->
            when (key) {
                // ── Stack Routes ─────────────────────────────────────────
                is HomeRoute -> NavEntry(key) { HomeScreen() }
                is AlbumDetailRoute -> NavEntry(key) { AlbumPageOrOriginal(album = key.album) }
                is ArtistDetailRoute -> NavEntry(key) { ArtistPageOrOriginal(artist = key.artist) }
                is PlaylistDetailRoute -> NavEntry(key) { PlaylistDetailScreen(playlist = key.playlist) }
                is AllPlaylistsRoute -> NavEntry(key) { AllPlaylistsScreen() }
                is PlaylistCreatorRoute -> NavEntry(key) { PlaylistCreatorScreen() }
                is SearchRoute -> NavEntry(key) { SearchScreen() }
                is ListeningStatsRoute -> NavEntry(key) { ListeningStatsScreen() }
                is SettingsRoute -> NavEntry(key) { SettingsScreen() }
                is AboutRoute -> NavEntry(key) { AboutScreen() }
                is AddonsRoute -> NavEntry(key) { AddonsScreen() }
                is StorageRoute -> NavEntry(key) { StorageScreen() }
                is AiRoute -> NavEntry(key) { AiScreen() } // add-on hook
                is AutoMixRoute -> NavEntry(key) { AutoMixScreen() } // add-on hook
                is AutoMixTestRoute -> NavEntry(key) { AutoMixTestScreen() } // add-on hook
                is AppStorageRoute -> NavEntry(key) { AppStorageScreen() }
                is ExternalStorageRoute -> NavEntry(key) { ExternalStorageScreen() }
                is AudioFeaturesRoute -> NavEntry(key) { AudioFeaturesScreen() }
                is MaterialGlassRoute -> NavEntry(key) { MaterialGlassScreen() }
                is MaterialGlassMergeRoute -> NavEntry(key) { MaterialGlassCompareScreen() }
                is MaterialGlassFabRoute -> NavEntry(key) { MaterialGlassFabScreen() }
                is MainScreenUiRoute -> NavEntry(key) { MainScreenUiScreen() }
                is IconsRoute -> NavEntry(key) { IconsScreen() }
                is LibraryRoute -> NavEntry(key) { LibraryScreen() }
                is SongsViewRoute -> NavEntry(key) { SongsSettingsScreen() }
                is AlbumsViewRoute -> NavEntry(key) { AlbumsSettingsScreen() }
                is AlbumPageViewRoute -> NavEntry(key) { AlbumPageSettingsScreen() }
                is ArtistPageViewRoute -> NavEntry(key) { ArtistPageSettingsScreen() }
                is ArtistsViewRoute -> NavEntry(key) { ArtistsSettingsScreen() }
                is ThumbnailsRoute -> NavEntry(key) { ThumbnailsScreen() }
                is FontsRoute -> NavEntry(key) { FontsScreen() }
                is AmllSettingsRoute -> NavEntry(key) { AmllSettingsScreen() } // add-on hook
                is ArtistSeparatorRoute -> NavEntry(key) { ArtistSeparatorScreen() }
                is MorphletRoute -> NavEntry(key) { MorphletScreen() } // add-on hook
                is ColorDodgeRoute -> NavEntry(key) { ColorDodgeHubScreen() }
                is ColorDodgeSettingsRoute -> NavEntry(key) { ColorDodgeScreen() }
                is ColorDodgeSupportRoute -> NavEntry(key) { ColorDodgeSupportScreen() }
                is ColorfulXRoute -> NavEntry(key) { ColorfulXSettingsScreen() }
                is ColorfulXArtworkRoute -> NavEntry(key) { ColorfulXArtworkScreen() }
                is ArtworkFlowRoute -> NavEntry(key) { ArtworkFlowSettingsScreen() }
                is DebugHistoryRoute -> NavEntry(key) { DebugHistoryScreen() }
                is AnimationRoute -> NavEntry(key) { AnimationScreen() }
                is TabsAnimationRoute -> NavEntry(key) { TabsAnimationScreen() }
                is RowsAnimationRoute -> NavEntry(key) { RowsAnimationScreen() }
                is PageAnimationRoute -> NavEntry(key) { PageAnimationScreen() } // add-on hook
                is OldEngineRoute -> NavEntry(key) { OldEngineScreen() } // add-on hook
                is CircleOpenRoute -> NavEntry(key) { CircleOpenScreen() } // add-on hook
                is LiquidGlassV2Route -> NavEntry(key) { LiquidGlassV2Screen() }
                is LiquidGlassV2PageRoute -> NavEntry(key) { LiquidGlassV2PageScreen(page = key.page) }
                is AppLicenseRoute -> NavEntry(key) { AppLicenseScreen() }
                is OpenSourceLicensesRoute -> NavEntry(key) { OpenSourceLicensesScreen() }
                is PrivacyPolicyRoute -> NavEntry(key) { PrivacyPolicyScreen() }
                is AudioEffectsRoute -> NavEntry(key) { AudioEffectsScreen() }
                is FavoriteRoute -> NavEntry(key) { FavoriteScreen() }
                is IgnoredSongsRoute -> NavEntry(key) { IgnoredSongsScreen() }
                is ScannerRoute -> NavEntry(key) { ScannerScreen() }
                // ── Dialog Routes ────────────────────────────────────────
                is CurrentListRoute -> NavEntry(key, metadata = dialogMetadata) { CurrentListDialogContent() }
                is SleepTimerRoute -> NavEntry(key, metadata = dialogMetadata) { SleepTimerDialogContent() }
                is ScanFoldersRoute -> NavEntry(key, metadata = dialogMetadata) { ScanFoldersDialogContent() }
                is ScanRulesRoute -> NavEntry(key, metadata = dialogMetadata) { ScanRulesDialogContent() }
                is LyricsSourceRoute -> NavEntry(key, metadata = dialogMetadata) { LyricsSourceDialogContent() }
                is SongMenuRoute -> NavEntry(key, metadata = dialogMetadata) { SongMenuDialogContent(song = key.song) }
                is SongInfoRoute -> NavEntry(key, metadata = dialogMetadata) { SongInfoDialogContent(song = key.song) }
                is AlbumMenuRoute -> NavEntry(key, metadata = dialogMetadata) { AlbumMenuDialogContent(album = key.album) }
                is ArtistPickerRoute -> NavEntry(key, metadata = dialogMetadata) { ArtistPickerDialogContent(credits = key.credits) }
                is PlaylistPickerRoute ->
                    NavEntry(
                        key,
                        metadata = dialogMetadata,
                    ) { PlaylistPickerDialogContent(song = key.song) }
                is CreatePlaylistForSongRoute ->
                    NavEntry(key, metadata = dialogMetadata) {
                        CreatePlaylistForSongDialogContent(song = key.song)
                    }
                is SongPickerRoute -> NavEntry(key, metadata = dialogMetadata) { SongPickerDialogContent(playlistId = key.playlistId) }
                is PlaylistOptionsRoute ->
                    NavEntry(key, metadata = dialogMetadataWith(key.anchor)) {
                        PlaylistOptionsDialogContent(
                            playlistName = key.playlistName,
                            isMultiSelectMode = key.isMultiSelectMode,
                            isPlaylistEmpty = key.isPlaylistEmpty,
                            playlistId = key.playlistId,
                            onSelectAll = key.onSelectAll,
                            onDeselectAll = key.onDeselectAll,
                            onEnterSortMode = key.onEnterSortMode,
                            onToggleMultiSelectMode = key.onToggleMultiSelectMode,
                            onRename = key.onRename,
                            onDelete = key.onDelete,
                        )
                    }
                is SortMenuDialogRoute ->
                    NavEntry(key, metadata = dialogMetadataWith(key.anchor)) {
                        SortMenuDialogContent(
                            options = key.options,
                            selectedId = key.selectedId,
                            onSelect = key.onSelect,
                        )
                    }
                is AddonSortMenuRoute ->
                    NavEntry(key, metadata = dialogMetadataWith(key.anchor)) {
                        key.content()
                    }
                is TextInputDialogRoute ->
                    NavEntry(key, metadata = dialogMetadata) {
                        TextInputDialogContent(
                            title = key.title,
                            initialValue = key.initialValue,
                            label = key.label,
                            confirmLabel = key.confirmLabel,
                            dismissLabel = key.dismissLabel,
                            onConfirm = key.onConfirm,
                        )
                    }
                is ConfirmationDialogRoute ->
                    NavEntry(key, metadata = dialogMetadata) {
                        ConfirmationDialogContent(
                            title = key.title,
                            message = key.message,
                            confirmLabel = key.confirmLabel,
                            dismissLabel = key.dismissLabel,
                            icon = key.icon,
                            destructive = key.destructive,
                            onConfirm = key.onConfirm,
                        )
                    }
            }
        }
    }

package me.spica27.spicamusic.addons.icons

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack as AFArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos as AFArrowBackIos
import androidx.compose.material.icons.automirrored.filled.ArrowForward as AFArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft as AFKeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight as AFKeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew as AFOpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd as AFPlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay as AFPlaylistPlay
import androidx.compose.material.icons.automirrored.filled.ShowChart as AFShowChart
import androidx.compose.material.icons.automirrored.filled.Sort as AFSort
import androidx.compose.material.icons.automirrored.filled.VolumeDown as AFVolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp as AFVolumeUp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight as ARKeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd as ARPlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic as ARQueueMusic
import androidx.compose.material.icons.filled.Add as FAdd
import androidx.compose.material.icons.filled.Album as FAlbum
import androidx.compose.material.icons.filled.ArrowBackIosNew as FArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowUpward as FArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome as FAutoAwesome
import androidx.compose.material.icons.filled.Bedtime as FBedtime
import androidx.compose.material.icons.filled.BlurOn as FBlurOn
import androidx.compose.material.icons.filled.Check as FCheck
import androidx.compose.material.icons.filled.CheckBox as FCheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank as FCheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Checklist as FChecklist
import androidx.compose.material.icons.filled.ChevronRight as FChevronRight
import androidx.compose.material.icons.filled.Clear as FClear
import androidx.compose.material.icons.filled.Close as FClose
import androidx.compose.material.icons.filled.Code as FCode
import androidx.compose.material.icons.filled.ContentCopy as FContentCopy
import androidx.compose.material.icons.filled.DarkMode as FDarkMode
import androidx.compose.material.icons.filled.Dashboard as FDashboard
import androidx.compose.material.icons.filled.DataUsage as FDataUsage
import androidx.compose.material.icons.filled.Delete as FDelete
import androidx.compose.material.icons.filled.Description as FDescription
import androidx.compose.material.icons.filled.DragIndicator as FDragIndicator
import androidx.compose.material.icons.filled.Edit as FEdit
import androidx.compose.material.icons.filled.ErrorOutline as FErrorOutline
import androidx.compose.material.icons.filled.ExpandMore as FExpandMore
import androidx.compose.material.icons.filled.Explore as FExplore
import androidx.compose.material.icons.filled.Extension as FExtension
import androidx.compose.material.icons.filled.Favorite as FFavorite
import androidx.compose.material.icons.filled.FavoriteBorder as FFavoriteBorder
import androidx.compose.material.icons.filled.FileDownload as FFileDownload
import androidx.compose.material.icons.filled.FileUpload as FFileUpload
import androidx.compose.material.icons.filled.Folder as FFolder
import androidx.compose.material.icons.filled.FolderOff as FFolderOff
import androidx.compose.material.icons.filled.FormatListNumbered as FFormatListNumbered
import androidx.compose.material.icons.filled.GraphicEq as FGraphicEq
import androidx.compose.material.icons.filled.HeartBroken as FHeartBroken
import androidx.compose.material.icons.filled.Info as FInfo
import androidx.compose.material.icons.filled.KeyboardArrowDown as FKeyboardArrowDown
import androidx.compose.material.icons.filled.Landscape as FLandscape
import androidx.compose.material.icons.filled.Layers as FLayers
import androidx.compose.material.icons.filled.LensBlur as FLensBlur
import androidx.compose.material.icons.filled.LibraryMusic as FLibraryMusic
import androidx.compose.material.icons.filled.LocationCity as FLocationCity
import androidx.compose.material.icons.filled.Lock as FLock
import androidx.compose.material.icons.filled.Menu as FMenu
import androidx.compose.material.icons.filled.MoreVert as FMoreVert
import androidx.compose.material.icons.filled.MusicNote as FMusicNote
import androidx.compose.material.icons.filled.MusicOff as FMusicOff
import androidx.compose.material.icons.filled.Palette as FPalette
import androidx.compose.material.icons.filled.Person as FPerson
import androidx.compose.material.icons.filled.PlaylistPlay as FPlaylistPlay
import androidx.compose.material.icons.filled.PowerSettingsNew as FPowerSettingsNew
import androidx.compose.material.icons.filled.PriorityHigh as FPriorityHigh
import androidx.compose.material.icons.filled.PrivacyTip as FPrivacyTip
import androidx.compose.material.icons.filled.Refresh as FRefresh
import androidx.compose.material.icons.filled.RestartAlt as FRestartAlt
import androidx.compose.material.icons.filled.Restore as FRestore
import androidx.compose.material.icons.filled.Scanner as FScanner
import androidx.compose.material.icons.filled.Schedule as FSchedule
import androidx.compose.material.icons.filled.Search as FSearch
import androidx.compose.material.icons.filled.SearchOff as FSearchOff
import androidx.compose.material.icons.filled.Settings as FSettings
import androidx.compose.material.icons.filled.Shuffle as FShuffle
import androidx.compose.material.icons.filled.SmartButton as FSmartButton
import androidx.compose.material.icons.filled.SortByAlpha as FSortByAlpha
import androidx.compose.material.icons.filled.SportsMartialArts as FSportsMartialArts
import androidx.compose.material.icons.filled.Tab as FTab
import androidx.compose.material.icons.filled.ToggleOn as FToggleOn
import androidx.compose.material.icons.filled.Tune as FTune
import androidx.compose.material.icons.filled.ViewAgenda as FViewAgenda
import androidx.compose.material.icons.filled.Visibility as FVisibility
import androidx.compose.material.icons.filled.Waves as FWaves
import androidx.compose.material.icons.filled.WbSunny as FWbSunny
import androidx.compose.material.icons.outlined.Explore as OExplore
import androidx.compose.material.icons.outlined.LibraryMusic as OLibraryMusic
import androidx.compose.material.icons.outlined.MusicNote as OMusicNote
import androidx.compose.material.icons.rounded.Add as RAdd
import androidx.compose.material.icons.rounded.Bedtime as RBedtime
import androidx.compose.material.icons.rounded.Check as RCheck
import androidx.compose.material.icons.rounded.Checklist as RChecklist
import androidx.compose.material.icons.rounded.Close as RClose
import androidx.compose.material.icons.rounded.DeleteSweep as RDeleteSweep
import androidx.compose.material.icons.rounded.Favorite as RFavorite
import androidx.compose.material.icons.rounded.FavoriteBorder as RFavoriteBorder
import androidx.compose.material.icons.rounded.HighQuality as RHighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown as RKeyboardArrowDown
import androidx.compose.material.icons.rounded.Language as RLanguage
import androidx.compose.material.icons.rounded.LibraryMusic as RLibraryMusic
import androidx.compose.material.icons.rounded.MusicNote as RMusicNote
import androidx.compose.material.icons.rounded.MusicOff as RMusicOff
import androidx.compose.material.icons.rounded.MyLocation as RMyLocation
import androidx.compose.material.icons.rounded.PlaylistRemove as RPlaylistRemove
import androidx.compose.material.icons.rounded.Remove as RRemove
import androidx.compose.material.icons.rounded.Repeat as RRepeat
import androidx.compose.material.icons.rounded.RepeatOne as RRepeatOne
import androidx.compose.material.icons.rounded.Shuffle as RShuffle
import androidx.compose.material.icons.rounded.SurroundSound as RSurroundSound
import androidx.compose.material.icons.rounded.SwapHoriz as RSwapHoriz
import androidx.compose.material.icons.rounded.Tune as RTune
import androidx.compose.ui.graphics.vector.ImageVector
import me.spica27.spicamusic.R
import androidx.compose.material.icons.filled.PlayArrow as PagePlayArrow
import androidx.compose.material.icons.filled.Pause as PagePause
import androidx.compose.material.icons.filled.MoreHoriz as PlayerMoreHoriz
import androidx.compose.material.icons.filled.SkipNext as PlayerSkipNext
import androidx.compose.material.icons.filled.SkipPrevious as PlayerSkipPrevious
import androidx.compose.material.icons.rounded.Abc as PlayerAbc
import androidx.compose.material.icons.rounded.FormatQuote as PlayerFormatQuote
import androidx.compose.material.icons.rounded.Translate as PlayerTranslate
import androidx.compose.material.icons.filled.Shuffle as PageShuffle

/** Groups of the icon list. Titles live in strings_icons.xml. */
internal enum class IconGroup(
    @StringRes val title: Int,
) {
    MainScreenUi(R.string.icons_group_main),
    TopBar(R.string.icons_group_top),
    Player(R.string.icons_group_player),
    Home(R.string.icons_group_home),
    Library(R.string.icons_group_library),
    Settings(R.string.icons_group_settings),
    Shared(R.string.icons_group_shared),
    AddOns(R.string.icons_group_addons),
    AudioLogo(R.string.icons_group_audio_logo),
    PageButtons(R.string.icons_group_page_buttons),
}

/**
 * One icon that can be replaced. [id] is the stored file name (ImageVector.name, or "res.<drawable>").
 * Play, pause, next and previous are not listed on purpose: they can never be changed.
 */
internal class IconEntry(
    val id: String,
    val label: String,
    val group: IconGroup,
    val vector: ImageVector? = null,
    @DrawableRes val res: Int = 0,
)

private val Excluded = setOf("PlayArrow", "Pause", "SkipNext", "SkipPrevious", "FastForward", "FastRewind")

/** True for icons that must always stay original. */
internal fun isIconLocked(id: String): Boolean = id.substringAfterLast('.') in Excluded

private fun humanize(base: String) = base.replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ")

private fun e(
    v: ImageVector,
    g: IconGroup,
): IconEntry {
    val parts = v.name.split('.')
    val style = if (parts.contains("Rounded")) " (rounded)" else if (parts.contains("Outlined")) " (outlined)" else ""
    return IconEntry(v.name, humanize(parts.last()) + style, g, vector = v)
}

internal val IconRegistry: List<IconEntry> by lazy {
    listOf(
        // The buttons of the STEMFY style player, and its icons that had no slot yet.
        IconEntry("player.play", "Play", IconGroup.Player, vector = Icons.Filled.PagePlayArrow),
        IconEntry("player.pause", "Pause", IconGroup.Player, vector = Icons.Filled.PagePause),
        IconEntry("player.previous", "Previous", IconGroup.Player, vector = Icons.Filled.PlayerSkipPrevious),
        IconEntry("player.next", "Next", IconGroup.Player, vector = Icons.Filled.PlayerSkipNext),
        e(Icons.Filled.PlayerMoreHoriz, IconGroup.Player),
        e(Icons.Rounded.PlayerFormatQuote, IconGroup.Player),
        e(Icons.Rounded.PlayerTranslate, IconGroup.Player),
        e(Icons.Rounded.PlayerAbc, IconGroup.Player),
        // The buttons of the new album and artist pages only. The player's play and pause stay locked.
        IconEntry("page.play", "Play", IconGroup.PageButtons, vector = Icons.Filled.PagePlayArrow),
        IconEntry("page.pause", "Pause", IconGroup.PageButtons, vector = Icons.Filled.PagePause),
        IconEntry("page.mix", "Mix (shuffle)", IconGroup.PageButtons, vector = Icons.Filled.PageShuffle),
        // Symbols shown before the audio quality names. Their ids are the same as in AudioTag.
        IconEntry("audio.hires", "Hi-Res", IconGroup.AudioLogo, vector = Icons.Rounded.RHighQuality),
        IconEntry("audio.lossless", "Lossless", IconGroup.AudioLogo, vector = Icons.Filled.FGraphicEq),
        IconEntry("audio.atmos", "Dolby Atmos", IconGroup.AudioLogo, vector = Icons.Rounded.RSurroundSound),
        IconEntry("res.ic_bbar_back", "Back (bottom bar)", IconGroup.MainScreenUi, res = R.drawable.ic_bbar_back),
        IconEntry("res.ic_bbar_dots", "Menu, 3 dots (bottom bar)", IconGroup.MainScreenUi, res = R.drawable.ic_bbar_dots),
        IconEntry("res.ic_bbar_library", "Library (bottom bar)", IconGroup.MainScreenUi, res = R.drawable.ic_bbar_library),
        e(Icons.Filled.FCheck, IconGroup.MainScreenUi),
        e(Icons.Filled.FDashboard, IconGroup.MainScreenUi),
        e(Icons.Filled.FLensBlur, IconGroup.MainScreenUi),
        e(Icons.Filled.FMenu, IconGroup.MainScreenUi),
        e(Icons.Filled.FSettings, IconGroup.MainScreenUi),
        e(Icons.Filled.FSmartButton, IconGroup.MainScreenUi),
        e(Icons.Filled.FTab, IconGroup.MainScreenUi),
        e(Icons.Filled.FToggleOn, IconGroup.MainScreenUi),
        e(Icons.Filled.FTune, IconGroup.MainScreenUi),
        e(Icons.Filled.FAdd, IconGroup.TopBar),
        e(Icons.Filled.FClose, IconGroup.TopBar),
        e(Icons.Filled.FScanner, IconGroup.TopBar),
        e(Icons.Filled.FSearch, IconGroup.TopBar),
        e(Icons.AutoMirrored.Filled.AFSort, IconGroup.TopBar),
        e(Icons.Rounded.RAdd, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFArrowBack, IconGroup.Player),
        e(Icons.Filled.FArrowBackIosNew, IconGroup.Player),
        e(Icons.Filled.FArrowUpward, IconGroup.Player),
        e(Icons.Rounded.RBedtime, IconGroup.Player),
        e(Icons.Rounded.RChecklist, IconGroup.Player),
        e(Icons.Rounded.RClose, IconGroup.Player),
        e(Icons.Rounded.RDeleteSweep, IconGroup.Player),
        e(Icons.Filled.FFavorite, IconGroup.Player),
        e(Icons.Rounded.RFavorite, IconGroup.Player),
        e(Icons.Filled.FFavoriteBorder, IconGroup.Player),
        e(Icons.Rounded.RFavoriteBorder, IconGroup.Player),
        e(Icons.Filled.FGraphicEq, IconGroup.Player),
        e(Icons.Filled.FKeyboardArrowDown, IconGroup.Player),
        e(Icons.Rounded.RKeyboardArrowDown, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFKeyboardArrowRight, IconGroup.Player),
        e(Icons.Rounded.RMyLocation, IconGroup.Player),
        e(Icons.AutoMirrored.Rounded.ARPlaylistAdd, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFPlaylistPlay, IconGroup.Player),
        e(Icons.Rounded.RPlaylistRemove, IconGroup.Player),
        e(Icons.AutoMirrored.Rounded.ARQueueMusic, IconGroup.Player),
        e(Icons.Rounded.RRemove, IconGroup.Player),
        e(Icons.Rounded.RRepeat, IconGroup.Player),
        e(Icons.Rounded.RRepeatOne, IconGroup.Player),
        e(Icons.Filled.FRestartAlt, IconGroup.Player),
        e(Icons.Filled.FSchedule, IconGroup.Player),
        e(Icons.Rounded.RShuffle, IconGroup.Player),
        e(Icons.Rounded.RTune, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFVolumeDown, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFVolumeUp, IconGroup.Player),
        e(Icons.AutoMirrored.Filled.AFArrowForward, IconGroup.Home),
        e(Icons.Filled.FClear, IconGroup.Home),
        e(Icons.Filled.FExplore, IconGroup.Home),
        e(Icons.Outlined.OExplore, IconGroup.Home),
        e(Icons.Filled.FFormatListNumbered, IconGroup.Home),
        e(Icons.AutoMirrored.Rounded.ARKeyboardArrowRight, IconGroup.Home),
        e(Icons.Filled.FLibraryMusic, IconGroup.Home),
        e(Icons.Outlined.OLibraryMusic, IconGroup.Home),
        e(Icons.Filled.FMoreVert, IconGroup.Home),
        e(Icons.Filled.FMusicNote, IconGroup.Home),
        e(Icons.Outlined.OMusicNote, IconGroup.Home),
        e(Icons.Rounded.RMusicNote, IconGroup.Home),
        e(Icons.Filled.FPerson, IconGroup.Home),
        e(Icons.Filled.FSearchOff, IconGroup.Home),
        e(Icons.Filled.FSortByAlpha, IconGroup.Home),
        e(Icons.Rounded.RCheck, IconGroup.Library),
        e(Icons.Filled.FCheckBox, IconGroup.Library),
        e(Icons.Filled.FCheckBoxOutlineBlank, IconGroup.Library),
        e(Icons.Filled.FChecklist, IconGroup.Library),
        e(Icons.Filled.FChevronRight, IconGroup.Library),
        e(Icons.Filled.FDelete, IconGroup.Library),
        e(Icons.Filled.FDragIndicator, IconGroup.Library),
        e(Icons.Filled.FEdit, IconGroup.Library),
        e(Icons.Filled.FErrorOutline, IconGroup.Library),
        e(Icons.Filled.FFolder, IconGroup.Library),
        e(Icons.Filled.FFolderOff, IconGroup.Library),
        e(Icons.Filled.FHeartBroken, IconGroup.Library),
        e(Icons.AutoMirrored.Filled.AFKeyboardArrowLeft, IconGroup.Library),
        e(Icons.Filled.FLock, IconGroup.Library),
        e(Icons.AutoMirrored.Filled.AFPlaylistAdd, IconGroup.Library),
        e(Icons.Filled.FPriorityHigh, IconGroup.Library),
        e(Icons.Filled.FShuffle, IconGroup.Library),
        e(Icons.AutoMirrored.Filled.AFArrowBackIos, IconGroup.Settings),
        e(Icons.Filled.FAutoAwesome, IconGroup.Settings),
        e(Icons.Filled.FBedtime, IconGroup.Settings),
        e(Icons.Filled.FBlurOn, IconGroup.Settings),
        e(Icons.Filled.FCode, IconGroup.Settings),
        e(Icons.Filled.FDarkMode, IconGroup.Settings),
        e(Icons.Filled.FDescription, IconGroup.Settings),
        e(Icons.Filled.FExpandMore, IconGroup.Settings),
        e(Icons.Filled.FFileDownload, IconGroup.Settings),
        e(Icons.Filled.FFileUpload, IconGroup.Settings),
        e(Icons.Filled.FInfo, IconGroup.Settings),
        e(Icons.Filled.FLandscape, IconGroup.Settings),
        e(Icons.Filled.FLayers, IconGroup.Settings),
        e(Icons.Filled.FLocationCity, IconGroup.Settings),
        e(Icons.Filled.FMusicOff, IconGroup.Settings),
        e(Icons.AutoMirrored.Filled.AFOpenInNew, IconGroup.Settings),
        e(Icons.Filled.FPalette, IconGroup.Settings),
        e(Icons.Filled.FPowerSettingsNew, IconGroup.Settings),
        e(Icons.Filled.FPrivacyTip, IconGroup.Settings),
        e(Icons.AutoMirrored.Filled.AFShowChart, IconGroup.Settings),
        e(Icons.Filled.FViewAgenda, IconGroup.Settings),
        e(Icons.Filled.FVisibility, IconGroup.Settings),
        e(Icons.Filled.FWaves, IconGroup.Settings),
        e(Icons.Filled.FWbSunny, IconGroup.Settings),
        e(Icons.Filled.FAlbum, IconGroup.Shared),
        e(Icons.Filled.FContentCopy, IconGroup.Shared),
        e(Icons.Filled.FDataUsage, IconGroup.Shared),
        e(Icons.Rounded.RHighQuality, IconGroup.Shared),
        e(Icons.Rounded.RLanguage, IconGroup.Shared),
        e(Icons.Rounded.RLibraryMusic, IconGroup.Shared),
        e(Icons.Rounded.RMusicOff, IconGroup.Shared),
        e(Icons.Filled.FPlaylistPlay, IconGroup.Shared),
        e(Icons.Filled.FRestore, IconGroup.Shared),
        e(Icons.Filled.FSportsMartialArts, IconGroup.Shared),
        e(Icons.Rounded.RSurroundSound, IconGroup.Shared),
        e(Icons.Rounded.RSwapHoriz, IconGroup.Shared),
        e(Icons.Filled.FExtension, IconGroup.AddOns),
        e(Icons.Filled.FRefresh, IconGroup.AddOns),
    ).distinctBy { it.id }.sortedBy { it.group.ordinal }
}

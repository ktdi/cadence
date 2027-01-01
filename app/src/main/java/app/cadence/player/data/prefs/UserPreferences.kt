package app.cadence.player.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.cadence.player.domain.FolderBrowseMode
import app.cadence.player.domain.HeadsetAction
import app.cadence.player.domain.LibraryBrowseLayouts
import app.cadence.player.domain.Destination
import app.cadence.player.domain.DestinationOrder
import app.cadence.player.domain.DestinationOrderCodec
import app.cadence.player.domain.LibraryTabCodec
import app.cadence.player.domain.LibraryTabLayout
import app.cadence.player.domain.NavBarOrder
import app.cadence.player.domain.NavBarOrderCodec
import app.cadence.player.domain.LibraryTabPosition
import app.cadence.player.domain.LibraryTabPositionSetting
import app.cadence.player.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("cadence_prefs")

data class CadenceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentArgb: Int = 0xFFE8B86D.toInt(),
    val minDurationMs: Long = 30_000L,
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val folderBrowseMode: FolderBrowseMode = FolderBrowseMode.TREE,
    val crossfadeMs: Int = 0,
    val playbackSpeed: Float = 1f,
    val playbackPitch: Float = 1f,
    val skipSilence: Boolean = false,
    val replayGainEnabled: Boolean = true,
    val replayGainAlbum: Boolean = false,
    val headsetSingle: HeadsetAction = HeadsetAction.PLAY_PAUSE,
    val headsetDouble: HeadsetAction = HeadsetAction.NEXT,
    val headsetTriple: HeadsetAction = HeadsetAction.PREVIOUS,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val reverb: Int = 0,
    val activeQueueId: Long = -1L,
    val libraryTabs: LibraryTabLayout = LibraryTabLayout(),
    val destinationOrder: DestinationOrder = DestinationOrder(),
    val navBarOrder: NavBarOrder = NavBarOrder(),
    val libraryBrowseLayouts: LibraryBrowseLayouts = LibraryBrowseLayouts(),
    val libraryTabPosition: LibraryTabPosition = LibraryTabPosition.TOP,
    val audiobookFolders: Set<String> = emptySet(),
    val hideAudiobooksFromLibrary: Boolean = true,
    val audiobookFiles: Set<String> = emptySet(),
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val accent = intPreferencesKey("accent")
        val minDuration = longPreferencesKey("min_duration")
        val included = stringSetPreferencesKey("included_folders")
        val excluded = stringSetPreferencesKey("excluded_folders")
        val folderMode = stringPreferencesKey("folder_mode")
        val crossfade = intPreferencesKey("crossfade_ms")
        val speed = floatPreferencesKey("speed")
        val pitch = floatPreferencesKey("pitch")
        val skipSilence = booleanPreferencesKey("skip_silence")
        val replayGain = booleanPreferencesKey("replay_gain")
        val replayGainAlbum = booleanPreferencesKey("replay_gain_album")
        val hs1 = stringPreferencesKey("headset_single")
        val hs2 = stringPreferencesKey("headset_double")
        val hs3 = stringPreferencesKey("headset_triple")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqPreset = stringPreferencesKey("eq_preset")
        val bass = intPreferencesKey("bass")
        val virt = intPreferencesKey("virtualizer")
        val reverb = intPreferencesKey("reverb")
        val activeQueue = longPreferencesKey("active_queue")
        val libraryTabOrder = stringPreferencesKey("library_tab_order")
        val hiddenLibraryTabs = stringPreferencesKey("hidden_library_tabs")
        val albumBrowseLayout = stringPreferencesKey("album_browse_layout")
        val artistBrowseLayout = stringPreferencesKey("artist_browse_layout")
        val albumArtistBrowseLayout = stringPreferencesKey("album_artist_browse_layout")
        val genreBrowseLayout = stringPreferencesKey("genre_browse_layout")
        val libraryTabPosition = stringPreferencesKey("library_tab_position")
        val destinationOrder = stringPreferencesKey("destination_order")
        val hiddenDestinations = stringPreferencesKey("hidden_destinations")
        val navBarOrder = stringPreferencesKey("nav_bar_order")
        val navVisibilityDefaults = booleanPreferencesKey("nav_visibility_defaults")
        val audiobookFolders = stringSetPreferencesKey("audiobook_folders")
        val hideAudiobooks = booleanPreferencesKey("hide_audiobooks")
        val audiobookFiles = stringSetPreferencesKey("audiobook_files")
    }

    val settings: Flow<CadenceSettings> = context.dataStore.data.map { prefs -> prefs.toSettings() }

    suspend fun update(transform: (CadenceSettings) -> CadenceSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(prefs.toSettings()).let { settings ->
                settings.copy(
                    libraryTabs = settings.libraryTabs.normalized(),
                    destinationOrder = settings.destinationOrder.normalized(),
                ).let { normalized ->
                    normalized.copy(
                        navBarOrder = normalized.navBarOrder.normalized(normalized.libraryTabs, normalized.destinationOrder),
                    )
                }
            }
            prefs[Keys.theme] = next.themeMode.name
            prefs[Keys.dynamic] = next.dynamicColor
            prefs[Keys.accent] = next.accentArgb
            prefs[Keys.minDuration] = next.minDurationMs
            prefs[Keys.included] = next.includedFolders
            prefs[Keys.excluded] = next.excludedFolders
            prefs[Keys.folderMode] = next.folderBrowseMode.name
            prefs[Keys.crossfade] = next.crossfadeMs
            prefs[Keys.speed] = next.playbackSpeed
            prefs[Keys.pitch] = next.playbackPitch
            prefs[Keys.skipSilence] = next.skipSilence
            prefs[Keys.replayGain] = next.replayGainEnabled
            prefs[Keys.replayGainAlbum] = next.replayGainAlbum
            prefs[Keys.hs1] = next.headsetSingle.name
            prefs[Keys.hs2] = next.headsetDouble.name
            prefs[Keys.hs3] = next.headsetTriple.name
            prefs[Keys.eqEnabled] = next.eqEnabled
            prefs[Keys.eqPreset] = next.eqPresetName
            prefs[Keys.bass] = next.bassBoost
            prefs[Keys.virt] = next.virtualizer
            prefs[Keys.reverb] = next.reverb
            prefs[Keys.activeQueue] = next.activeQueueId
            prefs[Keys.libraryTabOrder] = LibraryTabCodec.encodeOrder(next.libraryTabs.order)
            prefs[Keys.hiddenLibraryTabs] = LibraryTabCodec.encodeHidden(next.libraryTabs.hidden)
            prefs[Keys.albumBrowseLayout] = next.libraryBrowseLayouts.albums.name
            prefs[Keys.artistBrowseLayout] = next.libraryBrowseLayouts.artists.name
            prefs[Keys.albumArtistBrowseLayout] = next.libraryBrowseLayouts.albumArtists.name
            prefs[Keys.genreBrowseLayout] = next.libraryBrowseLayouts.genres.name
            prefs[Keys.libraryTabPosition] = next.libraryTabPosition.name
            prefs[Keys.destinationOrder] = DestinationOrderCodec.encode(next.destinationOrder)
            prefs[Keys.hiddenDestinations] = DestinationOrderCodec.encodeHidden(next.destinationOrder.hidden)
            prefs[Keys.navBarOrder] = NavBarOrderCodec.encode(next.navBarOrder)
            prefs[Keys.navVisibilityDefaults] = true
            prefs[Keys.audiobookFolders] = next.audiobookFolders
            prefs[Keys.hideAudiobooks] = next.hideAudiobooksFromLibrary
            prefs[Keys.audiobookFiles] = next.audiobookFiles
        }
    }

    private fun Preferences.toSettings(): CadenceSettings = CadenceSettings(
        themeMode = this[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        dynamicColor = this[Keys.dynamic] ?: true,
        accentArgb = this[Keys.accent] ?: 0xFFE8B86D.toInt(),
        minDurationMs = this[Keys.minDuration] ?: 30_000L,
        includedFolders = this[Keys.included] ?: emptySet(),
        excludedFolders = this[Keys.excluded] ?: emptySet(),
        folderBrowseMode = this[Keys.folderMode]?.let { runCatching { FolderBrowseMode.valueOf(it) }.getOrNull() }
            ?: FolderBrowseMode.TREE,
        crossfadeMs = this[Keys.crossfade] ?: 0,
        playbackSpeed = this[Keys.speed] ?: 1f,
        playbackPitch = this[Keys.pitch] ?: 1f,
        skipSilence = this[Keys.skipSilence] ?: false,
        replayGainEnabled = this[Keys.replayGain] ?: true,
        replayGainAlbum = this[Keys.replayGainAlbum] ?: false,
        headsetSingle = this[Keys.hs1].toHeadset(HeadsetAction.PLAY_PAUSE),
        headsetDouble = this[Keys.hs2].toHeadset(HeadsetAction.NEXT),
        headsetTriple = this[Keys.hs3].toHeadset(HeadsetAction.PREVIOUS),
        eqEnabled = this[Keys.eqEnabled] ?: false,
        eqPresetName = this[Keys.eqPreset] ?: "Flat",
        bassBoost = this[Keys.bass] ?: 0,
        virtualizer = this[Keys.virt] ?: 0,
        reverb = this[Keys.reverb] ?: 0,
        activeQueueId = this[Keys.activeQueue] ?: -1L,
        libraryTabs = LibraryTabLayout.fromStored(
            this[Keys.libraryTabOrder],
            this[Keys.hiddenLibraryTabs],
            blankHiddenUsesDefault = this[Keys.navVisibilityDefaults] != true,
        ),
        libraryBrowseLayouts = LibraryBrowseLayouts.fromStored(
            albums = this[Keys.albumBrowseLayout],
            artists = this[Keys.artistBrowseLayout],
            albumArtists = this[Keys.albumArtistBrowseLayout],
            genres = this[Keys.genreBrowseLayout],
        ),
        libraryTabPosition = LibraryTabPositionSetting.parse(this[Keys.libraryTabPosition]),
        audiobookFolders = this[Keys.audiobookFolders] ?: emptySet(),
        hideAudiobooksFromLibrary = this[Keys.hideAudiobooks] ?: true,
        audiobookFiles = this[Keys.audiobookFiles] ?: emptySet(),
        destinationOrder = if (this[Keys.navVisibilityDefaults] != true && this[Keys.hiddenDestinations].isNullOrBlank()) {
            DestinationOrder.fromStored(this[Keys.destinationOrder], null)
        } else {
            DestinationOrder(
                order = DestinationOrder.fromStored(this[Keys.destinationOrder], "SEARCH").order,
                hidden = this[Keys.hiddenDestinations].orEmpty().split(',').mapNotNull { Destination.fromName(it) }.toSet(),
            ).normalized()
        },
    ).let { settings ->
        settings.copy(
            navBarOrder = NavBarOrder.fromStored(this[Keys.navBarOrder], settings.libraryTabs, settings.destinationOrder),
        )
    }

    private fun String?.toHeadset(default: HeadsetAction): HeadsetAction =
        this?.let { runCatching { HeadsetAction.valueOf(it) }.getOrNull() } ?: default
}

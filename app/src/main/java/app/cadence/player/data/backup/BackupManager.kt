package app.cadence.player.data.backup

import android.content.Context
import android.net.Uri
import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.db.EqPresetEntity
import app.cadence.player.data.db.FavoriteEntity
import app.cadence.player.data.db.PlayStatsEntity
import app.cadence.player.data.db.PlaylistEntity
import app.cadence.player.data.db.PlaylistItemEntity
import app.cadence.player.data.db.QueueEntity
import app.cadence.player.data.db.QueueItemEntity
import app.cadence.player.data.prefs.CadenceSettings
import app.cadence.player.data.prefs.UserPreferences
import app.cadence.player.domain.DestinationOrder
import app.cadence.player.domain.LibraryBrowseLayouts
import app.cadence.player.domain.LibraryTabLayout
import app.cadence.player.domain.NavBarOrder
import app.cadence.player.domain.LibraryTabPositionSetting
import app.cadence.player.domain.RepeatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(
    private val context: Context,
    private val db: CadenceDatabase,
    private val prefs: UserPreferences,
) {
    suspend fun exportTo(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                ?: error("Unable to open backup destination")
        }
    }

    suspend fun importFrom(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read backup file")
            restore(JSONObject(text))
        }
    }

    private suspend fun buildBackupJson(): String {
        val queues = db.queueDao().getQueues()
        val queueItems = db.queueDao().getAllItems().groupBy { it.queueId }
        val playlists = db.playlistDao().getPlaylists()
        val playlistItems = db.playlistDao().getAllItems().groupBy { it.playlistId }
        val favorites = db.favoriteDao().getIds()
        val stats = db.playStatsDao().getAll()
        val presets = db.eqPresetDao().getAll()
        val settings = prefs.settings.first()

        val root = JSONObject()
        root.put("app", "Cadence")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("activeQueueId", settings.activeQueueId)
        root.put(
            "queues",
            JSONArray().also { array ->
                queues.forEach { queue ->
                    array.put(
                        JSONObject()
                            .put("id", queue.id)
                            .put("name", queue.name)
                            .put("currentIndex", queue.currentIndex)
                            .put("positionMs", queue.positionMs)
                            .put("shuffleEnabled", queue.shuffleEnabled)
                            .put("repeatMode", queue.repeatMode)
                            .put("shuffleOrder", queue.shuffleOrder)
                            .put("sortOrder", queue.sortOrder)
                            .put("trackIds", JSONArray(queueItems[queue.id].orEmpty().map { it.trackId })),
                    )
                }
            },
        )
        root.put(
            "playlists",
            JSONArray().also { array ->
                playlists.forEach { playlist ->
                    array.put(
                        JSONObject()
                            .put("id", playlist.id)
                            .put("name", playlist.name)
                            .put("createdAt", playlist.createdAt)
                            .put("updatedAt", playlist.updatedAt)
                            .put("trackIds", JSONArray(playlistItems[playlist.id].orEmpty().map { it.trackId })),
                    )
                }
            },
        )
        root.put("favorites", JSONArray(favorites))
        root.put(
            "playStats",
            JSONArray().also { array ->
                stats.forEach {
                    array.put(
                        JSONObject()
                            .put("trackId", it.trackId)
                            .put("playCount", it.playCount)
                            .put("lastPlayedAt", it.lastPlayedAt),
                    )
                }
            },
        )
        root.put(
            "eqPresets",
            JSONArray().also { array ->
                presets.filter { !it.builtIn }.forEach {
                    array.put(
                        JSONObject()
                            .put("name", it.name)
                            .put("bandLevels", it.bandLevels)
                            .put("bassBoost", it.bassBoost)
                            .put("virtualizer", it.virtualizer)
                            .put("reverb", it.reverb),
                    )
                }
            },
        )
        root.put("settings", SettingsBackupCodec.toJson(settings))
        return root.toString(2)
    }

    private suspend fun restore(root: JSONObject) {
        db.queueDao().deleteAllItems()
        db.queueDao().deleteAllQueues()
        val queues = root.optJSONArray("queues") ?: JSONArray()
        for (i in 0 until queues.length()) {
            val obj = queues.getJSONObject(i)
            val id = obj.getLong("id")
            db.queueDao().upsertQueue(
                QueueEntity(
                    id = id,
                    name = obj.optString("name", "Queue"),
                    currentIndex = obj.optInt("currentIndex"),
                    positionMs = obj.optLong("positionMs"),
                    shuffleEnabled = obj.optBoolean("shuffleEnabled"),
                    repeatMode = obj.optString("repeatMode", RepeatMode.OFF.name),
                    shuffleOrder = obj.optString("shuffleOrder"),
                    sortOrder = obj.optInt("sortOrder", i),
                ),
            )
            val ids = obj.optJSONArray("trackIds") ?: JSONArray()
            val items = buildList {
                for (p in 0 until ids.length()) add(QueueItemEntity(id, p, ids.getLong(p)))
            }
            if (items.isNotEmpty()) db.queueDao().upsertItems(items)
        }

        val playlists = root.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until playlists.length()) {
            val obj = playlists.getJSONObject(i)
            val newId = db.playlistDao().insertPlaylist(
                PlaylistEntity(
                    name = obj.optString("name", "Playlist"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
            val ids = obj.optJSONArray("trackIds") ?: JSONArray()
            val items = buildList {
                for (p in 0 until ids.length()) add(PlaylistItemEntity(newId, p, ids.getLong(p)))
            }
            if (items.isNotEmpty()) db.playlistDao().upsertItems(items)
        }

        db.favoriteDao().clear()
        val favorites = root.optJSONArray("favorites") ?: JSONArray()
        db.favoriteDao().insertAll(
            buildList {
                for (i in 0 until favorites.length()) {
                    add(FavoriteEntity(favorites.getLong(i), System.currentTimeMillis()))
                }
            },
        )

        db.playStatsDao().clear()
        val stats = root.optJSONArray("playStats") ?: JSONArray()
        db.playStatsDao().insertAll(
            buildList {
                for (i in 0 until stats.length()) {
                    val obj = stats.getJSONObject(i)
                    add(PlayStatsEntity(obj.getLong("trackId"), obj.optInt("playCount"), obj.optLong("lastPlayedAt")))
                }
            },
        )

        db.eqPresetDao().clearCustom()
        val presets = root.optJSONArray("eqPresets") ?: JSONArray()
        for (i in 0 until presets.length()) {
            val obj = presets.getJSONObject(i)
            db.eqPresetDao().upsert(
                EqPresetEntity(
                    name = obj.optString("name", "Custom"),
                    bandLevels = obj.optString("bandLevels"),
                    bassBoost = obj.optInt("bassBoost"),
                    virtualizer = obj.optInt("virtualizer"),
                    reverb = obj.optInt("reverb"),
                    builtIn = false,
                ),
            )
        }

        root.optJSONObject("settings")?.let { applySettings(it) }
        val active = root.optLong("activeQueueId", -1L)
        if (active > 0) prefs.update { it.copy(activeQueueId = active) }
    }

    private suspend fun applySettings(obj: JSONObject) {
        prefs.update { current -> SettingsBackupCodec.apply(current, obj) }
    }
}

/**
 * JSON helpers for settings backup. Kept free of Android framework types besides org.json
 * so restore stays backward-compatible when older backups omit newer fields.
 */
object SettingsBackupCodec {
    fun toJson(settings: CadenceSettings): JSONObject {
        val tabs = settings.libraryTabs.normalized()
        return JSONObject()
            .put("themeMode", settings.themeMode.name)
            .put("dynamicColor", settings.dynamicColor)
            .put("accentArgb", settings.accentArgb)
            .put("minDurationMs", settings.minDurationMs)
            .put("crossfadeMs", settings.crossfadeMs)
            .put("playbackSpeed", settings.playbackSpeed.toDouble())
            .put("playbackPitch", settings.playbackPitch.toDouble())
            .put("replayGainEnabled", settings.replayGainEnabled)
            .put("eqEnabled", settings.eqEnabled)
            .put("libraryTabOrder", JSONArray(tabs.order.map { it.name }))
            .put("hiddenLibraryTabs", JSONArray(tabs.order.filter { it in tabs.hidden }.map { it.name }))
            .put("albumBrowseLayout", settings.libraryBrowseLayouts.albums.name)
            .put("artistBrowseLayout", settings.libraryBrowseLayouts.artists.name)
            .put("albumArtistBrowseLayout", settings.libraryBrowseLayouts.albumArtists.name)
            .put("genreBrowseLayout", settings.libraryBrowseLayouts.genres.name)
            .put("libraryTabPosition", settings.libraryTabPosition.name)
            .put("destinationOrder", JSONArray(settings.destinationOrder.normalized().order.map { it.name }))
            .put("hiddenDestinations", JSONArray(settings.destinationOrder.normalized().hidden.map { it.name }))
            .put("navBarOrder", JSONArray(settings.navBarOrder.normalized(settings.libraryTabs, settings.destinationOrder).order))
    }

    fun apply(current: CadenceSettings, obj: JSONObject): CadenceSettings {
        val restoredTabs = if (obj.has("libraryTabOrder") || obj.has("hiddenLibraryTabs")) {
            LibraryTabLayout.fromBackup(
                orderNames = obj.optJSONArray("libraryTabOrder")?.toStringList(),
                hiddenNames = obj.optJSONArray("hiddenLibraryTabs")?.toStringList(),
            )
        } else {
            current.libraryTabs.normalized()
        }
        return current.copy(
            dynamicColor = obj.optBoolean("dynamicColor", current.dynamicColor),
            accentArgb = obj.optInt("accentArgb", current.accentArgb),
            minDurationMs = obj.optLong("minDurationMs", current.minDurationMs),
            crossfadeMs = obj.optInt("crossfadeMs", current.crossfadeMs),
            playbackSpeed = obj.optDouble("playbackSpeed", current.playbackSpeed.toDouble()).toFloat(),
            playbackPitch = obj.optDouble("playbackPitch", current.playbackPitch.toDouble()).toFloat(),
            replayGainEnabled = obj.optBoolean("replayGainEnabled", current.replayGainEnabled),
            eqEnabled = obj.optBoolean("eqEnabled", current.eqEnabled),
            libraryTabs = restoredTabs,
            libraryBrowseLayouts = LibraryBrowseLayouts.restore(
                current = current.libraryBrowseLayouts,
                albums = obj.optString("albumBrowseLayout").takeIf { obj.has("albumBrowseLayout") },
                artists = obj.optString("artistBrowseLayout").takeIf { obj.has("artistBrowseLayout") },
                albumArtists = obj.optString("albumArtistBrowseLayout").takeIf { obj.has("albumArtistBrowseLayout") },
                genres = obj.optString("genreBrowseLayout").takeIf { obj.has("genreBrowseLayout") },
                hasAlbums = obj.has("albumBrowseLayout"),
                hasArtists = obj.has("artistBrowseLayout"),
                hasAlbumArtists = obj.has("albumArtistBrowseLayout"),
                hasGenres = obj.has("genreBrowseLayout"),
            ),
            destinationOrder = if (obj.has("destinationOrder") || obj.has("hiddenDestinations")) {
                DestinationOrder.fromBackup(
                    names = obj.optJSONArray("destinationOrder")?.toStringList(),
                    hiddenNames = obj.optJSONArray("hiddenDestinations")?.toStringList(),
                )
            } else {
                current.destinationOrder.normalized()
            },
            libraryTabPosition = LibraryTabPositionSetting.restore(
                current = current.libraryTabPosition,
                raw = obj.optString("libraryTabPosition").takeIf { obj.has("libraryTabPosition") },
                present = obj.has("libraryTabPosition"),
            ),
        ).let { restored ->
            restored.copy(
                navBarOrder = if (obj.has("navBarOrder")) {
                    NavBarOrder.fromStored(
                        obj.optJSONArray("navBarOrder")?.toStringList()?.joinToString(","),
                        restored.libraryTabs,
                        restored.destinationOrder,
                    )
                } else {
                    NavBarOrder.migrated(restored.libraryTabs, restored.destinationOrder)
                },
            )
        }
    }

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) add(optString(i))
    }
}


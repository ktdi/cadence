package app.cadence.player

import android.app.Application
import app.cadence.player.data.LibraryRepository
import app.cadence.player.data.QueueRepository
import app.cadence.player.data.backup.BackupManager
import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.lyrics.LyricsRepository
import app.cadence.player.data.media.MediaStoreScanner
import app.cadence.player.data.prefs.UserPreferences
import app.cadence.player.data.tags.TagEditor
import app.cadence.player.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jaudiotagger.tag.TagOptionSingleton

class CadenceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        TagOptionSingleton.getInstance().isAndroid = true
        container = AppContainer(this)
        container.appScope.launch {
            container.queues.load()
        }
    }
}

class AppContainer(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val db = CadenceDatabase.create(app)
    val prefs = UserPreferences(app)
    val scanner = MediaStoreScanner(app)
    val tagEditor = TagEditor(app)
    val queues = QueueRepository(db)
    val library = LibraryRepository(scanner, db, prefs)
    val lyrics = LyricsRepository(app, db, tagEditor)
    val backup = BackupManager(app, db, prefs)
    val playback = PlaybackConnection(app)
}

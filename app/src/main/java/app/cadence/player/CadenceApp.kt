package app.cadence.player

import android.app.Application
import app.cadence.player.data.CrashLog
import app.cadence.player.data.LibraryRepository
import app.cadence.player.data.QueueRepository
import app.cadence.player.data.backup.BackupManager
import app.cadence.player.data.db.CadenceDatabase
import app.cadence.player.data.lyrics.LyricsRepository
import app.cadence.player.data.media.MediaStoreScanner
import app.cadence.player.data.mp3.Mp3IndexStore
import app.cadence.player.data.prefs.UserPreferences
import app.cadence.player.data.tags.TagEditor
import app.cadence.player.playback.PlaybackConnection
import app.cadence.player.ui.components.AlbumArtLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CadenceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
        }
        CrashLog.install(this)
        container = AppContainer(this)
        AlbumArtLoader.init(this)
        container.appScope.launch(Dispatchers.IO) {
            container.queues.load()
            container.library.loadCached()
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
    val mp3Indexes = Mp3IndexStore(app, appScope)
}

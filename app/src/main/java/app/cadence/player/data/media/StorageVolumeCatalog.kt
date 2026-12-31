package app.cadence.player.data.media

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import app.cadence.player.domain.FolderPaths
import app.cadence.player.domain.StorageLabels
import app.cadence.player.domain.StorageVolumeLabel

object StorageVolumeCatalog {
    fun load(context: Context): List<StorageVolumeLabel> {
        val volumes = ArrayList<StorageVolumeLabel>()
        val primaryPath = FolderPaths.normalize(
            Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0",
        )
        val manager = context.getSystemService(StorageManager::class.java)
        val storageVolumes = manager?.storageVolumes.orEmpty()
        if (storageVolumes.isEmpty()) {
            volumes += StorageVolumeLabel(
                rootPath = primaryPath.ifBlank { "/storage/emulated/0" },
                label = "Phone",
                removable = false,
                aliases = StorageLabels.primaryAliases(primaryPath),
            )
            return volumes
        }
        storageVolumes.forEach { volume ->
            val description = runCatching { volume.getDescription(context) }.getOrNull()?.trim().orEmpty()
            val directory = if (Build.VERSION.SDK_INT >= 30) {
                volume.directory?.absolutePath
            } else {
                null
            }
            val uuid = volume.uuid?.trim().orEmpty()
            val root = when {
                volume.isPrimary -> primaryPath.ifBlank { "/storage/emulated/0" }
                !directory.isNullOrBlank() -> FolderPaths.normalize(directory)
                uuid.isNotBlank() -> "/storage/$uuid"
                else -> null
            } ?: return@forEach
            val removable = volume.isRemovable || (!volume.isPrimary && !volume.isEmulated)
            val label = when {
                volume.isPrimary || (!removable && volume.isEmulated) -> "Phone"
                description.isNotBlank() && !description.equals("Internal shared storage", ignoreCase = true) -> description
                else -> "SD card"
            }
            volumes += StorageVolumeLabel(
                rootPath = FolderPaths.normalize(root),
                label = label,
                removable = removable,
                aliases = if (volume.isPrimary) StorageLabels.primaryAliases(root) else listOfNotNull(
                    uuid.takeIf { it.isNotBlank() }?.let { "/storage/$it" },
                    uuid.takeIf { it.isNotBlank() }?.let { "/mnt/media_rw/$it" },
                ),
            )
        }
        if (volumes.none { StorageLabels.isPrimaryRoot(it.rootPath) || it.label == "Phone" }) {
            volumes.add(
                0,
                StorageVolumeLabel(
                    rootPath = primaryPath.ifBlank { "/storage/emulated/0" },
                    label = "Phone",
                    removable = false,
                    aliases = StorageLabels.primaryAliases(primaryPath),
                ),
            )
        }
        return StorageLabels.disambiguate(volumes)
    }
}

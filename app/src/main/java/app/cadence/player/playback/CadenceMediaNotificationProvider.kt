package app.cadence.player.playback

import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import app.cadence.player.R
import com.google.common.collect.ImmutableList

class CadenceMediaNotificationProvider(context: Context) : DefaultMediaNotificationProvider(
    context,
    NotificationIdProvider { DEFAULT_NOTIFICATION_ID },
    CHANNEL_ID,
    R.string.notification_channel_playback,
) {
    init {
        setSmallIcon(R.drawable.ic_stat_cadence)
    }

    override fun getMediaButtons(
        session: MediaSession,
        playerCommands: Player.Commands,
        customLayout: ImmutableList<CommandButton>,
        showPauseButton: Boolean,
    ): ImmutableList<CommandButton> {
        val buttons = super.getMediaButtons(session, playerCommands, customLayout, showPauseButton)
        val compact = buttons.filter { button ->
            button.playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS ||
                button.playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                button.playerCommand == Player.COMMAND_PLAY_PAUSE ||
                button.playerCommand == Player.COMMAND_SEEK_TO_NEXT ||
                button.playerCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
        }
        return ImmutableList.copyOf(
            compact.mapIndexed { index, button ->
                val extras = Bundle(button.extras)
                extras.putInt(COMMAND_KEY_COMPACT_VIEW_INDEX, index.coerceAtMost(2))
                CommandButton.Builder()
                    .setPlayerCommand(button.playerCommand)
                    .setIconResId(button.iconResId)
                    .setDisplayName(button.displayName)
                    .setEnabled(button.isEnabled)
                    .setExtras(extras)
                    .build()
            },
        )
    }

    override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence =
        PlaybackNotificationPolicy.title(metadata.title?.toString() ?: metadata.displayTitle?.toString())

    override fun getNotificationContentText(metadata: MediaMetadata): CharSequence =
        PlaybackNotificationPolicy.artist(metadata.artist?.toString())

    companion object {
        const val CHANNEL_ID = "cadence_playback"
    }
}

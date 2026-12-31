package app.cadence.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadence.player.data.media.PermissionHelper
import app.cadence.player.ui.CadenceRoot
import app.cadence.player.ui.MainViewModel
import app.cadence.player.ui.theme.CadenceTheme
import app.cadence.player.widget.PlaybackWidgetProvider
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[PermissionHelper.audioPermission()] == true || PermissionHelper.hasAudioPermission(this)) {
            viewModel.onPermissionGranted()
        }
    }

    private val writePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        viewModel.retryPendingWrite()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        if (!PermissionHelper.hasAudioPermission(this) || !PermissionHelper.hasNotificationPermission(this)) {
            permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
        } else {
            viewModel.onPermissionGranted()
        }
        intent.getStringExtra(PlaybackWidgetProvider.EXTRA_WIDGET_ACTION)?.let(viewModel::handleWidgetAction)
        window.decorView.post { viewModel.onFirstFrame() }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val pending = state.pendingWrite
            LaunchedEffect(pending?.intentSender) {
                pending?.let {
                    writePermissionLauncher.launch(IntentSenderRequest.Builder(it.intentSender).build())
                }
            }
            CadenceTheme(
                themeMode = state.settings.themeMode,
                dynamicColor = state.settings.dynamicColor,
                accent = Color(state.settings.accentArgb),
            ) {
                CadenceRoot(
                    state = state,
                    viewModel = viewModel,
                    hasPermission = PermissionHelper.hasAudioPermission(this),
                    onRequestPermission = { permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions()) },
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(PlaybackWidgetProvider.EXTRA_WIDGET_ACTION)?.let(viewModel::handleWidgetAction)
    }
}

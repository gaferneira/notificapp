package dev.gaferneira.notificapp.core.notification.action

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.di.Dispatcher
import dev.gaferneira.notificapp.core.di.DispatcherType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Copies text with [ClipboardManager.setPrimaryClip]. Runs on the injected main dispatcher
 * (ADR 008): clipboard access is main-thread friendly and this marshals off the IO dispatcher
 * executors run on. On API 33+ the clip is flagged [ClipDescription.EXTRA_IS_SENSITIVE] so the
 * system hides its content in clipboard previews (copied text is often a one-time code).
 */
class AndroidClipboardController @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.Main) private val mainDispatcher: CoroutineDispatcher,
) : ClipboardController {

    override suspend fun copy(text: String) {
        withContext(mainDispatcher) {
            val manager = checkNotNull(context.getSystemService(ClipboardManager::class.java)) { "ClipboardManager unavailable" }
            val clip = ClipData.newPlainText(CLIP_LABEL, text)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            manager.setPrimaryClip(clip)
            // Android 13+ shows its own "Copied" confirmation, even for a background writer; older
            // versions show nothing, and a rule copies in the background, so confirm it ourselves.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, R.string.copy_to_clipboard_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private companion object {
        const val CLIP_LABEL = "Notificapp"
    }
}

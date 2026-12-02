package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.Context
import android.content.Intent
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.domain.model.ExportFormat
import dev.gaferneira.notificapp.features.databrowser.contract.DataBrowserEvent
import dev.gaferneira.notificapp.features.databrowser.viewmodel.UNDO_WINDOW_MS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Shows the Undo snackbar for a pending delete. Undo restores the record and a dismissal (swipe or a newer
 * snackbar) makes the delete final. The timeout and the commit belong to the ViewModel: this scope is
 * cancelled on rotation, so cancellation (or the [UNDO_WINDOW_MS] visual timeout) sends nothing.
 */
internal suspend fun showUndoSnackbar(
    context: Context,
    snackbarHostState: SnackbarHostState,
    executionId: String,
    onEvent: (DataBrowserEvent) -> Unit,
) {
    snackbarHostState.currentSnackbarData?.dismiss()
    val result = withTimeoutOrNull(UNDO_WINDOW_MS) {
        snackbarHostState.showSnackbar(
            message = context.getString(R.string.data_undo_deleted),
            actionLabel = context.getString(R.string.data_undo_action),
            duration = SnackbarDuration.Indefinite,
        )
    }
    when (result) {
        SnackbarResult.ActionPerformed -> onEvent(DataBrowserEvent.OnUndoDelete(executionId))
        SnackbarResult.Dismissed -> onEvent(DataBrowserEvent.OnDeleteCommitted(executionId))
        null -> Unit // Timed out: the ViewModel's own timer commits the delete.
    }
}

/**
 * Writes the export to a temp cache file via [exportTo] (a real `OutputStream` sink, so the
 * stream-batched repository write never holds the full result set in memory), then renames it into
 * place and launches the share sheet - mirroring `RulesScreen.shareRuleJson`'s file-ownership
 * split, since only this UI layer can create an Android file/Uri.
 *
 * Returns false only when a share-step failure still needs reporting to the user.
 */
// Any share-step failure must surface as a snackbar, never a crash.
@Suppress("TooGenericExceptionCaught")
internal suspend fun exportAndShare(
    context: Context,
    ioDispatcher: CoroutineDispatcher,
    exportTo: suspend (OutputStream, ExportFormat) -> Result<Unit>,
    format: ExportFormat,
): Boolean {
    val extension = if (format == ExportFormat.CSV) "csv" else "json"
    val exportId = UUID.randomUUID()
    var tempFile: File? = null
    return try {
        val finalFile = withContext(ioDispatcher) {
            val exportsDir = File(context.cacheDir, "data-exports").apply { mkdirs() }
            val temp = File(exportsDir, "export-$exportId.tmp").also { tempFile = it }
            val final = File(exportsDir, "extracted-data-$exportId.$extension")
            val writeResult = FileOutputStream(temp).use { stream -> exportTo(stream, format) }
            if (writeResult.isFailure) {
                temp.delete()
                return@withContext null
            }
            check(temp.renameTo(final)) { "Could not move export into place" }
            final
        }
        // A failed write was already reported by the ViewModel; don't show a second error.
        if (finalFile == null) return true
        val mimeType = if (format == ExportFormat.CSV) "text/csv" else "application/json"
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", finalFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.data_export_chooser_title)))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Failed to export and share data")
        tempFile?.delete()
        false
    }
}

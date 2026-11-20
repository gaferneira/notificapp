package dev.gaferneira.notificapp.core.ui.utils

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import dev.gaferneira.notificapp.core.rulesharing.RuleFile

/** Launches the share sheet for a file already written by [RuleFileStore.writeToShareCache]. */
fun shareRuleFile(context: Context, uri: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = RuleFile.MIME_TYPE
        putExtra(Intent.EXTRA_STREAM, uri.toUri())
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

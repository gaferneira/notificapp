package dev.gaferneira.notificapp.core.ui

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class DynamicString(val value: String) : UiText
    class StringResource(
        @StringRes val id: Int,
        val args: Array<Any> = arrayOf(),
    ) : UiText {
        override fun equals(other: Any?): Boolean = other is StringResource && other.id == id && other.args.contentEquals(args)

        override fun hashCode(): Int = 31 * id + args.contentHashCode()

        override fun toString(): String = "StringResource(id=$id, args=${args.contentToString()})"
    }

    /** A quantity string; [count] selects the plural form and is *not* passed implicitly: repeat it in [args] if the text uses it. */
    class PluralResource(
        @PluralsRes val id: Int,
        val count: Int,
        val args: Array<Any> = arrayOf(),
    ) : UiText {
        override fun equals(other: Any?): Boolean = other is PluralResource && other.id == id && other.count == count && other.args.contentEquals(args)

        override fun hashCode(): Int = 31 * (31 * id + count) + args.contentHashCode()

        override fun toString(): String = "PluralResource(id=$id, count=$count, args=${args.contentToString()})"

        @Suppress("SpreadOperator") // the platform APIs are vararg-only
        @Composable
        internal fun resolve(): String = pluralStringResource(id = id, count = count, *args)

        @Suppress("SpreadOperator")
        internal fun resolve(context: Context): String = context.resources.getQuantityString(id, count, *args)
    }

    @Composable
    fun asString(): String = when (this) {
        is DynamicString -> value
        is StringResource -> stringResource(id = id, *args)
        is PluralResource -> resolve()
    }

    fun asString(context: Context): String = when (this) {
        is DynamicString -> value
        is StringResource -> context.getString(id, *args)
        is PluralResource -> resolve(context)
    }
}

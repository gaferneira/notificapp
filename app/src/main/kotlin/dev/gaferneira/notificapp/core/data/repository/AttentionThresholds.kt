package dev.gaferneira.notificapp.core.data.repository

/** Thresholds and windows of the per-rule "Needs attention" warnings. */
internal object AttentionThresholds {
    const val DAY_MILLIS = 24L * 60 * 60 * 1000

    /** A quiet rule is looked at over this many days. */
    const val QUIET_WINDOW_DAYS = 30L

    /** A rule saved less than this many days ago is not quiet yet. */
    const val QUIET_GRACE_DAYS = 7L

    /** A rule in dry run longer than this many days is flagged. */
    const val DRY_RUN_DAYS = 14L

    /** "Too broad" looks at this many days of notifications and runs. */
    const val BROAD_WINDOW_DAYS = 30L

    /** A rule matching more than this share of notifications is too broad. */
    const val BROAD_SHARE = 0.30

    /** Fewer notifications than this make the share meaningless (noise). */
    const val BROAD_MIN_NOTIFICATIONS = 20

    /** Failed action executions looked at over this many days. */
    const val FAILURE_WINDOW_DAYS = 7L

    /** At least this many failures flag the rule. */
    const val FAILURE_MIN_COUNT = 3

    /** Length of a "Mute for 30 days". */
    const val MUTE_DAYS = 30L
}

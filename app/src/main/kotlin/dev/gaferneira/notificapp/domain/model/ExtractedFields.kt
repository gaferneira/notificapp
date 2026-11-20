package dev.gaferneira.notificapp.domain.model

/** One extracted value together with the identity of the [RuleField] that produced it. */
data class ExtractedField(
    val id: String,
    val name: String,
    val value: String,
)

/**
 * The extracted field values of a rule match, carrying both the stable field id (what
 * `{{field.<id>}}` template tokens and webhook field selections reference) and the user-facing
 * name (what a webhook FIELDS payload uses as JSON key).
 */
data class ExtractedFields(val fields: List<ExtractedField> = emptyList()) {
    private val byId: Map<String, ExtractedField> by lazy { fields.associateBy { it.id } }

    /** The extracted field with the given [id], or null if none was extracted. */
    fun findById(id: String): ExtractedField? = byId[id]

    companion object {
        val EMPTY = ExtractedFields()
    }
}

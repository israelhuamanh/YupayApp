package com.yupay.app.domain.model

/**
 * Commercialization unit for products in YupayApp.
 * Persisted as "kg" or "und" in PostgreSQL.
 */
enum class ProductUnit(
    val code: String,
    val displayLabel: String,
) {
    KG(code = "kg", displayLabel = "Kilogramo"),
    UNIT(code = "und", displayLabel = "Unidad"),
    ;

    companion object {
        fun fromCode(code: String): ProductUnit =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
                ?: throw IllegalArgumentException("Unsupported product unit code: $code")
    }
}

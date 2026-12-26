package no1.payamax.api.config.r2dbc

import org.springframework.data.relational.core.query.Criteria

/**
 * Case-insensitive partial match. LIKE wildcards in [text] are escaped, so they
 * match literally.
 */
fun Criteria.CriteriaStep.containsText(text: String): Criteria =
	like("%${escapeLike(text)}%").ignoreCase(true)

private fun escapeLike(text: String): String =
	text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

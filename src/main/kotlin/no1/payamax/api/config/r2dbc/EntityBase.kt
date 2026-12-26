package no1.payamax.api.config.r2dbc

import java.time.Instant as Jinstant
import java.util.UUID

interface EntityBase {
	var id: Long?
	var globalId: UUID

	/** Set once when the entity is constructed. It is never part of an SQL update. */
	var created: Jinstant

	/** Equals [created] on insert. [EntityUpdatedCallback] sets it on every later save. */
	var updated: Jinstant

	/** Null until the entity is soft deleted. */
	var deleted: Jinstant?
}

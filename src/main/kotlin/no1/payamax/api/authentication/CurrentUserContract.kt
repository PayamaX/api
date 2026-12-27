package no1.payamax.api.authentication

import java.util.UUID

interface CurrentUserContract {
	fun getId(): UUID?
	fun getIdOrThrow(): UUID

	fun get(): UserPortable?
	fun getOrThrow(): UserPortable
}

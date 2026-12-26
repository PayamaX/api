package no1.payamax.api.modules.client

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.springframework.stereotype.Component
import java.time.Instant as Jinstant
import java.util.Locale

data class CachedClientVersion(
	val versionKey: String,
	val deprecation: Jinstant?,
	val expiration: Jinstant?,
	/** Download link of the highest version number of the same client. */
	val latestDownloadLink: String,
	val endpointsVersions: Set<Int>,
)

/**
 * Client versions by key, ignoring case. They are read on first use and kept until
 * [clear] or a restart. An empty table is read again on the next request.
 */
@Component
class ClientVersionsCache(
	private val versions: ClientVersionRepository,
	private val endpoints: ClientVersionEndpointsRepository,
) {
	private val lock = Any()

	@Volatile
	private var cache: Map<String, CachedClientVersion> = emptyMap()

	fun isEmpty(): Boolean = loaded().isEmpty()

	fun find(versionKey: String): CachedClientVersion? = loaded()[normalize(versionKey)]

	fun clear() {
		synchronized(lock) { cache = emptyMap() }
	}

	private fun loaded(): Map<String, CachedClientVersion> {
		val current = cache
		if (current.isNotEmpty()) {
			return current
		}
		return synchronized(lock) {
			if (cache.isEmpty()) {
				cache = runBlocking { load() }
			}
			cache
		}
	}

	private suspend fun load(): Map<String, CachedClientVersion> {
		val all = versions.findAll().toList()
		val latestByClientId = all.groupBy { it.clientId }.mapValues { (_, own) -> own.maxBy { it.versionNumber } }
		val endpointsByVersionId = endpoints.findAll().toList().groupBy({ it.clientVersionId }, { it.endpointsVersion })
		return all.associate { version ->
			normalize(version.versionKey) to CachedClientVersion(
				versionKey = version.versionKey,
				deprecation = version.deprecation,
				expiration = version.expiration,
				latestDownloadLink = latestByClientId.getValue(version.clientId).downloadLink,
				endpointsVersions = endpointsByVersionId[version.id].orEmpty().toSet(),
			)
		}
	}

	private fun normalize(versionKey: String): String = versionKey.uppercase(Locale.ROOT)
}

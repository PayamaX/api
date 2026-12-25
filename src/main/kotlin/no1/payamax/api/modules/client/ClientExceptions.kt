package no1.payamax.api.modules.client

import no1.payamax.api.exceptions.SuperException
import org.springframework.http.HttpStatus

class UnspecifiedClientException :
	SuperException(HttpStatus.BAD_REQUEST, "Client version key is not specified in header `$CLIENT_VERSION_HEADER`.")

class UnsupportedClientException :
	SuperException(HttpStatus.BAD_REQUEST, "Unsupported client version key.")

class UndefinedClientException(versionKey: String) :
	SuperException(HttpStatus.BAD_REQUEST, "Client `$versionKey` is not defined.")

class ExpiredClientVersionException(version: CachedClientVersion) :
	SuperException(
		HttpStatus.UPGRADE_REQUIRED,
		"Client has been expired and no longer works. Please upgrade at ${version.latestDownloadLink}.",
	)

class ClientVersionEndpointsSupportException(version: CachedClientVersion, endpointsVersion: Int) :
	SuperException(
		HttpStatus.UPGRADE_REQUIRED,
		"Client `${version.versionKey}` does not support endpoints version $endpointsVersion. " +
			"Please upgrade at ${version.latestDownloadLink}.",
	)

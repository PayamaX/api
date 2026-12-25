package no1.payamax.api.modules.client

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "client")
class ClientProperties {
	/**
	 * When true, every API request must name a known client version in the
	 * `client` header.
	 */
	var checkForVersion: Boolean = true
}

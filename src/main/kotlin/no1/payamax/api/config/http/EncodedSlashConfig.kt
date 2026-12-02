package no1.payamax.api.config.http

import org.springframework.boot.tomcat.TomcatConnectorCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer
import org.springframework.security.web.firewall.StrictHttpFirewall

@Configuration
class EncodedSlashConfig {
	/**
	 * An origin such as `AA/JC` is one path segment. Swagger encodes the slash as
	 * `%2F`. Tomcat rejects that sequence before the controller runs. Decoding it
	 * turns the segment into `AA/JC`. Leaving it encoded keeps a `%` in the path,
	 * which Spring Security rejects with 400 before the method is called.
	 * The firewall still has to allow the original `%2F` in the request URI.
	 */
	@Bean
	fun encodedSolidusHandling(): TomcatConnectorCustomizer = TomcatConnectorCustomizer { connector ->
		connector.encodedSolidusHandling = "decode"
	}

	@Bean
	fun allowEncodedSlash(): WebSecurityCustomizer {
		val firewall = StrictHttpFirewall()
		firewall.setAllowUrlEncodedSlash(true)
		return WebSecurityCustomizer { web -> web.httpFirewall(firewall) }
	}
}

package no1.payamax.api.unit.config.http.r2dbc

import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.Id
import no1.payamax.api.config.r2dbc.KinstantAttributeConverter
import org.hibernate.boot.MetadataSources
import org.hibernate.boot.registry.StandardServiceRegistryBuilder
import org.hibernate.dialect.PostgreSQLDialect
import org.hibernate.mapping.Column
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.time.Instant as Kinstant

class KinstantAttributeConverterTest {
	@Test
	fun `when a kinstant field uses the attribute converter, then its column is a timestamp`() {
		// Arrange
		val registry = StandardServiceRegistryBuilder()
			.applySetting("hibernate.dialect", PostgreSQLDialect::class.java.name)
			.applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
			.build()

		// Act
		val columnType = registry.use {
			val metadata = MetadataSources(it).addAnnotatedClass(KinstantSample::class.java).buildMetadata()
			val column = metadata.getEntityBinding(KinstantSample::class.java.name)
				.getProperty("moment").value.columns.single() as Column
			column.getSqlType(metadata)
		}

		// Assert
		assertEquals("timestamp(6)", columnType)
	}
}

@Entity
class KinstantSample(
	@Id var id: Long,
	@Convert(converter = KinstantAttributeConverter::class) var moment: Kinstant,
)

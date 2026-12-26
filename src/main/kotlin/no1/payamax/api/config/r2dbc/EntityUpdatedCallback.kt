package no1.payamax.api.config.r2dbc

import org.reactivestreams.Publisher
import org.springframework.data.r2dbc.mapping.event.BeforeConvertCallback
import org.springframework.data.relational.core.sql.SqlIdentifier
import org.springframework.stereotype.Component
import reactor.core.publisher.Mono
import java.time.Instant as Jinstant

/** Sets [EntityBase.updated] whenever a repository or the entity template saves an entity. */
@Component
class EntityUpdatedCallback : BeforeConvertCallback<EntityBase> {
	override fun onBeforeConvert(entity: EntityBase, table: SqlIdentifier): Publisher<EntityBase> = Mono.fromSupplier {
		entity.updated = if (entity.id == null) entity.created else Jinstant.now()
		entity
	}
}

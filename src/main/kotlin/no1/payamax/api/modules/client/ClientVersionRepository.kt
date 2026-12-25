package no1.payamax.api.modules.client

import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import org.springframework.stereotype.Repository

@Repository
interface ClientVersionRepository : CoroutineCrudRepository<ClientVersionEntity, Long>

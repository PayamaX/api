package no1.payamax.api.modules.client

import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import org.springframework.stereotype.Repository

@Repository
interface ClientVersionEndpointsRepository : CoroutineCrudRepository<ClientVersionEndpointsEntity, Long>

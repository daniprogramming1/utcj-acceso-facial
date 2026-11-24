package edu.utcj.acceso.data.repository

import edu.utcj.acceso.data.local.VisitorDao
import edu.utcj.acceso.data.local.VisitorEntity
import edu.utcj.acceso.data.sync.CasetaOutbox
import edu.utcj.acceso.domain.model.Visitor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VisitorRepository @Inject constructor(
    private val dao: VisitorDao,
    private val outbox: CasetaOutbox
) {
    fun observeAll(): Flow<List<Visitor>> = dao.observeAll().map { it.map(::toDomain) }
    fun observeInside(): Flow<List<Visitor>> = dao.observeInside().map { it.map(::toDomain) }

    suspend fun register(nombre: String, motivo: String, visitaA: String, guard: String): Long {
        val entity = VisitorEntity(nombre = nombre, motivo = motivo, visitaA = visitaA, registeredByGuard = guard)
        val id = dao.insert(entity)
        outbox.visitorChanged(id, entity.entradaMs)
        return id
    }

    suspend fun markExit(id: Long) {
        val now = System.currentTimeMillis()
        dao.markExit(id, now)
        outbox.visitorChanged(id, now)
    }

    private fun toDomain(e: VisitorEntity) = Visitor(
        id = e.id,
        nombre = e.nombre,
        motivo = e.motivo,
        visitaA = e.visitaA,
        entradaMs = e.entradaMs,
        salidaMs = e.salidaMs,
        registeredByGuard = e.registeredByGuard
    )
}

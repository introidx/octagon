package com.introidx.octagon.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WorkoutRepository(private val dao: WorkoutDao) {
    fun getSessions(): Flow<List<WorkoutSession>> = dao.getSessions()

    suspend fun addSession(session: WorkoutSession) {
        withContext(Dispatchers.IO) {
            dao.upsert(session)
        }
    }

    suspend fun hasSessions(): Boolean {
        return withContext(Dispatchers.IO) { dao.countSessions() > 0 }
    }
}

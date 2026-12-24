package com.example.data.local

import kotlinx.coroutines.flow.Flow

class PickHistoryRepository(private val dao: PickHistoryDao) {
    val allRecords: Flow<List<PickRecord>> = dao.observeAll()

    suspend fun recordPick(
        label: String,
        positionHint: String,
        subject: String,
        mode: PickMode,
        callout: String,
        question: String,
        status: PickStatus = PickStatus.PENDING
    ): Int {
        return dao.insert(
            PickRecord(
                label = label,
                positionHint = positionHint,
                subject = subject,
                mode = mode.dbValue,
                callout = callout,
                question = question,
                status = status.dbValue
            )
        ).toInt()
    }

    suspend fun updateStatus(id: Int, status: PickStatus) {
        dao.updateStatus(id, status.dbValue)
    }

    suspend fun delete(id: Int) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}

class RosterRepository(private val dao: StudentDao) {
    val allStudents: Flow<List<StudentEntry>> = dao.observeAll()

    suspend fun addStudent(name: String) {
        val cleaned = name.trim()
        if (cleaned.isNotEmpty()) {
            dao.insert(StudentEntry(name = cleaned))
        }
    }

    suspend fun addStudents(names: List<String>) {
        val entries = names
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .map { StudentEntry(name = it) }
        if (entries.isNotEmpty()) {
            dao.insertAll(entries)
        }
    }

    suspend fun markCalled(id: Int, called: Boolean) {
        dao.markCalled(
            id = id,
            isCalled = called,
            calledAt = if (called) System.currentTimeMillis() else null
        )
    }

    suspend fun markAbsent(id: Int, absent: Boolean) {
        dao.markAbsent(id, absent)
    }

    suspend fun resetRound() {
        dao.resetAllCalled()
    }

    suspend fun delete(id: Int) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}

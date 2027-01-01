package com.ashcrest.sora.scripts

import kotlinx.coroutines.flow.Flow

class UserScriptRepository(private val dao: UserScriptDao) {

    fun observeAll(): Flow<List<UserScript>> = dao.observeAll()

    suspend fun getEnabled(): List<UserScript> = dao.getEnabled()

    suspend fun getById(id: Long): UserScript? = dao.getById(id)

    suspend fun import(source: String, sourceUrl: String? = null): UserScript? {
        val script = UserScriptMetadataParser.toUserScript(source, sourceUrl) ?: return null
        val id = dao.insert(script)
        return script.copy(id = id)
    }

    suspend fun setEnabled(script: UserScript, enabled: Boolean) =
        dao.update(script.copy(enabled = enabled, updatedAt = System.currentTimeMillis()))

    suspend fun updateSource(script: UserScript, source: String): UserScript? {
        val parsed = UserScriptMetadataParser.toUserScript(source, script.sourceUrl) ?: return null
        val updated = parsed.copy(
            id = script.id,
            enabled = script.enabled,
            updatedAt = System.currentTimeMillis(),
        )
        dao.update(updated)
        return updated
    }

    suspend fun replaceFromUpdate(script: UserScript, source: String): UserScript? =
        updateSource(script, source)

    suspend fun delete(id: Long) = dao.deleteById(id)
}

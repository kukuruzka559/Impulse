package com.example.impulse.data.repository

import com.example.impulse.data.local.entity.UserEntity
import com.example.impulse.data.local.source.ImpulseLocalDataSource

internal suspend fun ImpulseLocalDataSource.ensureUsers(ids: Collection<Long>) {
    val distinctIds = ids.distinct()
    if (distinctIds.isEmpty()) return
    val missing = distinctIds.toSet() - users.get(distinctIds).map { it.id }.toSet()
    if (missing.isNotEmpty()) users.upsert(missing.map { id -> UserEntity(id, "", "", null, null, null, null) })
}

internal suspend fun ImpulseLocalDataSource.userName(id: Long?): String? {
    if (id == null) return null
    return users.get(id)?.let { listOf(it.firstName, it.lastName).filter(String::isNotBlank).joinToString(" ") }
}

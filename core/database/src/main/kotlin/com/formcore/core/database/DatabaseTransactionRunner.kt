package com.formcore.core.database

import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton

interface DatabaseTransactionRunner {
    suspend fun <R> runInTransaction(block: suspend () -> R): R
}

object NoOpDatabaseTransactionRunner : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R = block()
}

@Singleton
class RoomDatabaseTransactionRunner @Inject constructor(
    private val database: FormDatabase,
) : DatabaseTransactionRunner {
    override suspend fun <R> runInTransaction(block: suspend () -> R): R =
        database.withTransaction(block)
}

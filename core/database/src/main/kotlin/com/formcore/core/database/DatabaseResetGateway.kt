package com.formcore.core.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface DatabaseResetGateway {
    suspend fun clearAllTables()
}

class RoomDatabaseResetGateway(
    private val database: FormDatabase,
) : DatabaseResetGateway {
    override suspend fun clearAllTables() {
        withContext(Dispatchers.IO) {
            database.clearAllTables()
        }
    }
}

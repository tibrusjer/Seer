package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.User
import kotlinx.coroutines.flow.Flow

interface SeerrRepository {

    val serverConfig: Flow<ServerConfig>

    suspend fun getServerConfigOnce(): ServerConfig

    suspend fun saveServerConfig(serverUrl: String, apiKey: String)

    suspend fun saveFcmToken(token: String)

    suspend fun clearServerConfig()

    suspend fun testConnection(serverUrl: String, apiKey: String): Result<User>

    suspend fun getPendingRequests(take: Int = 20, skip: Int = 0): Result<List<MediaRequest>>

    suspend fun getDemoRequests(): Result<List<MediaRequest>>

    suspend fun getAllRequests(
        take: Int = 20,
        skip: Int = 0,
        filter: String? = "pending"
    ): Result<List<MediaRequest>>

    suspend fun getRequestCount(): Result<RequestCountResponse>

    suspend fun getRequestById(requestId: Int): Result<MediaRequest>

    suspend fun approveRequest(requestId: Int): Result<MediaRequest>

    suspend fun declineRequest(requestId: Int): Result<MediaRequest>
}

package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.repository.SeerrRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSeerrRepository : SeerrRepository {

    val serverConfigFlow = MutableStateFlow(ServerConfig())
    override val serverConfig: Flow<ServerConfig> get() = serverConfigFlow

    var testConnectionResult: Result<User> = Result.success(User(id = 1, username = "TestUser"))
    var getPendingRequestsResult: Result<List<MediaRequest>> = Result.success(emptyList())
    var getAllRequestsResult: Result<List<MediaRequest>> = Result.success(emptyList())
    var getRequestCountResult: Result<RequestCountResponse> = Result.success(RequestCountResponse(pending = 0))
    var getRequestByIdResult: Result<MediaRequest>? = null
    var approveRequestResult: Result<MediaRequest>? = null
    var declineRequestResult: Result<MediaRequest>? = null

    val approveCalls = mutableListOf<Int>()
    val declineCalls = mutableListOf<Int>()
    var savedServerUrl: String? = null
    var savedApiKey: String? = null
    var savedFcmToken: String? = null
    var clearConfigCalled = false

    override suspend fun getServerConfigOnce(): ServerConfig = serverConfigFlow.value

    override suspend fun saveServerConfig(serverUrl: String, apiKey: String) {
        savedServerUrl = serverUrl
        savedApiKey = apiKey
        val updated = serverConfigFlow.value.copy(serverUrl = serverUrl, apiKey = apiKey)
        serverConfigFlow.value = updated
    }

    override suspend fun saveFcmToken(token: String) {
        savedFcmToken = token
        val updated = serverConfigFlow.value.copy(fcmToken = token)
        serverConfigFlow.value = updated
    }

    override suspend fun clearServerConfig() {
        clearConfigCalled = true
        serverConfigFlow.value = ServerConfig()
    }

    override suspend fun testConnection(serverUrl: String, apiKey: String): Result<User> {
        return testConnectionResult
    }

    override suspend fun getPendingRequests(take: Int, skip: Int): Result<List<MediaRequest>> {
        return getPendingRequestsResult
    }

    override suspend fun getDemoRequests(): Result<List<MediaRequest>> {
        return getPendingRequestsResult
    }

    override suspend fun getAllRequests(take: Int, skip: Int, filter: String?): Result<List<MediaRequest>> {
        return getAllRequestsResult
    }

    override suspend fun getRequestCount(): Result<RequestCountResponse> {
        return getRequestCountResult
    }

    override suspend fun getRequestById(requestId: Int): Result<MediaRequest> {
        return getRequestByIdResult ?: Result.success(MediaRequest(id = requestId))
    }

    override suspend fun approveRequest(requestId: Int): Result<MediaRequest> {
        approveCalls.add(requestId)
        return approveRequestResult ?: Result.success(MediaRequest(id = requestId, status = 2))
    }

    override suspend fun declineRequest(requestId: Int): Result<MediaRequest> {
        declineCalls.add(requestId)
        return declineRequestResult ?: Result.success(MediaRequest(id = requestId, status = 3))
    }
}

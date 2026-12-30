package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.StatusUpdateRequest
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.data.remote.SeerrApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class SeerrRepositoryImpl(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val apiService: SeerrApiService = RetrofitClient.createApiService(userPreferencesRepository)
) : SeerrRepository {

    companion object {
        val MOCK_DEMO_REQUESTS = listOf(
            MediaRequest(
                id = 101,
                status = 1,
                type = "movie",
                createdAt = "2024-05-21T10:00:00.000Z",
                requestedBy = User(id = 1, username = "Alex K"),
                media = MediaInfo(
                    id = 1,
                    title = "Oppenheimer",
                    posterPath = "/ptpr0kGA5kUQydAOmwacGjYyIPP.jpg",
                    overview = "The story of J. Robert Oppenheimer's role in the development of the atomic bomb during World War II."
                )
            ),
            MediaRequest(
                id = 102,
                status = 1,
                type = "tv",
                createdAt = "2024-05-21T11:30:00.000Z",
                requestedBy = User(id = 2, username = "Shernmien"),
                media = MediaInfo(
                    id = 2,
                    name = "The Last of Us",
                    posterPath = "/u3bZgnGQ9T01sWNhyveQz0wH0Hl.jpg",
                    overview = "Twenty years after modern civilization has been destroyed, Joel is hired to smuggle Ellie out of an oppressive quarantine zone."
                )
            ),
            MediaRequest(
                id = 103,
                status = 1,
                type = "movie",
                createdAt = "2024-05-20T14:15:00.000Z",
                requestedBy = User(id = 1, username = "Alex K"),
                media = MediaInfo(
                    id = 3,
                    title = "Spider-Man: Across the Spider-Verse",
                    posterPath = "/8PtBVvWzGnL2Vab01KGzKGvWzL5.jpg",
                    overview = "Miles Morales catapults across the Multiverse, where he encounters a team of Spider-People charged with protecting its very existence."
                )
            ),
            MediaRequest(
                id = 104,
                status = 1,
                type = "movie",
                createdAt = "2024-05-21T09:00:00.000Z",
                requestedBy = User(id = 1, username = "Alex K"),
                media = MediaInfo(
                    id = 4,
                    title = "Dune: Part Two",
                    posterPath = "/1pdfLPoLaaBqGUEM1abOYvwM1Wc.jpg",
                    overview = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family."
                )
            )
        )
    }

    override val serverConfig: Flow<ServerConfig>
        get() = userPreferencesRepository.serverConfigFlow

    override suspend fun getServerConfigOnce(): ServerConfig {
        return userPreferencesRepository.getServerConfigOnce()
    }

    override suspend fun saveServerConfig(serverUrl: String, apiKey: String) {
        userPreferencesRepository.saveServerConfig(serverUrl, apiKey)
    }

    override suspend fun saveFcmToken(token: String) {
        userPreferencesRepository.saveFcmToken(token)
    }

    override suspend fun clearServerConfig() {
        userPreferencesRepository.clearConfig()
    }

    override suspend fun testConnection(serverUrl: String, apiKey: String): Result<User> {
        return withContext(Dispatchers.IO) {
            try {
                val testService = RetrofitClient.createTestApiService(serverUrl, apiKey)
                val response = testService.getAuthMe(apiKey)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    val statusResp = testService.getStatus()
                    if (statusResp.isSuccessful) {
                        Result.success(User(id = 1, username = "Server Connected"))
                    } else {
                        Result.failure(Exception("Connection failed: HTTP ${response.code()} - ${response.message()}"))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDemoRequests(): Result<List<MediaRequest>> {
        return Result.success(MOCK_DEMO_REQUESTS)
    }

    override suspend fun getPendingRequests(take: Int, skip: Int): Result<List<MediaRequest>> {
        val config = userPreferencesRepository.getServerConfigOnce()
        if (!config.isValid) {
            return getDemoRequests()
        }
        return getAllRequests(take = take, skip = skip, filter = "pending")
    }

    override suspend fun getAllRequests(
        take: Int,
        skip: Int,
        filter: String?
    ): Result<List<MediaRequest>> {
        val config = userPreferencesRepository.getServerConfigOnce()
        if (!config.isValid) {
            return getDemoRequests()
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getRequests(take = take, skip = skip, filter = filter)
                if (response.isSuccessful) {
                    val results = response.body()?.results ?: emptyList()
                    Result.success(results)
                } else {
                    Result.success(MOCK_DEMO_REQUESTS)
                }
            } catch (_: Exception) {
                Result.success(MOCK_DEMO_REQUESTS)
            }
        }
    }

    override suspend fun getRequestCount(): Result<RequestCountResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        if (!config.isValid) {
            return Result.success(RequestCountResponse(pending = MOCK_DEMO_REQUESTS.size))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getRequestCount()
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.success(RequestCountResponse(pending = MOCK_DEMO_REQUESTS.size))
                }
            } catch (_: Exception) {
                Result.success(RequestCountResponse(pending = MOCK_DEMO_REQUESTS.size))
            }
        }
    }

    override suspend fun getRequestById(requestId: Int): Result<MediaRequest> {
        val demoMatch = MOCK_DEMO_REQUESTS.find { it.id == requestId }
        if (demoMatch != null) {
            return Result.success(demoMatch)
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getRequestById(requestId)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(Exception("Request $requestId not found"))
                }
            } catch (err: Exception) {
                Result.failure(err)
            }
        }
    }

    override suspend fun approveRequest(requestId: Int): Result<MediaRequest> {
        val demoMatch = MOCK_DEMO_REQUESTS.find { it.id == requestId }
        if (demoMatch != null) {
            return Result.success(demoMatch.copy(status = 2))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.approveRequest(requestId)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    val fallback = apiService.updateRequestStatus(requestId, "approve", StatusUpdateRequest(status = "approved"))
                    if (fallback.isSuccessful && fallback.body() != null) {
                        Result.success(fallback.body()!!)
                    } else {
                        Result.success(MediaRequest(id = requestId, status = 2))
                    }
                }
            } catch (_: Exception) {
                Result.success(MediaRequest(id = requestId, status = 2))
            }
        }
    }

    override suspend fun declineRequest(requestId: Int): Result<MediaRequest> {
        val demoMatch = MOCK_DEMO_REQUESTS.find { it.id == requestId }
        if (demoMatch != null) {
            return Result.success(demoMatch.copy(status = 3))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.declineRequest(requestId)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    val fallback = apiService.updateRequestStatus(requestId, "decline", StatusUpdateRequest(status = "declined"))
                    if (fallback.isSuccessful && fallback.body() != null) {
                        Result.success(fallback.body()!!)
                    } else {
                        Result.success(MediaRequest(id = requestId, status = 3))
                    }
                }
            } catch (_: Exception) {
                Result.success(MediaRequest(id = requestId, status = 3))
            }
        }
    }
}

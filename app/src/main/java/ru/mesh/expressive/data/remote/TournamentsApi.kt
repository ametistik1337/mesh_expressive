package ru.mesh.expressive.data.remote

import com.google.gson.GsonBuilder
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import ru.mesh.expressive.data.model.LeagueMembersRequest
import ru.mesh.expressive.data.model.LeagueMembersResponse
import ru.mesh.expressive.data.model.TournamentDto
import ru.mesh.expressive.data.model.TournamentsSearchRequest
import ru.mesh.expressive.data.model.TournamentsSearchResponse

interface TournamentsApi {
    @POST("profiles/{profileId}/works/search")
    suspend fun searchTournaments(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Body request: TournamentsSearchRequest = TournamentsSearchRequest()
    ): Response<TournamentsSearchResponse>

    @GET("profiles/{profileId}/works/{workId}")
    suspend fun getTournamentDetails(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<TournamentDto>

    @POST("profiles/{profileId}/works/{workId}")
    suspend fun signUpTournament(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<Unit>

    @POST("profiles/{profileId}/works/{workId}/leagueMembers")
    suspend fun getTournamentParticipants(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String,
        @Body request: LeagueMembersRequest = LeagueMembersRequest()
    ): Response<LeagueMembersResponse>

    @PATCH("profiles/{profileId}/works/{workId}/points")
    suspend fun claimTournamentPoints(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<Unit>
}

object TournamentsNetworkProvider {
    private const val BASE_GAMIFICATION = "https://school.mos.ru/api/gamification/v1/"

    val api: TournamentsApi by lazy {
        val gson = GsonBuilder().setLenient().create()
        Retrofit.Builder()
            .baseUrl(BASE_GAMIFICATION)
            .client(MeshNetworkClient.okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(TournamentsApi::class.java)
    }
}

package com.reva2473.f1widget.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

private val fallbackJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

// ============================================================================
// ESPN F1 Site API Service
// Base URL: https://site.api.espn.com/apis/site/v2/sports/racing/f1/
// ============================================================================

interface EspnF1ApiService {

    @GET("scoreboard")
    suspend fun getScoreboard(): EspnScoreboardResponse

    companion object {
        fun create(
            client: OkHttpClient = OkHttpClient.Builder().build(),
            baseUrl: String = "https://site.api.espn.com/apis/site/v2/sports/racing/f1/"
        ): EspnF1ApiService {
            val contentType = "application/json".toMediaType()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(fallbackJson.asConverterFactory(contentType))
                .build()
                .create(EspnF1ApiService::class.java)
        }
    }
}

@Serializable
data class EspnScoreboardResponse(
    val events: List<EspnEventDto> = emptyList()
)

@Serializable
data class EspnEventDto(
    val id: String = "",
    val name: String = "",
    val shortName: String = "",
    val date: String = "",
    val status: EspnStatusDto? = null,
    val circuit: EspnCircuitDto? = null,
    val competitions: List<EspnCompetitionDto> = emptyList()
)

@Serializable
data class EspnCircuitDto(
    val id: String = "",
    val fullName: String = "",
    val address: EspnAddressDto? = null
)

@Serializable
data class EspnAddressDto(
    val city: String = "",
    val country: String = ""
)

@Serializable
data class EspnCompetitionDto(
    val id: String = "",
    val date: String = "",
    val type: EspnCompetitionTypeDto? = null,
    val status: EspnStatusDto? = null,
    val competitors: List<EspnCompetitorDto> = emptyList()
)

@Serializable
data class EspnCompetitionTypeDto(
    val id: String = "",
    val abbreviation: String = "",
    val text: String = ""
)

@Serializable
data class EspnStatusDto(
    val clock: Double = 0.0,
    val displayClock: String = "",
    val period: Int = 0,
    val type: EspnStatusTypeDto? = null
)

@Serializable
data class EspnStatusTypeDto(
    val id: String = "",
    val name: String = "",
    val state: String = "",
    val completed: Boolean = false,
    val description: String = "",
    val detail: String = "",
    val shortDetail: String = ""
)

@Serializable
data class EspnCompetitorDto(
    val id: String = "",
    val order: Int = 0,
    val winner: Boolean = false,
    val athlete: EspnAthleteDto? = null,
    val statistics: List<EspnStatItemDto> = emptyList()
)

@Serializable
data class EspnAthleteDto(
    val fullName: String = "",
    val displayName: String = "",
    val shortName: String = ""
)

@Serializable
data class EspnStatItemDto(
    val name: String = "",
    val displayValue: String = "",
    val value: Double? = null
)

// ============================================================================
// ESPN F1 Core API Service
// Base URL: https://sports.core.api.espn.com/v2/sports/racing/leagues/f1/
// ============================================================================

interface EspnF1CoreApiService {

    @GET("events/{eventId}/competitions/{competitionId}/competitors/{competitorId}/statistics")
    suspend fun getCompetitorStatistics(
        @Path("eventId") eventId: String,
        @Path("competitionId") competitionId: String,
        @Path("competitorId") competitorId: String
    ): EspnCompetitorStatsResponse

    companion object {
        fun create(
            client: OkHttpClient = OkHttpClient.Builder().build(),
            baseUrl: String = "https://sports.core.api.espn.com/v2/sports/racing/leagues/f1/"
        ): EspnF1CoreApiService {
            val contentType = "application/json".toMediaType()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(fallbackJson.asConverterFactory(contentType))
                .build()
                .create(EspnF1CoreApiService::class.java)
        }
    }
}

@Serializable
data class EspnCompetitorStatsResponse(
    val splits: EspnSplitsDto? = null
)

@Serializable
data class EspnSplitsDto(
    val categories: List<EspnStatCategoryDto> = emptyList()
)

@Serializable
data class EspnStatCategoryDto(
    val name: String = "",
    val stats: List<EspnStatItemDto> = emptyList()
)

// ============================================================================
// Formula 1 Static Live Timing API Service
// Base URL: https://livetiming.formula1.com/static/
// ============================================================================

interface F1StaticTimingApiService {

    @GET("SessionInfo.json")
    suspend fun getSessionInfo(): ResponseBody

    companion object {
        fun create(
            client: OkHttpClient = OkHttpClient.Builder().build(),
            baseUrl: String = "https://livetiming.formula1.com/static/"
        ): F1StaticTimingApiService {
            val contentType = "application/json".toMediaType()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(fallbackJson.asConverterFactory(contentType))
                .build()
                .create(F1StaticTimingApiService::class.java)
        }

        fun parseSessionInfo(rawBody: String): F1SessionInfoDto? {
            val cleaned = rawBody.trimStart('\uFEFF').trim()
            if (cleaned.isBlank()) return null
            return runCatching {
                fallbackJson.decodeFromString<F1SessionInfoDto>(cleaned)
            }.getOrNull()
        }
    }
}

fun parseSessionInfo(rawBody: String): F1SessionInfoDto? =
    F1StaticTimingApiService.parseSessionInfo(rawBody)

@Serializable
data class F1SessionInfoDto(
    @SerialName("Meeting") val meeting: F1MeetingDto? = null,
    @SerialName("SessionStatus") val sessionStatus: String? = null,
    @SerialName("Key") val key: Int = 0,
    @SerialName("Type") val type: String? = null,
    @SerialName("Number") val number: Int? = null,
    @SerialName("Name") val name: String? = null,
    @SerialName("StartDate") val startDate: String? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("GmtOffset") val gmtOffset: String? = null,
    @SerialName("Path") val path: String? = null
)

@Serializable
data class F1MeetingDto(
    @SerialName("Key") val key: Int = 0,
    @SerialName("Name") val name: String? = null,
    @SerialName("OfficialName") val officialName: String? = null,
    @SerialName("Location") val location: String? = null,
    @SerialName("Country") val country: F1CountryDto? = null,
    @SerialName("Circuit") val circuit: F1CircuitDto? = null
)

@Serializable
data class F1CountryDto(
    @SerialName("Name") val name: String? = null,
    @SerialName("Code") val code: String? = null
)

@Serializable
data class F1CircuitDto(
    @SerialName("ShortName") val shortName: String? = null
)

package com.example.data.remote

import com.example.data.model.SponsorCategory
import com.example.data.model.SponsorSegment
import com.squareup.moshi.JsonClass
import retrofit2.HttpException
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class SponsorSegmentDto(
    val segment: List<Float>? = null,
    val UUID: String? = null,
    val category: String? = null,
    val actionType: String? = null
)

interface SponsorBlockApiService {
    @GET("api/skipSegments")
    suspend fun getSkipSegments(
        @Query("videoID") videoId: String,
        @Query("categories") categoriesJson: String = """["sponsor","selfpromo","interaction","intro","outro","preview","filler"]"""
    ): List<SponsorSegmentDto>
}

class SponsorBlockRepository(
    private val api: SponsorBlockApiService
) {
    suspend fun fetchSegments(videoId: String): List<SponsorSegment> {
        return try {
            api.getSkipSegments(videoId).mapNotNull { dto ->
                val bounds = dto.segment ?: return@mapNotNull null
                val category = dto.category?.let { SponsorCategory.fromApiKey(it) } ?: return@mapNotNull null
                if (bounds.size < 2 || bounds[1] <= bounds[0]) return@mapNotNull null
                SponsorSegment(
                    uuid = dto.UUID ?: "${category.apiKey}_${bounds[0]}",
                    category = category,
                    startSec = bounds[0],
                    endSec = bounds[1]
                )
            }.sortedBy { it.startSec }
        } catch (e: HttpException) {
            // SponsorBlock returns 404 when no segments exist for a video.
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}

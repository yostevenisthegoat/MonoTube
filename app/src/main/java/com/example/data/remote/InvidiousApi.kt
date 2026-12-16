package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class InvidiousThumbnailDto(
    val quality: String? = null,
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousAuthorThumbnailDto(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousVideoDto(
    val type: String? = null,
    val videoId: String? = null,
    val title: String? = null,
    val author: String? = null,
    val authorId: String? = null,
    val authorUrl: String? = null,
    val videoThumbnails: List<InvidiousThumbnailDto>? = null,
    val authorThumbnails: List<InvidiousAuthorThumbnailDto>? = null,
    val lengthSeconds: Long? = null,
    val viewCount: Long? = null,
    val publishedText: String? = null,
    val published: Long? = null,
    val liveNow: Boolean? = null,
    val isShort: Boolean? = null,
    val description: String? = null,
    // Search channel fields
    val subCount: Long? = null,
    val videoCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousFormatStreamDto(
    val url: String? = null,
    val itag: String? = null,
    val type: String? = null,
    val quality: String? = null,
    val qualityLabel: String? = null,
    val resolution: String? = null,
    val container: String? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousAdaptiveFormatDto(
    val url: String? = null,
    val type: String? = null,
    val qualityLabel: String? = null,
    val resolution: String? = null,
    val audioQuality: String? = null,
    val container: String? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousVideoDetailDto(
    val videoId: String? = null,
    val title: String? = null,
    val description: String? = null,
    val author: String? = null,
    val authorId: String? = null,
    val authorThumbnails: List<InvidiousAuthorThumbnailDto>? = null,
    val subCountText: String? = null,
    val videoThumbnails: List<InvidiousThumbnailDto>? = null,
    val lengthSeconds: Long? = null,
    val viewCount: Long? = null,
    val likeCount: Long? = null,
    val publishedText: String? = null,
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val formatStreams: List<InvidiousFormatStreamDto>? = null,
    val adaptiveFormats: List<InvidiousAdaptiveFormatDto>? = null,
    val recommendedVideos: List<InvidiousVideoDto>? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousChannelDto(
    val author: String? = null,
    val authorId: String? = null,
    val description: String? = null,
    val subCount: Long? = null,
    val authorThumbnails: List<InvidiousAuthorThumbnailDto>? = null,
    val authorBanners: List<InvidiousAuthorThumbnailDto>? = null,
    val latestVideos: List<InvidiousVideoDto>? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousChannelVideosDto(
    val videos: List<InvidiousVideoDto>? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousCommentDto(
    val commentId: String? = null,
    val author: String? = null,
    val authorThumbnails: List<InvidiousAuthorThumbnailDto>? = null,
    val content: String? = null,
    val publishedText: String? = null,
    val likeCount: Long? = null,
    val isPinned: Boolean? = null,
    val creatorHeart: Any? = null,
    val replies: InvidiousCommentRepliesDto? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousCommentRepliesDto(
    val replyCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousCommentsResponseDto(
    val comments: List<InvidiousCommentDto>? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousSuggestionsDto(
    val suggestions: List<String>? = null
)

interface InvidiousApiService {
    @GET
    suspend fun getTrending(
        @Url url: String,
        @Query("type") type: String? = null,
        @Query("region") region: String = "US"
    ): List<InvidiousVideoDto>

    @GET
    suspend fun search(
        @Url url: String,
        @Query("q") query: String,
        @Query("type") type: String = "all",
        @Query("region") region: String = "US"
    ): List<InvidiousVideoDto>

    @GET
    suspend fun getSuggestions(
        @Url url: String,
        @Query("q") query: String
    ): InvidiousSuggestionsDto

    @GET
    suspend fun getVideoDetail(
        @Url url: String,
        @Query("local") local: Boolean = true
    ): InvidiousVideoDetailDto

    @GET
    suspend fun getChannel(@Url url: String): InvidiousChannelDto

    @GET
    suspend fun getChannelVideos(@Url url: String): InvidiousChannelVideosDto

    @GET
    suspend fun getComments(@Url url: String): InvidiousCommentsResponseDto

    @GET
    suspend fun pingStats(@Url url: String): Map<String, Any?>
}

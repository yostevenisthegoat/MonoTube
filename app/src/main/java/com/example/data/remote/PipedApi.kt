package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class PipedItemDto(
    val type: String? = null,
    val url: String? = null,
    val title: String? = null,
    val name: String? = null,
    val thumbnail: String? = null,
    val uploaderName: String? = null,
    val uploaderUrl: String? = null,
    val uploaderAvatar: String? = null,
    val uploadedDate: String? = null,
    val uploaded: Long? = null,
    val duration: Long? = null,
    val views: Long? = null,
    val subscribers: Long? = null,
    val videos: Int? = null,
    val description: String? = null,
    val isShort: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class PipedSearchResponseDto(
    val items: List<PipedItemDto>? = null,
    val nextpage: String? = null
)

@JsonClass(generateAdapter = true)
data class PipedStreamEntryDto(
    val url: String? = null,
    val format: String? = null,
    val quality: String? = null,
    val mimeType: String? = null,
    val height: Int? = null,
    val videoOnly: Boolean? = null,
    val bitrate: Int? = null
)

@JsonClass(generateAdapter = true)
data class PipedStreamsResponseDto(
    val title: String? = null,
    val description: String? = null,
    val uploadDate: String? = null,
    val uploader: String? = null,
    val uploaderUrl: String? = null,
    val uploaderAvatar: String? = null,
    val uploaderSubscriberCount: Long? = null,
    val thumbnailUrl: String? = null,
    val hls: String? = null,
    val dash: String? = null,
    val duration: Long? = null,
    val views: Long? = null,
    val likes: Long? = null,
    val videoStreams: List<PipedStreamEntryDto>? = null,
    val audioStreams: List<PipedStreamEntryDto>? = null,
    val relatedStreams: List<PipedItemDto>? = null
)

@JsonClass(generateAdapter = true)
data class PipedChannelResponseDto(
    val id: String? = null,
    val name: String? = null,
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val description: String? = null,
    val subscriberCount: Long? = null,
    val relatedStreams: List<PipedItemDto>? = null
)

@JsonClass(generateAdapter = true)
data class PipedCommentDto(
    val commentId: String? = null,
    val author: String? = null,
    val thumbnail: String? = null,
    val commentText: String? = null,
    val commentedTime: String? = null,
    val likeCount: Long? = null,
    val pinned: Boolean? = null,
    val hearted: Boolean? = null,
    val replyCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class PipedCommentsResponseDto(
    val comments: List<PipedCommentDto>? = null
)

interface PipedApiService {
    @GET
    suspend fun getTrending(
        @Url url: String,
        @Query("region") region: String = "US"
    ): List<PipedItemDto>

    @GET
    suspend fun search(
        @Url url: String,
        @Query("q") query: String,
        @Query("filter") filter: String = "all",
        @Query("region") region: String = "US"
    ): PipedSearchResponseDto

    @GET
    suspend fun getSuggestions(
        @Url url: String,
        @Query("query") query: String
    ): List<String>

    @GET
    suspend fun getStreams(@Url url: String): PipedStreamsResponseDto

    @GET
    suspend fun getChannel(@Url url: String): PipedChannelResponseDto

    @GET
    suspend fun getComments(@Url url: String): PipedCommentsResponseDto
}

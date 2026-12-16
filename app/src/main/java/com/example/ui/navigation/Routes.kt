package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object SubsRoute

@Serializable
object ShortsRoute

@Serializable
object LibraryRoute

@Serializable
object SettingsRoute

@Serializable
object SearchRoute

@Serializable
data class ChannelRoute(val channelId: String)

@Serializable
data class PlaylistRoute(val playlistId: Long)

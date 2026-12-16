package lradio.app.screens

import lradio.app.network.PodcastMainRepository

data class EpisodePlayerModel(
    val showCoverUrl: String,
    val episode: PodcastMainRepository.Episode,
)

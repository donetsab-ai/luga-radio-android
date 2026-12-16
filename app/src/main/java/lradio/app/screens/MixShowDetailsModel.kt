package lradio.app.screens

import lradio.app.network.AirBaseScheduleRepository

/**
 * UI model for MixShow details screen.
 * time/day already converted to device local timezone.
 */
data class MixShowDetailsModel(
    val entry: AirBaseScheduleRepository.MixShowEntry,
    val localDay: String,
    val localTime: String,
)

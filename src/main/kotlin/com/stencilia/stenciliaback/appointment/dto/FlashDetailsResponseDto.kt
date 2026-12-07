package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.FlashAppointment

/** What only a flash request has: its copy of the flash, and the client's precisions. */
data class FlashDetailsResponseDto(
    val imageUrl: String,
    val caption: String,
    val precisions: String?,
) {
    constructor(appointment: FlashAppointment, imageUrl: String) : this(
        imageUrl = imageUrl,
        caption = appointment.caption,
        precisions = appointment.precisions,
    )
}

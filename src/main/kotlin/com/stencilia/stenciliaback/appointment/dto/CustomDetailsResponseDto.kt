package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.CustomAppointment

/** What only a custom request has. */
data class CustomDetailsResponseDto(
    val description: String,
) {
    constructor(appointment: CustomAppointment) : this(description = appointment.description)
}

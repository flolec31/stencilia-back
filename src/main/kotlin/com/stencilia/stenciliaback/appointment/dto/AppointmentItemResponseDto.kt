package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.TattooStyle
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

data class AppointmentItemResponseDto(
    val id: UUID,
    val description: String?,
    val firstName: String,
    val lastName: String,
    val tattooPlacement: String,
    val style: TattooStyle?,
    val receivedAt: LocalDate,
    val new: Boolean,
    val archived: Boolean,
    val unreadMessages: Boolean
) {
    constructor(appointment: Appointment, unreadMessages: Boolean) : this(
        id = appointment.id,
        description = appointment.tattooDescription,
        firstName = appointment.client.firstName,
        lastName = appointment.client.lastName,
        tattooPlacement = appointment.tattooPlacement,
        style = appointment.style,
        receivedAt = LocalDate.ofInstant(appointment.verifiedAt, ZoneId.of("UTC")),
        new = appointment.new,
        archived = appointment.archived,
        unreadMessages = unreadMessages
    )
}

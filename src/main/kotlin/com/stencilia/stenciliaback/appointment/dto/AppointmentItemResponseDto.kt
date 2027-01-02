package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.AppointmentType
import com.stencilia.stenciliaback.common.TattooStyle
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

data class AppointmentItemResponseDto(
    val id: UUID,
    val type: AppointmentType,
    val title: String,
    val firstName: String,
    val lastName: String,
    val tattooPlacement: String,
    val firstTattoo: Boolean,
    val coverUp: Boolean,
    val color: Boolean,
    val style: TattooStyle,
    val receivedAt: LocalDate,
    val new: Boolean,
    val archived: Boolean,
    val unreadMessages: Boolean
) {
    constructor(appointment: Appointment, unreadMessages: Boolean) : this(
        id = appointment.id,
        type = appointment.getType(),
        title = appointment.getTitle(),
        firstName = appointment.client.firstName,
        lastName = appointment.client.lastName,
        tattooPlacement = appointment.tattoo.placement,
        firstTattoo = appointment.tattoo.firstTattoo,
        coverUp = appointment.tattoo.coverUp,
        color = appointment.tattoo.color,
        style = appointment.tattoo.style,
        receivedAt = LocalDate.ofInstant(appointment.verifiedAt, ZoneId.of("UTC")),
        new = appointment.new,
        archived = appointment.archived,
        unreadMessages = unreadMessages
    )
}

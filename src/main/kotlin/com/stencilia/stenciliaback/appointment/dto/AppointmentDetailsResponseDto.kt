package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.AppointmentType
import com.stencilia.stenciliaback.common.TattooStyle
import java.time.LocalDate
import java.time.ZoneId
import java.util.*

data class AppointmentDetailsResponseDto(
    val id: UUID,
    val type: AppointmentType,
    val tattooPlacement: String,
    val tattooSize: String,
    val firstTattoo: Boolean,
    val coverUp: Boolean,
    val color: Boolean,
    val style: TattooStyle,
    val receivedAt: LocalDate,
    val references: List<ReferenceDetailsResponseDto>,
    /** Filled when [type] is CUSTOM, null otherwise. */
    val custom: CustomDetailsResponseDto?,
    /** Filled when [type] is FLASH, null otherwise. */
    val flash: FlashDetailsResponseDto?,
    val clientName: String,
    val new: Boolean,
    val archived: Boolean,
    val unreadMessages: Boolean
) {
    constructor(
        appointment: Appointment,
        references: List<ReferenceDetailsResponseDto>,
        custom: CustomDetailsResponseDto?,
        flash: FlashDetailsResponseDto?,
        unreadMessages: Boolean
    ) : this(
        id = appointment.id,
        type = appointment.getType(),
        tattooPlacement = appointment.tattoo.placement,
        tattooSize = appointment.tattoo.size,
        firstTattoo = appointment.tattoo.firstTattoo,
        coverUp = appointment.tattoo.coverUp,
        color = appointment.tattoo.color,
        style = appointment.tattoo.style,
        receivedAt = LocalDate.ofInstant(appointment.verifiedAt, ZoneId.of("UTC")),
        references = references,
        custom = custom,
        flash = flash,
        clientName = appointment.client.getFullName(),
        new = appointment.new,
        archived = appointment.archived,
        unreadMessages = unreadMessages
    )
}

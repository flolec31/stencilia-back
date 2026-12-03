package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.FlashAppointment
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import com.stencilia.stenciliaback.flash.model.FlashCopy
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import java.util.UUID

data class FlashAppointmentRequestDto(
    @field:Valid val common: AppointmentCommonRequestDto,
    val flashId: UUID,
    @field:Size(max = 2000) val precisions: String? = null,
) {
    fun toEntity(artist: TattooArtist, client: TattooClient, flash: FlashCopy) = FlashAppointment(
        artist = artist,
        client = client,
        tattoo = common.toTattooDetails(flash.style),
        imageKey = flash.imageKey,
        caption = flash.caption,
        precisions = precisions?.takeIf { it.isNotBlank() },
    )
}

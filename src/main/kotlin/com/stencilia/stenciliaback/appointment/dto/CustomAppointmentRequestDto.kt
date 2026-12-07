package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.CustomAppointment
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import com.stencilia.stenciliaback.common.TattooStyle
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CustomAppointmentRequestDto(
    @field:Valid val common: AppointmentCommonRequestDto,
    @field:NotBlank @field:Size(max = 2000) val description: String,
    val style: TattooStyle,
) {
    fun toEntity(artist: TattooArtist, client: TattooClient) = CustomAppointment(
        artist = artist,
        client = client,
        tattoo = common.toTattooDetails(style),
        description = description,
    )
}

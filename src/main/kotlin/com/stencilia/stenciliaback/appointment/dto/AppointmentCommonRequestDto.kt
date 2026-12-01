package com.stencilia.stenciliaback.appointment.dto

import com.stencilia.stenciliaback.appointment.entity.TattooDetails
import com.stencilia.stenciliaback.common.TattooStyle
import jakarta.validation.Valid
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

/** What every request asks for, custom or flash. */
data class AppointmentCommonRequestDto(
    @field:NotBlank @field:Email @field:Size(max = 254) val email: String,
    @field:NotBlank @field:Size(max = 100) val firstName: String,
    @field:NotBlank @field:Size(max = 100) val lastName: String,
    @field:NotBlank @field:Size(max = 255) val placement: String,
    @field:NotBlank @field:Size(max = 255) val size: String,
    val firstTattoo: Boolean,
    val coverUp: Boolean,
    val color: Boolean,
    @field:Valid @field:Size(max = 10) val references: List<ReferenceRequestDto> = emptyList(),
) {

    @Suppress("unused")
    @AssertTrue(message = "If the tattoo is a cover, a photo is needed")
    fun isAtLeastOneReferenceIfCover(): Boolean = !coverUp || references.isNotEmpty()

    fun toTattooDetails(style: TattooStyle) = TattooDetails(
        placement = placement,
        size = size,
        firstTattoo = firstTattoo,
        coverUp = coverUp,
        color = color,
        style = style,
    )
}

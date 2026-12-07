package com.stencilia.stenciliaback.flash.dto

import com.stencilia.stenciliaback.common.TattooStyle
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class FlashUpdateRequestDto(
    @field:Size(max = 255)
    @field:Pattern(regexp = ".*\\S.*", flags = [Pattern.Flag.DOTALL], message = "must not be blank")
    val caption: String? = null,
    val style: TattooStyle? = null,
) {
    @Suppress("unused")
    @AssertTrue(message = "At least one field must be provided")
    fun isAtLeastOneFieldPresent(): Boolean = caption != null || style != null
}

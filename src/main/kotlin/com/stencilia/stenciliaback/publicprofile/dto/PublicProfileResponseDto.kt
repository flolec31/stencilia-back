package com.stencilia.stenciliaback.publicprofile.dto

import com.stencilia.stenciliaback.artist.dto.ProfileResponseDto
import com.stencilia.stenciliaback.flash.dto.FlashResponseDto

data class PublicProfileResponseDto(
    val profile: ProfileResponseDto,
    val flashes: List<FlashResponseDto>,
)

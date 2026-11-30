package com.stencilia.stenciliaback.publicprofile.service

import com.stencilia.stenciliaback.publicprofile.dto.PublicProfileResponseDto

interface PublicProfileService {
    /** Returns the public page of the artist and counts a visit. */
    fun getPublicProfile(slug: String): PublicProfileResponseDto
}

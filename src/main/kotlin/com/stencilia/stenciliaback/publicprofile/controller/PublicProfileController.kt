package com.stencilia.stenciliaback.publicprofile.controller

import com.stencilia.stenciliaback.publicprofile.dto.PublicProfileResponseDto
import com.stencilia.stenciliaback.publicprofile.service.PublicProfileService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/artists")
class PublicProfileController(
    private val publicProfileService: PublicProfileService,
) {

    @GetMapping("/{slug}")
    fun getPublicProfile(@PathVariable slug: String): PublicProfileResponseDto =
        publicProfileService.getPublicProfile(slug)
}

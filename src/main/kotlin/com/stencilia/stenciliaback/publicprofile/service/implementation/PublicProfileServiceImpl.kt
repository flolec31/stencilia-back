package com.stencilia.stenciliaback.publicprofile.service.implementation

import com.stencilia.stenciliaback.artist.service.TattooArtistService
import com.stencilia.stenciliaback.flash.service.FlashService
import com.stencilia.stenciliaback.metrics.service.PageVisitService
import com.stencilia.stenciliaback.publicprofile.dto.PublicProfileResponseDto
import com.stencilia.stenciliaback.publicprofile.service.PublicProfileService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class PublicProfileServiceImpl(
    private val tattooArtistService: TattooArtistService,
    private val flashService: FlashService,
    private val pageVisitService: PageVisitService,
) : PublicProfileService {

    override fun getPublicProfile(slug: String): PublicProfileResponseDto {
        val artist = tattooArtistService.findActivatedBySlug(slug)
        // A failing visit count must not break the public page load.
        runCatching { pageVisitService.recordVisit(artist.id) }
        return PublicProfileResponseDto(
            profile = tattooArtistService.getProfile(artist.id),
            flashes = flashService.getFlashes(artist.id),
        )
    }
}

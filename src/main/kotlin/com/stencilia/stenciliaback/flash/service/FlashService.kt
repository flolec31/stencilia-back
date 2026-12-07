package com.stencilia.stenciliaback.flash.service

import com.stencilia.stenciliaback.common.TattooStyle
import com.stencilia.stenciliaback.flash.dto.FlashResponseDto
import com.stencilia.stenciliaback.flash.model.FlashCopy
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

interface FlashService {
    fun getFlashes(artistId: UUID): List<FlashResponseDto>
    fun create(artistId: UUID, image: MultipartFile, caption: String, style: TattooStyle): FlashResponseDto
    /** A null [caption] or [style] keeps the current one. */
    fun update(artistId: UUID, flashId: UUID, caption: String?, style: TattooStyle?): FlashResponseDto
    fun delete(artistId: UUID, flashId: UUID)
    fun reorder(artistId: UUID, flashIds: List<UUID>)

    /** Copies a flash, image included, so that a request keeps it whatever the artist does to the flash later. */
    fun copyForRequest(artistId: UUID, flashId: UUID): FlashCopy

    companion object {
        const val MAX_FLASHES = 50
    }
}

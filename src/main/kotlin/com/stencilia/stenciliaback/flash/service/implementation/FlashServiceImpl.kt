package com.stencilia.stenciliaback.flash.service.implementation

import com.stencilia.stenciliaback.artist.service.TattooArtistService
import com.stencilia.stenciliaback.common.TattooStyle
import com.stencilia.stenciliaback.flash.dto.FlashResponseDto
import com.stencilia.stenciliaback.flash.entity.Flash
import com.stencilia.stenciliaback.flash.exception.*
import com.stencilia.stenciliaback.flash.model.FlashCopy
import com.stencilia.stenciliaback.flash.repository.FlashRepository
import com.stencilia.stenciliaback.flash.service.FlashService
import com.stencilia.stenciliaback.flash.service.FlashService.Companion.MAX_FLASHES
import com.stencilia.stenciliaback.storage.exception.ImageUploadFailedException
import com.stencilia.stenciliaback.storage.exception.StoredObjectNotFoundException
import com.stencilia.stenciliaback.storage.service.ImageUploadService
import com.stencilia.stenciliaback.storage.service.StorageService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

@Service
@Transactional(readOnly = true)
class FlashServiceImpl(
    private val tattooArtistService: TattooArtistService,
    private val flashRepository: FlashRepository,
    private val imageUploadService: ImageUploadService,
    private val storageService: StorageService,
) : FlashService {

    override fun getFlashes(artistId: UUID): List<FlashResponseDto> =
        flashRepository.findByArtistIdOrderByPositionAsc(artistId)
            .map { FlashResponseDto(it, storageService.getSignedUrl(it.imageKey)) }

    @Transactional
    override fun create(artistId: UUID, image: MultipartFile, caption: String, style: TattooStyle): FlashResponseDto {
        val artist = tattooArtistService.findById(artistId)
        val flashes = flashRepository.findByArtistIdOrderByPositionAsc(artistId)
        if (flashes.size >= MAX_FLASHES) throw FlashLimitReachedException()
        val upload = imageUploadService.uploadFlashImage(artistId, image)
        val flash = flashRepository.save(
            Flash(
                artist = artist,
                imageKey = upload.key,
                caption = caption.trim(),
                style = style,
                // One below the lowest position puts it first without renumbering; gaps and negatives
                // are harmless since positions only sort, and the next reorder rewrites them to 0..n-1.
                position = (flashes.firstOrNull()?.position ?: 1) - 1,
            )
        )
        return FlashResponseDto(flash, upload.url)
    }

    @Transactional
    override fun update(artistId: UUID, flashId: UUID, caption: String?, style: TattooStyle?): FlashResponseDto {
        val flash = findOwnedFlash(artistId, flashId)
        caption?.let { flash.caption = it.trim() }
        style?.let { flash.style = it }
        return FlashResponseDto(flash, storageService.getSignedUrl(flash.imageKey))
    }

    @Transactional
    override fun delete(artistId: UUID, flashId: UUID) {
        val flash = findOwnedFlash(artistId, flashId)
        flashRepository.delete(flash)
        storageService.delete(flash.imageKey)
    }

    @Transactional
    override fun reorder(artistId: UUID, flashIds: List<UUID>) {
        val flashes = flashRepository.findByArtistIdOrderByPositionAsc(artistId)
        val byId = flashes.associateBy { it.id }
        if (flashIds.size != flashes.size || flashIds.toSet() != byId.keys) throw InvalidFlashOrderException()
        flashIds.forEachIndexed { index, id -> byId.getValue(id).position = index }
    }

    override fun copyForRequest(artistId: UUID, flashId: UUID): FlashCopy {
        val flash = findOwnedFlash(artistId, flashId)
        val copyKey = "appointment-flashes/$artistId/${UUID.randomUUID()}"
        try {
            storageService.copy(flash.imageKey, copyKey)
        } catch (_: StoredObjectNotFoundException) {
            // The artist removed the flash in the meantime.
            throw FlashNotFoundException()
        } catch (e: Exception) {
            throw ImageUploadFailedException(e)
        }
        return FlashCopy(copyKey, flash.caption, flash.style)
    }

    private fun findOwnedFlash(artistId: UUID, flashId: UUID): Flash =
        flashRepository.findByIdAndArtistId(flashId, artistId) ?: throw FlashNotFoundException()
}

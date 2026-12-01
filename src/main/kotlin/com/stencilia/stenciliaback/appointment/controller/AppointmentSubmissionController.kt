package com.stencilia.stenciliaback.appointment.controller

import com.stencilia.stenciliaback.appointment.dto.CustomAppointmentRequestDto
import com.stencilia.stenciliaback.appointment.dto.FlashAppointmentRequestDto
import com.stencilia.stenciliaback.appointment.dto.AppointmentLinksRequestDto
import com.stencilia.stenciliaback.appointment.service.AppointmentSubmissionService
import com.stencilia.stenciliaback.storage.dto.ImageUploadResponseDto
import jakarta.validation.Valid
import jakarta.validation.constraints.Pattern
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile
import java.util.*

@RestController
@RequestMapping("/appointment")
@Validated
class AppointmentSubmissionController(
    private val appointmentSubmissionService: AppointmentSubmissionService
) {

    @PostMapping("/{slug}/custom")
    @ResponseStatus(HttpStatus.CREATED)
    fun submitCustomRequest(
        @PathVariable @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$") slug: String,
        @Valid @RequestBody request: CustomAppointmentRequestDto
    ) = appointmentSubmissionService.submitCustomRequest(slug, request)

    @PostMapping("/{slug}/flash")
    @ResponseStatus(HttpStatus.CREATED)
    fun submitFlashRequest(
        @PathVariable @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$") slug: String,
        @Valid @RequestBody request: FlashAppointmentRequestDto
    ) = appointmentSubmissionService.submitFlashRequest(slug, request)

    @PostMapping("/{slug}/reference", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    fun uploadReference(
        @PathVariable @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$") slug: String,
        @RequestParam("image") photo: MultipartFile
    ): ImageUploadResponseDto = appointmentSubmissionService.uploadReference(slug, photo)

    @GetMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun verify(@RequestParam appointmentId: UUID) =
        appointmentSubmissionService.verify(appointmentId)

    @PostMapping("/{slug}/links")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun requestLinks(
        @PathVariable @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$") slug: String,
        @Valid @RequestBody request: AppointmentLinksRequestDto
    ) = appointmentSubmissionService.requestLinks(slug, request.email)
}

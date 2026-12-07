package com.stencilia.stenciliaback.appointment.service

import com.stencilia.stenciliaback.appointment.dto.CustomAppointmentRequestDto
import com.stencilia.stenciliaback.appointment.dto.FlashAppointmentRequestDto
import com.stencilia.stenciliaback.storage.dto.ImageUploadResponseDto
import org.springframework.web.multipart.MultipartFile
import java.util.*

interface AppointmentSubmissionService {
    fun submitCustomRequest(slug: String, request: CustomAppointmentRequestDto)
    fun submitFlashRequest(slug: String, request: FlashAppointmentRequestDto)
    fun uploadReference(slug: String, photo: MultipartFile): ImageUploadResponseDto
    fun verify(appointmentId: UUID)
    fun requestLinks(slug: String, email: String)
}

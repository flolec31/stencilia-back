package com.stencilia.stenciliaback.appointment.service.implementation

import com.stencilia.stenciliaback.appointment.dto.AppointmentDetailsResponseDto
import com.stencilia.stenciliaback.appointment.dto.CustomDetailsResponseDto
import com.stencilia.stenciliaback.appointment.dto.FlashDetailsResponseDto
import com.stencilia.stenciliaback.appointment.dto.AppointmentItemResponseDto
import com.stencilia.stenciliaback.appointment.dto.ReferenceDetailsResponseDto
import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.CustomAppointment
import com.stencilia.stenciliaback.appointment.entity.FlashAppointment
import com.stencilia.stenciliaback.appointment.exception.AppointmentAlreadyNewException
import com.stencilia.stenciliaback.appointment.exception.AppointmentArchiveStateException
import com.stencilia.stenciliaback.appointment.exception.CannotMarkArchivedAppointmentAsNewException
import com.stencilia.stenciliaback.appointment.repository.AppointmentRepository
import com.stencilia.stenciliaback.appointment.repository.ReferenceRepository
import com.stencilia.stenciliaback.appointment.service.AppointmentAccessService
import com.stencilia.stenciliaback.appointment.service.AppointmentManagementService
import com.stencilia.stenciliaback.discussion.entity.MessageSender
import com.stencilia.stenciliaback.discussion.repository.MessageRepository
import com.stencilia.stenciliaback.storage.service.StorageService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Service
@Transactional(readOnly = true)
class AppointmentManagementServiceImpl(
    private val storageService: StorageService,
    private val appointmentRepository: AppointmentRepository,
    private val referenceRepository: ReferenceRepository,
    private val appointmentAccessService: AppointmentAccessService,
    private val messageRepository: MessageRepository,
) : AppointmentManagementService {

    private companion object {
        const val PAGE_SIZE = 20
    }

    override fun getInbox(artistId: UUID, new: Boolean, unread: Boolean, page: Int): Page<AppointmentItemResponseDto> =
        mapWithUnreadFlag(
            appointmentRepository.findInbox(
                artistId = artistId,
                filterNew = new,
                filterUnread = unread,
                clientSender = MessageSender.CLIENT,
                pageable = PageRequest.of(page, PAGE_SIZE)
            )
        )

    override fun getArchive(artistId: UUID, page: Int): Page<AppointmentItemResponseDto> =
        mapWithUnreadFlag(
            appointmentRepository.findByArtistIdAndVerifiedAtNotNullAndArchivedTrueOrderByVerifiedAtDescIdAsc(
                artistId,
                PageRequest.of(page, PAGE_SIZE)
            )
        )

    /* Maps a page of appointments to item DTOs, flagging those with an unread client message
       via a single batched lookup over the page ids. */
    private fun mapWithUnreadFlag(page: Page<Appointment>): Page<AppointmentItemResponseDto> {
        val ids = page.content.map { it.id }
        val unreadIds =
            if (ids.isEmpty()) emptySet()
            else messageRepository.findAppointmentIdsWithUnreadFrom(ids, MessageSender.CLIENT)
        return page.map { AppointmentItemResponseDto(it, unreadMessages = it.id in unreadIds) }
    }

    @Transactional
    override fun getAppointmentDetails(
        artistId: UUID,
        appointmentId: UUID
    ): AppointmentDetailsResponseDto {
        val appointment = appointmentAccessService.findOwnedAppointment(artistId, appointmentId)

        if (appointment.new) {
            appointment.new = false
            appointmentRepository.save(appointment)
        }

        return toDetailsResponse(appointment)
    }

    @Transactional
    override fun archiveAppointment(artistId: UUID, appointmentId: UUID) =
        setArchived(artistId, appointmentId, archived = true)

    @Transactional
    override fun unarchiveAppointment(artistId: UUID, appointmentId: UUID) =
        setArchived(artistId, appointmentId, archived = false)

    @Transactional
    override fun markAppointmentAsNew(artistId: UUID, appointmentId: UUID) {
        val appointment = appointmentAccessService.findOwnedAppointment(artistId, appointmentId)
        if (appointment.archived) throw CannotMarkArchivedAppointmentAsNewException()
        if (appointment.new) throw AppointmentAlreadyNewException()

        appointment.new = true
        appointmentRepository.save(appointment)
    }

    private fun setArchived(artistId: UUID, appointmentId: UUID, archived: Boolean) {
        val appointment = appointmentAccessService.findOwnedAppointment(artistId, appointmentId)
        if (appointment.archived == archived) throw AppointmentArchiveStateException(archived)

        appointment.archived = archived
        appointmentRepository.save(appointment)
    }

    private fun toDetailsResponse(appointment: Appointment): AppointmentDetailsResponseDto {
        val references = referenceRepository.findByAppointmentId(appointment.id)
        val referencesDto = references.map {
            val url = storageService.getSignedUrl(it.key)
            ReferenceDetailsResponseDto(it, url)
        }
        val unreadMessages =
            messageRepository.existsByAppointmentIdAndSenderAndReadAtIsNull(appointment.id, MessageSender.CLIENT)
        return AppointmentDetailsResponseDto(
            appointment,
            referencesDto,
            toCustomDetails(appointment),
            toFlashDetails(appointment),
            unreadMessages,
        )
    }

    private fun toCustomDetails(appointment: Appointment): CustomDetailsResponseDto? =
        (appointment as? CustomAppointment)?.let { CustomDetailsResponseDto(it) }

    private fun toFlashDetails(appointment: Appointment): FlashDetailsResponseDto? =
        (appointment as? FlashAppointment)?.let { FlashDetailsResponseDto(it, storageService.getSignedUrl(it.imageKey)) }
}

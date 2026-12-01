package com.stencilia.stenciliaback.discussion

import com.stencilia.stenciliaback.appointment.AbstractAppointmentIntegrationTest
import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.CustomAppointment
import com.stencilia.stenciliaback.appointment.entity.TattooDetails
import com.stencilia.stenciliaback.common.TattooStyle
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import com.stencilia.stenciliaback.discussion.entity.Message
import com.stencilia.stenciliaback.discussion.entity.MessageSender
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class MessageRepositoryTest : AbstractAppointmentIntegrationTest() {

    private fun saveAppointment(artist: TattooArtist): Appointment {
        val client = tattooClientRepository.save(TattooClient(email = "c-${java.util.UUID.randomUUID()}@test.com", firstName = "Jane", lastName = "Doe"))
        return appointmentRepository.save(
            CustomAppointment(
                artist = artist,
                client = client,
                tattoo = TattooDetails(
                    placement = "arm",
                    size = "10x10cm",
                    firstTattoo = false,
                    coverUp = false,
                    color = false,
                    style = TattooStyle.REALISM,
                ),
                description = "desc",
            ).apply {
                this.verifiedAt = Instant.now()
            }
        )
    }

    @Test
    fun `findByAppointmentIdOrderBySentAtAsc returns messages oldest first`() {
        val artist = createActivatedArtist()
        val appointment = saveAppointment(artist)
        val now = Instant.now()
        messageRepository.save(Message(appointment = appointment, sender = MessageSender.ARTIST, content = "second", sentAt = now))
        messageRepository.save(Message(appointment = appointment, sender = MessageSender.ARTIST, content = "first", sentAt = now.minus(1, ChronoUnit.HOURS)))

        val result = messageRepository.findByAppointmentIdOrderBySentAtAsc(appointment.id)

        assertThat(result).extracting<String> { it.content }.containsExactly("first", "second")
        assertThat(result[0].sender).isEqualTo(MessageSender.ARTIST)
        assertThat(result[0].readAt).isNull()
    }

    @Test
    fun `findByAppointmentIdOrderBySentAtAsc returns empty list for appointment with no messages`() {
        val artist = createActivatedArtist()
        val appointment = saveAppointment(artist)

        assertThat(messageRepository.findByAppointmentIdOrderBySentAtAsc(appointment.id)).isEmpty()
    }

    @Test
    fun `findAppointmentIdsWithUnreadFrom returns only appointments with an unread message from the given sender`() {
        val artist = createActivatedArtist()
        val withUnreadClient = saveAppointment(artist)
        val onlyReadClient = saveAppointment(artist)
        val onlyArtist = saveAppointment(artist)

        messageRepository.save(Message(appointment = withUnreadClient, sender = MessageSender.CLIENT, content = "hi"))
        messageRepository.save(Message(appointment = onlyReadClient, sender = MessageSender.CLIENT, content = "seen", readAt = Instant.now()))
        messageRepository.save(Message(appointment = onlyArtist, sender = MessageSender.ARTIST, content = "reply"))

        val ids = listOf(withUnreadClient.id, onlyReadClient.id, onlyArtist.id)
        val result = messageRepository.findAppointmentIdsWithUnreadFrom(ids, MessageSender.CLIENT)

        assertThat(result).containsExactly(withUnreadClient.id)
    }

    @Test
    fun `findAppointmentIdsWithUnreadFrom returns empty for empty input`() {
        assertThat(messageRepository.findAppointmentIdsWithUnreadFrom(emptyList(), MessageSender.CLIENT)).isEmpty()
    }
}

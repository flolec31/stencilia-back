package com.stencilia.stenciliaback.appointment

import com.stencilia.stenciliaback.AbstractIntegrationTest
import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.appointment.entity.CustomAppointment
import com.stencilia.stenciliaback.appointment.entity.TattooDetails
import com.stencilia.stenciliaback.common.TattooStyle
import com.stencilia.stenciliaback.appointment.repository.AppointmentRepository
import com.stencilia.stenciliaback.appointment.repository.ReferenceRepository
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.artist.repository.TattooArtistRepository
import com.stencilia.stenciliaback.client.entity.TattooClient
import com.stencilia.stenciliaback.client.repository.TattooClientRepository
import com.stencilia.stenciliaback.discussion.repository.MessageRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.util.*

abstract class AbstractAppointmentIntegrationTest : AbstractIntegrationTest() {

    @Autowired lateinit var artistRepository: TattooArtistRepository
    @Autowired lateinit var appointmentRepository: AppointmentRepository
    @Autowired lateinit var tattooClientRepository: TattooClientRepository
    @Autowired lateinit var referenceRepository: ReferenceRepository
    @Autowired lateinit var messageRepository: MessageRepository

    @BeforeEach
    @AfterEach
    fun cleanupAppointments() {
        messageRepository.deleteAll()
        referenceRepository.deleteAll()
        appointmentRepository.deleteAll()
        tattooClientRepository.deleteAll()
        artistRepository.deleteAll()
    }

    protected fun createActivatedArtist(slug: String = "test-artist"): TattooArtist =
        artistRepository.save(
            TattooArtist(
                id = UUID.randomUUID(),
                email = "$slug@test.com",
                password = "hashed",
                artistName = "Test Artist",
                slug = slug,
                city = "Test City",
                countryCode = "FR",
                registeredAt = Instant.now(),
                activatedAt = Instant.now(),
            )
        )

    protected fun createClient(email: String = "client@test.com"): TattooClient =
        tattooClientRepository.save(TattooClient(email = email, firstName = "Jane", lastName = "Doe"))

    protected fun createAppointment(
        artist: TattooArtist,
        client: TattooClient,
        verifiedAt: Instant? = Instant.now(),
        archived: Boolean = false,
        description: String = "A beautiful dragon tattoo",
        submittedAt: Instant = Instant.now(),
    ): Appointment =
        appointmentRepository.save(
            CustomAppointment(
                artist = artist,
                client = client,
                tattoo = TattooDetails(
                    placement = "forearm",
                    size = "10x10cm",
                    firstTattoo = false,
                    coverUp = false,
                    color = false,
                    style = TattooStyle.REALISM,
                ),
                description = description,
            ).apply {
                this.submittedAt = submittedAt
                this.verifiedAt = verifiedAt
                this.archived = archived
            }
        )

    /* Builds a submission body: everything but the [projectFields] goes in the nested `common` object. */
    protected fun requestBody(fields: Map<String, Any?>, vararg projectFields: String): Map<String, Any?> =
        fields.filterKeys { it in projectFields } + ("common" to fields.filterKeys { it !in projectFields })
}

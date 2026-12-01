package com.stencilia.stenciliaback.appointment

import com.stencilia.stenciliaback.alert.entity.TestAccount
import com.stencilia.stenciliaback.alert.repository.TestAccountRepository
import com.stencilia.stenciliaback.alert.service.AdminAlertService
import com.stencilia.stenciliaback.appointment.entity.CustomAppointment
import com.stencilia.stenciliaback.common.TattooStyle
import com.stencilia.stenciliaback.email.service.EmailService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.*

class AppointmentSubmissionIntegrationTest : AbstractAppointmentIntegrationTest() {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper

    @MockitoBean lateinit var emailService: EmailService
    @MockitoBean lateinit var adminAlertService: AdminAlertService

    @Autowired lateinit var testAccountRepository: TestAccountRepository

    @BeforeEach
    @AfterEach
    fun cleanupTestAccounts() {
        testAccountRepository.deleteAll()
    }

    private fun validFormBody(coverUp: Boolean = false, references: List<Map<String, Any?>> = emptyList()) =
        mapOf(
            "email" to "client@test.com",
            "firstName" to "Jane",
            "lastName" to "Doe",
            "description" to "A beautiful dragon tattoo on my forearm",
            "placement" to "forearm",
            "size" to "10x10cm",
            "firstTattoo" to false,
            "coverUp" to coverUp,
            "color" to true,
            "style" to "REALISM",
            "references" to references
        )

    private fun customBody(fields: Map<String, Any?>) = requestBody(fields, "description", "style")

    // --- POST /appointment/{slug}/custom ---

    @Test
    fun `submit appointment form saves form and client and sends verification email`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        ).andExpect(status().isCreated)

        val form = appointmentRepository.findAll().single()
        assertThat(form.artist.id).isEqualTo(artist.id)
        assertThat(form).isInstanceOf(CustomAppointment::class.java)
        assertThat((form as CustomAppointment).description).isEqualTo("A beautiful dragon tattoo on my forearm")
        assertThat(form.tattoo.placement).isEqualTo("forearm")
        assertThat(form.tattoo.size).isEqualTo("10x10cm")
        assertThat(form.tattoo.firstTattoo).isFalse()
        assertThat(form.tattoo.coverUp).isFalse()
        assertThat(form.tattoo.color).isTrue()
        assertThat(form.tattoo.style).isEqualTo(TattooStyle.REALISM)
        assertThat(form.submittedAt).isNotNull()
        assertThat(form.verifiedAt).isNull()

        val client = tattooClientRepository.findAll().single()
        assertThat(client.email).isEqualTo("client@test.com")
        assertThat(client.firstName).isEqualTo("Jane")
        assertThat(client.lastName).isEqualTo("Doe")

        verify(emailService).sendAppointmentVerificationEmail(argThat { id == form.id })
    }

    @Test
    fun `submit appointment form with references saves references`() {
        val artist = createActivatedArtist()
        val refs = listOf(
            mapOf("key" to "uploads/ref1.jpg", "comment" to "Like this style"),
            mapOf("key" to "uploads/ref2.jpg", "comment" to null)
        )

        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody(coverUp = true, references = refs))))
        ).andExpect(status().isCreated)

        val savedRefs = referenceRepository.findAll()
        assertThat(savedRefs).hasSize(2)
        assertThat(savedRefs.map { it.key }).containsExactlyInAnyOrder("uploads/ref1.jpg", "uploads/ref2.jpg")
        assertThat(savedRefs.first { it.key == "uploads/ref1.jpg" }.comment).isEqualTo("Like this style")
        assertThat(savedRefs.first { it.key == "uploads/ref2.jpg" }.comment).isNull()
    }

    @Test
    fun `submit from same client email twice reuses existing tattoo client`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        ).andExpect(status().isCreated)

        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        ).andExpect(status().isCreated)

        assertThat(tattooClientRepository.findAll()).hasSize(1)
        assertThat(appointmentRepository.findAll()).hasSize(2)
    }

    @Test
    fun `submit appointment form for unknown slug returns 404`() {
        mockMvc.perform(
            post("/appointment/unknown-slug/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        ).andExpect(status().isNotFound)
    }

    @Test
    fun `submit appointment form with invalid slug format returns 400`() {
        mockMvc.perform(
            post("/appointment/INVALID/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        ).andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with invalid email returns 400`() {
        createActivatedArtist()

        mockMvc.perform(
            post("/appointment/test-artist/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody() + ("email" to "not-an-email"))))
        ).andExpect(status().isBadRequest)
    }

    @Test
    fun `submit cover appointment form without references returns 400`() {
        createActivatedArtist()

        mockMvc.perform(
            post("/appointment/test-artist/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody(coverUp = true))))
        ).andExpect(status().isBadRequest)
    }

    // --- field length limits (back #78) ---

    private fun submitForm(body: Map<String, Any?>) =
        mockMvc.perform(
            post("/appointment/test-artist/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(body)))
        )

    @Test
    fun `submit appointment form with description one over the 2000 limit returns 400 and saves nothing`() {
        createActivatedArtist()

        submitForm(validFormBody().toMutableMap().apply { put("description", "a".repeat(2001)) })
            .andExpect(status().isBadRequest)

        assertThat(appointmentRepository.findAll()).isEmpty()
        assertThat(tattooClientRepository.findAll()).isEmpty()
    }

    @Test
    fun `submit appointment form with a 10000 character description returns 400`() {
        createActivatedArtist()

        submitForm(validFormBody().toMutableMap().apply { put("description", "a".repeat(10_000)) })
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with description exactly at the 2000 limit is saved in full`() {
        createActivatedArtist()
        val atLimit = "a".repeat(2000)

        submitForm(validFormBody().toMutableMap().apply { put("description", atLimit) })
            .andExpect(status().isCreated)

        assertThat((appointmentRepository.findAll().single() as CustomAppointment).description).isEqualTo(atLimit)
    }

    @Test
    fun `submit appointment form with first name over the 100 limit returns 400`() {
        createActivatedArtist()

        submitForm(validFormBody().toMutableMap().apply { put("firstName", "a".repeat(101)) })
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with email over the 254 limit returns 400`() {
        createActivatedArtist()
        val longEmail = "a".repeat(250) + "@test.com"

        submitForm(validFormBody().toMutableMap().apply { put("email", longEmail) })
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with placement over the 255 limit returns 400`() {
        createActivatedArtist()

        submitForm(validFormBody().toMutableMap().apply { put("placement", "a".repeat(256)) })
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with reference comment over the 2000 limit returns 400`() {
        createActivatedArtist()
        val refs = listOf(mapOf("key" to "uploads/ref1.jpg", "comment" to "a".repeat(2001)))

        submitForm(validFormBody(references = refs).toMutableMap())
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `submit appointment form with more than 10 references returns 400`() {
        createActivatedArtist()
        val refs = (1..11).map { mapOf("key" to "uploads/ref$it.jpg", "comment" to null) }

        submitForm(validFormBody(references = refs).toMutableMap())
            .andExpect(status().isBadRequest)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `submit a custom request without description returns 400 and saves nothing`(description: String?) {
        createActivatedArtist()

        submitForm(validFormBody() + ("description" to description)).andExpect(status().isBadRequest)

        assertThat(appointmentRepository.findAll()).isEmpty()
    }

    @Test
    fun `submit a custom request without style returns 400 and saves nothing`() {
        createActivatedArtist()

        submitForm(validFormBody() - "style").andExpect(status().isBadRequest)

        assertThat(appointmentRepository.findAll()).isEmpty()
    }

    @Test
    fun `submit a custom request without the common part returns 400`() {
        createActivatedArtist()

        mockMvc.perform(
            post("/appointment/test-artist/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"description":"A dragon","style":"REALISM"}""")
        ).andExpect(status().isBadRequest)
    }

    @Test
    fun `the former submission endpoint is no longer public`() {
        createActivatedArtist()

        mockMvc.perform(
            post("/appointment/test-artist")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validFormBody()))
        ).andExpect(status().isUnauthorized)
    }

    // --- POST /appointment/{slug}/reference ---

    @Test
    fun `upload reference with jpeg returns 201 with key and signed url`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            multipart("/appointment/${artist.slug}/reference")
                .file(MockMultipartFile("image", "ref.jpg", "image/jpeg", ByteArray(100)))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.key").value(org.hamcrest.Matchers.matchesPattern("references/${artist.id}/[0-9a-f\\-]{36}")))
            .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.containsString("X-Amz-Signature")))
    }

    @Test
    fun `upload reference with png returns 201`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            multipart("/appointment/${artist.slug}/reference")
                .file(MockMultipartFile("image", "ref.png", "image/png", ByteArray(100)))
        ).andExpect(status().isCreated)
    }

    @Test
    fun `upload reference with webp returns 201`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            multipart("/appointment/${artist.slug}/reference")
                .file(MockMultipartFile("image", "ref.webp", "image/webp", ByteArray(100)))
        ).andExpect(status().isCreated)
    }

    @Test
    fun `upload reference with invalid content type returns 400`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            multipart("/appointment/${artist.slug}/reference")
                .file(MockMultipartFile("image", "file.pdf", "application/pdf", ByteArray(100)))
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("Image must be a JPEG, PNG, or WebP image"))
    }

    @Test
    fun `upload reference exceeding 5mb returns 400`() {
        val artist = createActivatedArtist()

        mockMvc.perform(
            multipart("/appointment/${artist.slug}/reference")
                .file(MockMultipartFile("image", "big.jpg", "image/jpeg", ByteArray(5 * 1024 * 1024 + 1)))
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.error").value("Image must not exceed 5 MB"))
    }

    @Test
    fun `upload reference for unknown slug returns 404`() {
        mockMvc.perform(
            multipart("/appointment/unknown-slug/reference")
                .file(MockMultipartFile("image", "ref.jpg", "image/jpeg", ByteArray(100)))
        ).andExpect(status().isNotFound)
    }

    @Test
    fun `upload reference with invalid slug format returns 400`() {
        mockMvc.perform(
            multipart("/appointment/INVALID/reference")
                .file(MockMultipartFile("image", "ref.jpg", "image/jpeg", ByteArray(100)))
        ).andExpect(status().isBadRequest)
    }

    // --- GET /appointment/verify ---

    @Test
    fun `verify appointment form sets verifiedAt and returns 204`() {
        val artist = createActivatedArtist()
        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        )
        val form = appointmentRepository.findAll().single()
        assertThat(form.verifiedAt).isNull()

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        assertThat(appointmentRepository.findById(form.id).get().verifiedAt).isNotNull()
    }

    @Test
    fun `verify appointment form sends notification email to artist`() {
        val artist = createActivatedArtist()
        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        )
        val form = appointmentRepository.findAll().single()

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(emailService).sendAppointmentNotificationEmail(argThat { id == form.id })
    }

    @Test
    fun `verify appointment form sends confirmation email with access link to client`() {
        val artist = createActivatedArtist()
        mockMvc.perform(
            post("/appointment/${artist.slug}/custom")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(customBody(validFormBody())))
        )
        val form = appointmentRepository.findAll().single()

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(emailService).sendAppointmentRequestConfirmationEmail(argThat { id == form.id })
    }

    @Test
    fun `validating a request sends admin new-request alert with slug`() {
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(), verifiedAt = null)

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(adminAlertService).send("📋 New tattoo request sent to ${artist.slug}")
    }

    @Test
    fun `re-validating sends no second admin alert`() {
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(), verifiedAt = null)

        repeat(2) {
            mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
                .andExpect(status().isNoContent)
        }

        verify(adminAlertService, times(1)).send(any())
    }

    @Test
    fun `self-request still alerts admin`() {
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(email = artist.email), verifiedAt = null)

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(adminAlertService).send("📋 New tattoo request sent to ${artist.slug}")
    }

    @Test
    fun `test-account client email sends no admin alert`() {
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(email = "client@test.com"), verifiedAt = null)
        testAccountRepository.save(TestAccount("CLIENT@test.com"))

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(adminAlertService, never()).send(any())
    }

    @Test
    fun `test-account artist email sends no alert on validation`() {
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(email = "client@test.com"), verifiedAt = null)
        testAccountRepository.save(TestAccount(artist.email))

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(adminAlertService, never()).send(any())
    }

    @Test
    fun `admin alert failure does not break request validation`() {
        whenever(adminAlertService.send(any())).thenThrow(RuntimeException("boom"))
        val artist = createActivatedArtist()
        val form = createAppointment(artist, createClient(), verifiedAt = null)

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(emailService).sendAppointmentNotificationEmail(argThat { id == form.id })
    }

    @Test
    fun `verify appointment form with unknown id returns 404`() {
        mockMvc.perform(get("/appointment/verify").param("appointmentId", UUID.randomUUID().toString()))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("Appointment not found"))
    }

    @Test
    fun `verify already-verified appointment keeps original verifiedAt and returns 204`() {
        val artist = createActivatedArtist()
        val client = createClient()
        val firstClick = Instant.parse("2026-11-17T10:00:00Z")
        val form = createAppointment(artist, client, verifiedAt = firstClick)

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        assertThat(appointmentRepository.findById(form.id).get().verifiedAt).isEqualTo(firstClick)
    }

    @Test
    fun `verify already-verified appointment sends no email`() {
        val artist = createActivatedArtist()
        val client = createClient()
        val form = createAppointment(artist, client, verifiedAt = Instant.parse("2026-11-17T10:00:00Z"))

        mockMvc.perform(get("/appointment/verify").param("appointmentId", form.id.toString()))
            .andExpect(status().isNoContent)

        verify(emailService, never()).sendAppointmentNotificationEmail(any())
        verify(emailService, never()).sendAppointmentRequestConfirmationEmail(any())
    }

    // --- POST /appointment/{slug}/links ---

    private fun requestLinks(slug: String, email: String) =
        mockMvc.perform(
            post("/appointment/$slug/links")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mapOf("email" to email)))
        )

    @Test
    fun `request links returns 204 and emails verified appointments including archived ones`() {
        val artist = createActivatedArtist()
        val client = createClient("client@test.com")
        val active = createAppointment(artist, client, description = "Dragon")
        val archived = createAppointment(artist, client, archived = true, description = "Old rose")

        requestLinks(artist.slug, "client@test.com").andExpect(status().isNoContent)

        verify(emailService).sendAppointmentLinksEmail(argThat {
            map { it.id }.toSet() == setOf(active.id, archived.id)
        })
    }

    @Test
    fun `request links emails appointments most recent first`() {
        val artist = createActivatedArtist()
        val client = createClient("client@test.com")
        val older = createAppointment(artist, client, submittedAt = Instant.parse("2026-01-01T10:00:00Z"))
        val newer = createAppointment(artist, client, submittedAt = Instant.parse("2026-06-01T10:00:00Z"))

        requestLinks(artist.slug, "client@test.com").andExpect(status().isNoContent)

        verify(emailService).sendAppointmentLinksEmail(argThat {
            map { it.id } == listOf(newer.id, older.id)
        })
    }

    @Test
    fun `request links matches email case-insensitively`() {
        val artist = createActivatedArtist()
        val client = createClient("client@test.com")
        createAppointment(artist, client)

        requestLinks(artist.slug, "CLIENT@TEST.COM").andExpect(status().isNoContent)

        verify(emailService).sendAppointmentLinksEmail(argThat { size == 1 })
    }

    @Test
    fun `request links returns 204 and sends no email when no appointments match`() {
        val artist = createActivatedArtist()

        requestLinks(artist.slug, "nobody@test.com").andExpect(status().isNoContent)

        verify(emailService, never()).sendAppointmentLinksEmail(any())
    }

    @Test
    fun `request links excludes unverified appointments`() {
        val artist = createActivatedArtist()
        val client = createClient("client@test.com")
        val verified = createAppointment(artist, client, description = "Verified one")
        createAppointment(artist, client, verifiedAt = null, description = "Unverified one")

        requestLinks(artist.slug, "client@test.com").andExpect(status().isNoContent)

        verify(emailService).sendAppointmentLinksEmail(argThat {
            map { it.id } == listOf(verified.id)
        })
    }

    @Test
    fun `request links sends no email when only unverified appointments exist`() {
        val artist = createActivatedArtist()
        val client = createClient("client@test.com")
        createAppointment(artist, client, verifiedAt = null)

        requestLinks(artist.slug, "client@test.com").andExpect(status().isNoContent)

        verify(emailService, never()).sendAppointmentLinksEmail(any())
    }

    @Test
    fun `request links only includes appointments with the given artist`() {
        val artist = createActivatedArtist("artist-a")
        val otherArtist = createActivatedArtist("artist-b")
        val client = createClient("client@test.com")
        val withArtist = createAppointment(artist, client, description = "With A")
        createAppointment(otherArtist, client, description = "With B")

        requestLinks(artist.slug, "client@test.com").andExpect(status().isNoContent)

        verify(emailService).sendAppointmentLinksEmail(argThat {
            map { it.id } == listOf(withArtist.id)
        })
    }

    @Test
    fun `request links for unknown slug returns 404`() {
        requestLinks("unknown-slug", "client@test.com").andExpect(status().isNotFound)
    }

    @Test
    fun `request links with invalid email returns 400`() {
        createActivatedArtist()

        requestLinks("test-artist", "not-an-email").andExpect(status().isBadRequest)
    }
}

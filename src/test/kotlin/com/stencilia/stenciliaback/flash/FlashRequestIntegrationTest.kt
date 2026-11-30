package com.stencilia.stenciliaback.flash

import com.stencilia.stenciliaback.TestcontainersConfiguration
import com.stencilia.stenciliaback.alert.service.AdminAlertService
import com.stencilia.stenciliaback.appointment.AbstractAppointmentIntegrationTest
import com.stencilia.stenciliaback.appointment.entity.Appointment
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.auth.Role
import com.stencilia.stenciliaback.auth.service.JwtService
import com.stencilia.stenciliaback.email.service.EmailService
import com.stencilia.stenciliaback.flash.entity.Flash
import com.stencilia.stenciliaback.flash.repository.FlashRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.kotlin.argThat
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.util.UUID

class FlashRequestIntegrationTest : AbstractAppointmentIntegrationTest() {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var jwtService: JwtService
    @Autowired lateinit var flashRepository: FlashRepository

    @MockitoBean lateinit var emailService: EmailService
    @MockitoBean lateinit var adminAlertService: AdminAlertService

    @Value($$"${app.storage.bucket}")
    lateinit var bucket: String

    private val s3Client: S3Client by lazy {
        S3Client.builder()
            .endpointOverride(URI.create(TestcontainersConfiguration.s3Endpoint))
            .region(Region.EU_WEST_3)
            .credentialsProvider(
                StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(TestcontainersConfiguration.s3AccessKey, TestcontainersConfiguration.s3SecretKey)
                )
            )
            .forcePathStyle(true)
            .build()
    }

    private fun storedContentType(key: String) =
        s3Client.headObject { it.bucket(bucket).key(key) }.contentType()

    /* Goes through the upload endpoint so that the flash image really exists in storage. */
    private fun createFlash(artist: TattooArtist, caption: String = "Serpent", style: String? = null): Flash {
        mockMvc.perform(
            multipart("/artists/me/flashes")
                .file(MockMultipartFile("image", "flash.png", "image/png", ByteArray(100)))
                .param("caption", caption)
                .apply { style?.let { param("style", it) } }
                .header("Authorization", "Bearer ${jwtService.generateAccessToken(artist.id, Role.ARTIST)}")
        ).andExpect(status().isCreated)
        return flashRepository.findByArtistIdOrderByPositionAsc(artist.id).first()
    }

    private fun form(vararg overrides: Pair<String, Any?>): Map<String, Any?> =
        mapOf<String, Any?>(
            "email" to "client@test.com",
            "firstName" to "Jane",
            "lastName" to "Doe",
            "placement" to "forearm",
            "size" to "10x10cm",
            "firstTattoo" to false,
            "coverUp" to false,
            "color" to true,
        ) + overrides

    private fun submit(body: Map<String, Any?>) =
        mockMvc.perform(
            post("/appointment/test-artist")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        )

    private fun savedRequest(): Appointment = appointmentRepository.findAll().single()

    private fun assertNothingSaved() {
        assertThat(appointmentRepository.findAll()).isEmpty()
        assertThat(tattooClientRepository.findAll()).isEmpty()
        assertThat(referenceRepository.findAll()).isEmpty()
        verifyNoInteractions(emailService)
    }

    // --- requesting a flash ---

    @Test
    fun `submit with a flash copies its image and caption onto the request`() {
        val artist = createActivatedArtist()
        val flash = createFlash(artist, "Serpent et pivoines")

        submit(form("flashId" to flash.id)).andExpect(status().isCreated)

        val request = savedRequest()
        assertThat(request.flashCaption).isEqualTo("Serpent et pivoines")
        assertThat(request.flashImageKey).matches("appointment-flashes/${artist.id}/[0-9a-f\\-]{36}")
        assertThat(storedContentType(request.flashImageKey!!)).isEqualTo("image/png")
        assertThat(storedContentType(flash.imageKey)).isEqualTo("image/png")
        verify(emailService).sendAppointmentVerificationEmail(argThat { id == request.id })
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `submit with a flash and no description saves a null description`(description: String?) {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "description" to description)).andExpect(status().isCreated)

        assertThat(savedRequest().tattooDescription).isNull()
    }

    @Test
    fun `submit with a flash keeps the description when given`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "description" to "Un peu plus petit")).andExpect(status().isCreated)

        assertThat(savedRequest().tattooDescription).isEqualTo("Un peu plus petit")
    }

    @Test
    fun `submit with a flash takes the style of the flash`() {
        val flash = createFlash(createActivatedArtist(), style = "BLACKWORK")

        submit(form("flashId" to flash.id)).andExpect(status().isCreated)

        assertThat(savedRequest().style.name).isEqualTo("BLACKWORK")
    }

    @Test
    fun `submit with a flash ignores the style sent by the client`() {
        val flash = createFlash(createActivatedArtist(), style = "BLACKWORK")

        submit(form("flashId" to flash.id, "style" to "REALISM")).andExpect(status().isCreated)

        assertThat(savedRequest().style.name).isEqualTo("BLACKWORK")
    }

    @Test
    fun `submit with a flash without a style saves OTHER_UNKNOWN`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id)).andExpect(status().isCreated)

        assertThat(savedRequest().style.name).isEqualTo("OTHER_UNKNOWN")
    }

    @Test
    fun `two requests for the same flash get distinct copies`() {
        val flash = createFlash(createActivatedArtist())

        repeat(2) { submit(form("flashId" to flash.id)).andExpect(status().isCreated) }

        val keys = appointmentRepository.findAll().map { it.flashImageKey!! }
        assertThat(keys).hasSize(2).doesNotHaveDuplicates()
        assertThat(keys.map { storedContentType(it) }).containsOnly("image/png")
    }

    @Test
    fun `submit with a flash and a 2001 character description returns 400`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "description" to "a".repeat(2001))).andExpect(status().isBadRequest)

        assertNothingSaved()
    }

    @Test
    fun `submit with a flash and a cover-up without reference returns 400`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "coverUp" to true)).andExpect(status().isBadRequest)

        assertNothingSaved()
    }

    @Test
    fun `submit with a malformed flashId returns 400`() {
        createActivatedArtist()

        submit(form("flashId" to "not-a-uuid", "description" to "A dragon", "style" to "REALISM"))
            .andExpect(status().isBadRequest)

        assertNothingSaved()
    }

    // --- flash no longer available ---

    private fun assertFlashNotFound(flashId: UUID) {
        submit(form("flashId" to flashId, "references" to listOf(mapOf("key" to "references/ref1"))))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("Flash not found"))

        assertNothingSaved()
    }

    @Test
    fun `submit with a removed flash returns 404 and saves nothing`() {
        val flash = createFlash(createActivatedArtist())
        flashRepository.delete(flash)

        assertFlashNotFound(flash.id)
    }

    @Test
    fun `submit with another artist flash returns 404 and saves nothing`() {
        createActivatedArtist()
        val flash = createFlash(createActivatedArtist(slug = "other-artist"))

        assertFlashNotFound(flash.id)
    }

    @Test
    fun `submit with a flash whose image is gone returns 404 and saves nothing`() {
        val flash = createFlash(createActivatedArtist())
        s3Client.deleteObject { it.bucket(bucket).key(flash.imageKey) }

        assertFlashNotFound(flash.id)
    }

    // --- custom project ---

    @Test
    fun `submit without a flash saves no flash`() {
        createActivatedArtist()

        submit(form("description" to "A dragon", "style" to "REALISM")).andExpect(status().isCreated)

        assertThat(savedRequest().flashImageKey).isNull()
        assertThat(savedRequest().flashCaption).isNull()
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `submit without a flash and without description returns 400`(description: String?) {
        createActivatedArtist()

        submit(form("description" to description, "style" to "REALISM")).andExpect(status().isBadRequest)

        assertNothingSaved()
    }

    @Test
    fun `submit without a flash and without style returns 400`() {
        createActivatedArtist()

        submit(form("description" to "A dragon")).andExpect(status().isBadRequest)

        assertNothingSaved()
    }
}

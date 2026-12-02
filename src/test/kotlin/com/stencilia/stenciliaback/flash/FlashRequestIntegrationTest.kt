package com.stencilia.stenciliaback.flash

import com.stencilia.stenciliaback.TestcontainersConfiguration
import com.stencilia.stenciliaback.alert.service.AdminAlertService
import com.stencilia.stenciliaback.appointment.AbstractAppointmentIntegrationTest
import com.stencilia.stenciliaback.appointment.entity.FlashAppointment
import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.auth.Role
import com.stencilia.stenciliaback.auth.service.JwtService
import com.stencilia.stenciliaback.email.service.EmailService
import com.stencilia.stenciliaback.flash.entity.Flash
import com.stencilia.stenciliaback.flash.repository.FlashRepository
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.time.Instant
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
            post("/appointment/test-artist/flash")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestBody(body, "flashId", "precisions")))
        )

    private fun savedRequest(): FlashAppointment = appointmentRepository.findAll().single() as FlashAppointment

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
        assertThat(request.caption).isEqualTo("Serpent et pivoines")
        assertThat(request.imageKey).matches("appointment-flashes/${artist.id}/[0-9a-f\\-]{36}")
        assertThat(storedContentType(request.imageKey)).isEqualTo("image/png")
        assertThat(storedContentType(flash.imageKey)).isEqualTo("image/png")
        verify(emailService).sendAppointmentVerificationEmail(argThat { id == request.id })
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `submit with a flash and no precisions saves null precisions`(precisions: String?) {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "precisions" to precisions)).andExpect(status().isCreated)

        assertThat(savedRequest().precisions).isNull()
    }

    @Test
    fun `submit with a flash keeps the precisions when given`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "precisions" to "Un peu plus petit")).andExpect(status().isCreated)

        assertThat(savedRequest().precisions).isEqualTo("Un peu plus petit")
    }

    @Test
    fun `submit with a flash takes the style of the flash`() {
        val flash = createFlash(createActivatedArtist(), style = "BLACKWORK")

        submit(form("flashId" to flash.id)).andExpect(status().isCreated)

        assertThat(savedRequest().tattoo.style.name).isEqualTo("BLACKWORK")
    }

    @Test
    fun `submit with a flash without a style saves OTHER_UNKNOWN`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id)).andExpect(status().isCreated)

        assertThat(savedRequest().tattoo.style.name).isEqualTo("OTHER_UNKNOWN")
    }

    @Test
    fun `two requests for the same flash get distinct copies`() {
        val flash = createFlash(createActivatedArtist())

        repeat(2) { submit(form("flashId" to flash.id)).andExpect(status().isCreated) }

        val keys = appointmentRepository.findAll().map { (it as FlashAppointment).imageKey }
        assertThat(keys).hasSize(2).doesNotHaveDuplicates()
        assertThat(keys.map { storedContentType(it) }).containsOnly("image/png")
    }

    @Test
    fun `submit with a flash and 2001 character precisions returns 400`() {
        val flash = createFlash(createActivatedArtist())

        submit(form("flashId" to flash.id, "precisions" to "a".repeat(2001))).andExpect(status().isBadRequest)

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

        submit(form("flashId" to "not-a-uuid"))
            .andExpect(status().isBadRequest)

        assertNothingSaved()
    }

    @Test
    fun `submit a flash request without flashId returns 400`() {
        createActivatedArtist()

        submit(form()).andExpect(status().isBadRequest)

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

    // --- reading a flash request ---

    private fun verifiedFlashRequest(caption: String = "Serpent", precisions: String? = "Plus petit"): FlashAppointment {
        val artist = artistRepository.findBySlug("test-artist").orElseGet { createActivatedArtist() }
        submit(form("flashId" to createFlash(artist, caption, style = "BLACKWORK").id, "precisions" to precisions))
            .andExpect(status().isCreated)
        return appointmentRepository.save(savedRequest().apply { verifiedAt = Instant.now() }) as FlashAppointment
    }

    private fun artistToken() = jwtService.generateAccessToken(artistRepository.findBySlug("test-artist").get().id, Role.ARTIST)

    private fun readAsArtist(request: FlashAppointment) =
        mockMvc.perform(get("/appointment/${request.id}").header("Authorization", "Bearer ${artistToken()}"))

    private fun readAsClient(request: FlashAppointment) =
        mockMvc.perform(
            get("/client/appointment/${request.id}")
                .header("Authorization", "Bearer ${jwtService.generateAccessToken(request.client.id, Role.CLIENT)}")
        )

    @Test
    fun `artist details of a flash request return the flash`() {
        val request = verifiedFlashRequest()

        readAsArtist(request)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.type").value("FLASH"))
            .andExpect(jsonPath("$.custom").value(null as Any?))
            .andExpect(jsonPath("$.flash.caption").value("Serpent"))
            .andExpect(jsonPath("$.flash.precisions").value("Plus petit"))
            .andExpect(jsonPath("$.flash.imageUrl").value(containsString(request.imageKey)))
            .andExpect(jsonPath("$.flash.imageUrl").value(containsString("X-Amz-Signature")))
            .andExpect(jsonPath("$.style").value("BLACKWORK"))
    }

    @Test
    fun `client details of a flash request return the flash`() {
        val request = verifiedFlashRequest(precisions = null)

        readAsClient(request)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.type").value("FLASH"))
            .andExpect(jsonPath("$.custom").value(null as Any?))
            .andExpect(jsonPath("$.flash.caption").value("Serpent"))
            .andExpect(jsonPath("$.flash.precisions").value(null as Any?))
            .andExpect(jsonPath("$.flash.imageUrl").value(containsString(request.imageKey)))
    }

    @Test
    fun `inbox lists a flash request with its caption as title`() {
        verifiedFlashRequest(caption = "Serpent et pivoines")

        mockMvc.perform(get("/appointment/inbox").header("Authorization", "Bearer ${artistToken()}"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].type").value("FLASH"))
            .andExpect(jsonPath("$.content[0].title").value("Serpent et pivoines"))
    }

    @Test
    fun `a request keeps its flash after the artist edits and removes the flash`() {
        val request = verifiedFlashRequest()
        val flash = flashRepository.findAll().single()
        mockMvc.perform(
            patch("/artists/me/flashes/${flash.id}")
                .header("Authorization", "Bearer ${artistToken()}")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"caption":"Autre","style":"REALISM"}""")
        ).andExpect(status().isOk)
        mockMvc.perform(delete("/artists/me/flashes/${flash.id}").header("Authorization", "Bearer ${artistToken()}"))
            .andExpect(status().isNoContent)

        for (read in listOf(readAsArtist(request), readAsClient(request))) {
            read.andExpect(status().isOk)
                .andExpect(jsonPath("$.flash.caption").value("Serpent"))
                .andExpect(jsonPath("$.style").value("BLACKWORK"))
        }
        assertThat(storedContentType(request.imageKey)).isEqualTo("image/png")
    }
}

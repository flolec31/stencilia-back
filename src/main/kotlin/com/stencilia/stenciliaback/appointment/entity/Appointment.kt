package com.stencilia.stenciliaback.appointment.entity

import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import jakarta.persistence.*
import java.time.Instant
import java.util.*

/** A tattoo request: either a [CustomAppointment] or a [FlashAppointment]. */
@Entity
@Table(name = "appointment")
@Inheritance(strategy = InheritanceType.JOINED)
abstract class Appointment(
    @ManyToOne @JoinColumn(name = "artist_id", nullable = false) var artist: TattooArtist,
    @ManyToOne @JoinColumn(name = "client_id", nullable = false) var client: TattooClient,
    @Embedded var tattoo: TattooDetails,
) {
    @Id var id: UUID = UUID.randomUUID()
    var submittedAt: Instant = Instant.now()
    var verifiedAt: Instant? = null
    var new: Boolean = true
    var archived: Boolean = false

    /** What identifies the request at a glance, in a list. */
    abstract fun getTitle(): String

    abstract fun getType(): AppointmentType
}

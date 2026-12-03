package com.stencilia.stenciliaback.appointment.entity

import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import jakarta.persistence.Entity
import jakarta.persistence.PrimaryKeyJoinColumn
import jakarta.persistence.Table

@Entity
@Table(name = "flash_appointment")
@PrimaryKeyJoinColumn(name = "appointment_id")
class FlashAppointment(
    artist: TattooArtist,
    client: TattooClient,
    tattoo: TattooDetails,
    /** Copies of the flash, so that the request keeps them whatever the artist does to it later. */
    var imageKey: String,
    var caption: String,
    /** The client's own words, optional. */
    var precisions: String? = null,
) : Appointment(artist, client, tattoo) {
    override fun getTitle(): String = caption

    override fun getType() = AppointmentType.FLASH
}

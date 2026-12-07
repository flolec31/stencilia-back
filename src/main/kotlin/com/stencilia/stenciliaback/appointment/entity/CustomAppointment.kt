package com.stencilia.stenciliaback.appointment.entity

import com.stencilia.stenciliaback.artist.entity.TattooArtist
import com.stencilia.stenciliaback.client.entity.TattooClient
import jakarta.persistence.Entity
import jakarta.persistence.PrimaryKeyJoinColumn
import jakarta.persistence.Table

@Entity
@Table(name = "custom_appointment")
@PrimaryKeyJoinColumn(name = "appointment_id")
class CustomAppointment(
    artist: TattooArtist,
    client: TattooClient,
    tattoo: TattooDetails,
    var description: String,
) : Appointment(artist, client, tattoo) {
    override fun getTitle(): String = description

    override fun getType() = AppointmentType.CUSTOM
}

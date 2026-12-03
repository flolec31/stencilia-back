package com.stencilia.stenciliaback.appointment.entity

import com.stencilia.stenciliaback.common.TattooStyle
import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated

/** The tattoo a request is about, whatever its kind. */
@Embeddable
class TattooDetails(
    @Column(name = "tattoo_placement") var placement: String,
    @Column(name = "tattoo_size") var size: String,
    var firstTattoo: Boolean,
    var coverUp: Boolean,
    var color: Boolean,
    @Enumerated(EnumType.STRING) var style: TattooStyle,
)

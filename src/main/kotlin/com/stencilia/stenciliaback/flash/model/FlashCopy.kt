package com.stencilia.stenciliaback.flash.model

import com.stencilia.stenciliaback.common.TattooStyle

data class FlashCopy(
    val imageKey: String,
    val caption: String,
    val style: TattooStyle,
)

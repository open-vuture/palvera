package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.data.CropWindow

/** Where a video's frames go on a surface of [width] x [height], on [band] where the fit leaves it uncovered. */
internal data class VideoFrame(
    val crop: CropWindow,
    val videoWidth: Int,
    val videoHeight: Int,
    val width: Int,
    val height: Int,
    val band: Int,
)

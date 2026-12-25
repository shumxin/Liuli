package com.kyant.shapes

/**
 * Compatibility shim for `androidx.compose.ui.util.fastCoerceIn`, which was added in newer
 * Compose UI releases and is unavailable in Compose Multiplatform 1.6.1-KBA-007 (`ohosArm64`).
 */
internal inline fun Float.fastCoerceIn(minimumValue: Float, maximumValue: Float): Float {
    var v = this
    if (v < minimumValue) v = minimumValue
    if (v > maximumValue) v = maximumValue
    return v
}

internal inline fun Double.fastCoerceIn(minimumValue: Double, maximumValue: Double): Double {
    var v = this
    if (v < minimumValue) v = minimumValue
    if (v > maximumValue) v = maximumValue
    return v
}

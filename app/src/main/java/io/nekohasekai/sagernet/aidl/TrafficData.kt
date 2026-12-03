package io.nekohasekai.sagernet.aidl

import android.os.Parcel
import android.os.Parcelable

/**
 * Parcelable implemented by hand here rather than via @Parcelize/kotlin-parcelize: that plugin
 * has a known incompatibility with AGP 9's built-in Kotlin, brought in alongside the standalone
 * WireGuard engine's compileSdk-37 requirement - see the wgtunnel integration's build.gradle.kts
 * comments for the compileSdk/AGP version bump itself, and google/ksp#3053 /
 * IndiaOlx/media-picker-android#35 for the kotlin-parcelize bug reports this works around (code
 * generation silently fails, or conflicts with KSP, under built-in Kotlin).
 */
data class TrafficData(
    var id: Long = 0L,
    var tx: Long = 0L,
    var rx: Long = 0L,
) : Parcelable {
    constructor(parcel: Parcel) : this(
        id = parcel.readLong(),
        tx = parcel.readLong(),
        rx = parcel.readLong(),
    )

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeLong(id)
        dest.writeLong(tx)
        dest.writeLong(rx)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<TrafficData> {
        override fun createFromParcel(parcel: Parcel) = TrafficData(parcel)
        override fun newArray(size: Int): Array<TrafficData?> = arrayOfNulls(size)
    }
}

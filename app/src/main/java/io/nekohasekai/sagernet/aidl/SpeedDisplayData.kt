package io.nekohasekai.sagernet.aidl

import android.os.Parcel
import android.os.Parcelable

/**
 * Parcelable implemented by hand here rather than via @Parcelize/kotlin-parcelize - see
 * TrafficData.kt's class doc in this same package for why.
 */
data class SpeedDisplayData(
    // Bytes per second
    var txRateProxy: Long = 0L,
    var rxRateProxy: Long = 0L,
    var txRateDirect: Long = 0L,
    var rxRateDirect: Long = 0L,

    // Bytes for the current session
    // Outbound "bypass" usage is not counted
    var txTotal: Long = 0L,
    var rxTotal: Long = 0L,
) : Parcelable {
    constructor(parcel: Parcel) : this(
        txRateProxy = parcel.readLong(),
        rxRateProxy = parcel.readLong(),
        txRateDirect = parcel.readLong(),
        rxRateDirect = parcel.readLong(),
        txTotal = parcel.readLong(),
        rxTotal = parcel.readLong(),
    )

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeLong(txRateProxy)
        dest.writeLong(rxRateProxy)
        dest.writeLong(txRateDirect)
        dest.writeLong(rxRateDirect)
        dest.writeLong(txTotal)
        dest.writeLong(rxTotal)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<SpeedDisplayData> {
        override fun createFromParcel(parcel: Parcel) = SpeedDisplayData(parcel)
        override fun newArray(size: Int): Array<SpeedDisplayData?> = arrayOfNulls(size)
    }
}

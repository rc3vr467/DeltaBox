@file:JvmName("Utils")

package com.github.shadowsocks.plugin

import android.os.Parcel
import android.os.Parcelable

// Parcelable implemented by hand here rather than via @Parcelize/kotlin-parcelize - see
// io.nekohasekai.sagernet.aidl.TrafficData's class doc for why. This class carries no fields of
// its own (it's a marker type used where an AlertDialogFragment's argument/result type must be
// Parcelable but there's nothing to actually pass), so there's nothing to read or write here.
class Empty : Parcelable {
    constructor()
    constructor(parcel: Parcel)

    override fun writeToParcel(dest: Parcel, flags: Int) {}

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<Empty> {
        override fun createFromParcel(parcel: Parcel) = Empty(parcel)
        override fun newArray(size: Int): Array<Empty?> = arrayOfNulls(size)
    }
}
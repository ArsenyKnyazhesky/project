package com.taskplanner.mobile.data.local

/**
 * Helper for temporary primary keys of rows that only exist on the device.
 *
 * Server IDs are always positive, so negative values can be used as local IDs and
 * later be replaced with the ID returned by the API.
 */
object LocalId {
    fun next(): Long = -kotlin.random.Random.nextLong(1, Long.MAX_VALUE)
}

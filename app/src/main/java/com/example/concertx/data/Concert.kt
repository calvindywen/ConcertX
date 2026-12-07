package com.example.concertx.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Concert(
    val id: Int,
    val title: String,
    val artist: String,
    val venue: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val date: String,
    val price: Int,
    val image: String,
    val description: String,
    val stock: Int
) {
    companion object {
        private const val KEY_ID = "concertId"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_VENUE = "venue"
        private const val KEY_CITY = "city"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
        private const val KEY_DATE = "date"
        private const val KEY_PRICE = "price"
        private const val KEY_IMAGE = "image"
        private const val KEY_DESCRIPTION = "description"
        private const val KEY_STOCK = "stock"

        fun listFromJson(array: JSONArray): List<Concert> =
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { fromJson(it) }
            }

        private fun fromJson(json: JSONObject): Concert? = try {
            Concert(
                id = json.getInt(KEY_ID),
                title = json.getString(KEY_TITLE),
                artist = json.getString(KEY_ARTIST),
                venue = json.getString(KEY_VENUE),
                city = json.getString(KEY_CITY),
                latitude = json.getDouble(KEY_LATITUDE),
                longitude = json.getDouble(KEY_LONGITUDE),
                date = json.getString(KEY_DATE),
                price = json.getInt(KEY_PRICE),
                image = json.getString(KEY_IMAGE),
                description = json.getString(KEY_DESCRIPTION),
                stock = json.getInt(KEY_STOCK)
            )
        } catch (_: JSONException) {
            null
        }
    }
}

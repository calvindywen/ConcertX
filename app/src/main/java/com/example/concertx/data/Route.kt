package com.example.concertx.data

import org.json.JSONException
import org.json.JSONObject

data class RoutePoint(val latitude: Double, val longitude: Double)

data class Route(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val path: List<RoutePoint>
) {
    companion object {
        private const val KEY_CODE = "code"
        private const val KEY_ROUTES = "routes"
        private const val KEY_GEOMETRY = "geometry"
        private const val KEY_COORDINATES = "coordinates"
        private const val KEY_DISTANCE = "distance"
        private const val KEY_DURATION = "duration"
        private const val CODE_OK = "Ok"

        fun fromOsrmJson(json: JSONObject): Route? {
            if (json.optString(KEY_CODE) != CODE_OK) return null
            return try {
                val route = json.getJSONArray(KEY_ROUTES).getJSONObject(0)
                val coordinates = route.getJSONObject(KEY_GEOMETRY).getJSONArray(KEY_COORDINATES)
                val path = (0 until coordinates.length()).map { index ->
                    val point = coordinates.getJSONArray(index)
                    RoutePoint(latitude = point.getDouble(1), longitude = point.getDouble(0))
                }
                Route(route.getDouble(KEY_DISTANCE), route.getDouble(KEY_DURATION), path)
            } catch (_: JSONException) {
                null
            }
        }
    }
}

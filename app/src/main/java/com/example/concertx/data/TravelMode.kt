package com.example.concertx.data

import androidx.annotation.StringRes
import com.example.concertx.R

enum class TravelMode(@param:StringRes val routeUrlRes: Int, val durationFactor: Double) {
    CAR(R.string.route_url_car, 1.0),
    MOTORBIKE(R.string.route_url_car, 0.8),
    WALK(R.string.route_url_foot, 1.0)
}

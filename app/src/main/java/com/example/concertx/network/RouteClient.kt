package com.example.concertx.network

import android.content.Context
import com.android.volley.Request
import com.android.volley.toolbox.JsonObjectRequest
import com.example.concertx.R
import com.example.concertx.data.Route
import com.example.concertx.data.RoutePoint
import com.example.concertx.data.TravelMode
import java.util.Locale

object RouteClient {

    private const val HEADER_USER_AGENT = "User-Agent"
    private const val HTTP_BAD_REQUEST = 400

    fun requestRoute(
        context: Context,
        mode: TravelMode,
        from: RoutePoint,
        to: RoutePoint,
        tag: Any,
        onSuccess: (Route) -> Unit,
        onFailure: (noRoute: Boolean) -> Unit
    ) {
        val url = String.format(
            Locale.US,
            context.getString(mode.routeUrlRes),
            from.longitude,
            from.latitude,
            to.longitude,
            to.latitude
        )
        val userAgent = context.getString(R.string.route_user_agent)
        val request = object : JsonObjectRequest(
            Request.Method.GET,
            url,
            null,
            { response ->
                val route = Route.fromOsrmJson(response)
                if (route != null) onSuccess(route) else onFailure(true)
            },
            { error -> onFailure(error.networkResponse?.statusCode == HTTP_BAD_REQUEST) }
        ) {
            override fun getHeaders(): MutableMap<String, String> =
                mutableMapOf(HEADER_USER_AGENT to userAgent)
        }
        request.tag = tag
        VolleyClient.getRequestQueue(context).add(request)
    }
}

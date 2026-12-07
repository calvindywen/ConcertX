package com.example.concertx.network

import android.content.Context
import com.android.volley.RequestQueue
import com.android.volley.toolbox.Volley

object VolleyClient {

    @Volatile
    private var requestQueue: RequestQueue? = null

    fun getRequestQueue(context: Context): RequestQueue =
        requestQueue ?: synchronized(this) {
            requestQueue ?: Volley.newRequestQueue(context.applicationContext).also { requestQueue = it }
        }
}

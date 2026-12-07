package com.example.concertx.data

import android.content.Context
import androidx.core.content.edit

class SessionManager(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    val userId: Long
        get() = preferences.getLong(KEY_USER_ID, NO_USER)

    val isLoggedIn: Boolean
        get() = userId != NO_USER

    fun saveUser(userId: Long) {
        preferences.edit { putLong(KEY_USER_ID, userId) }
    }

    fun clear() {
        preferences.edit { remove(KEY_USER_ID) }
    }

    companion object {
        const val NO_USER = -1L
        private const val PREFERENCES_NAME = "session"
        private const val KEY_USER_ID = "user_id"
    }
}

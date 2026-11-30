package com.lcmm.sysbar.android.services

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.lcmm.sysbar.android.models.User

class LocalStorageService(context: Context) {

    private val activeUserKey = "active_user_key"
    private val gson = Gson()
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("sysbar_prefs", Context.MODE_PRIVATE)

    fun setActiveUser(user: User) {
        prefs.edit {
            putString(activeUserKey, gson.toJson(user))
        }
    }

    fun getActiveUser(): User? {
        val userJson = prefs.getString(activeUserKey, null) ?: return null
        return gson.fromJson(userJson, User::class.java)
    }
}
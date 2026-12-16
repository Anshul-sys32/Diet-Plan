package com.anshul.dietplan

import android.app.Application
import com.anshul.dietplan.data.local.AppDatabase
import com.anshul.dietplan.data.repository.UserPreferencesRepository

class DietApplication : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository by lazy { UserPreferencesRepository(this) }
}
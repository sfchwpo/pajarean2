package com.example

import android.content.Context
import com.example.data.local.AvesCountDatabase
import com.example.data.location.BestFixLocator
import com.example.detection.BirdDetector
import com.example.data.local.SpeciesCatalog
import com.example.data.media.MediaStoreHelper
import com.example.data.repository.BirdSurveyRepository
import com.example.data.settings.SettingsProvider

/**
 * Manual dependency container wiring strictly offline Room SQLite, DataStore settings,
 * local species JSON catalog, and MediaStore helper.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AvesCountDatabase by lazy {
        AvesCountDatabase.getInstance(appContext)
    }

    val speciesCatalog: SpeciesCatalog by lazy {
        SpeciesCatalog.fromAssets(appContext)
    }

    val repository: BirdSurveyRepository by lazy {
        BirdSurveyRepository(
            database = database,
            dao = database.birdSurveyDao(),
            speciesCatalog = speciesCatalog
        )
    }

    val settingsProvider: SettingsProvider by lazy {
        SettingsProvider(appContext)
    }

    val mediaStoreHelper: MediaStoreHelper by lazy {
        MediaStoreHelper(appContext)
    }

    val birdDetector: BirdDetector by lazy { BirdDetector(appContext) }

    val locator: BestFixLocator by lazy { BestFixLocator(appContext) }
}

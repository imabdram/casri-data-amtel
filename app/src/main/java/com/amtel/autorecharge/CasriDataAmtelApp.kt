package com.amtel.autorecharge

import android.app.Application
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.service.AutoRechargeForegroundService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CasriDataAmtelApp : Application() {

    @Inject
    lateinit var settings: SettingsDataStore

    @Inject
    lateinit var bundleRepository: BundleRepository

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            bundleRepository.seedDefaultsIfEmpty()
            if (settings.masterSwitch.first()) {
                AutoRechargeForegroundService.start(this@CasriDataAmtelApp)
            }
        }
    }
}

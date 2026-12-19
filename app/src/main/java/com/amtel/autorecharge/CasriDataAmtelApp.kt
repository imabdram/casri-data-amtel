package com.amtel.autorecharge

import android.app.Application
import com.amtel.autorecharge.data.local.RawSmsCleanupScheduler
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.repository.AccountWipeCoordinator
import com.amtel.autorecharge.data.online.CustomerSyncWorkScheduler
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

    @Inject
    lateinit var customerSyncWorkScheduler: CustomerSyncWorkScheduler

    @Inject
    lateinit var rawSmsCleanupScheduler: RawSmsCleanupScheduler

    @Inject
    lateinit var wipeCoordinator: AccountWipeCoordinator

    override fun onCreate() {
        super.onCreate()
        customerSyncWorkScheduler.schedulePeriodicSync()
        rawSmsCleanupScheduler.schedule()
        // A device-removal wipe interrupted by process death finishes here.
        wipeCoordinator.resumePendingWipe()
        CoroutineScope(Dispatchers.IO).launch {
            bundleRepository.seedDefaultsIfEmpty()
            if (settings.masterSwitch.first()) {
                AutoRechargeForegroundService.start(this@CasriDataAmtelApp)
            }
        }
    }

}

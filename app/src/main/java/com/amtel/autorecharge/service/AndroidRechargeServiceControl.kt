package com.amtel.autorecharge.service

import android.content.Context
import com.amtel.autorecharge.domain.automation.RechargeServiceControl
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Stops the automatic-recharge foreground service from non-service code. */
@Singleton
class AndroidRechargeServiceControl @Inject constructor(
    @ApplicationContext private val context: Context
) : RechargeServiceControl {

    override fun stop() {
        AutoRechargeForegroundService.stop(context)
    }
}

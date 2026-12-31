package com.amtel.autorecharge.service

import android.content.Context
import com.amtel.autorecharge.domain.usecase.UssdDialogAccessibilityState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Checks whether the user enabled this app's USSD dialog accessibility service. */
@Singleton
class UssdDialogAccessibilityStateImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : UssdDialogAccessibilityState {

    override fun isServiceEnabled(): Boolean = UssdDialogAccessibility.isEnabled(context)
}

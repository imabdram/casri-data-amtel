package com.amtel.autorecharge.di

import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.online.OnlineAuthRepository
import com.amtel.autorecharge.domain.automation.AccountAutomationCoordinator
import com.amtel.autorecharge.domain.automation.AutomaticRechargeSwitch
import com.amtel.autorecharge.domain.automation.OnlineSessionClearer
import com.amtel.autorecharge.domain.automation.RechargeServiceControl
import com.amtel.autorecharge.service.AndroidRechargeServiceControl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AccountAutomationModule {

    @Provides
    @Singleton
    fun provideAutomaticRechargeSwitch(settings: SettingsDataStore): AutomaticRechargeSwitch = settings

    @Provides
    @Singleton
    fun provideRechargeServiceControl(
        control: AndroidRechargeServiceControl
    ): RechargeServiceControl = control

    @Provides
    @Singleton
    fun provideOnlineSessionClearer(auth: OnlineAuthRepository): OnlineSessionClearer = auth

    @Provides
    @Singleton
    fun provideAccountAutomationCoordinator(
        masterSwitch: AutomaticRechargeSwitch,
        service: RechargeServiceControl,
        session: OnlineSessionClearer
    ): AccountAutomationCoordinator = AccountAutomationCoordinator(masterSwitch, service, session)
}

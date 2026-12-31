package com.amtel.autorecharge.di

import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.usecase.CallStateMonitor
import com.amtel.autorecharge.domain.usecase.IncomingSmsDatabaseOps
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import com.amtel.autorecharge.domain.usecase.RechargeQueue
import com.amtel.autorecharge.domain.usecase.RechargeSettings
import com.amtel.autorecharge.domain.usecase.SmsNotifier
import com.amtel.autorecharge.domain.usecase.UssdDialogAccessibilityState
import com.amtel.autorecharge.domain.usecase.UssdDialogConfirmer
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.notification.NotificationHelper
import com.amtel.autorecharge.service.AndroidCallStateMonitor
import com.amtel.autorecharge.service.AndroidRechargeOverlayController
import com.amtel.autorecharge.service.AndroidUssdDispatcher
import com.amtel.autorecharge.service.UssdDialogAccessibilityStateImpl
import com.amtel.autorecharge.service.UssdQueueManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PinPrivacySeamsModule {

    @Provides
    @Singleton
    fun provideRechargeSettings(settings: SettingsDataStore): RechargeSettings = settings

    @Provides
    @Singleton
    fun provideRechargeQueue(manager: UssdQueueManager): RechargeQueue = manager

    @Provides
    @Singleton
    fun provideIncomingSmsDatabaseOps(database: AppDatabase): IncomingSmsDatabaseOps = database

    @Provides
    @Singleton
    fun provideSmsNotifier(helper: NotificationHelper): SmsNotifier = helper

    @Provides
    @Singleton
    fun provideUssdDispatcher(dispatcher: AndroidUssdDispatcher): UssdDispatcher = dispatcher

    @Provides
    @Singleton
    fun provideRechargeOverlayController(controller: AndroidRechargeOverlayController): RechargeOverlayController = controller

    @Provides
    @Singleton
    fun provideCallStateMonitor(monitor: AndroidCallStateMonitor): CallStateMonitor = monitor

    @Provides
    @Singleton
    fun provideUssdDialogAccessibilityState(
        state: UssdDialogAccessibilityStateImpl
    ): UssdDialogAccessibilityState = state

    @Provides
    @Singleton
    fun provideUssdDialogConfirmer(
        confirmer: com.amtel.autorecharge.domain.usecase.DefaultUssdDialogConfirmer
    ): UssdDialogConfirmer = confirmer
}

package com.amtel.autorecharge.di

import com.amtel.autorecharge.domain.parser.AmtelConfirmParser
import com.amtel.autorecharge.domain.parser.EvcSmsParser
import com.amtel.autorecharge.domain.parser.MyCashSmsParser
import com.amtel.autorecharge.domain.parser.SahalSmsParser
import com.amtel.autorecharge.domain.parser.SmsParser
import com.amtel.autorecharge.domain.parser.SmsParserRegistry
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ParserModule {

    @Provides
    fun provideSahalParser(): SahalSmsParser = SahalSmsParser()

    @Provides
    fun provideMyCashParser(): MyCashSmsParser = MyCashSmsParser()

    @Provides
    fun provideEvcParser(): EvcSmsParser = EvcSmsParser()

    @Provides
    fun provideAmtelConfirmParser(): AmtelConfirmParser = AmtelConfirmParser()

    @Provides
    @Singleton
    fun provideSmsParserRegistry(
        sahal: SahalSmsParser,
        myCash: MyCashSmsParser,
        evc: EvcSmsParser,
        amtelConfirm: AmtelConfirmParser
    ): SmsParserRegistry {
        return SmsParserRegistry(listOf(sahal, myCash, evc, amtelConfirm))
    }
}

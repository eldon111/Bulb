package com.emathias.bulb.config

import com.emathias.bulb.model.converters.ScheduledItemJsonConverter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ApiModule {

    @Provides
    @Singleton
    fun providesScheduledItemJsonConverter(): ScheduledItemJsonConverter {
        return ScheduledItemJsonConverter()
    }
}

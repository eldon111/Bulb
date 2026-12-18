package com.emathias.bulb.db.converters

import androidx.room.TypeConverter
import com.emathias.bulb.model.Schedule

class ScheduleConverter {
    @TypeConverter
    fun fromString(value: String?): Schedule? = value?.let { Schedule.parse(it) }

    @TypeConverter
    fun toString(schedule: Schedule?): String? = schedule?.serialize()
}

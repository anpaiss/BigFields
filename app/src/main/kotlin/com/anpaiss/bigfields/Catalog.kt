package com.anpaiss.bigfields

import io.hammerhead.karooext.models.DataType
import io.hammerhead.karooext.models.DataType.Field
import io.hammerhead.karooext.models.DataType.Type

/**
 * Tutti i campi offerti. Ogni voce deve avere il suo <DataType> in
 * res/xml/extension_info.xml e il nome in strings.xml (CatalogTest lo verifica).
 *
 * Unità dei valori grezzi: velocità in m/s e distanze in m verificate con
 * BetterEta; TIME_TO_DESTINATION in ms verificato il 30/08. Le altre sono da
 * confermare sul Karoo: il log registra il primo valore grezzo di ogni campo
 * (riga "DATA").
 *
 * I valori d'esempio di distanze e dislivelli sono al massimo realistico
 * (999 km, 1000 m): l'anteprima mostra il caso che riempie di più la riga.
 */
object Catalog {

    val all: List<Metric> = listOf(
        Metric("speed",         Type.SPEED,                         "SPEED",        Kind.SPEED,             7.5),
        Metric("speed-3s",      Type.SMOOTHED_3S_AVERAGE_SPEED,     "SPEED 3S",     Kind.SPEED,             7.5),
        Metric("avg-speed",     Type.AVERAGE_SPEED,                 "AVG SPEED",    Kind.SPEED,             6.1),
        Metric("max-speed",     Type.MAX_SPEED,                     "MAX SPEED",    Kind.SPEED,            15.3),
        Metric("hr",            Type.HEART_RATE,                    "HEART RATE",   Kind.COUNT,           142.0, "BPM",  "188",  ZoneSource.HR),
        Metric("avg-hr",        Type.AVERAGE_HR,                    "AVG HR",       Kind.COUNT,           131.0, "BPM",  "188"),
        Metric("power",         Type.POWER,                         "POWER",        Kind.COUNT,           215.0, "W",    "888",  ZoneSource.POWER),
        Metric("power-3s",      Type.SMOOTHED_3S_AVERAGE_POWER,     "POWER 3S",     Kind.COUNT,           210.0, "W",    "888",  ZoneSource.POWER),
        Metric("avg-power",     Type.AVERAGE_POWER,                 "AVG POWER",    Kind.COUNT,           176.0, "W",    "888"),
        Metric("np",            Type.NORMALIZED_POWER,              "NORM POWER",   Kind.COUNT,           192.0, "W",    "888"),
        Metric("cadence",       Type.CADENCE,                       "CADENCE",      Kind.COUNT,            84.0, "RPM",  "188"),
        Metric("distance",      Type.DISTANCE,                      "DISTANCE",     Kind.DISTANCE,     999000.0),
        Metric("ride-time",     Type.RIDE_TIME,                     "RIDE TIME",    Kind.DURATION,    5025000.0),
        Metric("elapsed-time",  Type.ELAPSED_TIME,                  "ELAPSED",      Kind.DURATION,    5710000.0),
        Metric("clock",         null,                               "TIME",         Kind.CLOCK,             0.0),
        Metric("grade",         Type.ELEVATION_GRADE,               "GRADE",        Kind.GRADE,             7.4),
        Metric("altitude",      Type.PRESSURE_ELEVATION_CORRECTION, "ALTITUDE",     Kind.ELEVATION,       812.0),
        Metric("ascent",        Type.ELEVATION_GAIN,                "ASCENT",       Kind.ELEVATION,      1000.0),
        Metric("dist-to-dest",  Type.DISTANCE_TO_DESTINATION,       "TO DEST",      Kind.DISTANCE,     999000.0),
        Metric("time-to-dest",  Type.TIME_TO_DESTINATION,           "TIME TO DEST", Kind.DURATION_HM, 3480000.0, short = "TO DEST"),
        Metric("arrival",       Type.TIME_TO_DESTINATION,           "ARRIVAL",      Kind.ARRIVAL,     3480000.0),
        Metric("climb-left",    Type.ELEVATION_REMAINING,           "CLIMB LEFT",   Kind.ELEVATION,      1000.0),
        Metric("next-turn",     Type.DISTANCE_TO_NEXT_TURN,         "NEXT TURN",    Kind.SHORT_DISTANCE,  350.0),
        Metric("dist-to-top",   Type.DISTANCE_TO_TOP,               "TO TOP",       Kind.SHORT_DISTANCE, 2300.0),
        Metric("elev-to-top",   Type.ELEVATION_TO_TOP,              "UP TO TOP",    Kind.ELEVATION,       185.0),
        Metric("lap-time",      Type.ELAPSED_TIME_LAP,              "LAP TIME",     Kind.DURATION,     754000.0),
        Metric("lap-distance",  Type.DISTANCE_LAP,                  "LAP DIST",     Kind.DISTANCE,       5000.0),
        Metric("lap-avg-speed", Type.AVERAGE_SPEED_LAP,             "LAP SPEED",    Kind.SPEED,             6.6),
        Metric("lap-power",     Type.POWER_LAP,                     "LAP POWER",    Kind.COUNT,           188.0, "W",    "888"),
        Metric("temperature",   Type.TEMPERATURE,                   "TEMP",         Kind.TEMPERATURE,      21.0),
        Metric("battery",       Type.BATTERY_PERCENT,               "BATTERY",      Kind.PERCENT,          64.0),
        Metric("calories",      Type.CALORIES,                      "CALORIES",     Kind.COUNT,           512.0, "KCAL", "8888"),
        // The Karoo's GPS accuracy (9/12/2026): metres from its location stream, no permission of ours; coloured by itself
        Metric("gps",           Type.LOCATION,                      "GPS ACCURACY", Kind.SHORT_DISTANCE,    4.0, zone = ZoneSource.GPS, field = Field.LOC_ACCURACY, short = "GPS"),
        // Our other extensions (12/11/2026): what they publish as a number, read with the right key and unit.
        // BetterETA: minutes for arrival and time to go, seconds for Way Home and the next point, -1 = no estimate yet.
        // Way Home's minutes from BetterETA's "minutes left" stream: the Karoo passes another extension only the
        // main value of a stream, so the "allowance" key of eta-way-home never arrived (16/11/2026)
        Metric("be-way-home", DataType.dataTypeId("better-eta", "eta-way-home-left"), "WAY HOME", Kind.MINUTES, 38.0, "", field = Field.SINGLE, scale = 1.0 / 60.0, negativeIsMissing = false),
        Metric("be-home-at", DataType.dataTypeId("better-eta", "eta-way-home"), "HOME AT", Kind.ARRIVAL, 2880000.0, "", field = Field.SINGLE, scale = 1000.0, negativeIsMissing = true),
        Metric("be-arrival", DataType.dataTypeId("better-eta", "eta-absolute"), "BETTER ETA", Kind.ARRIVAL, 3480000.0, "", field = Field.SINGLE, scale = 60_000.0, negativeIsMissing = true),
        Metric("be-to-go", DataType.dataTypeId("better-eta", "eta-remaining"), "BETTER TO GO", Kind.DURATION_HM, 3480000.0, "", field = Field.SINGLE, scale = 60_000.0, negativeIsMissing = true, short = "TO GO"),
        Metric("be-next-poi", DataType.dataTypeId("better-eta", "eta-next-poi"), "NEXT POINT", Kind.ARRIVAL, 1500000.0, "", field = Field.SINGLE, scale = 1000.0, negativeIsMissing = true),
        Metric("bosch-battery", DataType.dataTypeId("bosch-data", "bike_battery"), "BIKE BATTERY", Kind.PERCENT, 64.0, "", field = null, scale = 1.0, negativeIsMissing = false, short = "BIKE BATT"),
        Metric("bestie-battery", DataType.dataTypeId("bosch-data", "board_battery"), "BESTIE BATT", Kind.PERCENT, 87.0, "", field = null, scale = 1.0, negativeIsMissing = false, short = "BESTIE"),
        Metric("bosch-power", DataType.dataTypeId("bosch-data", "bike_power"), "RIDER POWER", Kind.COUNT, 180.0, "W", field = null, scale = 1.0, negativeIsMissing = false, short = "RIDER  W"),
        Metric("range-arrival", DataType.dataTypeId("bosch-range", "compact"), "BATT AT END", Kind.PERCENT, 23.0, "", field = null, scale = 1.0, negativeIsMissing = false, short = "END BATT"),
        Metric("range-margin", DataType.dataTypeId("bosch-range", "margin"), "BATT MARGIN", Kind.PERCENT, 21.0, "", template = "-88", field = null, scale = 1.0, negativeIsMissing = false, short = "MARGIN"),
        Metric("range-extra-climb", DataType.dataTypeId("bosch-range", "extra_climb"), "EXTRA CLIMB", Kind.ELEVATION, 420.0, "", field = null, scale = 1.0, negativeIsMissing = false, short = "EXTRA UP"),
        // RouteProfile (14/11/2026): the climbs ahead, metres and %, -1 = no climb ahead.
        Metric("rp-to-climb", DataType.dataTypeId("routeprofile", "to-climb"), "TO CLIMB", Kind.SHORT_DISTANCE, 1200.0, "", field = null, scale = 1.0, negativeIsMissing = true),
        Metric("rp-to-top", DataType.dataTypeId("routeprofile", "to-top"), "TO TOP", Kind.SHORT_DISTANCE, 3700.0, "", field = null, scale = 1.0, negativeIsMissing = true),
        Metric("rp-up-to-top", DataType.dataTypeId("routeprofile", "up-to-top"), "UP TO TOP", Kind.ELEVATION, 245.0, "", field = null, scale = 1.0, negativeIsMissing = true),
        Metric("rp-grade-to-top", DataType.dataTypeId("routeprofile", "grade-to-top"), "TOP GRADE", Kind.GRADE, 8.0, "", field = null, scale = 1.0, negativeIsMissing = true),
        // RideSafe (was NoExit, 2/12/2026): the next change of MTB difficulty on the route, grade 0-5 and metres, -1 = none.
        Metric("nx-grade", DataType.dataTypeId("ridesafe", "next-grade"), "NEXT GRADE", Kind.COUNT, 4.0, "S", template = "8", field = null, scale = 1.0, negativeIsMissing = true, short = "NEXT S"),
        Metric("nx-distance", DataType.dataTypeId("ridesafe", "next-distance"), "NEXT GRADE IN", Kind.SHORT_DISTANCE, 1200.0, "", field = null, scale = 1.0, negativeIsMissing = true, short = "NEXT S IN"),
        Metric("nx-length", DataType.dataTypeId("ridesafe", "next-length"), "NEXT GRADE LONG", Kind.SHORT_DISTANCE, 20.0, "", field = null, scale = 1.0, negativeIsMissing = true, short = "S LONG"),
        // RideSafe (4/12/2026): ice risk where the rider is 0-2, route or not (-1 not yet, -2 no weather), metres to the
        // next zone on the route (-1 none, -2 not known), coloured by the risk here and by the next zone's: half and half, "END" in
        // the colour of here when nothing changes to the end of the route (7/12/2026).
        Metric("ice-now", DataType.dataTypeId("ridesafe", "ice-here"), "ICE RISK", Kind.ICE_LEVEL, 1.0, "", zone = ZoneSource.ICE_NOW, field = null, scale = 1.0, negativeIsMissing = true, short = "ICE"),
        Metric("ice-next", DataType.dataTypeId("ridesafe", "ice-next"), "ICE CHANGE IN", Kind.SHORT_DISTANCE, 350.0, "", zone = ZoneSource.ICE_NEXT, field = null, scale = 1.0, negativeIsMissing = true, short = "ICE IN",
            zoneLeft = ZoneSource.ICE_NOW, noneText = "END"),
        // BetterETA: the next climb's top, seconds (its own model; never the Karoo's times), -1 = no climb ahead.
        Metric("be-top-at", DataType.dataTypeId("better-eta", "eta-top-at"), "AT THE TOP", Kind.ARRIVAL, 1440000.0, "", field = Field.SINGLE, scale = 1000.0, negativeIsMissing = true),
        Metric("be-time-to-top", DataType.dataTypeId("better-eta", "eta-time-to-top"), "TIME TO TOP", Kind.DURATION_HM, 1440000.0, "", field = Field.SINGLE, scale = 1000.0, negativeIsMissing = true, short = "TOP IN"),
        // BetterETA: the distance to the farthest point of the route (the turnaround, or the top of a loop), m, -1 = not yet.
        Metric("be-far-point", DataType.dataTypeId("better-eta", "eta-farthest"), "TO FAR POINT", Kind.DISTANCE, 12400.0, "", field = Field.SINGLE, scale = 1.0, negativeIsMissing = true, short = "FAR PT"),
    )

    fun byTypeId(typeId: String): Metric? = all.firstOrNull { it.typeId == typeId }
}

package com.anpaiss.bigfields

import io.hammerhead.karooext.models.DataType

/** Come si legge e si scrive un valore grezzo del Karoo. */
enum class Kind {
    SPEED,          // m/s
    DISTANCE,       // m, mostrato in km/mi con un decimale
    SHORT_DISTANCE, // m, in metri sotto 1 km (svolta, cima della salita)
    ELEVATION,      // m
    GRADE,          // %
    COUNT,          // numero intero con unità fissa (bpm, W, rpm, kcal)
    PERCENT,        // %
    TEMPERATURE,    // °C
    DURATION,       // ms, h:mm:ss
    DURATION_HM,    // ms, h:mm
    ARRIVAL,        // ms che mancano all'arrivo, mostrati come ora locale h:mm
    MINUTES,        // minuti interi con segno (Way Home di BetterETA: negativo = già tardi)
    CLOCK,          // ora locale, nessun dato Karoo
    ICE_LEVEL,      // rischio ghiaccio di RideSafe 0-2, scritto LOW, MED, HIGH
}

/** Zona che colora il campo negli stili che hanno colori di stato. */
enum class ZoneSource(val karooType: String, val iceLevel: Boolean = false, val gpsAccuracy: Boolean = false) {
    HR(DataType.Type.HR_ZONE),
    POWER(DataType.Type.POWER_ZONE),
    /** RideSafe's ice risk here and of the next zone, 0-2: coloured green, orange, red (zones 3, 4, 5). */
    ICE_NOW(DataType.dataTypeId("ridesafe", "ice-here"), iceLevel = true),
    ICE_NEXT(DataType.dataTypeId("ridesafe", "ice-next-level"), iceLevel = true),
    /** The Karoo's own GPS accuracy, metres: green up to 5 m, orange up to 15 m, red beyond (zones 3, 4, 5). */
    GPS(DataType.Type.LOCATION, gpsAccuracy = true),
    ;

    /** The zone 1..5 that colours the field, from the value of [karooType]. */
    fun zoneOf(v: Double): Int? =
        // 0 is "below zone 1 / no zone": the accent colour, not zone 1's grey (Gemini 7.A.3); 6-7 stay zone 5
        if (gpsAccuracy) when { v < 0 -> null; v <= GPS_GOOD_M -> 3; v <= GPS_FAIR_M -> 4; else -> 5 }
        else if (!iceLevel) v.toInt().takeIf { it >= 1 } else when (v.toInt()) { 0 -> 3; 1 -> 4; 2 -> 5; else -> null }

    /** Always in colour, in every style: the colour is what the field says (ice risk, GPS). */
    val alwaysColoured: Boolean get() = iceLevel || gpsAccuracy

    private companion object {
        const val GPS_GOOD_M = 5.0
        const val GPS_FAIR_M = 15.0
    }
}

/**
 * Un campo di BigFields: [typeId] è l'id nell'estensione (extension_info.xml),
 * [karooType] il dato nativo da cui legge (null = nessuno, vedi [Kind.CLOCK]).
 * [unitLabel] vale solo per [Kind.COUNT]; [sample] è il valore grezzo mostrato
 * nell'anteprima dell'editor profili; [template] sostituisce la larghezza tipica
 * del [Kind] (vedi [NumberPadding]).
 *
 * I dati delle nostre altre estensioni (TYPE_EXT::<estensione>::<campo>): [field] è la
 * chiave da leggere nel DataPoint (null = quella attesa del catalogo o l'unica), [scale]
 * porta il valore nell'unità del [Kind] (es. minuti -> ms), e con [negativeIsMissing] un
 * valore negativo è "nessun dato" (BetterETA pubblica -1 finché non ha una stima).
 */
data class Metric(
    val typeId: String,
    val karooType: String?,
    val label: String,
    val kind: Kind,
    val sample: Double,
    val unitLabel: String = "",
    val template: String? = null,
    val zone: ZoneSource? = null,
    val field: String? = null,
    val scale: Double = 1.0,
    val negativeIsMissing: Boolean = false,
    /** Didascalia per le celle strette, dove [label] non sta (16/11: "BIKE BAT…" in una mezza cella). */
    val short: String? = null,
    /** The zone of the field's left half ([FieldStyle.colorsForSplit]); null = one colour. */
    val zoneLeft: ZoneSource? = null,
    /** Shown for a negative value instead of "--", in the left zone's colour (RideSafe: no change to the end). */
    val noneText: String? = null,
)

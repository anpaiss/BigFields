package com.anpaiss.bigfields

import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Letture comuni a campi singoli e campi pagina. */

fun ViewConfig.align(): Align = when (alignment) {
    ViewConfig.Alignment.LEFT -> Align.LEFT
    ViewConfig.Alignment.CENTER -> Align.CENTER
    ViewConfig.Alignment.RIGHT -> Align.RIGHT
}

/**
 * Richieste di ridisegno per tutti i campi. Mentre l'app delle impostazioni è
 * in primo piano la schermata di corsa del Karoo è in pausa e può perdere
 * l'ultimo aggiornamento (prima prova 25/09: pagina rimasta a metà tra due
 * stili). L'app, chiudendosi, chiede a tutti i campi di ridisegnarsi.
 */
object Redraw {
    val requests = MutableStateFlow(0L)
}

/** Aspetto in corsa: la fascia per il banner vale solo mentre si naviga, fuori il banner non c'è. */
fun rideLook(hub: BigFieldsExtension): Flow<Prefs.Look> =
    combine(hub.look, hub.navigating) { look, nav -> look.copy(bannerRoom = look.bannerRoom && nav) }

/** Aspetto nell'editor profili: niente fascia, la cella è piccola e il banner lì non c'è. */
fun previewLook(hub: BigFieldsExtension): Flow<Prefs.Look> = hub.look.map { it.copy(bannerRoom = false) }

/** Quello che arriva dal Karoo per un dato: valore grezzo, zona, istante. */
data class RowInput(val raw: Double?, val zone: Int?, val now: Long, val zoneLeft: Int? = null, val none: Boolean = false)

/** Dati in corsa di un dato, aggiornati a ogni valore, zona o scatto d'orologio. */
fun rowInput(metric: Metric, hub: BigFieldsExtension): Flow<RowInput> =
    combine(values(metric, hub).orNullAfter(SILENT_STREAM_MS), zones(metric.zone, hub).orNullAfter(SILENT_STREAM_MS),
        zones(metric.zoneLeft, hub).orNullAfter(SILENT_STREAM_MS), ticks(metric)) { raw, zone, left, now ->
        // -1 with a [Metric.noneText] is "none" (RideSafe: no change to the end); other negatives are missing
        // (-2: no route, no weather), not END (Gemini 17.Q)
        when {
            metric.noneText != null && raw != null && raw == -1.0 -> RowInput(null, zone, now, left, none = true)
            metric.noneText != null && raw != null && raw < 0 -> RowInput(null, zone, now, left)
            else -> RowInput(raw, zone, now, left)
        }
    }

/**
 * A stream with nothing to say after this long counts as "no value": combine() waits for every input, so one
 * silent stream (an extension not installed, a zone that never comes) kept the field blank, and on a Big Page
 * the other row too (Gemini 7.A.1, 6/12/2026). Not at once: a "--" before the first real value would flash.
 */
private const val SILENT_STREAM_MS = 3_000L

private const val GPS_LOG_MS = 30_000L

/** [this], with a null first if it has sent nothing within [ms]. */
fun <T> Flow<T?>.orNullAfter(ms: Long): Flow<T?> = channelFlow {
    val fallback = launch { delay(ms); send(null) }
    collect { fallback.cancel(); send(it) }
}

/** Anteprima nell'editor profili: valore d'esempio, zona 3 per vedere i colori. */
fun previewInput(metric: Metric): Flow<RowInput> =
    flowOf(RowInput(metric.sample, if (metric.zoneLeft != null) 4 else 3, System.currentTimeMillis(), zoneLeft = 3))

/**
 * Il frame di un dato con un aspetto dato. Una pagina calcola tutte le righe
 * con lo stesso aspetto nello stesso passaggio: righe calcolate ognuna per
 * conto suo davano un disegno intermedio con stili diversi (25/09).
 */
fun frameOf(metric: Metric, input: RowInput, look: Prefs.Look, units: Units, align: Align): FieldFrame {
    val shown = input.raw ?: if (look.sampleValues) metric.sample else null
    val zone = input.zone ?: if (look.sampleValues) 3 else null
    return FieldFrames.frame(metric, shown, zone, look, units, align, input.now, zoneLeft = input.zoneLeft, none = input.none)
}

/** Valore grezzo del dato; null quando manca. Registra nel log il primo stato e i cambi di stato. */
private fun values(metric: Metric, hub: BigFieldsExtension): Flow<Double?> {
    val type = metric.karooType ?: return flowOf(0.0)
    var logged = false
    var loggedFields = false
    var lastKind: String? = null
    var lastGpsLog = 0L
    return hub.stream(type).onEach { state ->
        if (!logged) {
            logged = true
            FieldLog.shared?.log("DATA", "${metric.typeId} <- $type primo stato: " +
                if (state is StreamState.Streaming) "valori=${state.dataPoint.values}" else state.toString())
        }
        // Cambi di stato (sensore che si collega o si perde), non ogni valore
        val kind = state::class.simpleName
        if (lastKind != null && kind != lastKind) {
            FieldLog.shared?.debug("DATA", "${metric.typeId}: $lastKind -> $kind" +
                if (state is StreamState.Streaming) " valori=${state.dataPoint.values}" else "")
        }
        lastKind = kind
        // GPS accuracy in the log every half minute, to look back at how good the fix was along a ride (Andrea 9/12/2026)
        if (metric.zone == ZoneSource.GPS && state is StreamState.Streaming) {
            val now = System.currentTimeMillis()
            if (now - lastGpsLog >= GPS_LOG_MS) {
                lastGpsLog = now
                FieldLog.shared?.log("GPS", "accuracy ${state.dataPoint.values[metric.field]?.let { "%.1f m".format(java.util.Locale.US, it) } ?: "--"}")
            }
        }
    }.map { state ->
        val values = (state as? StreamState.Streaming)?.dataPoint?.values ?: return@map null
        val expected = metric.field ?: ValuePicker.fieldOf[metric.typeId]
        val v = ValuePicker.pick(values, expected, strict = metric.field != null)
            ?.let { if (metric.negativeIsMissing && it < 0 && metric.noneText == null) null else it * metric.scale }
        // Più valori insieme: una riga di log la prima volta, per verificare il campo scelto
        if (values.size > 1 && !loggedFields) {
            loggedFields = true
            FieldLog.shared?.log("DATA", "${metric.typeId}: valori multipli ${values.keys}, " +
                "letto ${expected ?: "nessun campo atteso"} = $v")
        }
        v
    }
}

private fun zones(zone: ZoneSource?, hub: BigFieldsExtension): Flow<Int?> {
    zone ?: return flowOf(null)
    return hub.stream(zone.karooType).map { state ->
        (state as? StreamState.Streaming)?.dataPoint?.values
            ?.let { ValuePicker.pick(it, ValuePicker.zoneFieldOf[zone]) }?.let(zone::zoneOf)
    }
}

/** Orologio a 1 s solo per i dati che cambiano col tempo; gli altri un istante fisso. */
private fun ticks(metric: Metric): Flow<Long> =
    if (metric.kind == Kind.CLOCK || metric.kind == Kind.ARRIVAL) flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    } else flowOf(0L)

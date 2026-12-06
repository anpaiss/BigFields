package com.anpaiss.bigfields

import android.content.Context
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.Emitter
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Campo pagina [page]: i dati scelti nell'app, in righe uguali (vedi [Pages]). */
class BigPageDataType(
    extension: String,
    private val page: Int,
    private val hub: BigFieldsExtension,
) : DataTypeImpl(extension, Pages.typeId(page)) {

    /** Nessun valore numerico unico da offrire: il campo è solo grafico. */
    override fun startStream(emitter: Emitter<StreamState>) {
        emitter.onNext(StreamState.NotAvailable)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        FieldLog.shared?.log("VIEW", "startView ${Pages.typeId(page)} size=${config.viewSize} " +
            "grid=${config.gridSize} preview=${config.preview}")
        val align = config.align()
        val dims = cellDims(context.resources)
        val (cellW, cellH) = config.viewSize
        var loggedSize = false
        val stats = RedrawStats(Pages.typeId(page))
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope.launch {
            emitter.onNext(UpdateGraphicConfig(showHeader = false))

            val look = if (config.preview) previewLook(hub) else rideLook(hub)
            val ids = hub.pageRows.map { it[page - 1] }.distinctUntilChanged()
            // Dati di tutte le righe insieme, poi un solo aspetto per tutte: niente
            // disegni intermedi con righe in stili diversi.
            val inputs: Flow<List<Pair<Metric, RowInput>>> = ids.flatMapLatest { ids ->
                val metrics = ids.mapNotNull { Catalog.byTypeId(it) }
                combine(metrics.map { if (config.preview) previewInput(it) else rowInput(it, hub) }) {
                    metrics.zip(it.toList())
                }
            }
            // The frames first, distinct: the clock ticks every second but shows h:mm, and the digit heights
            // are measured only when a frame changed (Gemini 7.A.4). Narrow cells get the short caption, as
            // in the single field.
            val frames = combine(inputs, look, hub.units) { rows, l, units ->
                rows.map { (m, input) ->
                    val f = frameOf(m, input, l, units, align)
                    f.copy(label = CellGeometry.fittingLabel(cellW, f.label, m.label, m.short))
                } to l.style
            }.distinctUntilChanged()
            val drawings = frames.map { (rows, style) -> PageRenderer.drawing(rows, cellW, cellH, dims, style) }
            // Tornando visibile o alla chiusura dell'app il campo ridisegna sempre, anche
            // se per lui il disegno non è cambiato: il Karoo può averne perso uno (vedi Redraw).
            // The redraw request before the visibility filter: a hidden page does not draw (Gemini 7.A.2).
            val requested = combine(drawings, Redraw.requests) { d, _ -> d }
            val shown = if (config.preview) requested else requested.whileVisible(hub.visibleDataTypeIds, dataTypeId)

            shown.collect { d ->
                if (!loggedSize) {
                    loggedSize = true
                    FieldLog.shared?.log("VIEW", "${Pages.typeId(page)} ${d.frames.size} righe, " +
                        "area numero ${d.w}x${d.h} px, cifre ${d.digitH.toInt()} px")
                }
                val t0 = System.currentTimeMillis()
                try {
                    emitter.updateView(PageRenderer.remoteViews(context.packageName, d))
                } catch (e: Exception) {
                    FieldLog.shared?.error("ERR", "Disegno di ${Pages.typeId(page)} fallito", e)
                }
                stats.record(d.frames.joinToString(" | ") { "'${it.text}'" } + " cifre ${d.digitH.toInt()} px",
                    System.currentTimeMillis() - t0)
            }
        }
        emitter.setCancellable {
            FieldLog.shared?.log("VIEW", "stop ${Pages.typeId(page)}")
            scope.cancel()
        }
    }
}

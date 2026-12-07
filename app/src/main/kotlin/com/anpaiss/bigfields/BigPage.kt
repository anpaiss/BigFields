package com.anpaiss.bigfields

import android.widget.RemoteViews

/**
 * Campi pagina: un solo campo nell'editor del Karoo che occupa la pagina e
 * dentro disegna 1 o [MAX_ROWS] dati in righe di altezza uguale. Nel Karoo 3
 * l'altezza dei campi la decide l'editor (due campi grafici = 21 e 39 righe su
 * 60, 25/09): solo così la divisione la scegliamo noi, come per la dashboard
 * di BetterEta.
 */
object Pages {
    const val COUNT = 4
    // Due righe al massimo (Andrea, 28/09): con tre righe le cifre scendono a
    // ~133 px, quanto i campi nativi (~130 px), e il vantaggio in dimensione
    // sparisce. Con due righe 180 px contro 130.
    const val MAX_ROWS = 2

    fun typeId(page: Int) = "page-$page"

    /** Le pagine che Andrea usa di solito (25/09). */
    val defaults: List<List<String>> = listOf(
        listOf("distance", "ascent"),               // fatto
        listOf("dist-to-dest", "climb-left"),       // da fare
        listOf("arrival", "time-to-dest"),          // ETA nativa, confronto con BetterEta
        listOf("altitude", "grade"),                // accanto al grafico altimetrico
    )

    /** Righe valide: solo dati del catalogo, al massimo [MAX_ROWS]; vuoto = default. */
    fun sanitize(page: Int, ids: List<String>): List<String> =
        ids.filter { Catalog.byTypeId(it) != null }.take(MAX_ROWS).ifEmpty { defaults[page - 1] }
}

/** Cosa disegnare in un campo pagina: una riga per frame, cifre alte uguali. */
data class PageDrawing(
    val frames: List<FieldFrame>,
    val w: Int,
    val h: Int,
    val digitH: Float,
    val separator: Int,
    /** Didascalie piccole: cella bassa, come l'anteprima dell'elenco campi. */
    val compact: Boolean = false,
)

object PageRenderer {

    private val ROW = intArrayOf(R.id.row_1, R.id.row_2)
    private val LEFT = intArrayOf(R.id.row_1_left, R.id.row_2_left)
    private val RIGHT = intArrayOf(R.id.row_1_right, R.id.row_2_right)
    private val LABEL = intArrayOf(R.id.tv_label_1, R.id.tv_label_2)
    private val VALUE = intArrayOf(R.id.iv_value_1, R.id.iv_value_2)

    /** Area delle righe e altezza delle cifre: la più bassa tra le righe, così sono tutte uguali. */
    fun drawing(allFrames: List<FieldFrame>, cellW: Int, cellH: Int, dims: CellDims, style: FieldStyle): PageDrawing {
        val head = allFrames.first()
        // the band only where it leaves room for the digits (CellGeometry.bandFits)
        val banded = if (head.bannerBand && !CellGeometry.bandFits(cellH, dims, head.showLabel, allFrames.size))
            allFrames.map { it.copy(bannerBand = false) } else allFrames
        // small captions where the normal ones leave the digits no room (CellGeometry.pageLabelFits)
        val compact = banded.first().showLabel && !banded.first().bannerBand &&
            !CellGeometry.pageLabelFits(cellW, cellH, dims, banded.size, band = false)
        val frames = if (compact) banded.map { it.copy(bannerBand = false) } else banded
        val first = frames.first()
        val (w, h) = CellGeometry.pageRowArea(cellW, cellH, if (compact) CellGeometry.compact(dims) else dims,
            frames.size, first.showLabel, first.bannerBand)
        val digitH = frames.minOf { NumberRenderer.maxDigitHeight(it.template, w, h, it.font) }.toInt().toFloat()
        return PageDrawing(frames, w, h, digitH, style.separator, compact)
    }

    fun remoteViews(packageName: String, d: PageDrawing): RemoteViews {
        val first = d.frames.first()
        val views = RemoteViews(packageName,
            if (d.compact) compactLayout(d.frames.size) else layoutFor(d.frames.size, first.showLabel, first.bannerBand))
        views.setInt(R.id.root, "setBackgroundColor", d.separator)
        d.frames.forEachIndexed { i, f ->
            val c = f.colors
            if (c.bgRes != null) views.setInt(ROW[i], "setBackgroundResource", c.bgRes)
            else views.setInt(ROW[i], "setBackgroundColor", c.fill)
            views.setInt(LEFT[i], "setBackgroundColor", if (c.fillRight != null) c.fill else 0)   // Gemini 17.Q.1
            views.setInt(RIGHT[i], "setBackgroundColor", c.fillRight ?: 0)
            views.setTextColor(LABEL[i], c.label)
            views.setTextViewText(LABEL[i], f.label)
            views.setImageViewBitmap(VALUE[i], NumberRenderer.render(f.text, f.align, d.w, d.h, d.digitH, f.font))
            views.setInt(VALUE[i], "setColorFilter", c.value)
        }
        return views
    }

    private fun layoutFor(rows: Int, label: Boolean, band: Boolean): Int = when (rows.coerceIn(1, Pages.MAX_ROWS)) {
        1 -> pick(label, band, R.layout.view_big_page_1, R.layout.view_big_page_1_band, R.layout.view_big_page_1_bare, R.layout.view_big_page_1_bare_band)
        else -> pick(label, band, R.layout.view_big_page_2, R.layout.view_big_page_2_band, R.layout.view_big_page_2_bare, R.layout.view_big_page_2_bare_band)
    }

    private fun compactLayout(rows: Int): Int =
        if (rows.coerceIn(1, Pages.MAX_ROWS) == 1) R.layout.view_big_page_1_compact else R.layout.view_big_page_2_compact

    private fun pick(label: Boolean, band: Boolean, plain: Int, withBand: Int, bare: Int, bareBand: Int) = when {
        label && band -> withBand
        label -> plain
        band -> bareBand
        else -> bare
    }
}

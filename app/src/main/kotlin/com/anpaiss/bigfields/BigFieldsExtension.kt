package com.anpaiss.bigfields

import android.content.SharedPreferences
import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.extension.KarooExtension
import io.hammerhead.karooext.models.ActiveRidePage
import io.hammerhead.karooext.models.OnNavigationState
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.StreamState
import io.hammerhead.karooext.models.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * L'estensione: un campo grafico per ogni voce del [Catalog]. Tiene la
 * connessione al Karoo e le poche cose che servono a tutti i campi: unità del
 * profilo utente e campi della pagina visibile.
 */
class BigFieldsExtension : KarooExtension("big-fields", BuildConfig.VERSION_NAME) {

    private lateinit var karooSystem: KarooSystemService
    private lateinit var log: FieldLog
    private lateinit var prefs: Prefs

    // Campo, non variabile locale: SharedPreferences tiene gli ascoltatori con
    // riferimenti deboli (vedi Prefs.register).
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> readPrefs() }
    private val _look = MutableStateFlow(Prefs.Look(FieldStyle.DEFAULT, true))
    private val _pageRows = MutableStateFlow(Pages.defaults)

    /** Aspetto scelto nell'app, per tutti i campi. */
    val look: StateFlow<Prefs.Look> = _look

    /** Righe dei campi pagina, indice 0 = Big Page 1. */
    val pageRows: StateFlow<List<List<String>>> = _pageRows
    private val consumerIds = mutableListOf<String>()   // filled once in the connect callback, emptied in onDestroy: under its lock
    /**
     * karoo-ext keeps the consumers across a reconnection and registers them again by itself, but calls the
     * connect callback again: subscribing there each time doubled them (Gemini 7.A.5, 6/12/2026).
     */
    private var subscribed = false

    private val connected = MutableStateFlow(false)
    private val _units = MutableStateFlow(Units())
    private val _visible = MutableStateFlow<Set<String>?>(null)
    private val _navigating = MutableStateFlow(false)
    // Altezza massima delle cifre di ogni vista aperta: chiave della vista -> (dato, px)
    private val _digitHeights = MutableStateFlow<Map<String, Pair<String, Float>>>(emptyMap())

    val units: StateFlow<Units> = _units

    // Id completi dei dati sulla pagina che l'utente sta guardando.
    // null = non ancora noto: tutti i campi disegnano (vedi whileVisible).
    val visibleDataTypeIds: StateFlow<Set<String>?> = _visible

    // Navigazione attiva (route o destinazione). L'SDK non dice quando il Karoo
    // mostra il banner "next cue" in fondo alla pagina; il banner esiste solo
    // in navigazione, quindi la fascia per il banner vale solo qui.
    val navigating: StateFlow<Boolean> = _navigating

    override val types by lazy {
        (1..Pages.COUNT).map { BigPageDataType(extension, it, this) } +
            Catalog.all.map { BigFieldDataType(extension, it, this) }
    }

    override fun onCreate() {
        super.onCreate()
        log = FieldLog.get(applicationContext)
        prefs = Prefs(applicationContext)
        readPrefs()
        prefs.register(prefsListener)
        NumberRenderer.init(applicationContext)
        val dm = resources.displayMetrics
        log.log("SYS", "=== BigFields avviato: schermo ${dm.widthPixels}x${dm.heightPixels} px, " +
            "density ${dm.density}, fontScale ${resources.configuration.fontScale}, campi ${Catalog.all.size}")

        karooSystem = KarooSystemService(applicationContext)
        karooSystem.connect { ok ->
            log.log("SYS", "Karoo connesso: $ok")
            connected.value = ok
            if (!ok) return@connect
            synchronized(consumerIds) {
                if (subscribed) return@connect
                subscribed = true

            consumerIds += karooSystem.addConsumer(
                UserProfile.Params, { _ -> }, {}
            ) { profile: UserProfile ->
                val u = profile.preferredUnit
                val next = Units(
                    imperialDistance = u.distance == UserProfile.PreferredUnit.UnitType.IMPERIAL,
                    imperialElevation = u.elevation == UserProfile.PreferredUnit.UnitType.IMPERIAL,
                    imperialTemperature = u.temperature == UserProfile.PreferredUnit.UnitType.IMPERIAL,
                )
                if (next != _units.value) log.log("SYS", "Unità: $next")
                _units.value = next
            }

            consumerIds += karooSystem.addConsumer(
                OnNavigationState.Params, { _ -> }, {}
            ) { event: OnNavigationState ->
                val nav = event.state !is OnNavigationState.NavigationState.Idle
                if (nav != _navigating.value) log.log("NAV", "Navigazione ${if (nav) "attiva" else "ferma"}: ${event.state::class.simpleName}")
                _navigating.value = nav
            }

            // Anche la misura della prima prova: com'è fatta ogni pagina (griglia 60 = altezza intera)
            consumerIds += karooSystem.addConsumer(
                ActiveRidePage.Params, { _ -> }, {}
            ) { event: ActiveRidePage ->
                val ids = event.page.elements.map { it.dataTypeId }.toSet()
                if (ids != _visible.value) {
                    log.log("PAGE", "Pagina visibile: " + event.page.elements.joinToString {
                        "${it.dataTypeId.removePrefix("TYPE_")} ${it.gridSize.first}x${it.gridSize.second}"
                    })
                }
                _visible.value = ids
            }
            }
        }
    }

    fun reportDigitHeight(viewKey: String, dataTypeId: String, px: Float) {
        _digitHeights.update { it + (viewKey to (dataTypeId to px)) }
    }

    fun forgetView(viewKey: String) {
        _digitHeights.update { it - viewKey }
    }

    /** Altezze massime delle cifre dei nostri campi sulla pagina visibile (tutti, se non è nota). */
    fun pageDigitHeights(): Flow<List<Float>> = combine(_digitHeights, _visible) { m, visible ->
        m.values.filter { visible == null || it.first in visible }.map { it.second }
    }.distinctUntilChanged()

    /** Stato di un dato del Karoo, come Flow; si iscrive quando la connessione è pronta. */
    fun stream(karooType: String): Flow<StreamState> = callbackFlow {
        connected.first { it }
        val id = karooSystem.addConsumer(
            OnStreamState.StartStreaming(karooType),
            // an error is "no data" for the field, not silence that keeps its page from drawing (Gemini 7.A.1)
            { err -> log.log("ERR", "Stream $karooType: $err"); trySend(StreamState.NotAvailable) },
            { close() },
        ) { event: OnStreamState -> trySend(event.state) }
        awaitClose { karooSystem.removeConsumer(id) }
    }

    private fun readPrefs() {
        _look.value = prefs.look()
        _pageRows.value = (1..Pages.COUNT).map { prefs.pageRows(it) }
    }

    override fun onDestroy() {
        log.log("SYS", "=== BigFields fermato")
        prefs.unregister(prefsListener)
        synchronized(consumerIds) {
            consumerIds.forEach { karooSystem.removeConsumer(it) }
            consumerIds.clear()
        }
        karooSystem.disconnect()
        super.onDestroy()
    }
}

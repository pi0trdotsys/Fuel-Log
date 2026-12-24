package app.tankowanie.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import app.tankowanie.data.Entry
import app.tankowanie.data.EntryDao
import app.tankowanie.data.Kind
import app.tankowanie.data.Snapshot
import app.tankowanie.data.amount
import app.tankowanie.data.formatConsumption
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.frequentTrips
import app.tankowanie.data.parseKm
import app.tankowanie.data.parseLitres
import app.tankowanie.data.parseMoney
import app.tankowanie.data.title
import app.tankowanie.tr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Liczba wierszy i ich tytuły są stałe, zmienia się tylko drugi wiersz tekstu. Dzięki temu
 * odświeżenie nie zużywa limitu pięciu kroków, po którym Android Auto zamyka aplikację.
 */
class HomeScreen(
    carContext: CarContext,
    private val dao: EntryDao,
    snapshots: Flow<Snapshot>,
) : Screen(carContext) {
    private var snapshot: Snapshot? = null
    private var saving = false

    init {
        lifecycleScope.launch {
            snapshots.collect {
                snapshot = it
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val header = Header.Builder()
            .setTitle(tr("Tankowanie", "Fuel Log"))
            .setStartHeaderAction(Action.APP_ICON)
            .build()
        val template = ListTemplate.Builder().setHeader(header)
        val snapshot = snapshot ?: return template.setLoading(true).build()
        val forecast = snapshot.forecast
        val advice = forecast?.advice

        val list = ItemList.Builder()
            .addItem(link(tr("Dodaj tankowanie", "Add a refuel"), tr("Wpisz litry i kwotę", "Enter litres and amount"), ::addRefuel))
            .addItem(link(tr("Dodaj podróż", "Add a trip"), tr("Wpisz kilometry", "Enter kilometres"), ::addTrip))
            .addItem(info(tr("Zasięg", "Range"), forecast?.let { tr("Ok. ${it.rangeKm} km", "About ${it.rangeKm} km") } ?: tr("Jeszcze nieznany", "Not known yet")))
            .addItem(info(tr("Następne tankowanie", "Next refuel"), advice?.let { "${it.title()}. ${it.amount()}" }
                ?: if (forecast == null) tr("Uzupełnij ustawienia na telefonie", "Fill in the settings on the phone") else tr("Jeszcze nie trzeba", "Not needed yet")))
            .addItem(info(tr("Średnie spalanie", "Average consumption"), snapshot.stats.averageConsumption?.let(::formatConsumption)
                ?: tr("Po dwóch tankowaniach do pełna", "After two full refuels")))
            .addItem(info(tr("Ostatni wpis", "Last entry"), snapshot.entries.firstOrNull()?.let(::describe) ?: tr("Brak", "None")))
            .build()
        return template.setSingleList(list).build()
    }

    private fun link(title: String, text: String, onClick: () -> Unit) =
        Row.Builder().setTitle(title).addText(text).setBrowsable(true)
            .setOnClickListener(onClick).build()

    private fun info(title: String, text: String) =
        Row.Builder().setTitle(title).addText(text).build()

    private fun describe(e: Entry) = when (e.kind) {
        Kind.TRIP -> tr("Podróż ${formatKm(e.tenthsKm)}", "Trip ${formatKm(e.tenthsKm)}")
        Kind.REFUEL -> tr("Tankowanie ${formatLitres(e.centilitres)}, ${formatMoney(e.grosze)}", "Refuel ${formatLitres(e.centilitres)}, ${formatMoney(e.grosze)}")
    }

    private fun addTrip() {
        val frequent = frequentTrips(snapshot?.entries.orEmpty(), limit = 3)
        screenManager.push(NumberScreen(carContext, tr("Ile kilometrów?", "How many kilometres?")) { text ->
            if (text.isBlank()) {
                frequent.map { Choice(formatKm(it), tr("Częsta podróż", "Frequent trip")) { save(Entry.trip(it)) } }
            } else {
                listOfNotNull(parseKm(text)?.let {
                    Choice(tr("Zapisz ${formatKm(it)}", "Save ${formatKm(it)}")) { save(Entry.trip(it)) }
                })
            }
        })
    }

    private fun addRefuel() {
        screenManager.push(NumberScreen(carContext, tr("Ile litrów?", "How many litres?")) { text ->
            listOfNotNull(parseLitres(text)?.let {
                Choice(tr("Dalej: ${formatLitres(it)}", "Next: ${formatLitres(it)}")) { askForAmount(it) }
            })
        })
    }

    private fun askForAmount(centilitres: Int) {
        screenManager.push(NumberScreen(carContext, tr("Ile złotych?", "How many złoty?")) { text ->
            val grosze = parseMoney(text) ?: return@NumberScreen emptyList()
            val summary = tr("${formatLitres(centilitres)} za ${formatMoney(grosze)}", "${formatLitres(centilitres)} for ${formatMoney(grosze)}")
            listOf(
                Choice(tr("Zapisz: do pełna", "Save: full tank"), summary) { save(Entry.refuel(centilitres, grosze, true)) },
                Choice(tr("Zapisz: nie do pełna", "Save: not full"), summary) { save(Entry.refuel(centilitres, grosze, false)) },
            )
        })
    }

    private fun save(entry: Entry) {
        if (saving) return
        saving = true
        lifecycleScope.launch {
            try {
                dao.save(entry)
                CarToast.makeText(carContext, tr("Zapisano", "Saved"), CarToast.LENGTH_SHORT).show()
                screenManager.popToRoot()
            } finally {
                saving = false
            }
        }
    }
}

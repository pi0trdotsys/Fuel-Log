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
import app.tankowanie.data.Stats
import app.tankowanie.data.formatConsumption
import app.tankowanie.data.formatKm
import app.tankowanie.data.formatLitres
import app.tankowanie.data.formatMoney
import app.tankowanie.data.frequentTrips
import app.tankowanie.data.parseKm
import app.tankowanie.data.parseLitres
import app.tankowanie.data.parseMoney
import kotlinx.coroutines.launch

/**
 * Liczba wierszy i ich tytuły są stałe, zmienia się tylko drugi wiersz tekstu. Dzięki temu
 * odświeżenie nie zużywa limitu pięciu kroków, po którym Android Auto zamyka aplikację.
 */
class HomeScreen(carContext: CarContext, private val dao: EntryDao) : Screen(carContext) {
    private var entries: List<Entry>? = null
    private var saving = false

    init {
        lifecycleScope.launch {
            dao.all().collect {
                entries = it
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val header = Header.Builder()
            .setTitle("Tankowanie")
            .setStartHeaderAction(Action.APP_ICON)
            .build()
        val template = ListTemplate.Builder().setHeader(header)
        val entries = entries ?: return template.setLoading(true).build()
        val stats = Stats.of(entries)

        val list = ItemList.Builder()
            .addItem(link("Dodaj podróż", "Wpisz kilometry", ::addTrip))
            .addItem(link("Dodaj tankowanie", "Wpisz litry i kwotę", ::addRefuel))
            .addItem(info("Średnie spalanie", stats.averageConsumption?.let(::formatConsumption)
                ?: "Po dwóch tankowaniach do pełna"))
            .addItem(info("Koszt 100 km", stats.groszePerKm
                ?.let { formatMoney(Math.round(it * 100).toInt()) } ?: "-"))
            .addItem(info("Ostatni wpis", entries.firstOrNull()?.let(::describe) ?: "Brak"))
            .build()
        return template.setSingleList(list).build()
    }

    private fun link(title: String, text: String, onClick: () -> Unit) =
        Row.Builder().setTitle(title).addText(text).setBrowsable(true)
            .setOnClickListener(onClick).build()

    private fun info(title: String, text: String) =
        Row.Builder().setTitle(title).addText(text).build()

    private fun describe(e: Entry) = when (e.kind) {
        Kind.TRIP -> "Podróż ${formatKm(e.tenthsKm)}"
        Kind.REFUEL -> "Tankowanie ${formatLitres(e.centilitres)}, ${formatMoney(e.grosze)}"
    }

    private fun addTrip() {
        val frequent = frequentTrips(entries.orEmpty(), limit = 3)
        screenManager.push(NumberScreen(carContext, "Ile kilometrów?") { text ->
            if (text.isBlank()) {
                frequent.map { Choice(formatKm(it), "Częsta podróż") { save(Entry.trip(it)) } }
            } else {
                listOfNotNull(parseKm(text)?.let {
                    Choice("Zapisz ${formatKm(it)}") { save(Entry.trip(it)) }
                })
            }
        })
    }

    private fun addRefuel() {
        screenManager.push(NumberScreen(carContext, "Ile litrów?") { text ->
            listOfNotNull(parseLitres(text)?.let {
                Choice("Dalej: ${formatLitres(it)}") { askForAmount(it) }
            })
        })
    }

    private fun askForAmount(centilitres: Int) {
        screenManager.push(NumberScreen(carContext, "Ile złotych?") { text ->
            val grosze = parseMoney(text) ?: return@NumberScreen emptyList()
            val summary = "${formatLitres(centilitres)} za ${formatMoney(grosze)}"
            listOf(
                Choice("Zapisz: do pełna", summary) { save(Entry.refuel(centilitres, grosze, true)) },
                Choice("Zapisz: nie do pełna", summary) { save(Entry.refuel(centilitres, grosze, false)) },
            )
        })
    }

    private fun save(entry: Entry) {
        if (saving) return
        saving = true
        lifecycleScope.launch {
            try {
                dao.save(entry)
                CarToast.makeText(carContext, "Zapisano", CarToast.LENGTH_SHORT).show()
                screenManager.popToRoot()
            } finally {
                saving = false
            }
        }
    }
}

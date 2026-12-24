package app.tankowanie.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import app.tankowanie.tr

class Choice(val title: String, val text: String? = null, val onClick: () -> Unit)

/**
 * Pytanie o jedną liczbę. Android Auto nie ma pola liczbowego, więc używamy pola wyszukiwania,
 * a "wynikami" są dostępne akcje, np. "Zapisz 23,4 km".
 */
class NumberScreen(
    carContext: CarContext,
    private val question: String,
    private val choices: (String) -> List<Choice>,
) : Screen(carContext) {
    private var text = ""

    override fun onGetTemplate(): Template {
        val list = ItemList.Builder().setNoItemsMessage(tr("Wpisz liczbę, np. 23,4", "Type a number, e.g. 23.4"))
        val current = choices(text)
        current.forEach { choice ->
            val row = Row.Builder().setTitle(choice.title).setOnClickListener(choice.onClick)
            choice.text?.let(row::addText)
            list.addItem(row.build())
        }
        return SearchTemplate.Builder(object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) = update(searchText)

            override fun onSearchSubmitted(searchText: String) {
                update(searchText)
                if (searchText.isNotBlank()) choices(searchText).singleOrNull()?.onClick?.invoke()
            }
        })
            .setHeaderAction(Action.BACK)
            .setSearchHint(question)
            // Przy gotowych podpowiedziach klawiatura by je zasłoniła.
            .setShowKeyboardByDefault(text.isBlank() && current.isEmpty())
            .setItemList(list.build())
            .build()
    }

    private fun update(newText: String) {
        if (newText == text) return
        text = newText
        invalidate()
    }
}

package app.tankowanie.data

import android.content.Context
import app.tankowanie.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Wszystko, co pokazują ekrany telefonu i auta, policzone w jednym miejscu. */
data class Snapshot(
    val entries: List<Entry>,
    val settings: Settings,
    val prices: Prices,
) {
    val stats = Stats.of(entries)
    val forecast = Forecast.of(entries, stats, settings, prices)

    companion object {
        fun flow(context: Context): Flow<Snapshot> = combine(
            Journal.dao(context).all(), SettingsStore.get(context).settings, PriceStore.get(context).prices,
            AppLanguage.polish, // prognoza zawiera zdania, więc zmiana języka liczy ją od nowa
        ) { entries, settings, prices, _ -> Snapshot(entries, settings, prices) }
    }
}

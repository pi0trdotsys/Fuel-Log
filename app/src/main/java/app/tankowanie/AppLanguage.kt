package app.tankowanie

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Język aplikacji: taki jak w telefonie (polski przy polskim, w każdym innym przypadku angielski) albo wybrany
 * w Ustawieniach. Od Androida 13 wybór trzyma system, więc widać go też w ustawieniach telefonu; na starszych
 * zapisujemy go sami.
 */
object AppLanguage {
    private const val PREFS = "jezyk"
    private const val KEY = "language"

    private val polishState = MutableStateFlow(true)

    /** Czy pokazywać polskie teksty. Strumienie z danymi słuchają tej wartości, żeby od razu zmienić język. */
    val polish: StateFlow<Boolean> = polishState

    /** Język dat i liczb: zawsze ten sam, co tekstów. */
    val locale: Locale
        get() = if (polishState.value) Locale.forLanguageTag("pl-PL") else Locale.UK

    /** Wybrany język („pl”, „en”) albo null, gdy aplikacja idzie za telefonem. */
    fun chosen(context: Context): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val own = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (own.isEmpty) null else if (own[0].language == "pl") "pl" else "en"
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }

    /** Ustawia język. Od Androida 13 ekran odświeża system, na starszych trzeba wywołać `recreate()`. */
    fun choose(context: Context, tag: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
        }
        refresh(context, tag)
    }

    fun refresh(context: Context, chosen: String? = chosen(context)) {
        polishState.value = (chosen ?: phoneLanguage(context)) == "pl"
    }

    /** Język telefonu; od Androida 13 pytamy system, bo zasoby procesu mogą jeszcze mówić językiem wybranym wcześniej. */
    private fun phoneLanguage(context: Context): String {
        val system = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { context.getSystemService(LocaleManager::class.java).systemLocales[0] }.getOrNull()
        } else {
            null
        }
        return (system ?: Resources.getSystem().configuration.locales[0]).language
    }

    /** Przed Androidem 13 dopasowuje do wybranego języka także to, co rysuje sam Android, np. kalendarz. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = chosen(base) ?: return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    /** Tylko do testów. */
    internal fun setForTest(polish: Boolean) {
        polishState.value = polish
    }
}

/** Tekst dla użytkownika w obu językach. Bez jednego z nich kod się nie skompiluje. */
fun tr(pl: String, en: String): String = if (AppLanguage.polish.value) pl else en

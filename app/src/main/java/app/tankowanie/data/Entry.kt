package app.tankowanie.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Kind { TRIP, REFUEL }

/**
 * Jeden wpis w dzienniku. Liczby są całkowite, żeby nie gubić groszy na zaokrągleniach:
 * dystans w dziesiątych km, paliwo w setnych litra, kwota w groszach.
 */
@Entity(tableName = "entries")
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: Kind,
    val timeMs: Long,
    val tenthsKm: Int = 0,
    val centilitres: Int = 0,
    val grosze: Int = 0,
    val fullTank: Boolean = false,
) {
    companion object {
        fun trip(tenthsKm: Int, timeMs: Long = System.currentTimeMillis()) =
            Entry(kind = Kind.TRIP, timeMs = timeMs, tenthsKm = tenthsKm)

        fun refuel(
            centilitres: Int,
            grosze: Int,
            fullTank: Boolean = true,
            timeMs: Long = System.currentTimeMillis(),
        ) = Entry(
            kind = Kind.REFUEL,
            timeMs = timeMs,
            centilitres = centilitres,
            grosze = grosze,
            fullTank = fullTank,
        )
    }
}

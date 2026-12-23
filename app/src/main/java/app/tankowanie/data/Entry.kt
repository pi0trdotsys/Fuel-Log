package app.tankowanie.data

import androidx.room.ColumnInfo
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
    /** Poniższe pola wypełnia tylko pomiar GPS; przy ręcznym wpisie są zerami. */
    @ColumnInfo(defaultValue = "0") val durationS: Int = 0,
    @ColumnInfo(defaultValue = "0") val movingS: Int = 0,
    @ColumnInfo(defaultValue = "0") val maxKmh: Int = 0,
    @ColumnInfo(defaultValue = "0") val harshBrakes: Int = 0,
    @ColumnInfo(defaultValue = "0") val harshStarts: Int = 0,
) {
    val measured: Boolean get() = durationS > 0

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

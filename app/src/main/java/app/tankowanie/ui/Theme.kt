package app.tankowanie.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Żółty znak drogowy: tylko pod wynikiem, zawsze z czarnym tekstem, także w trybie ciemnym. */
val SignYellow = Color(0xFFFFCB05)
val SignInk = Color(0xFF16181A)

private val Light = lightColorScheme(
    primary = SignInk, onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E6E6), onPrimaryContainer = SignInk,
    secondary = SignInk, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E6E6), onSecondaryContainer = SignInk,
    background = Color.White, onBackground = SignInk,
    surface = Color.White, onSurface = SignInk,
    surfaceVariant = Color(0xFFE4E6E6), onSurfaceVariant = Color(0xFF5C6266),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF3F4F4), surfaceContainerHigh = Color(0xFFF3F4F4),
    surfaceContainerHighest = Color(0xFFE4E6E6),
    outline = Color(0xFF7B8185), outlineVariant = Color(0xFFD5D8D9),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF1F2F2), onPrimary = SignInk,
    primaryContainer = Color(0xFF34383B), onPrimaryContainer = Color(0xFFF1F2F2),
    secondary = Color(0xFFF1F2F2), onSecondary = SignInk,
    secondaryContainer = Color(0xFF34383B), onSecondaryContainer = Color(0xFFF1F2F2),
    background = SignInk, onBackground = Color(0xFFF1F2F2),
    surface = SignInk, onSurface = Color(0xFFF1F2F2),
    surfaceVariant = Color(0xFF34383B), onSurfaceVariant = Color(0xFFA9AFB3),
    surfaceContainerLowest = SignInk, surfaceContainerLow = Color(0xFF212427),
    surfaceContainer = Color(0xFF212427), surfaceContainerHigh = Color(0xFF2A2E31),
    surfaceContainerHighest = Color(0xFF34383B),
    outline = Color(0xFF8A9195), outlineVariant = Color(0xFF34383B),
    error = Color(0xFFFFB4AB),
)

/** Wąski krój systemowy z cyframi równej szerokości, żeby kolumny liczb się zgadzały. */
private val Condensed = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
)

fun numbers(size: TextUnit, bold: Boolean = false) = TextStyle(
    fontFamily = Condensed,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size,
    fontFeatureSettings = "tnum",
)

@Composable
fun JournalTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = Typography().let {
            it.copy(
                bodyLarge = it.bodyLarge.copy(letterSpacing = 0.sp),
                labelLarge = it.labelLarge.copy(letterSpacing = 0.sp),
            )
        },
        content = content,
    )

package `in`.bankit.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF006C4C),
        onPrimary = Color.White,
        secondary = Color(0xFF4E6357),
        tertiary = Color(0xFF3E6374),
        background = Color(0xFFF8FAF7),
        surface = Color(0xFFF8FAF7),
        surfaceVariant = Color(0xFFDDE5DE),
        error = Color(0xFFBA1A1A),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF65DBA8),
        onPrimary = Color(0xFF003826),
        secondary = Color(0xFFB5CCBE),
        tertiary = Color(0xFFA6CDDF),
        background = Color(0xFF101512),
        surface = Color(0xFF101512),
        surfaceVariant = Color(0xFF414942),
        error = Color(0xFFFFB4AB),
    )

@Composable
fun BankitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = BankitTypography,
        content = content,
    )
}

val ColorScheme.positive: Color
    get() = primary

val ColorScheme.negative: Color
    get() = error

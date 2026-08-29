package `in`.bankit.core.designsystem

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import `in`.bankit.core.model.Money
import `in`.bankit.core.money.MoneyFormatter

@Composable
fun CurrencyText(
    money: Money,
    modifier: Modifier = Modifier,
    isMasked: Boolean = false,
    prefix: String = "",
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val formatter = remember { MoneyFormatter() }
    val displayText =
        remember(money, isMasked, prefix) {
            if (isMasked) {
                "••••••"
            } else {
                val formatted = formatter.format(money)
                if (prefix.isNotEmpty() && !formatted.startsWith("+") && !formatted.startsWith("-")) {
                    "$prefix$formatted"
                } else {
                    formatted
                }
            }
        }

    Text(
        text = displayText,
        modifier = modifier,
        style = style,
        color = color,
    )
}

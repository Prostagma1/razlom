package io.github.prostagma1.razlom.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.prostagma1.razlom.game.Relic
import io.github.prostagma1.razlom.ui.theme.Blood
import io.github.prostagma1.razlom.ui.theme.Bone
import io.github.prostagma1.razlom.ui.theme.Display
import io.github.prostagma1.razlom.ui.theme.Ember
import io.github.prostagma1.razlom.ui.theme.Gold
import io.github.prostagma1.razlom.ui.theme.Ink
import io.github.prostagma1.razlom.ui.theme.InkLine
import io.github.prostagma1.razlom.ui.theme.InkRaised
import io.github.prostagma1.razlom.ui.theme.Moss
import io.github.prostagma1.razlom.ui.theme.Steel

// Детали, из которых собраны все экраны. Один вид — один смысл.

val PanelShape = RoundedCornerShape(8.dp)

/** Свои фишки круглые, вражеские гранёные: сторону видно и без цвета. */
val FoeShape = CutCornerShape(percent = 30)

@Composable
fun Token(
    glyph: String,
    friendly: Boolean,
    size: Dp = 36.dp,
    color: Color = if (friendly) Moss else Blood,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(size)
            .clip(if (friendly) CircleShape else FoeShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            color = Ink,
            fontFamily = Display,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.5f).sp,
            lineHeight = (size.value * 0.5f).sp,
        )
    }
}

/** Главное действие экрана. На экране оно одно. */
@Composable
fun MainButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Ember,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = PanelShape,
        modifier = modifier.height(54.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = Ink,
            disabledContainerColor = InkRaised,
            disabledContentColor = Steel.copy(alpha = 0.7f),
        ),
    ) { Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1) }
}

/** Всё остальное: заметно, но не спорит с главным действием. */
@Composable
fun QuietButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = PanelShape,
        modifier = modifier.height(54.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = InkLine,
            contentColor = Bone,
            disabledContainerColor = InkRaised,
            disabledContentColor = Steel.copy(alpha = 0.7f),
        ),
    ) { Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1) }
}

/** Полоска здоровья: краснеет, когда осталось меньше трети. */
@Composable
fun HealthBar(hp: Int, maxHp: Int, modifier: Modifier = Modifier, friendly: Boolean = true) {
    val share by animateFloatAsState((hp.toFloat() / maxHp).coerceIn(0f, 1f), tween(450), label = "hp")
    Meter(share, if (!friendly || share <= 0.35f) Blood else Moss, modifier)
}

@Composable
fun Meter(share: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(InkLine),
    ) {
        Box(
            Modifier
                .fillMaxWidth(share.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color),
        )
    }
}

/** Кошелёк: монета и число. */
@Composable
fun GoldTag(gold: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Золото" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Coin()
        Text("$gold", style = MaterialTheme.typography.titleMedium, color = Gold)
    }
}

@Composable
fun Coin(size: Dp = 14.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Gold)
            .padding(size / 5)
            .border(1.dp, Ink.copy(alpha = 0.55f), CircleShape),
    )
}

/** Нажимаемая строка выбора: знак, название, пояснение и что-то справа. */
@Composable
fun ChoiceRow(
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(PanelShape)
            .background(InkRaised)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) Bone else Steel,
            )
            Text(description, style = MaterialTheme.typography.labelMedium, color = Steel)
        }
        trailing()
    }
}

/** Знак для наград и товаров, которые не бойцы. */
@Composable
fun Sign(glyph: String, color: Color = Ember, size: Dp = 40.dp) {
    Box(
        Modifier
            .size(size)
            .clip(PanelShape)
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) { Text(glyph, color = color, fontSize = (size.value * 0.5f).sp) }
}

/** Реликвии забега: коротко в строку, описание — по нажатию. */
@Composable
fun RelicChips(relics: List<Relic>, modifier: Modifier = Modifier) {
    if (relics.isEmpty()) return
    var shown by remember { mutableStateOf<Relic?>(null) }
    shown?.let { relic ->
        Notice(relic.title, relic.description) { shown = null }
    }
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        relics.forEach { relic ->
            Box(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(PanelShape)
                    .border(1.dp, InkLine, PanelShape)
                    .clickable { shown = relic }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(relic.title, style = MaterialTheme.typography.labelMedium, color = Gold)
            }
        }
    }
}

/** Короткая справка с одной кнопкой. */
@Composable
fun Notice(title: String, text: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = InkRaised,
        shape = PanelShape,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = Bone) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = Steel) },
        confirmButton = { TextButton(onClick = onClose) { Text("Понятно") } },
    )
}

/** Вопрос перед тем, что нельзя вернуть или легко нажать случайно. */
@Composable
fun Confirm(
    title: String,
    text: String,
    yes: String,
    no: String,
    onYes: () -> Unit,
    onNo: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onNo,
        containerColor = InkRaised,
        shape = PanelShape,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = Bone) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = Steel) },
        confirmButton = { TextButton(onClick = onYes) { Text(yes) } },
        dismissButton = { TextButton(onClick = onNo) { Text(no, color = Steel) } },
    )
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Bone, modifier = modifier)
}

@Composable
fun Figure(value: String, label: String, modifier: Modifier = Modifier, color: Color = Bone) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Steel,
            textAlign = TextAlign.Center,
        )
    }
}

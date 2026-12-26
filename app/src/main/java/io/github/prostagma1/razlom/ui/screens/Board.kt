package io.github.prostagma1.razlom.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import io.github.prostagma1.razlom.game.Pos
import io.github.prostagma1.razlom.game.Terrain
import io.github.prostagma1.razlom.ui.theme.Field
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Рисунок поля. Всё плоское и в долях клетки, поэтому одинаково читается на любом экране.

/** Постоянная «случайность» клетки: камни разные, но между кадрами не меняются. */
private fun Pos.grain(salt: Int): Float {
    var h = x * 374761393 + y * 668265263 + salt * 1274126177
    h = (h xor (h ushr 13)) * 1274126177
    return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
}

private fun DrawScope.plate(tl: Offset, cell: Float, inset: Float, color: Color, stroke: Float? = null) {
    drawRoundRect(
        color,
        tl + Offset(inset, inset),
        Size(cell - inset * 2, cell - inset * 2),
        CornerRadius(cell * 0.09f),
        style = stroke?.let { Stroke(it) } ?: Fill,
    )
}

/** Плитка с толщиной: снизу выглядывает тёмный торец. */
fun DrawScope.drawTile(p: Pos, tl: Offset, cell: Float) {
    val face = if ((p.x + p.y) % 2 == 0) Field.cell else Field.cellAlt
    val gap = cell * 0.02f
    plate(tl, cell, gap, lerp(face, Color.Black, 0.45f))
    drawRoundRect(
        face,
        tl + Offset(gap, gap),
        Size(cell - gap * 2, cell - gap * 2 - cell * 0.045f),
        CornerRadius(cell * 0.09f),
    )
}

fun DrawScope.fillTile(tl: Offset, cell: Float, color: Color) = plate(tl, cell, cell * 0.02f, color)

/** Перевёрнутая плитка: что под ней, отряд сейчас не видит. */
fun DrawScope.drawFog(tl: Offset, cell: Float, level: Float) {
    if (level <= 0.01f) return
    plate(tl, cell, 0f, Field.fog.copy(alpha = 0.88f * level))
    val c = tl + Offset(cell / 2, cell / 2)
    val r = cell * 0.09f
    drawPath(
        Path().apply {
            moveTo(c.x, c.y - r)
            lineTo(c.x + r, c.y)
            lineTo(c.x, c.y + r)
            lineTo(c.x - r, c.y)
            close()
        },
        Field.grid.copy(alpha = 0.7f * level),
        style = Stroke(cell * 0.015f),
    )
}

fun DrawScope.drawTerrain(kind: Terrain, p: Pos, tl: Offset, cell: Float) = when (kind) {
    Terrain.ROCK -> drawRock(p, tl, cell)
    Terrain.TREE -> drawTree(p, tl, cell)
    Terrain.BRAMBLE -> drawBramble(p, tl, cell)
}

/** Гранёный валун почти во всю клетку: видно, что не пройти. */
private fun DrawScope.drawRock(p: Pos, tl: Offset, cell: Float) {
    val c = tl + Offset(cell * 0.5f, cell * 0.52f)
    val corners = 7
    val turn = p.grain(1) * 2f
    fun outline(scale: Float, shift: Offset) = Path().apply {
        repeat(corners) { i ->
            val a = turn + i * 2 * PI.toFloat() / corners
            val r = cell * (0.36f + 0.08f * p.grain(10 + i)) * scale
            val at = c + shift + Offset(cos(a) * r * 1.08f, sin(a) * r * 0.95f)
            if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
        }
        close()
    }
    drawPath(outline(1f, Offset(0f, cell * 0.05f)), Color.Black.copy(alpha = 0.35f))
    drawPath(outline(1f, Offset.Zero), Field.rock)
    drawPath(outline(0.62f, Offset(-cell * 0.06f, -cell * 0.09f)), Field.rockTop)
}

/** Крона из трёх шапок: клетка занята, но между ними видно землю — пройти можно. */
private fun DrawScope.drawTree(p: Pos, tl: Offset, cell: Float) {
    val turn = p.grain(2) * 2 * PI.toFloat()
    val c = tl + Offset(cell * 0.5f, cell * 0.5f)
    val crowns = List(3) { i ->
        val a = turn + i * 2 * PI.toFloat() / 3
        c + Offset(cos(a), sin(a)) * (cell * 0.18f) to cell * (0.2f + 0.05f * p.grain(20 + i))
    }
    crowns.forEach { (at, r) -> drawCircle(Color.Black.copy(alpha = 0.3f), r, at + Offset(0f, cell * 0.05f)) }
    crowns.forEach { (at, r) -> drawCircle(Field.tree, r, at) }
    crowns.forEach { (at, r) -> drawCircle(Field.treeTop, r * 0.62f, at - Offset(r * 0.2f, r * 0.25f)) }
}

/** Бурелом: перекрещённые сучья, земля между ними видна. */
private fun DrawScope.drawBramble(p: Pos, tl: Offset, cell: Float) {
    fillTile(tl, cell, Field.bramble.copy(alpha = 0.7f))
    repeat(4) { i ->
        val a = (p.grain(30 + i) * 0.7f + i * 0.8f)
        val mid = tl + Offset(cell * (0.36f + 0.28f * p.grain(40 + i)), cell * (0.36f + 0.28f * p.grain(50 + i)))
        val half = Offset(cos(a), sin(a)) * (cell * 0.3f)
        val branch = if (i % 2 == 0) Field.brambleLine else lerp(Field.brambleLine, Field.bramble, 0.35f)
        drawLine(branch, mid - half, mid + half, cell * 0.045f, StrokeCap.Round)
        // Сучок в сторону: без него это просто штриховка.
        val twig = Offset(cos(a + 0.9f), sin(a + 0.9f)) * (cell * 0.13f)
        drawLine(branch, mid + half * 0.3f, mid + half * 0.3f + twig, cell * 0.03f, StrokeCap.Round)
    }
}

/** Граница области: линия только там, где соседняя клетка в неё не входит. */
fun DrawScope.drawEdge(cells: Set<Pos>, cell: Float, topLeft: (Pos) -> Offset, color: Color, width: Float) {
    cells.forEach { p ->
        val tl = topLeft(p)
        val tr = tl + Offset(cell, 0f)
        val bl = tl + Offset(0f, cell)
        val br = tl + Offset(cell, cell)
        fun side(n: Pos, a: Offset, b: Offset) {
            if (n !in cells) drawLine(color, a, b, width, StrokeCap.Round)
        }
        side(Pos(p.x, p.y - 1), tl, tr)
        side(Pos(p.x, p.y + 1), bl, br)
        side(Pos(p.x - 1, p.y), tl, bl)
        side(Pos(p.x + 1, p.y), tr, br)
    }
}

/** Прицельные уголки вокруг клетки. [grip] сжимает их к цели. */
fun DrawScope.drawAim(tl: Offset, cell: Float, color: Color, grip: Float) {
    val pad = cell * (0.02f + 0.04f * grip)
    val arm = cell * 0.24f
    val w = cell * 0.045f
    listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f).forEach { (sx, sy) ->
        val corner = Offset(
            if (sx > 0) tl.x + pad else tl.x + cell - pad,
            if (sy > 0) tl.y + pad else tl.y + cell - pad,
        )
        drawLine(color, corner, corner + Offset(arm * sx, 0f), w, StrokeCap.Round)
        drawLine(color, corner, corner + Offset(0f, arm * sy), w, StrokeCap.Round)
    }
}

/**
 * Фишка с торцом и ободком. Свои круглые, враги гранёные —
 * как `Token` на остальных экранах.
 */
fun DrawScope.drawPiece(friendly: Boolean, color: Color, radius: Float, center: Offset, alpha: Float) {
    piece(friendly, Color.Black.copy(alpha = 0.35f * alpha), radius * 1.02f, center + Offset(0f, radius * 0.24f))
    piece(friendly, lerp(color, Color.Black, 0.4f).copy(alpha = alpha), radius, center + Offset(0f, radius * 0.12f))
    piece(friendly, color.copy(alpha = alpha), radius, center)
    piece(friendly, lerp(color, Color.White, 0.35f).copy(alpha = 0.8f * alpha), radius * 0.84f, center, radius * 0.05f)
}

private fun DrawScope.piece(
    friendly: Boolean,
    color: Color,
    radius: Float,
    center: Offset,
    stroke: Float? = null,
) {
    val style = stroke?.let { Stroke(it) } ?: Fill
    if (friendly) {
        drawCircle(color, radius, center, style = style)
        return
    }
    val cut = radius * 0.6f
    drawPath(
        Path().apply {
            moveTo(center.x - radius + cut, center.y - radius)
            lineTo(center.x + radius - cut, center.y - radius)
            lineTo(center.x + radius, center.y - radius + cut)
            lineTo(center.x + radius, center.y + radius - cut)
            lineTo(center.x + radius - cut, center.y + radius)
            lineTo(center.x - radius + cut, center.y + radius)
            lineTo(center.x - radius, center.y + radius - cut)
            lineTo(center.x - radius, center.y - radius + cut)
            close()
        },
        color,
        style = style,
    )
}

package io.github.prostagma1.razlom.ui.theme

import androidx.compose.ui.graphics.Color

/** Янтарь — только у главного действия и у того, чей сейчас ход. */
val Ember = Color(0xFFF2A93B)
val EmberDim = Color(0xFF8A6428)

/** Свои и враги. Различаются ещё и формой фишки, см. `Token`. */
val Moss = Color(0xFF6FCB9F)
val Blood = Color(0xFFEE6A55)

/** Глубина разлома: фон, панели, линии. */
val Ink = Color(0xFF0D2126)
val InkRaised = Color(0xFF17333A)
val InkLine = Color(0xFF2C4F57)

val Bone = Color(0xFFF1EBDD)
val Steel = Color(0xFFA3BBBB)
val Arcane = Color(0xFFBDA2F2)
val Frost = Color(0xFF86CFEA)

/** Золото, слава и криты: их должно быть видно краем глаза. */
val Gold = Color(0xFFFFD66B)

/** Цвета игрового поля. */
object Field {
    val cell = Color(0xFF17323A)
    val cellAlt = Color(0xFF1B3942)
    val grid = Color(0xFF2B4C55)
    val rock = Color(0xFF3D565D)
    val rockTop = Color(0xFF56727A)
    val tree = Color(0xFF1F5140)
    val treeTop = Color(0xFF35775A)
    val bramble = Color(0xFF40382A)
    val brambleLine = Color(0xFF75633F)
    val fog = Color(0xFF061316)
    val reachable = Color(0xFF3B7480)
    val threat = Color(0xFF7A3229)
    val skill = Color(0xFF54458A)
    val ally = Moss
    val foe = Blood
    val active = Ember
}

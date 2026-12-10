package com.sergiocv.misgastos.ui.theme

import androidx.compose.ui.graphics.Color

// Colores de docs/maqueta-android.html (Material 3, esquema verde).
// Los nombres siguen las variables CSS de la maqueta: --m-primary, --m-surface-2...

// Tema claro
val PrimaryLight = Color(0xFF2F6D5B)
val OnPrimaryLight = Color(0xFFFFFFFF)
val SurfaceLight = Color(0xFFFBFDFB)
val Surface2Light = Color(0xFFEEF3EF)
val Surface3Light = Color(0xFFE4EBE6)
val OutlineLight = Color(0xFFD5DDD7)
val OnSurfaceLight = Color(0xFF191C1B)
val OnSurfaceVariantLight = Color(0xFF404944)

// Tema oscuro
val PrimaryDark = Color(0xFF64D8B4)
val OnPrimaryDark = Color(0xFF00382A)
val SurfaceDark = Color(0xFF191C1B)
val Surface2Dark = Color(0xFF1E2422)
val Surface3Dark = Color(0xFF252D29)
val OutlineDark = Color(0xFF3A423D)
val OnSurfaceDark = Color(0xFFE1E3E0)
val OnSurfaceVariantDark = Color(0xFFBFC9C2)

// "Gastas más que el periodo anterior" (▲): el rojo de la categoría Salud y, en oscuro, el
// --danger oscuro de la web. Contraste sobre surface: 4,82 (claro) y 5,45 (oscuro), ≥ 4,5.
val TrendUpLight = Color(0xFFC0493D)
val TrendUpDark = Color(0xFFE07063)

// Rediseño B (docs/rediseno-b-diseno.md). Degradado vertical de la cabecera y el bloque del total,
// de arriba abajo. Texto blanco encima: ≥ 4,5:1 en todo el degradado (peor caso, 4,70 sobre
// #38806A; el #3F8F74 de la maqueta se descartó porque daba 3,89).
val GradientTopLight = Color(0xFF1F5546)
val GradientSeamLight = Color(0xFF2F6D5B)
val GradientBottomLight = Color(0xFF38806A)
val GradientTopDark = Color(0xFF0F2A23)
val GradientSeamDark = Color(0xFF163D33)
val GradientBottomDark = Color(0xFF1F5546)

// Fondo de la pantalla (las tarjetas blancas destacan sobre él) y color de las tarjetas.
val ScreenBackgroundLight = Color(0xFFF2F5F3)
val ScreenBackgroundDark = Color(0xFF141817)
val CardLight = Color(0xFFFFFFFF)
val CardDark = Color(0xFF1E2422)

// Líneas de los años comparados en el gráfico anual (1.ª ocre discontinua, 2.ª azul de puntos).
// Contraste contra la tarjeta ≥ 3:1 (elementos gráficos): claro 3,74 y 5,36; oscuro 7,06 y 5,67.
val CompareLine1Light = Color(0xFFA87D1C)
val CompareLine2Light = Color(0xFF3A6EA0)
val CompareLine1Dark = Color(0xFFD4A73A)
val CompareLine2Dark = Color(0xFF6F9FD0)

// Barra del presupuesto (normal, aviso ≥ 80 %, pasado), dentro del bloque verde del total en los dos
// temas. Ámbar y rojo vivos para que el aviso salte a la vista (elegido por el usuario). Menta y
// ámbar: contraste ≥ 2,9 sobre el degradado y ≥ 4,7 sobre el carril. El rojo vivo sobre verde tiene
// poca diferencia de luz (1,5 en el peor caso, tema claro): no es la única pista, porque el texto ya
// dice "Te has pasado…".
val BudgetNormal = Color(0xFFB8F2DC)
val BudgetWarning = Color(0xFFFFC21A)
val BudgetOver = Color(0xFFFF5A4E)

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

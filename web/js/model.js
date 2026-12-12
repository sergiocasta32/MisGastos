// Modelo de dominio: categorías, importes, fechas y validación.
// Las reglas de validación replican las de firestore.rules (fuente de verdad).

// ---------- Categorías ----------
// Una categoría es { id, name, icon, color, createdMs? }: las 7 fijas viven aquí (sin createdMs)
// y las propias del usuario en users/{uid}/categories (con createdMs). Igual que Category.kt.

/** Las 7 fijas, en el orden en que se muestran ("Otros" siempre la última). */
export const FIXED_CATEGORIES = [
  { id: 'comida', name: 'Comida', color: '#e0813a', icon: '🍽' },
  { id: 'casa', name: 'Hogar', color: '#2f6d5b', icon: '🏠' },
  { id: 'transporte', name: 'Transporte', color: '#3a6ea0', icon: '🚗' },
  { id: 'ocio', name: 'Ocio', color: '#8b5ca0', icon: '🎉' },
  { id: 'salud', name: 'Salud', color: '#c0493d', icon: '➕' },
  { id: 'compras', name: 'Compras', color: '#c99a2e', icon: '🛍' },
  { id: 'otros', name: 'Otros', color: '#6b7280', icon: '•' },
];

const OTROS = FIXED_CATEGORIES[FIXED_CATEGORIES.length - 1];
const FIXED_IDS = new Set(FIXED_CATEGORIES.map((c) => c.id));

/** Largo máximo del nombre de una propia (como en firestore.rules) y cuántas puede haber. */
export const CATEGORY_NAME_MAX = 30;
export const MAX_CUSTOM_CATEGORIES = 20;
const ICON_MAX = 8; // un emoji puede ocupar varios caracteres

/** Iconos y colores que se pueden elegir (los mismos valores que Android). */
export const CATEGORY_ICONS = ['🐶', '🎁', '📚', '🛫', '💡', '👶', '🎓', '💼', '🎾', '🎮', '☕', '📱', '🧾', '🎵', '💈', '🌱'];
export const CATEGORY_COLORS = ['#1f8a8a', '#c2477f', '#5b5fc7', '#4f8a2f', '#8a5a3c', '#2a8fbd', '#8e2c48', '#a855c7'];

/** Id que puede llevar un gasto: uno fijo o el id automático de Firestore de una propia. */
const CUSTOM_ID_RE = /^[A-Za-z0-9]{20}$/;
export const isCategoryId = (id) => typeof id === 'string' && (FIXED_IDS.has(id) || CUSTOM_ID_RE.test(id));

/**
 * Lista completa en el orden en que se muestra: las 6 primeras fijas, las propias por orden de
 * creación (a igualdad, por id) y "Otros" la última.
 */
export function allCategories(custom) {
  const sorted = [...custom].sort((a, b) => a.createdMs - b.createdMs || a.id.localeCompare(b.id));
  return [...FIXED_CATEGORIES.slice(0, -1), ...sorted, OTROS];
}

/** Id guardado en un gasto → su categoría. Desconocido (p. ej. borrada) o null → "Otros". */
export const resolveCategory = (id, categories) => categories.find((c) => c.id === id) ?? OTROS;

/** "  Máscotas" → "mascotas": sin espacios de los lados, en minúsculas y sin tildes. */
const comparableName = (name) => name.trim().toLowerCase().normalize('NFD').replace(/\p{Mn}+/gu, '');

/**
 * Comprueba el nombre de una propia. Devuelve null si vale, o 'empty' | 'tooLong' | 'duplicate'.
 * `editingId`: la que se está editando (su propio nombre no cuenta como repetido).
 */
export function validateCategoryName(name, categories, editingId) {
  const trimmed = name.trim();
  if (!trimmed) return 'empty';
  if (trimmed.length > CATEGORY_NAME_MAX) return 'tooLong';
  const key = comparableName(trimmed);
  return categories.some((c) => c.id !== editingId && comparableName(c.name) === key) ? 'duplicate' : null;
}

/** Color que se propone al crear una: el primero de la paleta que no use ninguna propia. */
export function defaultCategoryColor(custom) {
  const used = new Set(custom.map((c) => c.color));
  return CATEGORY_COLORS.find((color) => !used.has(color)) ?? CATEGORY_COLORS[0];
}

const HEX_COLOR_RE = /^#[0-9a-f]{6}$/;

/**
 * Datos de un documento de categoría → categoría propia, o null si el nombre o el icono no
 * valen. Un color que no sea #rrggbb usa el gris de "Otros". Igual que categoryFromFields.
 */
export function categoryFromData(id, data, createdMs) {
  if (!data || typeof data.name !== 'string' || typeof data.icon !== 'string') return null;
  const name = data.name.trim();
  if (!name || name.length > CATEGORY_NAME_MAX) return null;
  if (!data.icon || data.icon.length > ICON_MAX) return null;
  const color = typeof data.color === 'string' && HEX_COLOR_RE.test(data.color) ? data.color : OTROS.color;
  return { id, name, icon: data.icon, color, createdMs };
}

/**
 * Filtro de la lista de movimientos: sin `categoryId` (null) devuelve los mismos gastos; si no,
 * solo los de esa categoría, en el mismo orden. Compara la categoría ya resuelta: filtrar por
 * "otros" incluye los gastos de categorías que ya no existen. Igual que filterByCategory en Android.
 */
export const filterByCategory = (gastos, categoryId, categories) => (categoryId
  ? gastos.filter((g) => resolveCategory(g.category, categories).id === categoryId)
  : gastos);

// ---------- Selección de varios gastos (igual que Selection.kt en Android) ----------
// La selección es un Set de ids (vacío = fuera del modo). Las funciones devuelven un Set NUEVO:
// nunca cambian el que reciben. "Visibles" son los ids de la lista con el filtro aplicado.

/** Marca `id` si no lo estaba y lo desmarca si lo estaba. */
export function toggleSelection(selected, id) {
  const next = new Set(selected);
  if (next.has(id)) next.delete(id); else next.add(id);
  return next;
}

/** "Todo": si ya están marcados todos los visibles, ninguno; si no, exactamente los visibles. */
export const selectAllOrNone = (selected, visibleIds) => (visibleIds.every((id) => selected.has(id))
  ? new Set()
  : new Set(visibleIds));

/** Quita los marcados que ya no se ven (filtro nuevo o gasto borrado en otro dispositivo). */
export const pruneSelection = (selected, visibleIds) => {
  const visible = new Set(visibleIds);
  return new Set([...selected].filter((id) => visible.has(id)));
};

export const MONTHS = [
  'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
  'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre',
];

// ---------- Importes (siempre céntimos enteros en datos) ----------

export const MAX_CENTS = 100_000_000;
export const CONCEPT_MAX = 100;

const euroFormat = new Intl.NumberFormat('es-ES', { style: 'currency', currency: 'EUR' });
export const formatCents = (cents) => euroFormat.format(cents / 100);

/** Texto del formulario ("12", "12,5", "12.50") → céntimos enteros, o null si no es válido. */
export function parseEurosToCents(text) {
  const match = String(text).trim().match(/^(\d{1,7})(?:[.,](\d{1,2}))?$/);
  if (!match) return null;
  const cents = Number(match[1]) * 100 + Number((match[2] ?? '').padEnd(2, '0'));
  return cents > 0 && cents <= MAX_CENTS ? cents : null;
}

/** Céntimos → texto editable en el formulario: 1250 → "12,50". */
export const centsToInput = (cents) => (cents / 100).toFixed(2).replace('.', ',');

// ---------- Fechas (strings 'YYYY-MM-DD' en hora local, sin zona) ----------

const pad2 = (n) => String(n).padStart(2, '0');

/** Date → 'YYYY-MM-DD' con la fecha LOCAL (toISOString usaría UTC y podría dar el día anterior). */
export const toIsoDate = (d) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
export const todayIso = () => toIsoDate(new Date());

/** 'YYYY-MM-DD' → Date local (new Date('YYYY-MM-DD') lo interpretaría como UTC). */
export function parseIsoDate(iso) {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
}

/** Rango [start, end) del periodo visible, para la consulta por `date`. */
export function periodRange(view, cur) {
  const y = cur.getFullYear();
  const m = cur.getMonth();
  if (view === 'month') {
    return { start: toIsoDate(new Date(y, m, 1)), end: toIsoDate(new Date(y, m + 1, 1)) };
  }
  return { start: `${y}-01-01`, end: `${y + 1}-01-01` };
}

/**
 * Día 1 del periodo desplazado `step` meses (vista mensual) o años (anual): -1 = anterior.
 * Siempre al día 1: con setMonth() un 31 de marzo "menos un mes" daría 3 de marzo.
 */
export function shiftDate(view, cur, step) {
  const y = cur.getFullYear();
  const m = cur.getMonth();
  return view === 'month' ? new Date(y, m + step, 1) : new Date(y + step, m, 1);
}

/**
 * Cómo entra el contenido de un periodo nuevo. `from` y `to`: { view, start } con `start` el
 * 'YYYY-MM-DD' de periodRange(), o `from` null (primer pintado). Igual que periodTransition()
 * en Android (ui/gastos/PeriodTransition.kt), más 'none' para "sin animación".
 */
export function periodTransition(from, to) {
  if (!from || (from.view === to.view && from.start === to.start)) return 'none';
  if (from.view !== to.view) return 'fade';
  // Strings ISO 'YYYY-MM-DD': compararlas como texto ordena por fecha.
  return to.start > from.start ? 'forward' : 'backward';
}

// ---------- Resumen (mismas reglas que Android: model/Comparison.kt y GastoSummary.kt) ----------

/** Total de cada mes en céntimos: siempre 12 valores, índice 0 = enero. Para el gráfico anual. */
export function monthlyTotals(gastos) {
  const totals = new Array(12).fill(0);
  gastos.forEach((g) => { totals[Number(g.date.slice(5, 7)) - 1] += g.amountCents; });
  return totals;
}

/**
 * Línea bajo el total frente al periodo anterior: { text, trend: 'up' | 'down' | 'same' },
 * o null si no hay nada que comparar (los dos a 0). `previousCur`: un día del periodo anterior.
 */
export function compareTotals(currentCents, previousCents, view, previousCur) {
  const name = view === 'month'
    ? MONTHS[previousCur.getMonth()].toLowerCase()
    : String(previousCur.getFullYear());
  if (currentCents === 0 && previousCents === 0) return null;
  if (previousCents === 0) return { text: `Sin gastos en ${name}`, trend: 'same' };
  if (currentCents === previousCents) return { text: `= que ${name}`, trend: 'same' };

  const up = currentCents > previousCents;
  // Redondeo con mitades hacia arriba solo con enteros (12,5 → 13); mínimo 1 si son distintos.
  const diff = Math.abs(currentCents - previousCents);
  const percent = Math.max(1, Math.floor((2 * diff * 100 + previousCents) / (2 * previousCents)));
  //   = espacio de no separación: "12 %" nunca se parte en dos líneas.
  return {
    text: `${up ? '▲' : '▼'} ${percent} % · ${name}: ${formatCents(previousCents)}`,
    trend: up ? 'up' : 'down',
  };
}

// ---------- Gráfico anual: comparación de años (mismas reglas que Android, model/YearLines.kt) ----------

/** Cuántos años se pueden superponer al visible (3 líneas en total). */
export const MAX_COMPARED_YEARS = 2;

/**
 * Años que se pueden elegir en los chips, del más reciente al más antiguo: desde el del gasto más
 * antiguo hasta el año actual (y el visible, si queda fuera). Sin gasto más antiguo, solo el visible.
 */
export function availableYears(oldestYear, currentYear, visibleYear) {
  if (oldestYear == null) return [visibleYear];
  const years = [];
  for (let y = Math.max(currentYear, visibleYear); y >= Math.min(oldestYear, visibleYear); y -= 1) years.push(y);
  return years;
}

/** Años encendidos por defecto además del visible: el anterior, si se puede elegir. */
export const defaultComparedYears = (visibleYear, available) =>
  (available.includes(visibleYear - 1) ? [visibleYear - 1] : []);

/**
 * Encender o apagar `year`. `compared` va en orden de encendido (el primero, el más antiguo).
 * El visible no se toca. Si se pasa del límite, se apaga el que lleva más tiempo encendido.
 */
export function toggleComparedYear(compared, year, visibleYear) {
  if (year === visibleYear) return compared;
  if (compared.includes(year)) return compared.filter((y) => y !== year);
  return [...compared, year].slice(-MAX_COMPARED_YEARS); // slice(-2): se queda con los 2 últimos
}

/**
 * Total por mes de `year` (índice 0 = enero). En el año en curso, los meses posteriores al de
 * `today` son null (aún no han llegado); un año futuro es todo null. Un 0 en un mes pasado es real.
 */
export function yearSeries(gastos, year, today) {
  const totals = monthlyTotals(gastos.filter((g) => Number(g.date.slice(0, 4)) === year));
  const todayYear = today.getFullYear();
  let monthsWithData = 0;
  if (year < todayYear) monthsWithData = 12;
  else if (year === todayYear) monthsWithData = today.getMonth() + 1;
  return totals.map((cents, i) => (i < monthsWithData ? cents : null));
}

/**
 * Lo que anuncia el lector de pantalla en un mes, con `lines` ([{ year, totals }]) en orden (la
 * visible primero): "Marzo: 2026, 780,00 €; 2025, 900,00 €". Sin dato en ninguno: "Abril: sin datos".
 */
export function monthAccessibilityLabel(monthIndex, lines) {
  const parts = lines
    .filter((l) => l.totals[monthIndex] != null)
    .map((l) => `${l.year}, ${formatCents(l.totals[monthIndex])}`);
  return `${MONTHS[monthIndex]}: ${parts.length ? parts.join('; ') : 'sin datos'}`;
}

// ---------- Presupuesto mensual (mismas reglas que Android: model/Budget.kt y data/BudgetMapper.kt) ----------

/**
 * Datos del documento `settings/budget` → presupuesto en céntimos, o null si no hay documento o
 * `monthlyCents` no es un entero en 1..MAX_CENTS: un documento raro cuenta como "sin presupuesto".
 */
export function budgetFromData(data) {
  const cents = data?.monthlyCents;
  return Number.isInteger(cents) && cents > 0 && cents <= MAX_CENTS ? cents : null;
}

/**
 * Estado del presupuesto del mes de `month` (cualquier día de ese mes):
 * { budgetCents, spentCents, remainingCents (negativo si se ha pasado), level: 'normal' | 'warning'
 * | 'over', fraction (0..1, lo que se llena la barra), perDayCents (null fuera del mes de `today`
 * o si ya no queda nada) }. `budgetCents` es siempre > 0.
 */
export function budgetStatus(budgetCents, spentCents, month, today) {
  const remainingCents = budgetCents - spentCents;
  // Umbral del 80 % con enteros (5·S < 4·B), sin decimales: web y Android dan lo mismo siempre.
  let level = 'normal';
  if (spentCents > budgetCents) level = 'over';
  else if (5 * spentCents >= 4 * budgetCents) level = 'warning';

  const sameMonth = month.getFullYear() === today.getFullYear() && month.getMonth() === today.getMonth();
  let perDayCents = null;
  if (sameMonth && remainingCents > 0) {
    // Día 0 del mes siguiente = último día de este. Los días que quedan cuentan hoy.
    const lastDay = new Date(today.getFullYear(), today.getMonth() + 1, 0).getDate();
    perDayCents = Math.floor(remainingCents / (lastDay - today.getDate() + 1));
  }
  return {
    budgetCents,
    spentCents,
    remainingCents,
    level,
    fraction: Math.min(spentCents / budgetCents, 1),
    perDayCents,
  };
}

// ---------- Validación ----------

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

/** Mismas comprobaciones que isValidGasto() en firestore.rules. */
export function isValidGasto(g) {
  return typeof g.concept === 'string' && g.concept.length > 0 && g.concept.length <= CONCEPT_MAX
    && Number.isInteger(g.amountCents) && g.amountCents > 0 && g.amountCents <= MAX_CENTS
    && isCategoryId(g.category)
    && typeof g.date === 'string' && DATE_RE.test(g.date);
}

const ID_RE = /^[A-Za-z0-9_-]{1,100}$/;

/**
 * Normaliza un gasto de un JSON importado. Acepta el formato actual
 * ({ id, concept, amountCents, category, date }) y el del prototipo
 * ({ id, concept, amount en euros, cat, date }). Devuelve { id, data } o null.
 */
export function normalizeImported(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const amountCents = Number.isInteger(raw.amountCents)
    ? raw.amountCents
    : typeof raw.amount === 'number' ? Math.round(raw.amount * 100) : NaN;
  const category = raw.category ?? raw.cat;
  const data = {
    concept: String(raw.concept ?? '').trim().slice(0, CONCEPT_MAX) || 'Gasto',
    amountCents,
    category: isCategoryId(category) ? category : 'otros',
    date: raw.date,
  };
  if (!isValidGasto(data)) return null;
  const id = typeof raw.id === 'string' && ID_RE.test(raw.id) ? raw.id : null;
  return { id, data };
}

/**
 * Prepara una copia de seguridad para importarla. `parsed` es el JSON pegado: el formato nuevo
 * { categories: [...], gastos: [...] } o el antiguo (solo la lista de gastos). `existingCustom`
 * son las categorías propias que ya tiene el usuario. Las categorías del fichero, en orden de
 * creación:
 * - con el mismo id que una que ya existe → se queda la que hay (no se reescribe ni se mueve);
 * - con el nombre de otra (fija, propia o ya aceptada del fichero) → no se crea; sus gastos pasan
 *   a esa otra;
 * - si ya no caben (máximo 20 propias) o sus datos no valen → no se crea; sus gastos, a "otros";
 * - si no → se crea con su id y su createdMs (así conserva su sitio).
 * Devuelve { categories: [{ id, data, createdMs }], gastos: [{ id, data }], skippedGastos }, o
 * null si el JSON no tiene ninguno de los dos formatos.
 */
export function planImport(parsed, existingCustom) {
  const rawGastos = Array.isArray(parsed) ? parsed : parsed?.gastos;
  if (!Array.isArray(rawGastos)) return null;
  const rawCategories = Array.isArray(parsed?.categories) ? parsed.categories : [];

  const known = allCategories(existingCustom); // contra la que se comparan ids y nombres
  let customCount = existingCustom.length;
  const remap = new Map(); // id del fichero → id con el que se guardan sus gastos
  const categories = [];

  const ordered = [...rawCategories].sort((a, b) => (a?.createdMs ?? 0) - (b?.createdMs ?? 0));
  ordered.forEach((raw) => {
    const id = raw?.id;
    if (typeof id !== 'string' || !CUSTOM_ID_RE.test(id)) return; // sin id válido: nada que remapear
    if (existingCustom.some((c) => c.id === id)) return; // ya existe: sus gastos conservan el id
    const createdMs = Number.isFinite(raw.createdMs) ? raw.createdMs : null;
    const category = categoryFromData(id, raw, createdMs ?? 0);
    if (!category) {
      remap.set(id, 'otros');
      return;
    }
    const sameName = known.find((c) => comparableName(c.name) === comparableName(category.name));
    if (sameName) {
      remap.set(id, sameName.id);
      return;
    }
    if (customCount >= MAX_CUSTOM_CATEGORIES) {
      remap.set(id, 'otros');
      return;
    }
    customCount += 1;
    known.push(category);
    categories.push({
      id, data: { name: category.name, icon: category.icon, color: category.color }, createdMs,
    });
  });

  const gastos = rawGastos.map(normalizeImported).filter(Boolean);
  gastos.forEach(({ data }) => {
    if (remap.has(data.category)) data.category = remap.get(data.category);
  });
  return { categories, gastos, skippedGastos: rawGastos.length - gastos.length };
}

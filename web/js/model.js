// Modelo de dominio: categorías, importes, fechas y validación.
// Las reglas de validación replican las de firestore.rules (fuente de verdad).

export const CATEGORIES = [
  { id: 'comida', name: 'Comida', color: '#e0813a', icon: '🍽' },
  { id: 'casa', name: 'Hogar', color: '#2f6d5b', icon: '🏠' },
  { id: 'transporte', name: 'Transporte', color: '#3a6ea0', icon: '🚗' },
  { id: 'ocio', name: 'Ocio', color: '#8b5ca0', icon: '🎉' },
  { id: 'salud', name: 'Salud', color: '#c0493d', icon: '➕' },
  { id: 'compras', name: 'Compras', color: '#c99a2e', icon: '🛍' },
  { id: 'otros', name: 'Otros', color: '#6b7280', icon: '•' },
];

const CATEGORY_BY_ID = new Map(CATEGORIES.map((c) => [c.id, c]));
export const isCategory = (id) => CATEGORY_BY_ID.has(id);
export const categoryById = (id) => CATEGORY_BY_ID.get(id) ?? CATEGORY_BY_ID.get('otros');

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

// ---------- Validación ----------

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

/** Mismas comprobaciones que isValidGasto() en firestore.rules. */
export function isValidGasto(g) {
  return typeof g.concept === 'string' && g.concept.length > 0 && g.concept.length <= CONCEPT_MAX
    && Number.isInteger(g.amountCents) && g.amountCents > 0 && g.amountCents <= MAX_CENTS
    && isCategory(g.category)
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
    category: isCategory(category) ? category : 'otros',
    date: raw.date,
  };
  if (!isValidGasto(data)) return null;
  const id = typeof raw.id === 'string' && ID_RE.test(raw.id) ? raw.id : null;
  return { id, data };
}

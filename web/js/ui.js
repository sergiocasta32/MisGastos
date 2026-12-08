// Vista: pinta el estado y lee formularios. No sabe nada de Firebase.
import {
  CATEGORIES, MONTHS, categoryById, centsToInput, compareTotals, formatCents,
  monthlyTotals, parseEurosToCents, parseIsoDate, periodRange, shiftDate, todayIso,
} from './model.js';

const $ = (id) => document.getElementById(id);

const escapeHtml = (s) => String(s).replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
}[c]));

/** 'loading' | 'in' | 'out': qué pantalla se ve (ver reglas data-auth en styles.css). */
export function showScreen(screen) {
  document.body.dataset.auth = screen;
}

// ---------- Pantalla principal ----------

const byNewest = (a, b) => b.date.localeCompare(a.date) || b.createdMs - a.createdMs;

const sumCents = (gastos) => gastos.reduce((sum, g) => sum + g.amountCents, 0);

export function render({
  view, cur, gastos, loading, loadFailed, previousGastos,
}) {
  $('periodLabel').textContent = view === 'month'
    ? `${MONTHS[cur.getMonth()]} ${cur.getFullYear()}`
    : String(cur.getFullYear());
  document.querySelectorAll('.seg button').forEach((b) => {
    b.classList.toggle('active', b.dataset.view === view);
  });

  const items = [...gastos].sort(byNewest);
  const total = sumCents(items);
  $('total').textContent = formatCents(total);
  $('totalSub').textContent = items.length
    ? `${items.length} movimiento${items.length > 1 ? 's' : ''}`
    : 'Sin movimientos';

  // Visible cargando o fallido → su total de 0 no es real: no se compara.
  const comparable = !loading && !loadFailed && previousGastos !== null;
  renderComparison(comparable
    ? compareTotals(total, sumCents(previousGastos), view, shiftDate(view, cur, -1))
    : null);
  renderYearChart(view, items);
  renderCategories(items, total);
  renderList(items, loading, `${view}:${periodRange(view, cur).start}`);
}

const ENTER_CLASSES = ['enter-forward', 'enter-backward', 'enter-fade'];

/**
 * Entrada animada del contenido del periodo: 'forward' (desde la derecha), 'backward' (desde la
 * izquierda), 'fade' (otra vista) o 'none'. Solo hay entrada: el contenido viejo ya se ha
 * repintado en el sitio, no queda nada que pueda "salir".
 */
export function animatePeriodChange(kind) {
  const el = $('periodContent');
  el.classList.remove(...ENTER_CLASSES);
  if (kind === 'none') return;
  // Forzar un reflow: sin esto, quitar y volver a poner la misma clase en el mismo instante
  // no reinicia la animación (el navegador no llega a ver que se quitó).
  void el.offsetWidth;
  el.classList.add(`enter-${kind}`);
}

function renderComparison(comparison) {
  const el = $('totalCmp');
  el.hidden = !comparison;
  el.textContent = comparison?.text ?? '';
  el.className = comparison ? `cmp ${comparison.trend}` : 'cmp';
}

/** 12 barras (enero → diciembre) proporcionales al mes de mayor gasto; solo en la vista anual. */
function renderYearChart(view, items) {
  const chart = $('yearChart');
  chart.hidden = view !== 'year';
  if (chart.hidden) {
    chart.innerHTML = '';
    return;
  }
  const totals = monthlyTotals(items);
  const max = Math.max(...totals);
  chart.innerHTML = totals.map((cents, i) => {
    const pct = max ? (cents / max) * 100 : 0; // a 0 queda la raya de min-height
    return `<button type="button" data-month="${i}" aria-label="${MONTHS[i]}: ${formatCents(cents)}">
      <span class="bar-area"><i style="height:${pct}%"></i></span>
      <span class="ini" aria-hidden="true">${MONTHS[i][0]}</span>
    </button>`;
  }).join('');
}

function renderCategories(items, total) {
  const byCat = new Map();
  items.forEach((g) => byCat.set(g.category, (byCat.get(g.category) ?? 0) + g.amountCents));
  const ordered = [...byCat.entries()].sort((a, b) => b[1] - a[1]);
  $('cats').innerHTML = ordered.length
    ? '<h2>Por categoría</h2>' + ordered.map(([id, cents]) => {
      const c = categoryById(id);
      const pct = total ? Math.round((cents / total) * 100) : 0;
      return `<div class="catrow"><span class="dot" style="background:${c.color}"></span>
        <span class="name">${c.name}</span>
        <span class="bar"><i style="width:${pct}%;background:${c.color}"></i></span>
        <span class="val">${formatCents(cents)}</span></div>`;
    }).join('')
    : '';
}

/**
 * Lo último que pintó la lista: de qué periodo era (`key`), si ya había cargado y qué ids tenía.
 * Sirve para animar solo los gastos nuevos de verdad: nunca en la primera carga de un periodo
 * ni al cambiar de periodo, solo cuando aparece un id que no estaba en el mismo periodo ya cargado.
 */
let lastList = { key: null, loaded: false, ids: new Set() };

function renderList(items, loading, key) {
  const list = $('movs');
  const canAnimate = lastList.key === key && lastList.loaded;
  const previousIds = lastList.ids; // se guarda antes de sustituir lastList
  const isNew = (id) => canAnimate && !previousIds.has(id);
  lastList = { key, loaded: !loading, ids: new Set(items.map((g) => g.id)) };

  if (!items.length) {
    list.innerHTML = loading
      ? '<div class="empty">Cargando…</div>'
      : '<div class="empty">No hay gastos en este periodo.<br>Pulsa + para añadir el primero.</div>';
    return;
  }
  list.innerHTML = items.map((g) => {
    const c = categoryById(g.category);
    const d = parseIsoDate(g.date);
    const day = `${d.getDate()} ${MONTHS[d.getMonth()].slice(0, 3).toLowerCase()}`;
    const pending = g.pending ? ' · <span class="pending">sin sincronizar</span>' : '';
    return `<div class="mov${isNew(g.id) ? ' enter' : ''}" data-id="${escapeHtml(g.id)}" role="button" tabindex="0" title="Editar">
      <span class="ico" style="background:${c.color}22">${c.icon}</span>
      <span class="mid"><div class="t">${escapeHtml(g.concept)}</div><div class="d">${c.name} · ${day}${pending}</div></span>
      <span class="amt">${formatCents(g.amountCents)}</span>
      <button class="del" data-id="${escapeHtml(g.id)}" title="Borrar" aria-label="Borrar">×</button>
    </div>`;
  }).join('');
}

// ---------- Hoja de añadir / editar ----------

let editingId = null;

/** Sin argumento: nuevo gasto. Con un gasto: modo edición. */
export function openSheet(gasto = null) {
  editingId = gasto?.id ?? null;
  $('sheetTitle').textContent = gasto ? 'Editar gasto' : 'Nuevo gasto';
  $('deleteBtn').hidden = !gasto;
  $('fCat').innerHTML = CATEGORIES
    .map((c) => `<option value="${c.id}">${c.icon} ${c.name}</option>`).join('');
  $('fConcept').value = gasto?.concept ?? '';
  $('fAmount').value = gasto ? centsToInput(gasto.amountCents) : '';
  $('fDate').value = gasto?.date ?? todayIso();
  $('fCat').value = gasto?.category ?? CATEGORIES[0].id;
  $('fAmount').classList.remove('invalid');
  $('sheetBg').classList.add('open');
  if (!gasto) setTimeout(() => $('fConcept').focus(), 50);
}

export const closeSheet = () => $('sheetBg').classList.remove('open');
export const editingGastoId = () => editingId;

/** Devuelve { id, gasto } listo para guardar, o null si el importe no es válido. */
export function readSheet() {
  const amountCents = parseEurosToCents($('fAmount').value);
  if (amountCents === null) {
    $('fAmount').classList.add('invalid');
    $('fAmount').focus();
    return null;
  }
  const gasto = {
    concept: $('fConcept').value.trim().slice(0, 100) || 'Gasto',
    amountCents,
    category: $('fCat').value,
    date: $('fDate').value || todayIso(),
  };
  return { id: editingId, gasto };
}

// ---------- Hoja de menú (sesión y datos) ----------

export function openMenu(email) {
  $('userEmail').textContent = email ?? '';
  $('menuBg').classList.add('open');
}

export const closeMenu = () => $('menuBg').classList.remove('open');
export const setDataBox = (text) => { $('dataBox').value = text; };
export const getDataBox = () => $('dataBox').value;

/** Cambia el texto de un botón un momento (feedback rápido). */
export function flashButton(id, text, ms = 1400) {
  const btn = $(id);
  const original = btn.dataset.label ?? btn.textContent;
  btn.dataset.label = original;
  btn.textContent = text;
  setTimeout(() => { btn.textContent = original; }, ms);
}

// ---------- Avisos ----------

let toastTimer;
export function toast(message) {
  const el = $('toast');
  el.textContent = message;
  el.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove('show'), 3200);
}

// Vista: pinta el estado y lee formularios. No sabe nada de Firebase.
import {
  CATEGORY_COLORS, CATEGORY_ICONS, MAX_CUSTOM_CATEGORIES, MONTHS, allCategories, budgetStatus,
  centsToInput, compareTotals, filterByCategory, formatCents, monthAccessibilityLabel,
  parseEurosToCents, parseIsoDate, periodRange, resolveCategory, shiftDate, todayIso, yearSeries,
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

export function render(appState) {
  // Hasta tener las categorías, el periodo se pinta como "cargando": si no, un gasto de una
  // categoría propia se vería un instante como "Otros" y luego saltaría a la suya.
  const state = appState.categories.status === 'loading'
    ? { ...appState, gastos: [], loading: true }
    : appState;
  const {
    view, cur, gastos, loading, loadFailed, previousGastos, categoryFilter,
  } = state;
  const categories = allCategories(state.categories.custom);
  $('periodLabel').textContent = view === 'month'
    ? `${MONTHS[cur.getMonth()]} ${cur.getFullYear()}`
    : String(cur.getFullYear());
  document.querySelectorAll('.seg button').forEach((b) => {
    b.classList.toggle('active', b.dataset.view === view);
  });

  const items = [...gastos].sort(byNewest);
  const total = sumCents(items);
  // "Total · Diciembre" / "Total · 2026", igual que Android (el CSS lo pone en mayúsculas).
  $('totalCap').textContent = view === 'month'
    ? `Total · ${MONTHS[cur.getMonth()]}`
    : `Total · ${cur.getFullYear()}`;
  $('total').textContent = formatCents(total);
  $('totalSub').textContent = items.length
    ? `${items.length} movimiento${items.length > 1 ? 's' : ''}`
    : 'Sin movimientos';

  // Qué periodo se está pintando: para no mezclar nada de un periodo con otro al animar.
  const key = `${view}:${periodRange(view, cur).start}`;

  // Visible cargando o fallido → su total de 0 no es real: no se compara.
  const comparable = !loading && !loadFailed && previousGastos !== null;
  renderComparison(comparable
    ? compareTotals(total, sumCents(previousGastos), view, shiftDate(view, cur, -1))
    : null, key);
  renderBudget(state, total, key);
  renderYearChart(state);
  renderCategories(items, total, key, categoryFilter, categories);
  // La lista va filtrada; el total, la comparación, el presupuesto, el gráfico y la barra usan el
  // periodo entero.
  const filterName = categoryFilter ? resolveCategory(categoryFilter, categories).name : null;
  renderFilterLine(filterName);
  // El filtro forma parte de la clave de la lista: ponerlo o quitarlo no anima filas como nuevas.
  const listItems = filterByCategory(items, categoryFilter, categories);
  renderList(
    listItems,
    loading,
    `${key}:${categoryFilter ?? ''}`,
    filterName,
    categories,
    state.selectMode ? state.selection : null,
  );
  renderSelection(state, listItems.length > 0 && !loading);
  // Si hay hojas abiertas que muestran categorías o los marcados, se ponen al día.
  refreshCategoryViews(categories, canAddCategory(state), state.selection.size);
}

// ---------- Modo selección ----------

const selectedCountText = (n) => (n === 1 ? '1 seleccionado' : `${n} seleccionados`);

/**
 * Fuera del modo: el botón "Seleccionar" (solo con gastos ya cargados). Dentro: la barra con el
 * número de marcados en lugar del título, y el "+" oculto (clase en body, ver styles.css).
 */
function renderSelection({ selectMode, selection }, hasItems) {
  document.body.classList.toggle('selecting', selectMode);
  $('selectBtn').hidden = selectMode || !hasItems;
  $('movsTitle').hidden = selectMode;
  $('selectBar').hidden = !selectMode;
  if (selectMode) $('selCount').textContent = selectedCountText(selection.size);
}

// La barra de selección se queda fija justo debajo de la cabecera, que también es fija: su alto
// cambia (gira el móvil, cambia la letra), así que se mide y se pasa al CSS como --header-h.
new ResizeObserver(([entry]) => {
  document.documentElement.style.setProperty('--header-h', `${entry.target.offsetHeight}px`);
}).observe(document.querySelector('header'));

/** Después de repintar la lista, devuelve el foco a la fila `id` (si sigue en ella). */
export function focusRow(id) {
  $('movs').querySelector(`.mov[data-id="${CSS.escape(id)}"]`)?.focus();
}

/** Hoja "Mover N gastos a…": una fila-botón por categoría (nombres siempre escapados). */
export function openMoveSheet(count, categories) {
  fillMoveSheet(count, categories);
  openBackdrop('moveBg');
  setTimeout(() => $('moveList').querySelector('button')?.focus(), 50);
}

/** Lo último que se pintó en la hoja "Mover a…" (para no rehacerla si nada ha cambiado). */
let lastMoveKey = null;

/**
 * Título y lista de la hoja. Solo se rehace si cambia el número de marcados o alguna categoría:
 * rehacer la lista sin motivo (p. ej. al sincronizar un gasto) le quitaría el foco al teclado.
 */
function fillMoveSheet(count, categories) {
  const key = `${count}|${categories.map((c) => `${c.id}:${c.name}:${c.icon}:${c.color}`).join(',')}`;
  if (key === lastMoveKey) return;
  lastMoveKey = key;
  $('moveTitle').textContent = count === 1 ? 'Mover 1 gasto a…' : `Mover ${count} gastos a…`;
  $('moveList').innerHTML = categories
    .map((c) => `<li><button type="button" data-id="${escapeHtml(c.id)}">${categoryItem(c)}</button></li>`)
    .join('');
}

export const closeMoveSheet = () => closeBackdrop('moveBg');
export const isMoveSheetOpen = () => isOpen('moveBg');

/** Si se puede crear otra categoría: ya cargadas y por debajo del máximo. */
export const canAddCategory = ({ categories }) => categories.status !== 'loading'
  && categories.custom.length < MAX_CUSTOM_CATEGORIES;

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

let lastComparisonKey = null;

/**
 * Línea de comparación. Aparece y desaparece con transición (clase `show` en styles.css).
 * Al ocultarse conserva su último texto para poder desvanecerse, salvo si ha cambiado el
 * periodo: entonces se vacía en el acto (nunca se ve, ni desvaneciéndose, la de otro periodo).
 */
function renderComparison(comparison, key) {
  const wrap = $('totalCmpWrap');
  const el = $('totalCmp');
  if (key !== lastComparisonKey) {
    el.textContent = '';
    lastComparisonKey = key;
  }
  wrap.classList.toggle('show', Boolean(comparison));
  if (!comparison) return;
  el.textContent = comparison.text;
  el.className = `cmp ${comparison.trend}`;
}

let lastBudgetKey = null;

/**
 * Bloque del presupuesto bajo la comparación (mismas reglas que Android, ui/gastos/BudgetState.kt):
 * solo en la vista Mensual y cuando el mes y el presupuesto han llegado bien. `total` es el del mes
 * entero (el filtro por categoría no cuenta). Sin presupuesto, el enlace "Fijar presupuesto mensual".
 *
 * Aparece y desaparece como la comparación (.cmp-wrap). El esqueleto se crea al cambiar de tipo
 * (enlace o bloque) o de periodo; después solo se actualizan textos y ancho de la barra, para que
 * la barra crezca suave (transición CSS) al cambiar el gasto o el presupuesto.
 */
function renderBudget({
  view, cur, loading, loadFailed, budget,
}, total, key) {
  const wrap = $('budgetWrap');
  const box = $('budget');
  if (key !== lastBudgetKey) {
    box.innerHTML = ''; // otro periodo: nunca se ve, ni desvaneciéndose, el bloque de otro mes
    delete box.dataset.type;
    lastBudgetKey = key;
  }
  const visible = view === 'month' && !loading && !loadFailed && budget.status === 'ok';
  let type = null;
  if (visible) type = budget.cents === null ? 'link' : 'status';
  wrap.classList.toggle('show', Boolean(type));
  if (!type) return; // se oculta conservando lo último, para que se desvanezca

  if (box.dataset.type !== type) {
    box.dataset.type = type;
    box.innerHTML = type === 'link'
      ? '<button type="button" class="budget-link">Fijar presupuesto mensual</button>'
      : `<button type="button" class="budget-open"></button>
        <div class="budget-bar" role="progressbar" aria-label="Gastado del presupuesto"
          aria-valuemin="0" aria-valuemax="100"><i></i></div>
        <div class="budget-day"></div>`;
  }
  if (type === 'link') return;

  const s = budgetStatus(budget.cents, total, cur, new Date());
  box.querySelector('.budget-open').textContent = s.remainingCents >= 0
    ? `Te quedan ${formatCents(s.remainingCents)} de ${formatCents(s.budgetCents)}`
    : `Te has pasado ${formatCents(-s.remainingCents)} de ${formatCents(s.budgetCents)}`;
  const bar = box.querySelector('.budget-bar');
  bar.className = `budget-bar ${s.level}`;
  bar.setAttribute('aria-valuenow', String(Math.round(s.fraction * 100)));
  bar.querySelector('i').style.width = `${s.fraction * 100}%`;
  const day = box.querySelector('.budget-day');
  day.hidden = s.perDayCents === null;
  day.textContent = s.perDayCents === null ? '' : `≈ ${formatCents(s.perDayCents)} al día hasta fin de mes`;
}

/**
 * Gráfico de la vista anual: chips de años, la línea del año visible con su área y, encima, las
 * líneas de los años comparados (mismas reglas que Android). Dibujado en SVG, sin librerías.
 *
 * El esqueleto (chips, SVG, columnas pulsables, iniciales) se crea una vez por año visible; así la
 * animación de subida (.rise en styles.css) solo se ve al aparecer el gráfico y no en cada
 * repintado. En los repintados se rehacen los chips y las líneas.
 */
const CHART_W = 300; // viewBox: el SVG escala con el ancho; las columnas, en % del mismo ancho
const CHART_BASE = 104; // y de la base (0 €)
const CHART_PLOT = 96; // alto útil por encima de la base

/** Años comparados cuya línea apareció ya, para animar con fundido solo las nuevas. */
let shownComparedYears = new Set();

function renderYearChart({
  view, cur, gastos, availableYears: years, selectedYears, comparedLines,
}) {
  const chart = $('yearChart');
  chart.hidden = view !== 'year';
  if (chart.hidden) {
    chart.innerHTML = '';
    delete chart.dataset.key;
    return;
  }
  const visibleYear = cur.getFullYear();
  const key = String(visibleYear);
  if (chart.dataset.key !== key) {
    chart.dataset.key = key;
    chart.innerHTML = `<div class="year-chips"></div>
      <div class="chart-area">
        <svg viewBox="0 0 ${CHART_W} 110" aria-hidden="true" focusable="false">
          <defs><linearGradient id="yc-area" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0" style="stop-color:var(--accent);stop-opacity:.32"/>
            <stop offset="1" style="stop-color:var(--accent);stop-opacity:0"/>
          </linearGradient></defs>
          <g class="rise"></g>
        </svg>
        <div class="cols">${MONTHS.map((_, i) => `<button type="button" data-month="${i}"></button>`).join('')}</div>
      </div>
      <div class="year-ini" aria-hidden="true">${MONTHS.map((m) => `<span>${m[0]}</span>`).join('')}</div>`;
    shownComparedYears = new Set();
  }

  // Encendidos de verdad: sin los que fallaron (su chip sale apagado). El orden da el estilo:
  // el 1.º ocre discontinuo (s2), el 2.º azul de puntos (s3); el visible es s1.
  const effective = selectedYears.filter((y) => comparedLines.get(y)?.status !== 'failed');
  const styleOf = (year) => (year === visibleYear ? 's1' : `s${effective.indexOf(year) + 2}`);

  chart.querySelector('.year-chips').innerHTML = years.length > 1
    ? years.map((year) => {
      const on = year === visibleYear || effective.includes(year);
      return `<button type="button" class="ychip${on ? ` ${styleOf(year)}` : ''}" data-year="${year}"
        aria-pressed="${on}"${year === visibleYear ? ' disabled' : ''}>${on ? '<i class="sw"></i>' : ''}${year}</button>`;
    }).join('')
    : ''; // con un solo año posible no hay nada que comparar

  const visible = { year: visibleYear, totals: yearSeries(gastos, visibleYear, new Date()) };
  const compared = effective
    .filter((year) => comparedLines.get(year)?.status === 'ok')
    .map((year) => ({ year, totals: comparedLines.get(year).totals }));
  const lines = [visible, ...compared];

  // Escala común: el punto más alto de todas las líneas visibles llega arriba.
  const max = Math.max(1, ...lines.flatMap((l) => l.totals.filter((t) => t != null)));
  const x = (i) => (CHART_W / 12) * (i + 0.5); // centro de la columna del mes
  const y = (cents) => CHART_BASE - (cents / max) * CHART_PLOT;
  // Puntos hasta el primer mes sin dato (en el año en curso, los futuros van al final).
  const pointsOf = (totals) => {
    const points = [];
    for (let i = 0; i < 12 && totals[i] != null; i += 1) points.push([x(i), y(totals[i])]);
    return points;
  };
  const polyline = (points) => points.map(([px, py]) => `${px.toFixed(1)},${py.toFixed(1)}`).join(' ');

  // Primero las comparadas; encima, el área y la línea del visible.
  let svg = compared.map((line) => {
    const points = pointsOf(line.totals);
    if (points.length < 2) return '';
    const isNew = !shownComparedYears.has(line.year);
    return `<polyline class="ln ln-${effective.indexOf(line.year) + 1}${isNew ? ' enter' : ''}" points="${polyline(points)}"/>`;
  }).join('');
  shownComparedYears = new Set(compared.map((l) => l.year));

  const vPoints = pointsOf(visible.totals);
  if (vPoints.length) {
    const first = vPoints[0][0].toFixed(1);
    const last = vPoints[vPoints.length - 1][0].toFixed(1);
    svg += `<path class="area" d="M${first},${CHART_BASE} L${polyline(vPoints)} L${last},${CHART_BASE} Z"/>`;
    svg += `<polyline class="ln ln-visible" points="${polyline(vPoints)}"/>`;
    svg += vPoints.map(([px, py]) => `<circle class="pt" cx="${px.toFixed(1)}" cy="${py.toFixed(1)}" r="2.8"/>`).join('');
  }
  chart.querySelector('.rise').innerHTML = svg;

  // Columnas pulsables a todo el alto: abren el mes y dicen todas las cifras al lector de pantalla.
  chart.querySelectorAll('.cols button').forEach((button, i) => {
    button.setAttribute('aria-label', monthAccessibilityLabel(i, lines));
  });
}

let lastCatsKey = null;

/**
 * "Por categoría": una barra repartida por colores y debajo un chip por categoría (icono,
 * nombre, importe) de mayor a menor. Los tramos de la barra van en el orden de `categories`
 * (fijas + propias): así cada categoría ocupa siempre su sitio y, si cambia su importe, su tramo
 * cambia de ancho suave (transición CSS) en vez de saltar de posición. Para que haya transición,
 * la barra se crea una vez por periodo y lista de categorías (con sus anchos finales: la primera
 * carga no se anima) y luego solo se actualizan los anchos. Los chips se repintan siempre.
 * Los chips son botones: filtran la lista por su categoría; el de `filter` sale marcado.
 * Nombres e iconos de las propias los escribe el usuario: van siempre por escapeHtml.
 */
function renderCategories(items, total, key, filter, categories) {
  const cats = $('cats');
  const byCat = new Map();
  items.forEach((g) => {
    // Un id desconocido (categoría borrada) cuenta como "otros", como en su icono.
    const { id } = resolveCategory(g.category, categories);
    byCat.set(id, (byCat.get(id) ?? 0) + g.amountCents);
  });
  if (!byCat.size) {
    cats.innerHTML = ''; // vacío: la tarjeta flotante se oculta sola (:has en styles.css)
    lastCatsKey = null;
    return;
  }

  // Crear, borrar o cambiar el color de una categoría rehace la barra (sin animar).
  const barKey = `${key}|${categories.map((c) => `${c.id}${c.color}`).join(',')}`;
  if (barKey !== lastCatsKey || !cats.querySelector('.share-bar')) {
    cats.innerHTML = '<h2>Por categoría</h2><div class="share-bar">'
      + categories.map((c) => `<i data-cat="${escapeHtml(c.id)}" style="background:${c.color}"></i>`).join('')
      + '</div><div class="chips"></div>';
    lastCatsKey = barKey;
  }
  let anyBefore = false;
  cats.querySelectorAll('.share-bar i').forEach((segment) => {
    const cents = byCat.get(segment.dataset.cat) ?? 0;
    segment.style.width = `${total ? (cents / total) * 100 : 0}%`;
    // Hueco de 2 px solo delante de un tramo visible que tiene otro visible antes (con `gap`,
    // las categorías a 0 también dejarían su hueco).
    segment.classList.toggle('after', cents > 0 && anyBefore);
    if (cents > 0) anyBefore = true;
  });

  const ordered = [...byCat.entries()].sort((a, b) => b[1] - a[1]);
  cats.querySelector('.chips').innerHTML = ordered.map(([id, cents]) => {
    const c = resolveCategory(id, categories);
    return `<button type="button" class="chip" data-cat="${escapeHtml(c.id)}" aria-pressed="${id === filter}" style="--cat:${c.color}"><span class="ci" aria-hidden="true">${escapeHtml(c.icon)}</span>${escapeHtml(c.name)} <b>${formatCents(cents)}</b></button>`;
  }).join('');
}

/** "Solo Comida ✕" junto a "Movimientos" mientras hay filtro: la lista corta nunca engaña. */
function renderFilterLine(filterName) {
  const line = $('filterLine');
  line.hidden = !filterName;
  if (filterName) $('filterName').textContent = `Solo ${filterName}`; // textContent: sin HTML
}

/**
 * Lo último que pintó la lista: de qué periodo era (`key`), si ya había cargado y qué ids tenía.
 * Sirve para animar solo los gastos nuevos de verdad: nunca en la primera carga de un periodo
 * ni al cambiar de periodo, solo cuando aparece un id que no estaba en el mismo periodo ya cargado.
 */
let lastList = { key: null, loaded: false, ids: new Set() };

function renderList(items, loading, key, filterName, categories, selection) {
  const list = $('movs');
  const canAnimate = lastList.key === key && lastList.loaded;
  const previousIds = lastList.ids; // se guarda antes de sustituir lastList
  const isNew = (id) => canAnimate && !previousIds.has(id);
  lastList = { key, loaded: !loading, ids: new Set(items.map((g) => g.id)) };

  if (!items.length) {
    if (loading) list.innerHTML = '<div class="empty">Cargando…</div>';
    else if (filterName) list.innerHTML = `<div class="empty">No hay gastos de ${escapeHtml(filterName)} en este periodo.</div>`;
    else list.innerHTML = '<div class="empty">No hay gastos en este periodo.<br>Pulsa + para añadir el primero.</div>';
    return;
  }
  list.innerHTML = items.map((g) => {
    const c = resolveCategory(g.category, categories);
    const d = parseIsoDate(g.date);
    const day = `${d.getDate()} ${MONTHS[d.getMonth()].slice(0, 3).toLowerCase()}`;
    const pending = g.pending ? ' · <span class="pending">sin sincronizar</span>' : '';
    // Modo selección: la fila es una casilla (Enter/Espacio o un clic la marca) y, marcada, su
    // icono pasa a ✓ (no se distingue solo por el color).
    const checked = selection?.has(g.id) ?? false;
    const role = selection
      ? `role="checkbox" aria-checked="${checked}"`
      : 'role="button" title="Editar"';
    return `<div class="mov${isNew(g.id) ? ' enter' : ''}" data-id="${escapeHtml(g.id)}" ${role} tabindex="0">
      <span class="ico" style="background:${c.color}">${checked ? '✓' : escapeHtml(c.icon)}</span>
      <span class="mid"><div class="t">${escapeHtml(g.concept)}</div><div class="d">${escapeHtml(c.name)} · ${day}${pending}</div></span>
      <span class="amt">${formatCents(g.amountCents)}</span>
      <button class="del" data-id="${escapeHtml(g.id)}" title="Borrar" aria-label="Borrar">×</button>
    </div>`;
  }).join('');
}

// ---------- Hojas inferiores (añadir/editar y menú) ----------

/** Cierres en curso por id de hoja, para cancelarlos si se vuelve a abrir antes de que acaben. */
const pendingClose = new Map();

/** Abre una hoja: el fondo se oscurece y la hoja sube (animaciones en styles.css). */
function openBackdrop(id) {
  const el = $(id);
  el.removeEventListener('animationend', pendingClose.get(id));
  pendingClose.delete(id);
  el.classList.remove('closing');
  el.classList.add('open');
}

/**
 * Cierra con la animación inversa. La hoja sigue en pantalla (clase `closing`) hasta que acaba la
 * animación del fondo; solo entonces se quita `open` y desaparece. Con "reducir movimiento" la
 * animación dura casi 0 pero sigue terminando, así que animationend llega igual.
 */
function closeBackdrop(id) {
  const el = $(id);
  if (!el.classList.contains('open') || el.classList.contains('closing')) return;
  const done = (e) => {
    if (e.target !== el) return; // también llega el animationend de la hoja hija (burbujea)
    el.removeEventListener('animationend', done);
    pendingClose.delete(id);
    el.classList.remove('open', 'closing');
  };
  pendingClose.set(id, done);
  el.addEventListener('animationend', done);
  el.classList.add('closing');
}

// ---------- "+ Añadir" desplegable (Gasto / Categoría) ----------

export const isFabOpen = () => $('addBtn').getAttribute('aria-expanded') === 'true';

/** Despliega o recoge los dos botones (la animación está en styles.css). */
export function setFabOpen(open) {
  $('addBtn').setAttribute('aria-expanded', String(open));
  $('addBtn').setAttribute('aria-label', open ? 'Cerrar' : 'Añadir');
  $('fabActions').classList.toggle('open', open);
  $('fabScrim').classList.toggle('open', open);
  if (open) $('addGastoBtn').focus({ preventScroll: true });
}

// ---------- Hoja de añadir / editar ----------

let editingId = null;

/** Valor de la opción "➕ Nueva" del selector de categoría (no es una categoría). */
export const NEW_CATEGORY_OPTION = '__new__';

/**
 * Rellena el selector de categoría con `categories` y, al final, "➕ Nueva" (desactivada con
 * "Máximo 20 categorías" si no caben más). Deja elegida `selected` si existe; si no, "Otros".
 */
function fillCategorySelect(categories, canAdd, selected) {
  const select = $('fCat');
  select.innerHTML = categories
    .map((c) => `<option value="${escapeHtml(c.id)}">${escapeHtml(c.icon)} ${escapeHtml(c.name)}</option>`)
    .join('')
    + `<option value="${NEW_CATEGORY_OPTION}"${canAdd ? '' : ' disabled'}>${canAdd ? '➕ Nueva' : 'Máximo 20 categorías'}</option>`;
  select.value = resolveCategory(selected, categories).id;
  select.dataset.previous = select.value; // para volver a ella si se elige "➕ Nueva"
}

/**
 * Sin gasto: nuevo. Con un gasto: modo edición; si su categoría ya no existe, sale elegida
 * "Otros", que es como se ve el gasto.
 */
export function openSheet(gasto, categories, canAdd) {
  editingId = gasto?.id ?? null;
  $('sheetTitle').textContent = gasto ? 'Editar gasto' : 'Nuevo gasto';
  $('deleteBtn').hidden = !gasto;
  fillCategorySelect(categories, canAdd, gasto?.category ?? 'comida');
  $('fConcept').value = gasto?.concept ?? '';
  $('fAmount').value = gasto ? centsToInput(gasto.amountCents) : '';
  $('fDate').value = gasto?.date ?? todayIso();
  $('fAmount').classList.remove('invalid');
  openBackdrop('sheetBg');
  if (!gasto) setTimeout(() => $('fConcept').focus(), 50);
}

export const closeSheet = () => closeBackdrop('sheetBg');
export const editingGastoId = () => editingId;

/** Tras elegir "➕ Nueva" en el selector: vuelve a la categoría que había. */
export function revertCategorySelect() {
  $('fCat').value = $('fCat').dataset.previous;
}

/** Recuerda la categoría elegida a mano (para revertCategorySelect). */
export function rememberCategorySelect() {
  if ($('fCat').value !== NEW_CATEGORY_OPTION) $('fCat').dataset.previous = $('fCat').value;
}

/**
 * Deja elegida en el gasto la categoría recién creada con "➕ Nueva". Puede que su opción aún no
 * esté (la lista llega por onSnapshot): entonces se añade antes de "➕ Nueva".
 */
export function pickSheetCategory(category) {
  const select = $('fCat');
  if (![...select.options].some((o) => o.value === category.id)) {
    const option = new Option(`${category.icon} ${category.name}`, category.id); // texto, sin HTML
    select.add(option, select.options[select.options.length - 1]);
  }
  select.value = category.id;
  select.dataset.previous = category.id;
}

const isOpen = (id) => $(id).classList.contains('open') && !$(id).classList.contains('closing');

/** Pone al día lo que muestra categorías en las hojas abiertas (las llama render()). */
function refreshCategoryViews(categories, canAdd, selectedCount) {
  if (isOpen('sheetBg')) fillCategorySelect(categories, canAdd, $('fCat').dataset.previous);
  if (isOpen('catsBg')) renderCategoriesSheet(categories, canAdd);
  // "Mover a…": al día con los marcados (la poda puede quitar alguno) y con las categorías (se
  // puede crear o borrar una en otro dispositivo), como en Android.
  if (isOpen('moveBg') && selectedCount > 0) fillMoveSheet(selectedCount, categories);
}

// ---------- Hoja de categorías (lista) ----------

const categoryItem = (c) => `<span class="ico" style="background:${c.color}" aria-hidden="true">${escapeHtml(c.icon)}</span><span class="name">${escapeHtml(c.name)}</span>`;

/** Fijas (solo para ver) y tuyas (botón que la edita), más el botón de nueva y el límite. */
function renderCategoriesSheet(categories, canAdd) {
  const custom = categories.filter((c) => c.createdMs !== undefined);
  $('catsFixed').innerHTML = categories
    .filter((c) => c.createdMs === undefined)
    .map((c) => `<li>${categoryItem(c)}</li>`).join('');
  $('catsCustom').innerHTML = custom
    .map((c) => `<li><button type="button" data-id="${escapeHtml(c.id)}" aria-label="Editar ${escapeHtml(c.name)}">${categoryItem(c)}<span aria-hidden="true">✏️</span></button></li>`)
    .join('');
  $('catsEmpty').hidden = custom.length > 0;
  $('catNewBtn').disabled = !canAdd;
  $('catsLimit').hidden = canAdd || custom.length === 0;
}

export function openCategoriesSheet(categories, canAdd) {
  renderCategoriesSheet(categories, canAdd);
  openBackdrop('catsBg');
}

export const closeCategoriesSheet = () => closeBackdrop('catsBg');

// ---------- Hoja de nueva / editar categoría ----------

/**
 * `category`: la que se edita, o null para una nueva (entonces icono = el primero y color =
 * `defaultColor`). Los iconos y colores son radios: teclado y lector de pantalla sin más.
 */
export function openCategoryEditor(category, defaultColor) {
  const icon = category?.icon ?? CATEGORY_ICONS[0];
  const color = category?.color ?? defaultColor;
  $('catEditTitle').textContent = category ? 'Editar categoría' : 'Nueva categoría';
  $('cName').value = category?.name ?? '';
  $('cDeleteBtn').hidden = !category;
  showCategoryNameError(null);
  $('cIcons').innerHTML = CATEGORY_ICONS.map((i) => `<label class="opt"><input type="radio" name="cIcon" value="${i}"${i === icon ? ' checked' : ''} aria-label="${i}"><span>${i}</span></label>`).join('');
  $('cColors').innerHTML = CATEGORY_COLORS.map((c, n) => `<label class="opt color" style="--c:${c}"><input type="radio" name="cColor" value="${c}"${c === color ? ' checked' : ''} aria-label="Color ${n + 1}"><span></span></label>`).join('');
  paintIconPicks();
  openBackdrop('catEditBg');
  setTimeout(() => $('cName').focus(), 50);
}

/** El icono elegido se ve sobre el color elegido: así se ve cómo quedará. */
function paintIconPicks() {
  const color = document.querySelector('input[name="cColor"]:checked')?.value;
  $('cIcons').style.setProperty('--pick', color ?? 'var(--accent)');
}
$('cColors').addEventListener('change', paintIconPicks);

export const closeCategoryEditor = () => closeBackdrop('catEditBg');

/** Lo elegido en la hoja: { name, icon, color } (el nombre sin recortar: lo valida app.js). */
export function readCategoryEditor() {
  return {
    name: $('cName').value,
    icon: document.querySelector('input[name="cIcon"]:checked')?.value ?? CATEGORY_ICONS[0],
    color: document.querySelector('input[name="cColor"]:checked')?.value ?? CATEGORY_COLORS[0],
  };
}

const NAME_ERRORS = {
  empty: 'Escribe un nombre',
  tooLong: 'Máximo 30 caracteres',
  duplicate: 'Ya existe una categoría con ese nombre',
};

/** `code`: 'empty' | 'tooLong' | 'duplicate', o null para quitar el error. */
export function showCategoryNameError(code) {
  $('cNameError').hidden = !code;
  $('cNameError').textContent = code ? NAME_ERRORS[code] : '';
  $('cName').classList.toggle('invalid', Boolean(code));
  $('cName').setAttribute('aria-invalid', String(Boolean(code)));
  if (code) $('cName').focus();
}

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

// ---------- Hoja del presupuesto ----------

/** `currentCents`: el presupuesto actual (precarga el campo y muestra "Quitar") o null si no hay. */
export function openBudgetSheet(currentCents) {
  $('bAmount').value = currentCents === null ? '' : centsToInput(currentCents);
  $('bAmount').classList.remove('invalid');
  $('bClearBtn').hidden = currentCents === null;
  openBackdrop('budgetBg');
  setTimeout(() => $('bAmount').focus(), 50);
}

export const closeBudgetSheet = () => closeBackdrop('budgetBg');

/** Céntimos listos para guardar, o null si el importe no es válido (el campo se marca en rojo). */
export function readBudgetSheet() {
  const cents = parseEurosToCents($('bAmount').value);
  if (cents === null) {
    $('bAmount').classList.add('invalid');
    $('bAmount').focus();
  }
  return cents;
}

// ---------- Hoja de menú (sesión y datos) ----------

export function openMenu(email) {
  $('userEmail').textContent = email ?? '';
  openBackdrop('menuBg');
}

export const closeMenu = () => closeBackdrop('menuBg');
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
  hideUndoToast(); // los dos avisos van en el mismo sitio: nunca uno encima del otro
  const el = $('toast');
  el.textContent = message;
  el.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove('show'), 3200);
}

const UNDO_MS = 5000;
let undoTimer;
let undoExpired = null; // qué hacer cuando el aviso se va sin que se pulse Deshacer

/**
 * Aviso con acción ("Gasto borrado · Deshacer") encima del botón +. Uno nuevo sustituye al
 * anterior. `onUndo` al pulsar Deshacer; `onExpire` si se va solo (por tiempo o por otro aviso).
 */
export function undoToast(message, onUndo, onExpire) {
  hideUndoToast();
  $('toast').classList.remove('show');
  $('undoText').textContent = message;
  $('undoBtn').onclick = () => {
    undoExpired = null; // se ha usado: no "caduca"
    hideUndoToast();
    onUndo();
  };
  undoExpired = onExpire;
  $('undoToast').classList.add('show');
  undoTimer = setTimeout(hideUndoToast, UNDO_MS);
}

function hideUndoToast() {
  clearTimeout(undoTimer);
  $('undoToast').classList.remove('show');
  const expired = undoExpired;
  undoExpired = null;
  expired?.();
}

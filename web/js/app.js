// Orquestador: estado de la app + conexión entre la UI y los datos.
import { signInWithGoogle, signOutUser, watchAuth } from './auth.js';
import {
  clearBudget, createCategory, createGasto, deleteCategory, deleteGasto, deleteGastos, exportData,
  importData, newCategoryId, restoreCategory, restoreGasto, restoreGastos, saveBudget,
  setGastoCategories, updateCategory, updateGasto, watchBudget, watchCategories, watchGastos,
  watchOldestDate,
} from './db.js';
import {
  allCategories, availableYears, defaultCategoryColor, defaultComparedYears, filterByCategory,
  parseIsoDate, periodRange, periodTransition, planImport, pruneSelection, resolveCategory,
  selectAllOrNone, shiftDate, toggleComparedYear, toggleSelection, validateCategoryName, yearSeries,
} from './model.js';
import * as ui from './ui.js';

const $ = (id) => document.getElementById(id);

const state = {
  user: null,
  view: 'month', // 'month' | 'year'
  cur: new Date(), // cualquier día dentro del periodo visible
  gastos: [],
  loading: true,
  loadFailed: false, // la escucha del periodo visible falló: la lista vacía no es "sin gastos"
  previousGastos: null, // gastos del periodo anterior (comparación); null = cargando o falló
  unsubscribe: null, // para dejar de escuchar el periodo visible al cambiar de periodo
  unsubscribePrevious: null, // ídem para la escucha del periodo anterior
  shownPeriod: null, // { view, start } del periodo pintado, para saber hacia dónde animar el cambio
  // ---- Gráfico anual: comparación de años ----
  oldestYear: null, // año del gasto más antiguo (null = no hay, aún no se sabe o falló)
  unsubscribeOldest: null,
  userCompared: null, // años elegidos con los chips, en orden de encendido; null = los de por defecto
  availableYears: [], // chips (del más reciente al más antiguo); los calcula syncComparedYears()
  selectedYears: [], // años comparados encendidos (sin el visible); ídem
  comparedLines: new Map(), // año → { status: 'loading' | 'ok' | 'failed', totals }
  unsubscribeCompared: new Map(), // año → función para dejar de escucharlo
  // ---- Lista ----
  categoryFilter: null, // id de la categoría elegida en "Por categoría" (null = sin filtro)
  lastDeleted: null, // último gasto borrado, mientras se puede deshacer (null = nada)
  // ---- Presupuesto mensual (depende del usuario, no del periodo) ----
  budget: { status: 'loading', cents: null }, // status: 'loading' | 'ok' | 'failed'; cents null = sin presupuesto
  unsubscribeBudget: null,
  // ---- Categorías propias (dependen del usuario, no del periodo) ----
  categories: { status: 'loading', custom: [] }, // status: 'loading' | 'ok' | 'failed'
  unsubscribeCategories: null,
  lastDeletedCategory: null, // última categoría borrada, mientras se puede deshacer
  // ---- Modo selección (varios gastos del periodo visible) ----
  selectMode: false, // en la web se entra con "Seleccionar", aún sin ninguno marcado
  selection: new Set(), // ids marcados
  lastMoved: null, // Map id → categoría que tenía antes de "Mover a…" (para deshacer)
  lastDeletedMany: null, // gastos borrados a la vez (para deshacer)
};

/** Lista completa (fijas + propias) en el orden en que se muestra. */
const currentCategories = () => allCategories(state.categories.custom);

/** Ids de los gastos que se ven en la lista (con el filtro aplicado). */
const visibleIds = () => filterByCategory(state.gastos, state.categoryFilter, currentCategories())
  .map((g) => g.id);

/** Sale del modo selección (✕, Esc, cambio de periodo o de usuario, mover, borrar…). */
function exitSelection() {
  state.selectMode = false;
  state.selection = new Set();
  ui.closeMoveSheet();
}

/**
 * Pone la selección nueva; si se ha quedado sin ninguno marcado, sale del modo (en la web se
 * puede estar en el modo sin marcados solo justo después de pulsar "Seleccionar").
 */
function setSelection(next) {
  const hadSome = state.selection.size > 0;
  state.selection = next;
  if (hadSome && next.size === 0) exitSelection();
}

/**
 * Hoja de categoría abierta: { category } (null = nueva) y `forGasto` (abierta con "➕ Nueva"
 * desde la hoja del gasto: al guardar, la nueva queda elegida en él). null = cerrada.
 */
let categoryEditor = null;

/**
 * Pinta el estado. Antes, con el periodo ya cargado, quita de la selección los gastos que ya no
 * se ven (filtro nuevo, o borrados en otro dispositivo): nunca se mueve ni se borra lo que no se ve.
 */
const render = () => {
  if (state.selection.size && !state.loading && state.categories.status !== 'loading') {
    setSelection(pruneSelection(state.selection, visibleIds()));
  }
  ui.render(state);
};

const reportError = (message) => (error) => {
  console.error(error);
  ui.toast(message);
};

// ---------- Sesión ----------

watchAuth((user) => {
  stopListening();
  state.unsubscribeOldest?.();
  state.unsubscribeOldest = null;
  state.oldestYear = null;
  state.unsubscribeBudget?.();
  state.unsubscribeBudget = null;
  state.budget = { status: 'loading', cents: null };
  ui.closeBudgetSheet();
  state.unsubscribeCategories?.();
  state.unsubscribeCategories = null;
  state.categories = { status: 'loading', custom: [] };
  state.lastDeletedCategory = null;
  categoryEditor = null;
  ui.closeCategoryEditor();
  ui.closeCategoriesSheet();
  ui.setFabOpen(false);
  state.user = user;
  state.shownPeriod = null; // al entrar, el primer periodo aparece sin animación
  state.categoryFilter = null; // cada sesión empieza sin filtro
  state.lastDeleted = null;
  state.lastMoved = null;
  state.lastDeletedMany = null;
  exitSelection();
  ui.showScreen(user ? 'in' : 'out');
  if (!user) return;
  // El gasto más antiguo se escucha durante toda la sesión (una lectura): dice desde qué año
  // ofrecer la comparación en el gráfico anual. Si falla, solo consola: sin aviso.
  state.unsubscribeOldest = watchOldestDate(
    user.uid,
    (iso) => {
      state.oldestYear = iso ? Number(iso.slice(0, 4)) : null;
      syncComparedYears();
      render();
    },
    (error) => {
      console.error(error);
      state.oldestYear = null;
      syncComparedYears();
      render();
    },
  );
  // El presupuesto también se escucha toda la sesión: no depende del periodo, así que cambiar de
  // mes no lo vuelve a pedir. Si falla, solo consola: el bloque no se ve (ni el enlace).
  state.unsubscribeBudget = watchBudget(
    user.uid,
    (cents) => {
      state.budget = { status: 'ok', cents };
      render();
    },
    (error) => {
      console.error(error);
      state.budget = { status: 'failed', cents: null };
      render();
    },
  );
  // Las categorías propias, también toda la sesión. Si falla, solo consola: se sigue con las
  // fijas (sus gastos se ven como "Otros").
  state.unsubscribeCategories = watchCategories(
    user.uid,
    (custom) => {
      state.categories = { status: 'ok', custom };
      // Si se ha borrado (aquí o en otro dispositivo) la categoría del filtro, el filtro se quita.
      if (state.categoryFilter && !currentCategories().some((c) => c.id === state.categoryFilter)) {
        state.categoryFilter = null;
      }
      render();
    },
    (error) => {
      console.error(error);
      state.categories = { status: 'failed', custom: [] };
      render();
    },
  );
  listenToPeriod();
});

$('loginBtn').onclick = () => {
  signInWithGoogle().catch((error) => {
    if (error.code === 'auth/popup-closed-by-user' || error.code === 'auth/cancelled-popup-request') return;
    reportError(error.code === 'auth/unauthorized-domain'
      ? 'Este dominio no está autorizado en Firebase Authentication'
      : 'No se pudo iniciar sesión')(error);
  });
};

$('logoutBtn').onclick = () => {
  ui.closeMenu();
  signOutUser().catch(reportError('No se pudo cerrar sesión'));
};

// ---------- Escucha del periodo visible (y del anterior, para la comparación) ----------

function stopListening() {
  state.unsubscribe?.();
  state.unsubscribe = null;
  state.unsubscribePrevious?.();
  state.unsubscribePrevious = null;
  stopComparedYears();
}

function listenToPeriod() {
  stopListening();
  exitSelection(); // otro periodo u otra vista: nunca quedan marcados gastos que no se ven
  state.gastos = [];
  state.loading = true;
  state.loadFailed = false;
  state.previousGastos = null;
  // La selección de años comparados es de ESE año: con otro periodo, vuelve a la de por defecto.
  state.userCompared = null;
  syncComparedYears();
  render();
  // Entrada animada del contenido según hacia dónde se ha ido (adelante, atrás, otra vista).
  const next = { view: state.view, start: periodRange(state.view, state.cur).start };
  ui.animatePeriodChange(periodTransition(state.shownPeriod, next));
  state.shownPeriod = next;
  state.unsubscribe = watchGastos(
    state.user.uid,
    periodRange(state.view, state.cur),
    (gastos) => {
      state.gastos = gastos;
      state.loading = false;
      render();
    },
    (error) => {
      state.loading = false;
      state.loadFailed = true;
      render();
      reportError('No se pudieron cargar los gastos')(error);
    },
  );
  // Escucha independiente: el total y la lista nunca esperan a esta.
  // Si falla, solo consola: la escucha principal ya avisa de los problemas reales.
  state.unsubscribePrevious = watchGastos(
    state.user.uid,
    periodRange(state.view, shiftDate(state.view, state.cur, -1)),
    (gastos) => {
      state.previousGastos = gastos;
      render();
    },
    (error) => {
      console.error(error);
      state.previousGastos = null;
      render();
    },
  );
}

// ---------- Gráfico anual: años comparados (una escucha por año encendido) ----------

function stopComparedYears() {
  state.unsubscribeCompared.forEach((unsubscribe) => unsubscribe());
  state.unsubscribeCompared.clear();
  state.comparedLines.clear();
}

/**
 * Recalcula qué años se pueden elegir y cuáles están encendidos, y deja abiertas justo las
 * escuchas de esos años: cierra las que sobran y abre las que faltan (las que siguen igual no se
 * tocan, así su línea no parpadea). Fuera de la vista Anual no hay ninguna.
 */
function syncComparedYears() {
  if (state.view !== 'year' || !state.user) {
    stopComparedYears();
    state.availableYears = [];
    state.selectedYears = [];
    return;
  }
  const visibleYear = state.cur.getFullYear();
  state.availableYears = availableYears(state.oldestYear, new Date().getFullYear(), visibleYear);
  state.selectedYears = (state.userCompared ?? defaultComparedYears(visibleYear, state.availableYears))
    .filter((year) => state.availableYears.includes(year));

  state.unsubscribeCompared.forEach((unsubscribe, year) => {
    if (state.selectedYears.includes(year)) return;
    unsubscribe();
    state.unsubscribeCompared.delete(year);
    state.comparedLines.delete(year);
  });
  state.selectedYears.forEach((year) => {
    if (state.unsubscribeCompared.has(year)) return;
    state.comparedLines.set(year, { status: 'loading', totals: null });
    state.unsubscribeCompared.set(year, watchGastos(
      state.user.uid,
      periodRange('year', new Date(year, 0, 1)),
      (gastos) => {
        state.comparedLines.set(year, { status: 'ok', totals: yearSeries(gastos, year, new Date()) });
        render();
      },
      (error) => {
        // Solo consola: su línea no aparece y su chip sale apagado (ui.js), sin aviso.
        console.error(error);
        state.comparedLines.set(year, { status: 'failed', totals: null });
        render();
      },
    ));
  });
}

/** Desde un chip: enciende o apaga la línea de `year` (el visible no se toca). */
function toggleYear(year) {
  if (state.view !== 'year' || !state.availableYears.includes(year)) return;
  const visibleYear = state.cur.getFullYear();
  const current = state.userCompared ?? defaultComparedYears(visibleYear, state.availableYears);
  state.userCompared = toggleComparedYear(current, year, visibleYear);
  syncComparedYears();
  render();
}

function goToPeriodOf(date) {
  const same = periodRange(state.view, date).start === periodRange(state.view, state.cur).start;
  state.cur = date;
  if (!same) listenToPeriod();
}

function shiftPeriod(step) {
  state.cur = shiftDate(state.view, state.cur, step);
  listenToPeriod();
}

$('prev').onclick = () => shiftPeriod(-1);
$('next').onclick = () => shiftPeriod(1);

// Gráfico anual (un solo listener para todo, por delegación):
// - un chip de año enciende o apaga su línea;
// - una columna de mes abre ese mes del año visible en la vista mensual.
$('yearChart').onclick = (e) => {
  const chip = e.target.closest('button[data-year]');
  if (chip) {
    toggleYear(Number(chip.dataset.year));
    return;
  }
  const column = e.target.closest('button[data-month]');
  if (!column) return;
  state.view = 'month';
  state.cur = new Date(state.cur.getFullYear(), Number(column.dataset.month), 1);
  listenToPeriod();
};
document.querySelectorAll('.seg button').forEach((btn) => {
  btn.onclick = () => {
    if (state.view === btn.dataset.view) return;
    state.view = btn.dataset.view;
    listenToPeriod();
  };
});

// ---------- Tema claro/oscuro (preferencia guardada en el dispositivo) ----------

$('themeBtn').onclick = () => {
  const root = document.documentElement;
  const isDark = root.dataset.theme === 'dark'
    || (!root.dataset.theme && matchMedia('(prefers-color-scheme: dark)').matches);
  root.dataset.theme = isDark ? 'light' : 'dark';
  try { localStorage.setItem('misgastos_theme', root.dataset.theme); } catch { /* sin almacenamiento */ }
};

// ---------- Añadir / editar / borrar ----------

/** Hoja del gasto: sin gasto, uno nuevo; con un gasto, editarlo. */
const openGastoSheet = (gasto = null) => ui.openSheet(gasto, currentCategories(), ui.canAddCategory(state));

// "+ Añadir" despliega dos botones: Gasto (lo de siempre) y Categoría (abre "Nueva categoría").
$('addBtn').onclick = () => ui.setFabOpen(!ui.isFabOpen());
$('fabScrim').onclick = () => ui.setFabOpen(false);
$('addGastoBtn').onclick = () => {
  ui.setFabOpen(false);
  openGastoSheet();
};
$('addCategoryBtn').onclick = () => {
  ui.setFabOpen(false);
  openCategoryEditor(null, false);
};
document.addEventListener('keydown', (e) => {
  if (e.key !== 'Escape') return;
  if (ui.isFabOpen()) {
    ui.setFabOpen(false);
    $('addBtn').focus();
  } else if (ui.isMoveSheetOpen()) {
    ui.closeMoveSheet(); // primero se cierra la hoja; otro Esc ya sale del modo
    $('selMove').focus();
  } else if (state.selectMode) {
    exitSelection();
    render();
    $('movsTitle').focus();
  }
});

$('cancelBtn').onclick = ui.closeSheet;
$('sheetBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeSheet(); };

// "➕ Nueva" en el selector de categoría: vuelve a la que había y abre "Nueva categoría" encima.
$('fCat').onchange = () => {
  if ($('fCat').value !== ui.NEW_CATEGORY_OPTION) {
    ui.rememberCategorySelect();
    return;
  }
  ui.revertCategorySelect();
  openCategoryEditor(null, true);
};

$('saveBtn').onclick = () => {
  const result = ui.readSheet();
  if (!result) return;
  const { id, gasto } = result;
  const write = id ? updateGasto(state.user.uid, id, gasto) : createGasto(state.user.uid, gasto);
  write.catch(reportError('El servidor rechazó el gasto. No se ha guardado.'));
  ui.closeSheet();
  goToPeriodOf(parseIsoDate(gasto.date)); // como el prototipo: salta al periodo del gasto
};

/**
 * Borra sin preguntar y ofrece "Deshacer" unos segundos. Se guarda una copia del gasto: un
 * borrado nuevo la sustituye (solo se deshace el último) y se olvida al irse el aviso.
 */
function deleteNow(id) {
  const gasto = state.gastos.find((g) => g.id === id);
  if (!gasto) return;
  state.lastDeleted = gasto;
  deleteGasto(state.user.uid, id).catch(reportError('No se pudo borrar el gasto'));
  // Al caducar, olvida SOLO este gasto: si caduca porque se ha borrado otro, la copia ya es la
  // del nuevo y no se toca.
  ui.undoToast('Gasto borrado', undoDelete, () => {
    if (state.lastDeleted === gasto) state.lastDeleted = null;
  });
}

/** Vuelve a crear el último borrado. Lo olvida antes de nada: un segundo toque no hace nada. */
function undoDelete() {
  const gasto = state.lastDeleted;
  if (!gasto) return;
  state.lastDeleted = null;
  restoreGasto(state.user.uid, gasto).catch(reportError('No se pudo recuperar el gasto'));
}

$('deleteBtn').onclick = () => {
  deleteNow(ui.editingGastoId());
  ui.closeSheet();
};

/** En el modo selección: marca o desmarca la fila `id` y le devuelve el foco tras repintar. */
function toggleRow(id) {
  setSelection(toggleSelection(state.selection, id));
  render();
  ui.focusRow(id);
}

// Delegación: un único listener en la lista en vez de uno por fila.
$('movs').onclick = (e) => {
  const row = e.target.closest('.mov');
  // En el modo selección, tocar una fila la marca o desmarca: nunca abre la hoja ni borra.
  if (state.selectMode) {
    if (row) toggleRow(row.dataset.id);
    return;
  }
  const del = e.target.closest('.del');
  if (del) { deleteNow(del.dataset.id); return; }
  if (row) openGastoSheet(state.gastos.find((g) => g.id === row.dataset.id));
};
$('movs').onkeydown = (e) => {
  // Solo con el foco en la fila: Enter sobre su × es borrar (lo hace el click), no editar.
  const row = e.target.closest('.mov');
  if (!row || e.target !== row) return;
  if (state.selectMode && (e.key === 'Enter' || e.key === ' ')) {
    e.preventDefault(); // Espacio no debe hacer scroll
    toggleRow(row.dataset.id);
  } else if (e.key === 'Enter') {
    openGastoSheet(state.gastos.find((g) => g.id === row.dataset.id));
  }
};

// ---------- Modo selección: Seleccionar, Todo, Mover a…, Borrar ----------

$('selectBtn').onclick = () => {
  state.selectMode = true;
  state.selection = new Set();
  ui.setFabOpen(false);
  render();
  $('movs').querySelector('.mov')?.focus();
};
$('selExit').onclick = () => {
  exitSelection();
  render();
  $('movsTitle').focus();
};
$('selAll').onclick = () => {
  setSelection(selectAllOrNone(state.selection, visibleIds()));
  render();
  if (!state.selectMode) $('movsTitle').focus();
};
$('selMove').onclick = () => {
  if (state.selection.size) ui.openMoveSheet(state.selection.size, currentCategories());
};
$('moveCancelBtn').onclick = ui.closeMoveSheet;
$('moveBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeMoveSheet(); };

/** Los gastos marcados, en el orden de la lista. */
const selectedGastos = () => state.gastos.filter((g) => state.selection.has(g.id));

/**
 * Mueve todos los marcados a `categoryId` en batches y sale del modo. Para deshacer se guarda la
 * categoría que tenía CADA uno (pueden venir de varias). Sin esperar al servidor.
 */
$('moveList').onclick = (e) => {
  const button = e.target.closest('button[data-id]');
  if (!button) return;
  const categoryId = button.dataset.id;
  const chosen = selectedGastos();
  if (!chosen.length) return;
  const name = resolveCategory(categoryId, currentCategories()).name;
  const moved = new Map(chosen.map((g) => [g.id, g.category]));
  setGastoCategories(state.user.uid, new Map(chosen.map((g) => [g.id, categoryId])))
    .catch(reportError('No se pudieron mover los gastos'));
  exitSelection();
  render();
  state.lastMoved = moved;
  const n = chosen.length;
  ui.undoToast(n === 1 ? `1 gasto movido a ${name}` : `${n} gastos movidos a ${name}`, undoMove, () => {
    if (state.lastMoved === moved) state.lastMoved = null;
  });
  $('movsTitle').focus();
};

/** Deshacer mover: cada gasto vuelve a SU categoría anterior. Un segundo toque no hace nada. */
function undoMove() {
  const moved = state.lastMoved;
  if (!moved) return;
  state.lastMoved = null;
  setGastoCategories(state.user.uid, moved).catch(reportError('No se pudieron mover los gastos'));
}

/** Borra todos los marcados en batches, sin preguntar, y ofrece Deshacer. */
$('selDelete').onclick = () => {
  const chosen = selectedGastos();
  if (!chosen.length) return;
  deleteGastos(state.user.uid, chosen.map((g) => g.id)).catch(reportError('No se pudieron borrar los gastos'));
  exitSelection();
  render();
  state.lastDeletedMany = chosen;
  ui.undoToast(chosen.length === 1 ? 'Gasto borrado' : `${chosen.length} gastos borrados`, undoDeleteMany, () => {
    if (state.lastDeletedMany === chosen) state.lastDeletedMany = null;
  });
  $('movsTitle').focus();
};

/** Deshacer borrar varios: los recrea con su id y su fecha. Un segundo toque no hace nada. */
function undoDeleteMany() {
  const gastos = state.lastDeletedMany;
  if (!gastos) return;
  state.lastDeletedMany = null;
  restoreGastos(state.user.uid, gastos).catch(reportError('No se pudieron recuperar los gastos'));
}

// ---------- Filtro por categoría ----------

// Un chip de "Por categoría" filtra la lista por su categoría; el mismo chip otra vez lo quita.
// El filtro sigue al cambiar de periodo o de vista (no se toca en listenToPeriod).
// render() rehace los chips con innerHTML: el botón enfocado desaparece y el foco caería a <body>
// (el siguiente Tab volvería al principio de la página). Por eso, tras pintar, se devuelve el
// foco al chip equivalente; si ya no existe, al título "Movimientos".
const focusCategoryChip = (id) => {
  ($('cats').querySelector(`button[data-cat="${id}"]`) ?? $('movsTitle')).focus();
};

$('cats').onclick = (e) => {
  const chip = e.target.closest('button[data-cat]');
  if (!chip) return;
  const id = chip.dataset.cat;
  state.categoryFilter = state.categoryFilter === id ? null : id;
  render();
  focusCategoryChip(id);
};
$('filterClear').onclick = () => {
  const id = state.categoryFilter;
  state.categoryFilter = null;
  render(); // la ✕ se oculta con el foco dentro: también hay que llevarlo a otro sitio
  focusCategoryChip(id);
};

// ---------- Categorías propias ----------

/**
 * Abre la hoja de categoría: `category` para editarla o null para una nueva (si aún caben).
 * `forGasto`: abierta con "➕ Nueva" desde la hoja del gasto.
 */
function openCategoryEditor(category, forGasto) {
  if (!category && !ui.canAddCategory(state)) {
    // Sin cargar aún, nada; con 20 ya, se dice por qué no se abre (el botón no se queda callado).
    if (state.categories.status !== 'loading') ui.toast('Máximo 20 categorías');
    return;
  }
  categoryEditor = { category, forGasto };
  ui.openCategoryEditor(category, defaultCategoryColor(state.categories.custom));
}

function closeCategoryEditor() {
  categoryEditor = null;
  ui.closeCategoryEditor();
}

// Menú ⋯ → Categorías: la hoja con la lista (sustituye a la del menú).
$('catsMenuBtn').onclick = () => {
  ui.closeMenu();
  ui.openCategoriesSheet(currentCategories(), ui.canAddCategory(state));
};
$('catsCloseBtn').onclick = ui.closeCategoriesSheet;
$('catsBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeCategoriesSheet(); };
$('catNewBtn').onclick = () => openCategoryEditor(null, false);
$('catsCustom').onclick = (e) => {
  const button = e.target.closest('button[data-id]');
  const category = button && state.categories.custom.find((c) => c.id === button.dataset.id);
  if (category) openCategoryEditor(category, false);
};

$('cCancelBtn').onclick = closeCategoryEditor;
$('catEditBg').onclick = (e) => { if (e.target === e.currentTarget) closeCategoryEditor(); };
$('cName').oninput = () => ui.showCategoryNameError(null);

/**
 * Guarda sin esperar al servidor (como los gastos). El id de una nueva se conoce ya, sin
 * conexión: así puede quedar elegida en el gasto que se estaba apuntando.
 */
$('cSaveBtn').onclick = () => {
  if (!categoryEditor) return;
  const { category, forGasto } = categoryEditor;
  const { name, icon, color } = ui.readCategoryEditor();
  const error = validateCategoryName(name, currentCategories(), category?.id ?? null);
  if (error) {
    ui.showCategoryNameError(error);
    return;
  }
  const data = { name: name.trim(), icon, color };
  const id = category?.id ?? newCategoryId(state.user.uid);
  const write = category
    ? updateCategory(state.user.uid, id, data)
    : createCategory(state.user.uid, id, data);
  write.catch(reportError('No se pudo guardar la categoría'));
  closeCategoryEditor();
  if (forGasto) ui.pickSheetCategory({ id, ...data });
};

/** Borra sin preguntar y ofrece "Deshacer". Sus gastos no se tocan (se verán como "Otros"). */
$('cDeleteBtn').onclick = () => {
  const category = categoryEditor?.category;
  if (!category) return;
  closeCategoryEditor();
  state.lastDeletedCategory = category;
  deleteCategory(state.user.uid, category.id).catch(reportError('No se pudo borrar la categoría'));
  // Si caduca por tiempo o por otro aviso, se olvida solo ESTA (como con los gastos).
  ui.undoToast('Categoría borrada', undoDeleteCategory, () => {
    if (state.lastDeletedCategory === category) state.lastDeletedCategory = null;
  });
};

/** Vuelve a crear la última borrada con su id y su fecha. Un segundo toque no hace nada. */
function undoDeleteCategory() {
  const category = state.lastDeletedCategory;
  if (!category) return;
  state.lastDeletedCategory = null;
  restoreCategory(state.user.uid, category).catch(reportError('No se pudo recuperar la categoría'));
}

// ---------- Presupuesto mensual ----------

// Todo el bloque abre la hoja (delegación: su contenido se repinta). Con teclado, su botón.
$('budget').onclick = () => {
  ui.openBudgetSheet(state.budget.status === 'ok' ? state.budget.cents : null);
};
$('bCancelBtn').onclick = ui.closeBudgetSheet;
$('budgetBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeBudgetSheet(); };

// Como los gastos: no se espera al servidor (sin conexión se cierra igual); si lo rechaza, aviso.
$('bSaveBtn').onclick = () => {
  const cents = ui.readBudgetSheet();
  if (cents === null) return; // importe no válido: la hoja sigue abierta con el campo en rojo
  saveBudget(state.user.uid, cents).catch(reportError('No se pudo guardar el presupuesto'));
  ui.closeBudgetSheet();
};
$('bClearBtn').onclick = () => {
  clearBudget(state.user.uid).catch(reportError('No se pudo quitar el presupuesto'));
  ui.closeBudgetSheet();
};

// ---------- Menú: exportar / importar ----------

$('menuBtn').onclick = () => {
  ui.openMenu(state.user.email);
  ui.setDataBox('Cargando…');
  exportData(state.user.uid)
    .then((gastos) => ui.setDataBox(JSON.stringify(gastos, null, 2)))
    .catch((error) => {
      ui.setDataBox('');
      reportError('No se pudieron exportar los datos')(error);
    });
};
$('closeMenuBtn').onclick = ui.closeMenu;
$('menuBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeMenu(); };

$('copyBtn').onclick = async () => {
  try {
    await navigator.clipboard.writeText(ui.getDataBox());
    ui.flashButton('copyBtn', '¡Copiado!', 1200);
  } catch {
    $('dataBox').select();
  }
};

$('loadBtn').onclick = () => {
  // Hacen falta las categorías que ya hay para decidir qué se crea y qué se junta.
  if (state.categories.status === 'loading') { ui.flashButton('loadBtn', 'Cargando…'); return; }
  let parsed;
  try { parsed = JSON.parse(ui.getDataBox()); } catch { parsed = null; }
  const plan = planImport(parsed, state.categories.custom);
  if (!plan) { ui.flashButton('loadBtn', 'JSON no válido'); return; }
  if (!plan.gastos.length && !plan.categories.length) { ui.flashButton('loadBtn', 'Nada que importar'); return; }

  importData(state.user.uid, plan).catch(reportError('Error al importar en Firestore'));
  ui.closeMenu();
  const cats = plan.categories.length;
  ui.toast(`Importados ${plan.gastos.length} gastos`
    + `${cats ? ` y ${cats} categoría${cats > 1 ? 's' : ''}` : ''}`
    + `${plan.skippedGastos ? ` · ${plan.skippedGastos} descartados por no ser válidos` : ''}`);
};

// ---------- PWA ----------

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('./sw.js').catch((error) => console.error('SW', error));
}

// Orquestador: estado de la app + conexión entre la UI y los datos.
import { signInWithGoogle, signOutUser, watchAuth } from './auth.js';
import {
  createGasto, deleteGasto, exportGastos, importGastos, updateGasto, watchGastos,
} from './db.js';
import {
  normalizeImported, parseIsoDate, periodRange, periodTransition, shiftDate,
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
};

const render = () => ui.render(state);

const reportError = (message) => (error) => {
  console.error(error);
  ui.toast(message);
};

// ---------- Sesión ----------

watchAuth((user) => {
  stopListening();
  state.user = user;
  state.shownPeriod = null; // al entrar, el primer periodo aparece sin animación
  ui.showScreen(user ? 'in' : 'out');
  if (user) listenToPeriod();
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
}

function listenToPeriod() {
  stopListening();
  state.gastos = [];
  state.loading = true;
  state.loadFailed = false;
  state.previousGastos = null;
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

// Gráfico anual: pulsar una barra abre ese mes del año visible en la vista mensual.
$('yearChart').onclick = (e) => {
  const bar = e.target.closest('button[data-month]');
  if (!bar) return;
  state.view = 'month';
  state.cur = new Date(state.cur.getFullYear(), Number(bar.dataset.month), 1);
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

$('addBtn').onclick = () => ui.openSheet();
$('cancelBtn').onclick = ui.closeSheet;
$('sheetBg').onclick = (e) => { if (e.target === e.currentTarget) ui.closeSheet(); };

$('saveBtn').onclick = () => {
  const result = ui.readSheet();
  if (!result) return;
  const { id, gasto } = result;
  const write = id ? updateGasto(state.user.uid, id, gasto) : createGasto(state.user.uid, gasto);
  write.catch(reportError('El servidor rechazó el gasto. No se ha guardado.'));
  ui.closeSheet();
  goToPeriodOf(parseIsoDate(gasto.date)); // como el prototipo: salta al periodo del gasto
};

function confirmAndDelete(id) {
  const gasto = state.gastos.find((g) => g.id === id);
  if (!gasto || !confirm(`¿Borrar «${gasto.concept}»?`)) return false;
  deleteGasto(state.user.uid, id).catch(reportError('No se pudo borrar el gasto'));
  return true;
}

$('deleteBtn').onclick = () => {
  if (confirmAndDelete(ui.editingGastoId())) ui.closeSheet();
};

// Delegación: un único listener en la lista en vez de uno por fila.
$('movs').onclick = (e) => {
  const del = e.target.closest('.del');
  if (del) { confirmAndDelete(del.dataset.id); return; }
  const row = e.target.closest('.mov');
  if (row) ui.openSheet(state.gastos.find((g) => g.id === row.dataset.id));
};
$('movs').onkeydown = (e) => {
  const row = e.target.closest('.mov');
  if (row && e.key === 'Enter') ui.openSheet(state.gastos.find((g) => g.id === row.dataset.id));
};

// ---------- Menú: exportar / importar ----------

$('menuBtn').onclick = () => {
  ui.openMenu(state.user.email);
  ui.setDataBox('Cargando…');
  exportGastos(state.user.uid)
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
  let parsed;
  try { parsed = JSON.parse(ui.getDataBox()); } catch { parsed = null; }
  const list = Array.isArray(parsed) ? parsed : null;
  if (!list) { ui.flashButton('loadBtn', 'JSON no válido'); return; }

  const items = list.map(normalizeImported).filter(Boolean);
  if (!items.length) { ui.flashButton('loadBtn', 'Nada que importar'); return; }

  importGastos(state.user.uid, items).catch(reportError('Error al importar en Firestore'));
  const skipped = list.length - items.length;
  ui.closeMenu();
  ui.toast(`Importados ${items.length} gastos${skipped ? ` · ${skipped} descartados por no ser válidos` : ''}`);
};

// ---------- PWA ----------

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('./sw.js').catch((error) => console.error('SW', error));
}

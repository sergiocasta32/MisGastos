// Acceso a datos: users/{uid}/gastos, users/{uid}/categories y users/{uid}/settings/budget. Es el "repositorio" de la web.
//
// Ojo con las escrituras: con la caché offline, setDoc/updateDoc/deleteDoc/commit
// aplican el cambio en local al instante (onSnapshot lo ve ya), pero su promesa
// solo se resuelve cuando el SERVIDOR lo confirma. Sin conexión no se resuelve
// hasta volver a tenerla. Por eso la UI no espera a estas promesas: solo las usa
// para avisar si el servidor rechaza la escritura.
import {
  collection, db, deleteDoc, doc, getDocs, limit, onSnapshot, orderBy, query,
  serverTimestamp, setDoc, Timestamp, updateDoc, where, writeBatch,
} from './firebase.js';
import { budgetFromData, categoryFromData } from './model.js';

const gastosRef = (uid) => collection(db, 'users', uid, 'gastos');
const budgetRef = (uid) => doc(db, 'users', uid, 'settings', 'budget');

function toGasto(snapshot) {
  // 'estimate': mientras el serverTimestamp está pendiente, usa la hora local.
  const data = snapshot.data({ serverTimestamps: 'estimate' });
  return {
    id: snapshot.id,
    concept: data.concept,
    amountCents: data.amountCents,
    category: data.category,
    date: data.date,
    createdMs: data.createdAt?.toMillis() ?? Date.now(),
    pending: snapshot.metadata.hasPendingWrites,
  };
}

/**
 * Escucha en tiempo real los gastos con date en [start, end).
 * Devuelve la función para dejar de escuchar (hay que llamarla al cambiar de periodo).
 */
export function watchGastos(uid, { start, end }, onData, onError) {
  const q = query(gastosRef(uid), where('date', '>=', start), where('date', '<', end));
  return onSnapshot(
    q,
    { includeMetadataChanges: true }, // para enterarnos de cuándo se sincroniza lo pendiente
    (snap) => onData(snap.docs.map(toGasto)),
    onError,
  );
}

/**
 * Fecha ('YYYY-MM-DD') del gasto más antiguo, en tiempo real; null si no hay ninguno.
 * Ordena por date y se queda con el primero: una lectura, con el índice automático de un campo.
 * Sirve para saber desde qué año ofrecer la comparación del gráfico anual.
 */
export function watchOldestDate(uid, onData, onError) {
  const q = query(gastosRef(uid), orderBy('date'), limit(1));
  return onSnapshot(q, (snap) => onData(snap.docs[0]?.data().date ?? null), onError);
}

export function createGasto(uid, gasto) {
  return setDoc(doc(gastosRef(uid)), {
    ...gasto,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
}

export function updateGasto(uid, id, gasto) {
  return updateDoc(doc(gastosRef(uid), id), { ...gasto, updatedAt: serverTimestamp() });
}

export function deleteGasto(uid, id) {
  return deleteDoc(doc(gastosRef(uid), id));
}

/**
 * Deshacer: vuelve a crear un gasto borrado con su MISMO id y su fecha de creación original,
 * para que vuelva exactamente a su sitio en la lista (si no se conocía, la del servidor).
 * `gasto` es uno de los de watchGastos. Para las reglas es un "create" normal.
 */
export function restoreGasto(uid, gasto) {
  return setDoc(doc(gastosRef(uid), gasto.id), restoredGastoData(gasto));
}

/** Campos para volver a crear `gasto` tal cual estaba (si no se conocía su creación, la del servidor). */
function restoredGastoData({
  concept, amountCents, category, date, createdMs,
}) {
  return {
    concept,
    amountCents,
    category,
    date,
    createdAt: createdMs > 0 ? Timestamp.fromMillis(createdMs) : serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

// ---------- Varios gastos a la vez (modo selección), con batches ----------

/** Cambia la categoría de varios gastos: `changes` es un Map id del gasto → id de categoría. */
export function setGastoCategories(uid, changes) {
  return commitInBatches([...changes].map(([id, category]) => (batch) => batch.update(
    doc(gastosRef(uid), id),
    { category, updatedAt: serverTimestamp() },
  )));
}

export function deleteGastos(uid, ids) {
  return commitInBatches(ids.map((id) => (batch) => batch.delete(doc(gastosRef(uid), id))));
}

/** Deshacer un borrado múltiple: los recrea con su id y su fecha de creación. */
export function restoreGastos(uid, gastos) {
  return commitInBatches(gastos.map((g) => (batch) => batch.set(doc(gastosRef(uid), g.id), restoredGastoData(g))));
}

// ---------- Presupuesto mensual: users/{uid}/settings/budget (uno por usuario) ----------

/**
 * Presupuesto en céntimos en tiempo real: onData recibe un número, o null si no hay presupuesto
 * (o el documento no es válido). Devuelve la función para dejar de escuchar.
 */
export function watchBudget(uid, onData, onError) {
  // data() es undefined si el documento no existe: budgetFromData lo convierte en null.
  return onSnapshot(budgetRef(uid), (snap) => onData(budgetFromData(snap.data())), onError);
}

/** Crea o sustituye el documento entero (solo quedan monthlyCents y updatedAt). */
export function saveBudget(uid, monthlyCents) {
  return setDoc(budgetRef(uid), { monthlyCents, updatedAt: serverTimestamp() });
}

/** Quitar el presupuesto = borrar el documento. */
export function clearBudget(uid) {
  return deleteDoc(budgetRef(uid));
}

// ---------- Categorías propias: users/{uid}/categories/{id} (las fijas viven en model.js) ----------

const categoriesRef = (uid) => collection(db, 'users', uid, 'categories');

/**
 * Categorías propias en tiempo real: onData recibe la lista de las válidas (categoryFromData
 * descarta las que no lo son). Devuelve la función para dejar de escuchar.
 */
export function watchCategories(uid, onData, onError) {
  return onSnapshot(
    categoriesRef(uid),
    (snap) => onData(snap.docs
      .map((d) => {
        // 'estimate': una recién creada aún no tiene la hora del servidor; usa la local.
        const data = d.data({ serverTimestamps: 'estimate' });
        return categoryFromData(d.id, data, data.createdAt?.toMillis() ?? Date.now());
      })
      .filter(Boolean)),
    onError,
  );
}

/**
 * Id para una categoría nueva, sin escribir nada (doc() sin id genera uno de 20 caracteres, como
 * exigen las reglas). Así se conoce al momento, también sin conexión.
 */
export const newCategoryId = (uid) => doc(categoriesRef(uid)).id;

/** `data` = { name, icon, color }. */
export function createCategory(uid, id, data) {
  return setDoc(doc(categoriesRef(uid), id), {
    ...data,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
}

/** Cambia nombre, icono y color; createdAt (su orden) no se toca. */
export function updateCategory(uid, id, data) {
  return updateDoc(doc(categoriesRef(uid), id), { ...data, updatedAt: serverTimestamp() });
}

/** Borra la categoría; sus gastos no se tocan (se verán como "Otros"). */
export function deleteCategory(uid, id) {
  return deleteDoc(doc(categoriesRef(uid), id));
}

/** Deshacer: la vuelve a crear con su MISMO id y su fecha de creación (vuelve a su sitio). */
export function restoreCategory(uid, category) {
  const {
    id, name, icon, color, createdMs,
  } = category;
  return setDoc(doc(categoriesRef(uid), id), {
    name,
    icon,
    color,
    createdAt: createdMs > 0 ? Timestamp.fromMillis(createdMs) : serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
}

/**
 * Copia de seguridad: { categories, gastos } en el formato del modelo. Las categorías propias,
 * por orden de creación y con createdMs (al importarlas conservan su sitio); los gastos, por fecha.
 */
export async function exportData(uid) {
  const [categoriesSnap, gastosSnap] = await Promise.all([
    getDocs(categoriesRef(uid)),
    getDocs(gastosRef(uid)),
  ]);
  const categories = categoriesSnap.docs
    .map((d) => {
      const {
        name, icon, color, createdAt,
      } = d.data();
      return {
        id: d.id, name, icon, color, createdMs: createdAt?.toMillis() ?? null,
      };
    })
    .sort((a, b) => (a.createdMs ?? 0) - (b.createdMs ?? 0));
  const gastos = gastosSnap.docs
    .map((d) => {
      const { concept, amountCents, category, date } = d.data();
      return { id: d.id, concept, amountCents, category, date };
    })
    .sort((a, b) => a.date.localeCompare(b.date));
  return { categories, gastos };
}

const BATCH_LIMIT = 500; // máximo de operaciones por batch en Firestore

/**
 * Aplica `ops` en batches de BATCH_LIMIT: cada op recibe el batch y le añade su escritura. Cada
 * batch se aplica entero o nada. Como las demás escrituras, la caché local lo ve al momento; la
 * promesa solo dice si el servidor lo aceptó.
 */
function commitInBatches(ops) {
  const commits = [];
  for (let i = 0; i < ops.length; i += BATCH_LIMIT) {
    const batch = writeBatch(db);
    ops.slice(i, i + BATCH_LIMIT).forEach((op) => op(batch));
    commits.push(batch.commit());
  }
  return Promise.all(commits);
}

/**
 * Escribe una copia ya preparada por planImport ({ categories, gastos }) con batches. Primero las
 * categorías (con su id y su fecha de creación) y después los gastos.
 * Gasto con id → set sobre ese documento (reimportar no duplica). Sin id → documento nuevo.
 */
export function importData(uid, { categories, gastos }) {
  const writes = [
    ...categories.map(({ id, data, createdMs }) => [doc(categoriesRef(uid), id), {
      ...data,
      createdAt: createdMs > 0 ? Timestamp.fromMillis(createdMs) : serverTimestamp(),
      updatedAt: serverTimestamp(),
    }]),
    ...gastos.map(({ id, data }) => [id ? doc(gastosRef(uid), id) : doc(gastosRef(uid)), {
      ...data, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    }]),
  ];
  return commitInBatches(writes.map(([ref, data]) => (batch) => batch.set(ref, data)));
}

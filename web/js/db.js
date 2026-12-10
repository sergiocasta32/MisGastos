// Acceso a datos: users/{uid}/gastos y users/{uid}/settings/budget. Es el "repositorio" de la web.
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
import { budgetFromData } from './model.js';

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
  const {
    id, concept, amountCents, category, date, createdMs,
  } = gasto;
  return setDoc(doc(gastosRef(uid), id), {
    concept,
    amountCents,
    category,
    date,
    createdAt: createdMs > 0 ? Timestamp.fromMillis(createdMs) : serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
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

/** Todos los gastos del usuario, en el formato del modelo (sin timestamps). */
export async function exportGastos(uid) {
  const snap = await getDocs(gastosRef(uid));
  return snap.docs
    .map((d) => {
      const { concept, amountCents, category, date } = d.data();
      return { id: d.id, concept, amountCents, category, date };
    })
    .sort((a, b) => a.date.localeCompare(b.date));
}

const BATCH_LIMIT = 500; // máximo de operaciones por batch en Firestore

/**
 * Escribe gastos ya normalizados ({ id, data }) con batches.
 * Con id → set sobre ese documento (reimportar no duplica). Sin id → documento nuevo.
 */
export function importGastos(uid, items) {
  const commits = [];
  for (let i = 0; i < items.length; i += BATCH_LIMIT) {
    const batch = writeBatch(db);
    for (const { id, data } of items.slice(i, i + BATCH_LIMIT)) {
      const ref = id ? doc(gastosRef(uid), id) : doc(gastosRef(uid));
      batch.set(ref, { ...data, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
    }
    commits.push(batch.commit());
  }
  return Promise.all(commits);
}

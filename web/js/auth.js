// Autenticación: solo Google, con popup.
import { auth, GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signOut } from './firebase.js';

const provider = new GoogleAuthProvider();
provider.setCustomParameters({ prompt: 'select_account' });

/** Llama a `callback(user | null)` al arrancar y cada vez que cambia la sesión. */
export const watchAuth = (callback) => onAuthStateChanged(auth, callback);

export const signInWithGoogle = () => signInWithPopup(auth, provider);

export const signOutUser = () => signOut(auth);

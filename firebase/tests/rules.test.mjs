// Pruebas de firestore.rules. Reproducen las mismas escrituras que hace la app Android.
// Ejecutar:  npm test   (levanta el emulador de Firestore, requiere Java)
import { test, before, beforeEach, after } from "node:test";
import { readFileSync } from "node:fs";
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} from "@firebase/rules-unit-testing";
import {
  doc, collection, getDoc, getDocs, query, where, orderBy, writeBatch, runTransaction,
  serverTimestamp, increment, updateDoc, setDoc, Timestamp,
} from "firebase/firestore";

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-unipark",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
});
after(async () => env?.cleanup());
beforeEach(async () => env.clearFirestore());

const ctx = (uid, verified = true) =>
  env.authenticatedContext(uid, { email: `${uid}@test.co`, email_verified: verified }).firestore();

const CAR = { placa: "ABC123", modelo: "Renault Logan", tipo: "AUTOMOVIL", color: "Gris" };

function profile(uid, overrides = {}) {
  return {
    nombre: "Ana Pérez", cedula: "1144000001", email: `${uid}@test.co`, rol: "ESTUDIANTE",
    facultad: "Facultad de Ingeniería", vehiculo: CAR, dentro: false, parkingActualId: null,
    parkingActualNombre: null, activeQrTokenId: null, lastEventId: null, fcmTokens: [],
    createdAt: serverTimestamp(), ...overrides,
  };
}

// Igual que UserRepository.registerProfile
function register(db, uid, data) {
  const b = writeBatch(db);
  b.set(doc(db, "users", uid), data);
  b.set(doc(db, "cedulas", data.cedula), { uid });
  if (data.vehiculo) b.set(doc(db, "plates", data.vehiculo.placa), { uid });
  return b.commit();
}

// Datos sembrados sin reglas: un guardia, un admin y un parqueadero.
async function seedStaff() {
  await env.withSecurityRulesDisabled(async (c) => {
    const db = c.firestore();
    await setDoc(doc(db, "users", "guard"), { ...profile("guard"), nombre: "Carlos Guardia", rol: "GUARDIA", cedula: "900", vehiculo: null, createdAt: Timestamp.now() });
    await setDoc(doc(db, "users", "admin"), { ...profile("admin"), nombre: "Laura Admin", rol: "ADMIN", cedula: "901", vehiculo: null, createdAt: Timestamp.now() });
    await setDoc(doc(db, "parkings", "p1"), { nombre: "Parqueadero Principal", capacidad: 2, ocupados: 0 });
  });
}

// Igual que QrRepository.issueToken
async function issueQr(db, uid, previous = null) {
  const tokenRef = doc(collection(db, "qrTokens"));
  const b = writeBatch(db);
  b.set(tokenRef, { uid, placa: CAR.placa, issuedAt: serverTimestamp(), used: false });
  b.update(doc(db, "users", uid), { activeQrTokenId: tokenRef.id, lastQrIssuedAt: serverTimestamp() });
  if (previous) b.delete(doc(db, "qrTokens", previous));
  await b.commit();
  return tokenRef.id;
}

// Igual que GuardRepository.validateQrToken (camino exitoso de ENTRADA)
function guardEnter(db, tokenId, uid, parkingId = "p1") {
  return runTransaction(db, async (tx) => {
    const parking = (await tx.get(doc(db, "parkings", parkingId))).data();
    const token = await tx.get(doc(db, "qrTokens", tokenId));
    const user = (await tx.get(doc(db, "users", uid))).data();
    if (!token.exists()) throw new Error("no token");
    const eventRef = doc(collection(db, "events"));
    tx.update(token.ref, { used: true, usedAt: serverTimestamp(), usedBy: "guard", parkingId });
    tx.update(doc(db, "parkings", parkingId), { ocupados: increment(1) });
    tx.update(doc(db, "users", uid), {
      dentro: true, parkingActualId: parkingId, parkingActualNombre: parking.nombre,
      activeQrTokenId: null, lastEventId: eventRef.id,
    });
    tx.set(eventRef, {
      placa: CAR.placa, uid, nombre: user.nombre, tipo: "ENTRADA", estado: "AUTORIZADO", metodo: "QR",
      motivo: null, guardUid: "guard", guardNombre: "Carlos Guardia", parkingId,
      parkingNombre: parking.nombre, tokenId, createdAt: serverTimestamp(),
    });
    tx.set(doc(collection(db, "users", uid, "notifications")), {
      titulo: "Código escaneado con éxito", mensaje: "Entrada autorizada", tokenId, read: false,
      createdAt: serverTimestamp(),
    });
  });
}

// ---------------------------------------------------------------------------

test("registro válido con vehículo, cédula y placa", async () => {
  await assertSucceeds(register(ctx("ana"), "ana", profile("ana")));
});

test("nadie puede registrarse como GUARDIA o ADMIN", async () => {
  await assertFails(register(ctx("ana"), "ana", profile("ana", { rol: "ADMIN" })));
  await assertFails(register(ctx("ana"), "ana", profile("ana", { rol: "GUARDIA" })));
});

test("no se puede registrar sin reservar la cédula, ni con campos extra o placa inválida", async () => {
  const db = ctx("ana");
  await assertFails(setDoc(doc(db, "users", "ana"), profile("ana", { vehiculo: null })));
  await assertFails(register(db, "ana", profile("ana", { dentro: true })));
  await assertFails(register(db, "ana", { ...profile("ana"), extra: 1 }));
  await assertFails(register(db, "ana", profile("ana", { vehiculo: { ...CAR, placa: "AB12" } })));
  await assertFails(register(db, "ana", profile("ana", { nombre: "<script>x</script> y" })));
});

test("placa y cédula son únicas entre cuentas", async () => {
  await register(ctx("ana"), "ana", profile("ana"));
  await assertFails(register(ctx("beto"), "beto", profile("beto", { cedula: "222222" })));
  await assertFails(register(ctx("beto"), "beto", profile("beto", { vehiculo: { ...CAR, placa: "XYZ987" } })));
  await assertSucceeds(register(ctx("beto"), "beto", profile("beto", { cedula: "222222", vehiculo: { ...CAR, placa: "XYZ987" } })));
});

test("el usuario no puede cambiarse el rol ni marcarse dentro", async () => {
  const db = ctx("ana");
  await register(db, "ana", profile("ana"));
  await assertFails(updateDoc(doc(db, "users", "ana"), { rol: "ADMIN" }));
  await assertFails(updateDoc(doc(db, "users", "ana"), { dentro: true }));
  await assertSucceeds(updateDoc(doc(db, "users", "ana"), { fcmTokens: ["tok1"] }));
});

// El correo verificado NO se exige a propósito (emailVerified() devuelve true en las reglas).
test("QR: limita la frecuencia", async () => {
  await register(ctx("ana"), "ana", profile("ana"));
  const t1 = await assertSucceeds(issueQr(ctx("ana"), "ana"));
  await assertFails(issueQr(ctx("ana"), "ana", t1)); // menos de 3 s después
});

test("QR: no se puede emitir a nombre de otro", async () => {
  await register(ctx("ana"), "ana", profile("ana"));
  await assertFails(issueQr(ctx("mallory"), "ana"));
});

test("guardia valida el QR: entrada, ocupación, evento y notificación", async () => {
  await seedStaff();
  await register(ctx("ana"), "ana", profile("ana"));
  const tokenId = await issueQr(ctx("ana"), "ana");
  const guard = ctx("guard");
  await assertSucceeds(guardEnter(guard, tokenId, "ana"));

  const p = await getDoc(doc(guard, "parkings", "p1"));
  if (p.data().ocupados !== 1) throw new Error("ocupación no actualizada");
  // El dueño ve su notificación y su evento.
  const ana = ctx("ana");
  await assertSucceeds(getDocs(collection(ana, "users", "ana", "notifications")));
  await assertSucceeds(getDocs(query(collection(ana, "events"), where("uid", "==", "ana"), orderBy("createdAt", "desc"))));
});

test("un QR usado no se puede volver a usar", async () => {
  await seedStaff();
  await register(ctx("ana"), "ana", profile("ana"));
  const tokenId = await issueQr(ctx("ana"), "ana");
  await guardEnter(ctx("guard"), tokenId, "ana");
  await assertFails(guardEnter(ctx("guard"), tokenId, "ana"));
});

test("un usuario normal no puede hacer de guardia", async () => {
  await seedStaff();
  await register(ctx("ana"), "ana", profile("ana"));
  await register(ctx("beto"), "beto", profile("beto", { cedula: "222222", vehiculo: { ...CAR, placa: "XYZ987" } }));
  const tokenId = await issueQr(ctx("ana"), "ana");
  await assertFails(guardEnter(ctx("beto"), tokenId, "ana"));
  await assertFails(updateDoc(doc(ctx("beto"), "parkings", "p1"), { ocupados: increment(1) }));
});

test("el guardia no puede mover usuarios sin evento de auditoría", async () => {
  await seedStaff();
  await register(ctx("ana"), "ana", profile("ana"));
  await assertFails(updateDoc(doc(ctx("guard"), "users", "ana"), {
    dentro: true, parkingActualId: "p1", parkingActualNombre: "X", activeQrTokenId: null, lastEventId: "inventado",
  }));
});

test("la ocupación no supera la capacidad", async () => {
  await seedStaff();
  const g = ctx("guard");
  await assertSucceeds(updateDoc(doc(g, "parkings", "p1"), { ocupados: increment(1) }));
  await assertSucceeds(updateDoc(doc(g, "parkings", "p1"), { ocupados: increment(1) }));
  await assertFails(updateDoc(doc(g, "parkings", "p1"), { ocupados: increment(1) }));
  await assertFails(updateDoc(doc(g, "parkings", "p1"), { ocupados: 0 })); // salto de -2
});

test("historial: un usuario solo ve sus eventos", async () => {
  await register(ctx("ana"), "ana", profile("ana"));
  await assertFails(getDocs(collection(ctx("ana"), "events")));
  await assertSucceeds(getDocs(collection(ctx("guard2"), "parkings")));
});

test("cambio de vehículo libera la placa anterior", async () => {
  const db = ctx("ana");
  await register(db, "ana", profile("ana"));
  const nuevo = { placa: "QWE45F", modelo: "Yamaha FZ", tipo: "MOTOCICLETA", color: "Negra" };
  const sinLiberar = writeBatch(db);
  sinLiberar.set(doc(db, "plates", nuevo.placa), { uid: "ana" });
  sinLiberar.update(doc(db, "users", "ana"), { vehiculo: nuevo, activeQrTokenId: null });
  await assertFails(sinLiberar.commit());

  const b = writeBatch(db);
  b.set(doc(db, "plates", nuevo.placa), { uid: "ana" });
  b.delete(doc(db, "plates", CAR.placa));
  b.update(doc(db, "users", "ana"), { vehiculo: nuevo, activeQrTokenId: null });
  await assertSucceeds(b.commit());
});

test("admin: crea parqueaderos y cambia roles ajenos, no el propio", async () => {
  await seedStaff();
  await register(ctx("ana"), "ana", profile("ana"));
  const a = ctx("admin");
  await assertSucceeds(setDoc(doc(collection(a, "parkings")), { nombre: "Parqueadero Norte", capacidad: 80, ocupados: 0 }));
  await assertSucceeds(updateDoc(doc(a, "users", "ana"), { rol: "GUARDIA" }));
  await assertFails(updateDoc(doc(a, "users", "admin"), { rol: "ESTUDIANTE" }));
  await assertFails(setDoc(doc(collection(ctx("guard"), "parkings")), { nombre: "Otro", capacidad: 5, ocupados: 0 }));
});

test("evento con nombre de guardia falso se rechaza", async () => {
  await seedStaff();
  await assertFails(setDoc(doc(collection(ctx("guard"), "events")), {
    placa: "ABC123", uid: null, nombre: "Desconocido", tipo: "ENTRADA", estado: "DENEGADO", metodo: "PLACA",
    motivo: "x", guardUid: "guard", guardNombre: "Otro Nombre", parkingId: "p1", parkingNombre: "P",
    tokenId: null, createdAt: serverTimestamp(),
  }));
});

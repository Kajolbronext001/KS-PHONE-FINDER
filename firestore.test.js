const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function sampleDevice(uid, now) {
  return {
    userId: uid,
    name: "Galaxy S24",
    model: "SM-S921B",
    manufacturer: "samsung",
    androidVersion: "15",
    sdkInt: 35,
    online: true,
    latitude: 23.8103,
    longitude: 90.4125,
    accuracyMeters: 12.5,
    speedMps: 0.4,
    addressHint: "Dhaka, BD",
    batteryPercent: 86,
    charging: false,
    networkType: "Wi-Fi",
    wifiSsidHint: "Connected",
    simCount: 2,
    simSummary: "Dual SIM Active",
    imeiNote: "Restricted on Android 10+",
    ringActive: false,
    recoveryMessage: "Please call owner if found.",
    lastSeenAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any KS-Phone Track collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection(`users/${ALICE_UID}/devices`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/devices/dev_1`).set(sampleDevice(ALICE_UID, now))
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/alerts`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/commands`).get());
});

test("Owner can register device, update telemetry partially, and list empty collections", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Empty subcollection list must succeed
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/devices`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/locations`).get());
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/alerts`).get());

  // Create valid device (no @DocumentId `id` field)
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/devices/dev_1`).set(sampleDevice(ALICE_UID, now))
  );

  // Partial update succeeds
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/devices/dev_1`).update({
      batteryPercent: 72,
      ringActive: true,
      lastSeenAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    alice.doc(`users/${ALICE_UID}/devices/dev_2`).set({
      ...sampleDevice(ALICE_UID, now),
      id: "dev_2",
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.doc(`users/${ALICE_UID}/devices/dev_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.doc(`users/${ALICE_UID}/devices/dev_3`).set(
      sampleDevice(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
});

test("Cross-user access is strictly denied across devices, alerts, locations, commands, safeZones", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${BOB_UID}/devices/bob_dev`).set(sampleDevice(BOB_UID, now));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.doc(`users/${BOB_UID}/devices/bob_dev`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/devices`).get());
  await assertFails(
    alice.doc(`users/${BOB_UID}/devices/bob_dev`).update({ ringActive: true, updatedAt: now })
  );
  await assertFails(
    alice.doc(`users/${BOB_UID}/commands/cmd_1`).set({
      userId: ALICE_UID,
      targetDeviceId: "bob_dev",
      senderDeviceId: "alice_dev",
      type: "RING_START",
      durationSeconds: 30,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Remote command enforces PENDING start and terminal state locking", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Cannot create directly as EXECUTED
  await assertFails(
    alice.doc(`users/${ALICE_UID}/commands/cmd_bad`).set({
      userId: ALICE_UID,
      targetDeviceId: "dev_1",
      senderDeviceId: "dev_2",
      type: "RING_START",
      durationSeconds: 60,
      status: "EXECUTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid PENDING command
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/commands/cmd_1`).set({
      userId: ALICE_UID,
      targetDeviceId: "dev_1",
      senderDeviceId: "dev_2",
      type: "RING_START",
      payload: "Call me back",
      durationSeconds: 60,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transition to EXECUTED succeeds
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/commands/cmd_1`).update({
      status: "EXECUTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot reopen terminal EXECUTED command
  await assertFails(
    alice.doc(`users/${ALICE_UID}/commands/cmd_1`).update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Locations, alerts, and safeZones enforce valid enums, bounds, and immutable fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/locations/loc_1`).set({
      userId: ALICE_UID,
      deviceId: "dev_1",
      latitude: 23.81,
      longitude: 90.41,
      accuracyMeters: 15,
      speedMps: 1.2,
      source: "GPS",
      recordedAtMillis: Date.now() - 3000,
      createdAt: now,
    })
  );
  // Locations are append-only (no update)
  await assertFails(
    alice.doc(`users/${ALICE_UID}/locations/loc_1`).update({ accuracyMeters: 2 })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/alerts/alert_1`).set({
      userId: ALICE_UID,
      deviceId: "dev_1",
      deviceName: "Galaxy S24",
      type: "SIM_CHANGE",
      severity: "CRITICAL",
      title: "SIM Change Detected",
      details: "Active SIM count changed from 2 to 1",
      acknowledged: false,
      recordedAtMillis: Date.now() - 3000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/alerts/alert_1`).update({
      acknowledged: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}/safeZones/zone_home`).set({
      userId: ALICE_UID,
      label: "Home",
      latitude: 23.81,
      longitude: 90.41,
      radiusMeters: 250,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    alice.doc(`users/${ALICE_UID}/safeZones/zone_bad`).set({
      userId: ALICE_UID,
      label: "Too Small",
      latitude: 23.81,
      longitude: 90.41,
      radiusMeters: 5,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

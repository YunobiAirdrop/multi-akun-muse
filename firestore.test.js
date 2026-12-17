const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_usvault_123";
const BOB_UID = "bob_usvault_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAccountPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    slotNumber: 1,
    profileKey: "usvault_p_abc1234567890def",
    name: "Muse AI #1",
    platformTag: "Muse AI",
    usernameHint: "alice@gmail.com",
    accentColorHex: 0xff6366f1,
    lastUrl: "https://muse.ai",
    lastTitle: "Muse AI",
    pinned: false,
    desktopMode: false,
    usHubId: "ny",
    proxyAddress: "",
    hasActiveSession: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validVpnPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "US New York WG",
    usHubId: "ny",
    endpointHost: "198.51.100.10:51820",
    wireGuardConfig:
      "[Interface]\nPrivateKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=\nAddress = 10.0.0.2/32\n[Peer]\nPublicKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAE=\nEndpoint = 198.51.100.10:51820\nAllowedIPs = 0.0.0.0/0",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("usvault_p_abc1234567890def")
      .set(validAccountPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vpn_configs").get()
  );
  await assertFails(unauthDb.collection("unspecified_root").get());
});

test("Authenticated owner: valid account create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const accountsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("accounts");
  const docRef = accountsCol.doc("usvault_p_abc1234567890def");

  await assertSucceeds(docRef.set(validAccountPayload(ALICE_UID)));
  await assertSucceeds(accountsCol.get());
  await assertSucceeds(docRef.get());

  // Mirror Kotlin partial updates: pin toggle, navigation update, profile edit
  await assertSucceeds(
    docRef.update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    docRef.update({
      lastUrl: "https://muse.ai/app",
      lastTitle: "Muse AI Studio",
      hasActiveSession: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    docRef.update({
      name: "Muse US Main",
      usernameHint: "alice.us@gmail.com",
      usHubId: "la",
      proxyAddress: "198.51.100.20:8080",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobDb = context.firestore();
    await bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("accounts")
      .doc("usvault_p_bob1")
      .set(validAccountPayload(BOB_UID, { profileKey: "usvault_p_bob1" }));
    await bobDb
      .collection("users")
      .doc(BOB_UID)
      .collection("vpn_configs")
      .doc("vpn_bob_1")
      .set(validVpnPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobAccounts = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("accounts");
  const bobVpns = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("vpn_configs");

  await assertFails(bobAccounts.get());
  await assertFails(bobAccounts.doc("usvault_p_bob1").get());
  await assertFails(
    bobAccounts
      .doc("usvault_p_alice_spoof")
      .set(validAccountPayload(ALICE_UID))
  );
  await assertFails(
    bobAccounts
      .doc("usvault_p_bob1")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bobAccounts.doc("usvault_p_bob1").delete());

  await assertFails(bobVpns.get());
  await assertFails(bobVpns.doc("vpn_bob_1").get());
  await assertFails(bobVpns.doc("vpn_bob_1").delete());
});

test("Schema & invariant enforcement: rejects shadow fields, @DocumentId id key, non-US hub, out-of-range slot, future timestamp, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const accountsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("accounts");

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    accountsCol
      .doc("usvault_p_with_id")
      .set(validAccountPayload(ALICE_UID, { id: "usvault_p_with_id" }))
  );

  // Reject ghost field
  await assertFails(
    accountsCol
      .doc("usvault_p_ghost")
      .set(validAccountPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject non-US hub
  await assertFails(
    accountsCol
      .doc("usvault_p_nonus")
      .set(validAccountPayload(ALICE_UID, { usHubId: "uk" }))
  );

  // Reject slot > 5000 or < 1
  await assertFails(
    accountsCol
      .doc("usvault_p_slot_over")
      .set(validAccountPayload(ALICE_UID, { slotNumber: 5001 }))
  );
  await assertFails(
    accountsCol
      .doc("usvault_p_slot_zero")
      .set(validAccountPayload(ALICE_UID, { slotNumber: 0 }))
  );

  // Reject future timestamp
  await assertFails(
    accountsCol.doc("usvault_p_future").set(
      validAccountPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Valid doc for update immutability tests
  const docRef = accountsCol.doc("usvault_p_immutable_test");
  await assertSucceeds(docRef.set(validAccountPayload(ALICE_UID)));

  // Reject mutating createdAt
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating slotNumber
  await assertFails(
    docRef.update({
      slotNumber: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating userId
  await assertFails(
    docRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized name (> 120 chars)
  await assertFails(
    docRef.update({
      name: "A".repeat(121),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid VPN config create, list, update, delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const vpnCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vpn_configs");
  const vpnRef = vpnCol.doc("vpn_ny_1");

  await assertSucceeds(vpnRef.set(validVpnPayload(ALICE_UID)));
  await assertSucceeds(vpnCol.get());
  await assertSucceeds(
    vpnRef.update({
      name: "US Dallas WG",
      usHubId: "dal",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(vpnRef.delete());
});

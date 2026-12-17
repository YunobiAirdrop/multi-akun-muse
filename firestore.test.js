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
const ADMIN_UID = "admin_yunobi_001";
const ADMIN_EMAIL = "stokwebyakis@gmail.com";

const DEVICE_A_HASH = "a".repeat(64);
const DEVICE_B_HASH = "b".repeat(64);
const DEVICE_ADMIN_HASH = "c".repeat(64);
const SAMPLE_SALT = "0123456789abcdef0123456789abcdef";
const SAMPLE_HASH = "f".repeat(64);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function aliceDb() {
  return testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@gmail.com",
      email_verified: true,
    })
    .firestore();
}

function bobDb() {
  return testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@gmail.com",
      email_verified: true,
    })
    .firestore();
}

function verifiedAdminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function spoofedUnverifiedAdminDb() {
  return testEnv
    .authenticatedContext("spoof_uid_999", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
}

function validUserProfile(uid, username, email, deviceHash, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username,
    email,
    planTier: "FREE",
    deviceHash,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validDeviceLock(uid, username, deviceHash, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerUid: uid,
    deviceHash,
    ownerUsername: username,
    createdAt: now,
    ...overrides,
  };
}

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

function validOrderPayload(uid, username, email, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username,
    email,
    planTier: "PREMIUM",
    amountIdr: 50000,
    gatewayProvider: "Midtrans",
    referenceCode: "USV-10001",
    paymentNote: "Menunggu pembayaran Rp 50.000",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validStorePublicConfig(overrides = {}) {
  return {
    gatewayProvider: "Midtrans",
    clientKey: "Mid-client-public-demo",
    checkoutUrl: "https://checkout.example.com/usvault-50k",
    qrisOrBankInfo: "QRIS USVault / BCA 1234567890",
    premiumPriceIdr: 50000,
    gatewayEnabled: true,
    updatedAt: new Date(Date.now() - 2000),
    ...overrides,
  };
}

function validAdminConfig(overrides = {}) {
  return {
    adminUsername: "yunobi",
    passcodeSalt: SAMPLE_SALT,
    passcodeHash: SAMPLE_HASH,
    gatewayProvider: "Midtrans",
    apiEndpointUrl: "https://api.midtrans.com/v2",
    merchantId: "G123456789",
    gatewayApiToken: "secret-server-token-demo",
    webhookVerifyUrl: "https://verify.example.com/check",
    updatedAt: new Date(Date.now() - 2000),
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
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("device_locks").doc(DEVICE_A_HASH).get());
  await assertFails(unauthDb.collection("public_config").doc("store").get());
  await assertFails(unauthDb.collection("admin_config").doc("settings").get());
  await assertFails(unauthDb.collection("payment_orders").doc("order_1").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("usvault_p_abc")
      .set(validAccountPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("unspecified_root").get());
});

test("1-device anti-cheat: first user binds device, second user blocked on same device, user cannot self-upgrade to PREMIUM", async () => {
  const alice = aliceDb();
  const bob = bobDb();

  // Alice cannot self-register directly as PREMIUM
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .set(
        validUserProfile(ALICE_UID, "alice_us", "alice@gmail.com", DEVICE_A_HASH, {
          planTier: "PREMIUM",
        })
      )
  );

  // Alice registers device lock + FREE profile
  await assertSucceeds(
    alice
      .collection("device_locks")
      .doc(DEVICE_A_HASH)
      .set(validDeviceLock(ALICE_UID, "alice_us", DEVICE_A_HASH))
  );
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserProfile(ALICE_UID, "alice_us", "alice@gmail.com", DEVICE_A_HASH))
  );

  // Bob CANNOT overwrite Alice's device lock or register on DEVICE_A_HASH
  await assertFails(
    bob
      .collection("device_locks")
      .doc(DEVICE_A_HASH)
      .set(validDeviceLock(BOB_UID, "bob_cheat", DEVICE_A_HASH))
  );
  await assertFails(
    bob
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfile(BOB_UID, "bob_cheat", "bob@gmail.com", DEVICE_A_HASH))
  );

  // Bob CAN register on a different device (DEVICE_B_HASH)
  await assertSucceeds(
    bob
      .collection("device_locks")
      .doc(DEVICE_B_HASH)
      .set(validDeviceLock(BOB_UID, "bob_real", DEVICE_B_HASH))
  );
  await assertSucceeds(
    bob
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfile(BOB_UID, "bob_real", "bob@gmail.com", DEVICE_B_HASH))
  );

  // Alice CAN update her own username, but CANNOT self-upgrade planTier or swap deviceHash
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      username: "alice_updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      planTier: "PREMIUM",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      deviceHash: DEVICE_B_HASH,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Free vs Premium gating: Free limited to 5 slots & NY hub & no VPN; Premium unlocks 5000 slots, all US hubs, and WireGuard VPN", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserProfile(ALICE_UID, "alice_free", "alice@gmail.com", DEVICE_A_HASH));
  });

  const alice = aliceDb();
  const accountsCol = alice.collection("users").doc(ALICE_UID).collection("accounts");
  const vpnCol = alice.collection("users").doc(ALICE_UID).collection("vpn_configs");

  // Free user: slot 1..5 in NY hub allowed
  await assertSucceeds(
    accountsCol.doc("usvault_p_1").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 1,
        profileKey: "usvault_p_1",
        usHubId: "ny",
      })
    )
  );
  await assertSucceeds(
    accountsCol.doc("usvault_p_5").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 5,
        profileKey: "usvault_p_5",
        usHubId: "ny",
      })
    )
  );

  // Free user: slot 6 rejected
  await assertFails(
    accountsCol.doc("usvault_p_6").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 6,
        profileKey: "usvault_p_6",
        usHubId: "ny",
      })
    )
  );

  // Free user: non-NY US hub ('la') rejected
  await assertFails(
    accountsCol.doc("usvault_p_la").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 2,
        profileKey: "usvault_p_la",
        usHubId: "la",
      })
    )
  );

  // Free user: WireGuard VPN config create rejected
  await assertFails(vpnCol.doc("vpn_ny_1").set(validVpnPayload(ALICE_UID)));

  // Admin upgrades Alice to PREMIUM
  const admin = verifiedAdminDb();
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      planTier: "PREMIUM",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Premium user: slot 6..5000, LA hub, and WireGuard VPN all succeed
  await assertSucceeds(
    accountsCol.doc("usvault_p_6").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 6,
        profileKey: "usvault_p_6",
        usHubId: "la",
      })
    )
  );
  await assertSucceeds(
    accountsCol.doc("usvault_p_5000").set(
      validAccountPayload(ALICE_UID, {
        slotNumber: 5000,
        profileKey: "usvault_p_5000",
        usHubId: "dal",
      })
    )
  );
  await assertSucceeds(vpnCol.doc("vpn_ny_1").set(validVpnPayload(ALICE_UID)));
  await assertSucceeds(
    vpnCol.doc("vpn_ny_1").update({
      name: "US Dallas WG",
      usHubId: "dal",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(vpnCol.doc("vpn_ny_1").delete());
});

test("Cross-user isolation: Alice cannot read or mutate Bob's profile, accounts, or orders", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .set(
        validUserProfile(BOB_UID, "bob_prem", "bob@gmail.com", DEVICE_B_HASH, {
          planTier: "PREMIUM",
        })
      );
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("accounts")
      .doc("usvault_p_bob1")
      .set(validAccountPayload(BOB_UID, { profileKey: "usvault_p_bob1" }));
    await db
      .collection("payment_orders")
      .doc("order_bob_1")
      .set(validOrderPayload(BOB_UID, "bob_prem", "bob@gmail.com"));
  });

  const alice = aliceDb();
  await assertFails(alice.collection("users").doc(BOB_UID).get());
  await assertFails(alice.collection("users").get());
  await assertFails(
    alice.collection("users").doc(BOB_UID).collection("accounts").get()
  );
  await assertFails(alice.collection("payment_orders").doc("order_bob_1").get());
  await assertFails(alice.collection("payment_orders").get());
});

test("Payment orders, public store config, and admin-only gateway config + Email Spoofing check", async () => {
  const alice = aliceDb();
  const spoofedAdmin = spoofedUnverifiedAdminDb();
  const admin = verifiedAdminDb();

  // Spoofed unverified admin MUST be denied
  await assertFails(adminConfigDoc(spoofedAdmin).set(validAdminConfig()));
  await assertFails(adminConfigDoc(spoofedAdmin).get());
  await assertFails(spoofedAdmin.collection("users").get());
  await assertFails(
    spoofedAdmin.collection("public_config").doc("store").set(validStorePublicConfig())
  );

  // Regular user Alice cannot read or write /admin_config/settings or write /public_config/store
  await assertFails(adminConfigDoc(alice).get());
  await assertFails(adminConfigDoc(alice).set(validAdminConfig()));
  await assertFails(
    alice.collection("public_config").doc("store").set(validStorePublicConfig())
  );

  // Verified admin configures gateway & public store
  await assertSucceeds(adminConfigDoc(admin).set(validAdminConfig()));
  await assertSucceeds(adminConfigDoc(admin).get());
  await assertSucceeds(
    admin.collection("public_config").doc("store").set(validStorePublicConfig())
  );

  // Signed-in user CAN get /public_config/store
  await assertSucceeds(alice.collection("public_config").doc("store").get());

  // Alice creates a PENDING order for Rp 50.000
  const orderRef = alice.collection("payment_orders").doc("order_alice_1");
  await assertSucceeds(
    orderRef.set(validOrderPayload(ALICE_UID, "alice_us", "alice@gmail.com"))
  );

  // Alice cannot create an already-PAID order or wrong amount or approve her own order
  await assertFails(
    alice
      .collection("payment_orders")
      .doc("order_alice_cheat")
      .set(
        validOrderPayload(ALICE_UID, "alice_us", "alice@gmail.com", {
          status: "PAID",
        })
      )
  );
  await assertFails(
    alice
      .collection("payment_orders")
      .doc("order_alice_cheap")
      .set(
        validOrderPayload(ALICE_UID, "alice_us", "alice@gmail.com", {
          amountIdr: 1000,
        })
      )
  );
  await assertFails(
    orderRef.update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed unverified admin CANNOT approve order
  await assertFails(
    spoofedAdmin.collection("payment_orders").doc("order_alice_1").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin CAN approve PENDING -> PAID, and terminal lock blocks re-updating after PAID
  await assertSucceeds(
    admin.collection("payment_orders").doc("order_alice_1").update({
      status: "PAID",
      paymentNote: "Diverifikasi oleh admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    admin.collection("payment_orders").doc("order_alice_1").update({
      status: "REJECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Verified admin can also reset device lock
  await assertSucceeds(
    admin.collection("device_locks").doc(DEVICE_ADMIN_HASH).set(
      validDeviceLock(ADMIN_UID, "yunobi", DEVICE_ADMIN_HASH)
    )
  );
  await assertSucceeds(admin.collection("device_locks").doc(DEVICE_ADMIN_HASH).delete());
});

test("Schema & invariant enforcement on accounts: rejects shadow fields, @DocumentId id, non-US hub, out-of-range slot, future timestamp", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set(
        validUserProfile(ALICE_UID, "alice_prem", "alice@gmail.com", DEVICE_A_HASH, {
          planTier: "PREMIUM",
        })
      );
  });

  const accountsCol = aliceDb()
    .collection("users")
    .doc(ALICE_UID)
    .collection("accounts");

  await assertFails(
    accountsCol
      .doc("usvault_p_with_id")
      .set(validAccountPayload(ALICE_UID, { id: "usvault_p_with_id" }))
  );
  await assertFails(
    accountsCol
      .doc("usvault_p_ghost")
      .set(validAccountPayload(ALICE_UID, { isAdmin: true }))
  );
  await assertFails(
    accountsCol
      .doc("usvault_p_nonus")
      .set(validAccountPayload(ALICE_UID, { usHubId: "uk" }))
  );
  await assertFails(
    accountsCol
      .doc("usvault_p_slot_over")
      .set(validAccountPayload(ALICE_UID, { slotNumber: 5001 }))
  );
  await assertFails(
    accountsCol.doc("usvault_p_future").set(
      validAccountPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );
});

function adminConfigDoc(db) {
  return db.collection("admin_config").doc("settings");
}

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_789";
const ADMIN_EMAIL = "parthib.sil2006@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const SAMPLE_HASH = "a".repeat(64);
const pastDate = (msAgo = 2000) => new Date(Date.now() - msAgo);
const futureDate = (msAhead = 24 * 60 * 60 * 1000) => new Date(Date.now() + msAhead);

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("accessTokens").get());
  await assertFails(db.collection("announcements").where("active", "==", true).get());
  await assertFails(db.collection("appSettings").doc("global").get());
  await assertFails(db.collection("auditLogs").get());
});

test("UserAccount: owner can register as USER, cannot self-assign SUPER_ADMIN, cannot read other users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate();

  // Valid USER registration
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "AlicePlayer",
      email: "alice@example.com",
      role: "USER",
      accountStatus: "ACTIVE",
      discordLinked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-escalation to SUPER_ADMIN rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "BobHacker",
      email: "bob@example.com",
      role: "SUPER_ADMIN",
      accountStatus: "ACTIVE",
      discordLinked: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow update adding ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "AliceUpdated",
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );

  // Valid owner update of linked Minecraft profile succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      minecraftUsername: "AliceCraft",
      minecraftUuid: "069a79f4-44e9-4726-a5be-fca90e38aaf5",
      updatedAt: pastDate(500),
    })
  );

  // Owner cannot change own role or accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Email spoofing with email_verified=false cannot gain Super Admin privileges", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(spoofedAdminDb.collection("auditLogs").get());
  await assertFails(
    spoofedAdminDb.collection("announcements").doc("ann_1").set({
      title: "Spoof",
      message: "Fake announcement",
      priority: "CRITICAL",
      active: true,
      authorUid: "spoof_uid",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("AccessToken: 24h expiry enforced, owner scoped query succeeds, unfiltered query fails, terminal revocation locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate();

  // Valid 24h token succeeds
  await assertSucceeds(
    aliceDb.collection("accessTokens").doc("tok_1").set({
      userId: ALICE_UID,
      tokenHash: SAMPLE_HASH,
      tokenPrefix: "NXV-1A2B",
      label: "Pixel 9 Session",
      status: "ACTIVE",
      expiresAt: futureDate(24 * 60 * 60 * 1000),
      createdAt: now,
      updatedAt: now,
    })
  );

  // 48h token rejected (exceeds 25h rule cap)
  await assertFails(
    aliceDb.collection("accessTokens").doc("tok_long").set({
      userId: ALICE_UID,
      tokenHash: SAMPLE_HASH,
      tokenPrefix: "NXV-LONG",
      label: "Too Long",
      status: "ACTIVE",
      expiresAt: futureDate(48 * 60 * 60 * 1000),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped owner query succeeds; unfiltered query fails for regular user
  await assertSucceeds(aliceDb.collection("accessTokens").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("accessTokens").get());
  await assertFails(bobDb.collection("accessTokens").doc("tok_1").get());

  // Super Admin can list all tokens and revoke Alice's token
  await assertSucceeds(adminDb.collection("accessTokens").get());
  await assertSucceeds(
    adminDb.collection("accessTokens").doc("tok_1").update({
      status: "REVOKED",
      revokedBy: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock: REVOKED token cannot be re-activated
  await assertFails(
    aliceDb.collection("accessTokens").doc("tok_1").update({
      status: "ACTIVE",
      revokedBy: ALICE_UID,
      updatedAt: pastDate(200),
    })
  );
});

test("User subcollections (profiles, servers, localServers): strict owner isolation & schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Empty subcollection list succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("profiles").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("profiles").get());

  // Create valid LauncherProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set({
      userId: ALICE_UID,
      name: "Fabric 1.21.4",
      minecraftVersion: "1.21.4",
      modLoader: "FABRIC",
      loaderVersion: "0.16.10",
      javaVersion: 21,
      ramMb: 2048,
      resolutionScale: 85,
      renderer: "ZINK",
      jvmArgs: "-XX:+UseG1GC",
      touchControlLayout: "default_pro",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update preserving createdAt succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").update({
      ramMb: 3072,
      updatedAt: pastDate(500),
    })
  );

  // Create SavedServer & LocalServerConfig
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("servers").doc("srv_1").set({
      userId: ALICE_UID,
      name: "Crossplay SMP",
      address: "play.example.net",
      port: 25565,
      category: "CROSSPLAY",
      crossPlaySupported: true,
      bedrockPort: 19132,
      notes: "Geyser + Floodgate enabled",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("localServers").doc("loc_1").set({
      userId: ALICE_UID,
      name: "My Paper Node",
      software: "PAPER",
      minecraftVersion: "1.21.4",
      port: 25565,
      maxPlayers: 10,
      ramMb: 2048,
      gamemode: "survival",
      difficulty: "normal",
      onlineMode: true,
      rconHost: "192.168.1.50",
      rconPort: 25575,
      motd: "Nexvoro Managed Server",
      eulaAccepted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or mutate Alice's servers
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("servers").doc("srv_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("localServers").doc("loc_1").delete());
});

test("Super Admin controls: announcements, global settings, and immutable auditLogs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = pastDate();

  // Admin publishes active announcement
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann_1").set({
      title: "Nexvoro 1.0 Live",
      message: "Official Microsoft OAuth and live Java server ping ready.",
      priority: "UPDATE",
      active: true,
      authorUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user can query active announcements, cannot query all or write
  await assertSucceeds(aliceDb.collection("announcements").where("active", "==", true).get());
  await assertFails(aliceDb.collection("announcements").get());
  await assertFails(
    aliceDb.collection("announcements").doc("ann_2").set({
      title: "Unauthorized",
      message: "Nope",
      priority: "INFO",
      active: true,
      authorUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin writes global app settings; regular user can get global but cannot write
  await assertSucceeds(
    adminDb.collection("appSettings").doc("global").set({
      maintenanceMode: false,
      maintenanceMessage: "",
      minMinecraftVersion: "1.20.4",
      recommendedJavaVersion: 21,
      allowNewTokens: true,
      privacyPolicyUrl: "https://nexvoro.app/privacy",
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("appSettings").doc("global").get());
  await assertFails(
    aliceDb.collection("appSettings").doc("global").update({
      maintenanceMode: true,
      updatedBy: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Admin writes immutable audit log; cannot update or delete; regular user cannot read
  await assertSucceeds(
    adminDb.collection("auditLogs").doc("log_1").set({
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      action: "UPDATE_APP_SETTINGS",
      targetId: "global",
      details: "Initialized global launcher settings.",
      createdAt: now,
    })
  );
  await assertSucceeds(adminDb.collection("auditLogs").get());
  await assertFails(aliceDb.collection("auditLogs").get());
  await assertFails(adminDb.collection("auditLogs").doc("log_1").update({ details: "Tampered" }));
  await assertFails(adminDb.collection("auditLogs").doc("log_1").delete());
});

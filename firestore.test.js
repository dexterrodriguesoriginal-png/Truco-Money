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
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function buildValidProfilePayload(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Zeca Truqueiro",
    skinTone: "WARM_TAN",
    faceShape: "CHISELED",
    hairStyle: "SHORT_FADE",
    hairColor: "DARK_BROWN",
    beardStyle: "GOATEE",
    bodyBuild: "ATHLETIC",
    outfitStyle: "SAMBA_SHIRT",
    outfitColor: "EMERALD_GOLD",
    accessory: "AVIATOR_GLASSES",
    expressionStyle: "CONFIDENT_SMIRK",
    deckTheme: "ROYAL_DOURADO",
    tableTheme: "FELTRO_VERDE_BOTECO",
    cameraSensitivityPercent: 100,
    demoCoins: 1000,
    matchesPlayed: 0,
    matchesWon: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidRoomPayload(hostUid) {
  const now = new Date(Date.now() - 1000);
  return {
    hostId: hostUid,
    hostName: "Zeca Truqueiro",
    roomCode: "TRUCO123",
    mode: "TRIO_3V3",
    variant: "PAULISTA",
    visibility: "PRIVATE",
    status: "WAITING",
    environmentId: "BOTECO_BAIRRO",
    memberUids: [hostUid],
    seatNames: ["Zeca Truqueiro", "Bot 1", "Bot 2", "Bot 3", "Bot 4", "Bot 5"],
    teamAScore: 0,
    teamBScore: 0,
    currentStakes: 1,
    turnSeatIndex: 0,
    statePayload: "VIRA:4C|HAND:1",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied all reads and writes across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildValidProfilePayload(ALICE_UID)));
  await assertFails(unauthDb.collection("truco_rooms").doc("TRUCO123").get());
  await assertFails(unauthDb.collection("truco_rooms").get());
});

test("UserProfile: owner can create, read, and partial-update; cross-user and shadow updates fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidProfilePayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).get()
  );

  // Partial update of avatar & camera sensitivity
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      outfitStyle: "JACKET_VIP",
      cameraSensitivityPercent: 135,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with extra field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & update must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("MatchHistory & ModerationLogs: owner can create and list; updates and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("match_history").doc("match_1").set({
      userId: ALICE_UID,
      variant: "PAULISTA",
      mode: "TRIO_3V3",
      environmentId: "BOTECO_BAIRRO",
      roomCode: "TRUCO123",
      teamAName: "Os Reis do Zap",
      teamBName: "Mesa do Canto",
      teamAScore: 12,
      teamBScore: 8,
      winnerTeam: "TEAM_A",
      summary: "Vitória de 12 a 8 no Truco Paulista (Modo Trios 3v3).",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("match_history").get()
  );

  // History is immutable
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("match_history").doc("match_1").update({
      teamAScore: 15,
    })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("match_history").get()
  );

  // Moderation log create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("moderation_logs").doc("log_1").set({
      userId: ALICE_UID,
      targetPlayerId: BOB_UID,
      targetPlayerName: "Bob",
      actionType: "BLOCK",
      reason: "Abuso de áudio no chat de voz",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("moderation_logs").get()
  );
});

test("TrucoRoom: creation, join action, gameplay move, terminal lock, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Host creates room
  await assertSucceeds(
    aliceDb.collection("truco_rooms").doc("TRUCO123").set(buildValidRoomPayload(ALICE_UID))
  );

  // Filtered list query matching memberUids succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("truco_rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    aliceDb.collection("truco_rooms").get()
  );

  // Bob can inspect WAITING room by code and join it
  await assertSucceeds(
    bobDb.collection("truco_rooms").doc("TRUCO123").get()
  );
  await assertSucceeds(
    bobDb.collection("truco_rooms").doc("TRUCO123").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatNames: ["Zeca Truqueiro", "Bob", "Bot 2", "Bot 3", "Bot 4", "Bot 5"],
      status: "IN_PROGRESS",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-member Charlie cannot read IN_PROGRESS room or make moves
  await assertFails(
    charlieDb.collection("truco_rooms").doc("TRUCO123").get()
  );
  await assertFails(
    charlieDb.collection("truco_rooms").doc("TRUCO123").update({
      teamAScore: 12,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Member Bob can update gameplay state and finish match
  await assertSucceeds(
    bobDb.collection("truco_rooms").doc("TRUCO123").update({
      status: "FINISHED",
      teamAScore: 12,
      teamBScore: 6,
      currentStakes: 3,
      turnSeatIndex: 1,
      statePayload: "FINISHED:TEAM_A",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state lock: once FINISHED, further updates fail
  await assertFails(
    aliceDb.collection("truco_rooms").doc("TRUCO123").update({
      teamAScore: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

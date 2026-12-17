const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_krishna";
const BOB_UID = "bob_aspirant";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("studyGroups").where("privateGroup", "==", false).get());
  await assertFails(unauthDb.collection("leaderboardEntries").where("optedInPublic", "==", true).get());
  await assertFails(
    unauthDb.collection("studyGroups").doc("grp_jee").set({
      ownerUid: ALICE_UID,
      name: "JEE Sprint",
      examTag: "JEE Main",
      joinCode: "JEE123",
      privateGroup: false,
      memberCount: 1,
      memberUids: [ALICE_UID],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("StudyGroups: create, join, leave, and private isolation work as designed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates a private group
  await assertSucceeds(
    aliceDb.collection("studyGroups").doc("grp_priv").set({
      ownerUid: ALICE_UID,
      name: "Night Owls",
      examTag: "JEE Advanced",
      joinCode: "OWL999",
      privateGroup: true,
      memberCount: 1,
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates invite lookup
  await assertSucceeds(
    aliceDb.collection("groupInvites").doc("OWL999").set({
      groupId: "grp_priv",
      ownerUid: ALICE_UID,
      name: "Night Owls",
      examTag: "JEE Advanced",
      createdAt: now,
    })
  );

  // Bob cannot list invites or read private group before joining
  await assertFails(bobDb.collection("groupInvites").get());
  await assertFails(bobDb.collection("studyGroups").doc("grp_priv").get());
  await assertFails(bobDb.collection("studyGroups").get());

  // Bob can look up invite by exact code and join grp_priv
  await assertSucceeds(bobDb.collection("groupInvites").doc("OWL999").get());
  await assertSucceeds(
    bobDb.collection("studyGroups").doc("grp_priv").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read grp_priv and query joined groups
  await assertSucceeds(bobDb.collection("studyGroups").doc("grp_priv").get());
  await assertSucceeds(
    bobDb.collection("studyGroups").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Bob cannot rename Alice's group or tamper with ownerUid
  await assertFails(
    bobDb.collection("studyGroups").doc("grp_priv").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can leave the group cleanly
  await assertSucceeds(
    bobDb.collection("studyGroups").doc("grp_priv").update({
      memberUids: [ALICE_UID],
      memberCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Room members: member writes own live status and matches list query filters", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("studyGroups").doc("grp_pub").set({
      ownerUid: ALICE_UID,
      name: "JEE Physics Hall",
      examTag: "JEE Main",
      joinCode: "PHY101",
      privateGroup: false,
      memberCount: 1,
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("studyGroups").doc("grp_pub").collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      groupId: "grp_pub",
      displayName: "Krishna",
      subjectTag: "Physics",
      focusing: true,
      focusStartedAtMs: Date.now() - 60000,
      targetMinutes: 50,
      streakDays: 7,
      publicGroup: true,
      groupMemberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot spoof Alice's member document
  await assertFails(
    bobDb.collection("studyGroups").doc("grp_pub").collection("members").doc(ALICE_UID).update({
      subjectTag: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can list public room members with matching query filter
  await assertSucceeds(
    bobDb.collection("studyGroups").doc("grp_pub").collection("members")
      .where("publicGroup", "==", true)
      .get()
  );
});

test("LeaderboardEntries: owner-only writes, ghost-field rejection, and scoped list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("leaderboardEntries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Krishna",
      examTag: "JEE Main",
      dailyMinutes: 180,
      weeklyMinutes: 940,
      monthlyMinutes: 3200,
      streakDays: 12,
      optedInPublic: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("leaderboardEntries").doc(ALICE_UID).update({
      dailyMinutes: 200,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb.collection("leaderboardEntries").doc(ALICE_UID).update({
      dailyMinutes: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can query optedInPublic leaderboard entries
  await assertSucceeds(
    bobDb.collection("leaderboardEntries").where("optedInPublic", "==", true).get()
  );

  // Unfiltered leaderboard query fails
  await assertFails(bobDb.collection("leaderboardEntries").get());
});

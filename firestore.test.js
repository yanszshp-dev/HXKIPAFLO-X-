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

test("Unauthenticated user cannot read or write global_chat", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("global_chat").where("roomId", "==", "global").get());
  await assertFails(
    unauthDb.collection("global_chat").doc("msg_1").set({
      userId: ALICE_UID,
      roomId: "global",
      senderName: "alice",
      senderRole: "MEMBER",
      text: "halo",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated user can send, query, and delete own global_chat message", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("global_chat").doc("msg_1").set({
      userId: ALICE_UID,
      roomId: "global",
      senderName: "alice",
      senderRole: "MEMBER",
      text: "halo semua",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("global_chat").where("roomId", "==", "global").get()
  );

  // Unfiltered query must fail
  await assertFails(aliceDb.collection("global_chat").get());

  // Spoofed userId must fail
  await assertFails(
    aliceDb.collection("global_chat").doc("msg_2").set({
      userId: BOB_UID,
      roomId: "global",
      senderName: "alice",
      senderRole: "MEMBER",
      text: "spoof",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unexpected @DocumentId id field must fail
  await assertFails(
    aliceDb.collection("global_chat").doc("msg_3").set({
      id: "msg_3",
      userId: ALICE_UID,
      roomId: "global",
      senderName: "alice",
      senderRole: "MEMBER",
      text: "with id",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot delete Alice's message
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("global_chat").doc("msg_1").delete());

  // Alice can delete her own message
  await assertSucceeds(aliceDb.collection("global_chat").doc("msg_1").delete());
});

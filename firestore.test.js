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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("user_directory").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("user_directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      bio: "Hi",
      online: true,
      discoverable: true,
      lastActiveAt: pastTime(),
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Private user profile: owner can read/write; other user denied; list always denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      readReceiptsEnabled: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      readReceiptsEnabled: false,
      updatedAt: pastTime(500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      readReceiptsEnabled: true,
      updatedAt: pastTime(500),
    })
  );
  // List on /users denied
  await assertFails(aliceDb.collection("users").get());
});

test("User directory: owner creates/updates; discoverable query succeeds; unfiltered query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTime();

  await assertSucceeds(
    aliceDb.collection("user_directory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice Rivera",
      bio: "On PulseChat",
      online: true,
      discoverable: true,
      lastActiveAt: t,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    bobDb.collection("user_directory").where("discoverable", "==", true).get()
  );

  // Unfiltered directory query fails
  await assertFails(bobDb.collection("user_directory").get());

  // Cross-user impersonation or modification fails
  await assertFails(
    bobDb.collection("user_directory").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastTime(500),
    })
  );

  // Ghost field rejected
  await assertFails(
    bobDb.collection("user_directory").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      bio: "Hi",
      online: true,
      discoverable: true,
      isAdmin: true,
      lastActiveAt: t,
      createdAt: t,
      updatedAt: t,
    })
  );
});

test("Conversations & Messages: participants read/write/react; non-participants denied; unfiltered list fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const t = pastTime(5000);
  const convId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Alice creates DM conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantPhotos: {},
      groupChat: false,
      title: "",
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageSenderName: "",
      lastMessageAt: t,
      unreadBy: [],
      createdBy: ALICE_UID,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Matching filtered list query succeeds for Bob
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered query rejected
  await assertFails(bobDb.collection("conversations").get());

  // Non-participant Charlie cannot read or write
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Alice sends a message (no @DocumentId `id` key in payload)
  const msgRef = aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hey Bob! How is it going?",
      messageType: "TEXT",
      reactions: {},
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: pastTime(2000),
      updatedAt: pastTime(2000),
    })
  );

  // Update conversation preview
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).update({
      lastMessageText: "Hey Bob! How is it going?",
      lastMessageSenderId: ALICE_UID,
      lastMessageSenderName: "Alice",
      lastMessageAt: pastTime(1500),
      unreadBy: [BOB_UID],
      updatedAt: pastTime(1500),
    })
  );

  // Bob queries messages with participantUids filter
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob reacts to Alice's message
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastTime(1000),
    })
  );

  // Bob marks conversation read
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      unreadBy: [],
      updatedAt: pastTime(900),
    })
  );

  // Bob cannot edit Alice's message text
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Spoofed text",
      updatedAt: pastTime(800),
    })
  );

  // Charlie cannot read Alice+Bob DM messages (unfiltered, cross-user filter, or direct doc get)
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .get()
  );
  const charlieSnap = await assertSucceeds(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID)
      .get()
  );
  if (!charlieSnap.empty) {
    throw new Error("Non-participant received messages!");
  }
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_2").set({
      conversationId: convId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intruder",
      messageType: "TEXT",
      reactions: {},
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: pastTime(700),
      updatedAt: pastTime(700),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_future").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Future",
      messageType: "TEXT",
      reactions: {},
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

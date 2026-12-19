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

function validProfile(uid, ts) {
  return {
    userId: uid,
    userNickname: "Você é meu dono ♡",
    partnerSince: "17/12/2026",
    likes: ["Jogos", "Tecnologia", "Anime", "Pizza", "Música", "Conversar"],
    affection: 90,
    playfulness: 85,
    shyness: 20,
    initiative: 80,
    conversationStyle: "Fofa",
    moreAffectionate: true,
    tellJokes: true,
    selectedOutfitId: "loungewear_sakura",
    selectedOccasion: "Noite",
    selectedExpression: "Sorriso",
    selectedModel: "gemini-4-hydrogen",
    economicMode: false,
    themeMode: "Escuro",
    voiceEnabled: true,
    language: "Português",
    notificationsEnabled: true,
    animationsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user: cannot read or write profile, messages, or memories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
});

test("Owner UserProfile: create and all 5 partial update actions succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.set(validProfile(ALICE_UID, created)));
  await assertSucceeds(userRef.get());

  // 1. Memories/profile update
  await assertSucceeds(
    userRef.update({
      userNickname: "Meu querido ♡",
      likes: ["Jogos", "Anime", "Café"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Personality update
  await assertSucceeds(
    userRef.update({
      affection: 95,
      playfulness: 80,
      shyness: 15,
      initiative: 88,
      conversationStyle: "Direta",
      moreAffectionate: true,
      tellJokes: false,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // 3. Appearance / wardrobe update
  await assertSucceeds(
    userRef.update({
      selectedOutfitId: "kimono_sakura",
      selectedOccasion: "Especial".includes("Noite") ? "Noite" : "Noite",
      selectedExpression: "Carinhosa",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 4. AI Model + Thinking Mode update
  await assertSucceeds(
    userRef.update({
      selectedModel: "gemini-3.5-flash-lite",
      economicMode: true,
      thinkingMode: "Profundo",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // 4b. Offline compact model allowed
  await assertSucceeds(
    userRef.update({
      selectedModel: "mina-offline-compact",
      economicMode: false,
      thinkingMode: "Rápido",
      updatedAt: new Date(Date.now() - 650),
    })
  );

  // 5. Voice settings update
  await assertSucceeds(
    userRef.update({
      voiceEnabled: true,
      voicePitch: 1.32,
      voiceSpeed: 1.05,
      voicePreset: "Jovem & Doce",
      updatedAt: new Date(Date.now() - 620),
    })
  );

  // 6. Settings update
  await assertSucceeds(
    userRef.update({
      themeMode: "Automático",
      voiceEnabled: false,
      language: "Português",
      notificationsEnabled: false,
      animationsEnabled: true,
      updatedAt: new Date(Date.now() - 600),
    })
  );
});

test("UserProfile security bounds: rejects cross-user, ghost fields, immutable mutation, bad enums, future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ affection: 10, updatedAt: new Date(Date.now() - 500) }));

  // Ghost field shadow update denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      affection: 50,
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid enum denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedModel: "gpt-4o",
      economicMode: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      affection: 80,
      playfulness: 80,
      shyness: 20,
      initiative: 80,
      conversationStyle: "Fofa",
      moreAffectionate: true,
      tellJokes: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Messages and Memories subcollections: owner CRUD & list succeed; @DocumentId id key & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Empty collection list succeeds for owner, fails for non-owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());

  // Valid message create (no `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "mina",
      text: "Oi! Que bom que você voltou. ♡",
      timeLabel: "09:41",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject `@DocumentId` `id` field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      id: "msg_2",
      userId: ALICE_UID,
      sender: "user",
      text: "Oi Mina!",
      timeLabel: "09:42",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid memory create & delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      title: "Nossa primeira conversa",
      dateLabel: "17/12/2026",
      iconType: "heart",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").delete());
});

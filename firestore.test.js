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

function buildSessionPayload(uid, now) {
  return {
    userId: uid,
    aiName: "Kaelen Vance",
    personality: "Detektif cybernetic yang sinis namun berhati lembut.",
    scenario: "Hujan turun di Neo-Jakarta tahun 2099 saat kamu masuk ke kantornya.",
    userName: "Raka",
    genre: "Sci-Fi",
    countryName: "Indonesia",
    countryFlag: "🇮🇩",
    currency: "IDR (Rp)",
    multiCharacterMode: false,
    extraAiCharacters: [],
    sideCharactersEnabled: true,
    lastMessagePreview: "Hujan turun deras...",
    createdAt: now,
    updatedAt: now,
  };
}

function buildMessagePayload(uid, sessionId, seq, now) {
  return {
    userId: uid,
    sessionId: sessionId,
    role: "model",
    text: "Kaelen menatap keluar jendela, lalu menoleh pelan. \"Kau datang terlambat, Raka.\"",
    sequenceNumber: seq,
    createdAt: now,
    updatedAt: now,
  };
}

test("UserProfile age gate: 18+ allows NSFW and NON_NSFW; under 18 only allows NON_NSFW and rejects NSFW", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);
  const currentYear = new Date().getUTCFullYear();

  // Adult user (25 years old) can set NSFW mode
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      birthYear: currentYear - 25,
      birthMonth: 1,
      birthDay: 15,
      contentMode: "NSFW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Adult user can switch to NON_NSFW
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      contentMode: "NON_NSFW",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Minor (16 years old) CANNOT set NSFW mode
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      birthYear: currentYear - 16,
      birthMonth: 6,
      birthDay: 10,
      contentMode: "NSFW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Minor (16 years old) CAN set NON_NSFW mode
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      birthYear: currentYear - 16,
      birthMonth: 6,
      birthDay: 10,
      contentMode: "NON_NSFW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Minor cannot escalate to NSFW via update
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      contentMode: "NSFW",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user profile read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set(buildSessionPayload(ALICE_UID, now))
  );
});

test("Authenticated owner: valid session create, partial update, message create/update, and list queries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1");
  await assertSucceeds(sessionRef.set(buildSessionPayload(ALICE_UID, created)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").orderBy("updatedAt", "desc").get()
  );

  await assertSucceeds(
    sessionRef.update({
      aiName: "Kaelen V.",
      personality: "Lebih misterius.",
      scenario: "Kantor gelap di Tokyo.",
      userName: "Raka",
      genre: "Misteri",
      countryName: "Jepang",
      countryFlag: "🇯🇵",
      currency: "JPY (¥)",
      multiCharacterMode: true,
      extraAiCharacters: [
        { name: "Sora", role: "Rekannya yang ceria" },
        { name: "Ren", role: "Informan bayangan" },
      ],
      sideCharactersEnabled: true,
      updatedAt: updated,
    })
  );

  // Max 9 extra AI characters (10 total) succeeds; 10 extra (11 total) fails; multi mode with 0 extra fails
  const nineExtras = Array.from({ length: 9 }, (_, i) => ({ name: `Char ${i + 2}`, role: "Teman" }));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_max10").set({
      ...buildSessionPayload(ALICE_UID, created),
      multiCharacterMode: true,
      extraAiCharacters: nineExtras,
      sideCharactersEnabled: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_over10").set({
      ...buildSessionPayload(ALICE_UID, created),
      multiCharacterMode: true,
      extraAiCharacters: [...nineExtras, { name: "Char 11", role: "Extra" }],
      sideCharactersEnabled: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_multi_empty").set({
      ...buildSessionPayload(ALICE_UID, created),
      multiCharacterMode: true,
      extraAiCharacters: [],
      sideCharactersEnabled: true,
    })
  );

  await assertSucceeds(
    sessionRef.update({
      lastMessagePreview: "Pesan terbaru",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    sessionRef.update({
      sessionMemory: "Hubungan: Kaelen dan Raka bersekutu. Lokasi: Kafe Tokyo.",
      updatedAt: updated,
    })
  );

  await assertFails(
    sessionRef.update({
      sessionMemory: "x".repeat(8001),
      updatedAt: updated,
    })
  );

  // Bot NPC roster up to 12 succeeds; 13 fails
  await assertSucceeds(
    sessionRef.update({
      npcBots: [
        { name: "Pak Budi", role: "Satpam gedung" },
        { name: "Rina", role: "Pelayan kafe" },
      ],
      updatedAt: updated,
    })
  );
  const thirteenBots = Array.from({ length: 13 }, (_, i) => ({ name: `Bot ${i + 1}`, role: "NPC" }));
  await assertFails(
    sessionRef.update({
      npcBots: thirteenBots,
      updatedAt: updated,
    })
  );

  const msgRef = sessionRef.collection("messages").doc("msg_1");
  await assertSucceeds(msgRef.set(buildMessagePayload(ALICE_UID, "sess_1", 1, created)));

  await assertSucceeds(
    sessionRef.collection("messages").orderBy("sequenceNumber", "asc").get()
  );

  await assertSucceeds(
    msgRef.update({
      text: "Kaelen tersenyum tipis sambil menyodorkan secangkir kopi hangat. \"Masuklah.\"",
      updatedAt: updated,
    })
  );

  // Verify unlimited-length character name, personality, scenario, and custom opening dialogue succeed
  const longText = "Narasi panjang ".repeat(600);
  const longSessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_long");
  await assertSucceeds(
    longSessionRef.set({
      userId: ALICE_UID,
      aiName: "Karakter Dengan Nama Sangat Panjang ".repeat(10),
      personality: longText,
      scenario: longText,
      userName: "Pengguna ".repeat(20),
      genre: "Fantasi Epik",
      countryName: "Korea Selatan",
      countryFlag: "🇰🇷",
      currency: "KRW (₩)",
      multiCharacterMode: false,
      extraAiCharacters: [],
      sideCharactersEnabled: true,
      lastMessagePreview: "Preview singkat",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    longSessionRef.collection("messages").doc("msg_custom_open").set({
      userId: ALICE_UID,
      sessionId: "sess_long",
      role: "model",
      text: longText,
      sequenceNumber: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Verify user message edit + deleting subsequent messages (Gemini-style edit & regenerate)
  const userMsgRef = longSessionRef.collection("messages").doc("msg_user_2");
  const modelMsgRef = longSessionRef.collection("messages").doc("msg_model_3");
  await assertSucceeds(
    userMsgRef.set({
      userId: ALICE_UID,
      sessionId: "sess_long",
      role: "user",
      text: "Halo!",
      sequenceNumber: 2,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    modelMsgRef.set({
      userId: ALICE_UID,
      sessionId: "sess_long",
      role: "model",
      text: "\"Halo juga!\"",
      sequenceNumber: 3,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    userMsgRef.update({
      text: "Halo, apa kabar?",
      updatedAt: updated,
    })
  );
  const following = await assertSucceeds(
    longSessionRef.collection("messages").where("sequenceNumber", ">", 2).get()
  );
  for (const docSnap of following.docs) {
    await assertSucceeds(docSnap.ref.delete());
  }
});

test("Cross-user isolation: Bob cannot read, write, or delete Alice's sessions or messages", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set(buildSessionPayload(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").collection("messages").doc("msg_1").set(buildMessagePayload(ALICE_UID, "sess_1", 1, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceSessions = bobDb.collection("users").doc(ALICE_UID).collection("sessions");

  await assertFails(aliceSessions.get());
  await assertFails(aliceSessions.doc("sess_1").get());
  await assertFails(aliceSessions.doc("sess_1").update({ lastMessagePreview: "Hijack", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceSessions.doc("sess_1").delete());
  await assertFails(aliceSessions.doc("sess_1").collection("messages").get());
  await assertFails(aliceSessions.doc("sess_1").collection("messages").doc("msg_1").delete());
});

test("Security invariants: reject @DocumentId 'id' field, future timestamps, ghost fields, and orphaned messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const future = new Date(Date.now() + 60000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_bad_id").set({
      ...buildSessionPayload(ALICE_UID, created),
      id: "sess_bad_id",
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_ghost").set({
      ...buildSessionPayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_future").set(
      buildSessionPayload(ALICE_UID, future)
    )
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("nonexistent").collection("messages").doc("msg_1").set(
      buildMessagePayload(ALICE_UID, "nonexistent", 1, created)
    )
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_ok").set(buildSessionPayload(ALICE_UID, created))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("PersonalSettings: owner can save personal intelligence & dialogue guides; nsfwIntelligence requires verified 18+ profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);
  const currentYear = new Date().getUTCFullYear();

  const buildPrefs = (uid, nsfwText = "") => ({
    userId: uid,
    personalIntelligenceEnabled: true,
    personalMemory: "Suka cerita misteri atmosferik.",
    nonNsfwIntelligence: "Hangat dan imajinatif.",
    nsfwIntelligence: nsfwText,
    dialogueGuidelines: "Gunakan dialog ekspresif.",
    dialoguePov: "AUTO",
    responseLength: "BALANCED",
    dialogueTone: "CINEMATIC",
    temperature: 0.85,
    historyTurnLimit: 30,
    showQuickDialogueHints: true,
    autoScrollStreaming: true,
    createdAt: now,
    updatedAt: now,
  });

  // Unverified user can still save Non-NSFW personal intelligence (with empty nsfwIntelligence)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("personal_ai").set(buildPrefs(ALICE_UID, ""))
  );

  // Unverified user CANNOT write non-empty nsfwIntelligence
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("personal_ai").update({
      nsfwIntelligence: "Tema dewasa intens.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create verified 18+ UserProfile for Alice and under-18 profile for Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      birthYear: currentYear - 25,
      birthMonth: 3,
      birthDay: 10,
      contentMode: "NSFW",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      birthYear: currentYear - 16,
      birthMonth: 3,
      birthDay: 10,
      contentMode: "NON_NSFW",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified 18+ Alice CAN update nsfwIntelligence and detailed response lengths
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("personal_ai").update({
      nsfwIntelligence: "Drama psikologis dewasa yang intens.",
      responseLength: "VERY_DETAILED",
      temperature: 1.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("personal_ai").update({
      responseLength: "NOVEL",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Under-18 Bob CANNOT write non-empty nsfwIntelligence
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("preferences").doc("personal_ai").set(
      buildPrefs(BOB_UID, "Coba bypass.")
    )
  );

  // Under-18 Bob CAN save Non-NSFW personal intelligence
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("preferences").doc("personal_ai").set(
      buildPrefs(BOB_UID, "")
    )
  );

  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("personal_ai").get()
  );
});

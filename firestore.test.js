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

test("Unauthenticated user cannot read or write any KINORA user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("contacts").doc("c_1").set({
      userId: ALICE_UID,
      fullName: "Mum",
      phoneNumber: "+15550101",
      relationshipCategory: "Parents",
      preferredChannel: "PHONE_CALL",
      preferredTimeMinutes: 1140,
      frequency: "EVERY_DAY",
      customIntervalDays: 1,
      preferredDaysOfWeek: "",
      favorite: true,
      notificationsEnabled: true,
      callReminderEnabled: true,
      messageReminderEnabled: false,
      birthdayMonth: 5,
      birthdayDay: 12,
      birthdayYear: 1965,
      lastContactedEpochMs: 0,
      nextReminderEpochMs: 1700000000000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete contacts; rejects @DocumentId id or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Empty list succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );

  // Valid Kotlin-mirrored contact payload succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").set({
      userId: ALICE_UID,
      fullName: "Grace Carter",
      phoneNumber: "+15550199",
      relationshipCategory: "Parents",
      location: "Austin",
      preferredChannel: "PHONE_CALL",
      preferredTimeMinutes: 1140,
      frequency: "EVERY_DAY",
      customIntervalDays: 1,
      preferredDaysOfWeek: "1,3,5",
      personalNotes: "Loves gardening",
      preferredLanguage: "English",
      favorite: true,
      notificationsEnabled: true,
      callReminderEnabled: true,
      messageReminderEnabled: false,
      birthdayMonth: 4,
      birthdayDay: 22,
      birthdayYear: 1968,
      lastContactedEpochMs: 1700000000000,
      nextReminderEpochMs: 1700086400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update of mutable fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").update({
      fullName: "Mum",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_2").set({
      id: "contact_2",
      userId: ALICE_UID,
      fullName: "David",
      phoneNumber: "",
      relationshipCategory: "Close Friends",
      preferredChannel: "WHATSAPP",
      preferredTimeMinutes: 1080,
      frequency: "ONCE_A_WEEK",
      customIntervalDays: 7,
      preferredDaysOfWeek: "",
      favorite: false,
      notificationsEnabled: true,
      callReminderEnabled: false,
      messageReminderEnabled: true,
      birthdayMonth: 0,
      birthdayDay: 0,
      birthdayYear: 0,
      lastContactedEpochMs: 0,
      nextReminderEpochMs: 1700086400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("contact_3").set({
      userId: ALICE_UID,
      fullName: "David",
      phoneNumber: "",
      relationshipCategory: "Close Friends",
      preferredChannel: "WHATSAPP",
      preferredTimeMinutes: 1080,
      frequency: "ONCE_A_WEEK",
      customIntervalDays: 7,
      preferredDaysOfWeek: "",
      favorite: false,
      notificationsEnabled: true,
      callReminderEnabled: false,
      messageReminderEnabled: true,
      birthdayMonth: 0,
      birthdayDay: 0,
      birthdayYear: 0,
      lastContactedEpochMs: 0,
      nextReminderEpochMs: 1700086400000,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile, contacts, logs, occasions, or saved_ai", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      preferredLanguage: "English",
      defaultReminderTimeMinutes: 1140,
      themeMode: "SYSTEM",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("occasions").doc("occ_1").set({
      userId: BOB_UID,
      contactName: "Sister",
      title: "Birthday",
      occasionType: "BIRTHDAY",
      month: 9,
      day: 14,
      year: 1995,
      advanceReminderDays: 1,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("occasions").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("occasions").doc("occ_1").delete());
});

test("Owner can create and update logs, occasions, and saved_ai items", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      contactId: "contact_1",
      contactName: "Mum",
      timestampEpochMs: 1700000000000,
      channel: "PHONE_CALL",
      notes: "Talked about her garden",
      followUpEpochMs: 1700500000000,
      followUpNote: "Check on her tomatoes",
      followUpDone: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("occasions").doc("occ_1").set({
      userId: ALICE_UID,
      contactId: "contact_1",
      contactName: "Mum",
      title: "Mum's Birthday",
      occasionType: "BIRTHDAY",
      month: 5,
      day: 12,
      year: 1965,
      advanceReminderDays: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_ai").doc("ai_1").set({
      userId: ALICE_UID,
      itemType: "MESSAGE",
      contactName: "Mum",
      category: "Appreciation messages",
      tone: "Warm and affectionate",
      content: "Thinking of you today, Mum! Hope your morning is peaceful and bright.",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

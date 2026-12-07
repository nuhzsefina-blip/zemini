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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cases").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_1").set({
      userId: ALICE_UID,
      title: "Unauthorized",
      category: "Civil",
      summary: "",
      draft: "",
      draftType: "ብይን",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("UserWorkspace: owner create, partial updates, and security boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create valid workspace
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      courtName: "ፍርድ ቤት",
      preferredModel: "gemini-4-hydrogen",
      styleGuide: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Update courtName & preferredModel
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      courtName: "የሐረሪ ከፍተኛ ፍርድ ቤት",
      preferredModel: "gemini-3.5-flash-lite",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Update styleGuide
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      styleGuide: "1. Header style...",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / invalid model / createdAt mutation / cross-user access
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredModel: "gemini-1.5-pro",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("LegalCase & CaseMessage: owner CRUD, parent check, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 10000);

  // List empty subcollection succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").get()
  );

  // Create LegalCase (no @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").set({
      userId: ALICE_UID,
      title: "መዝገብ 1234",
      category: "ፍትሐብሔር",
      summary: "",
      draft: "",
      draftType: "ብይን",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject create with extra `id` field or future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_002").set({
      id: "case_002",
      userId: ALICE_UID,
      title: "Invalid",
      category: "Civil",
      summary: "",
      draft: "",
      draftType: "ብይን",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_003").set({
      userId: ALICE_UID,
      title: "Future",
      category: "Civil",
      summary: "",
      draft: "",
      draftType: "ብይን",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );

  // Partial update summary & draft
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").update({
      summary: "የተጠቃለለ ፍሬ ነገር",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").update({
      draft: "ፍርድ ቤቱ መዝገቡን መርምሮ...",
      draftType: "ውሳኔ",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid draftType
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").update({
      draftType: "InvalidType",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Touch updatedAt when a new consultation message is posted
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").update({
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Create CaseMessage on existing parent case
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("cases").doc("case_001")
      .collection("messages").doc("msg_001")
      .set({
        userId: ALICE_UID,
        role: "user",
        text: "ሰላም ዘመናይ",
        imageCount: 2,
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Reject CaseMessage on non-existent parent case
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID)
      .collection("cases").doc("missing_case")
      .collection("messages").doc("msg_002")
      .set({
        userId: ALICE_UID,
        role: "user",
        text: "Orphaned message",
        imageCount: 0,
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cases").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cases").doc("case_001").delete()
  );
});

test("StyleDoc: owner create, list, delete, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("styleDocs").doc("doc_1").set({
      userId: ALICE_UID,
      name: "sample_ruling.txt",
      content: "በኢትዮጵያ ፌዴራላዊ ዲሞክራሲያዊ ሪፐብሊክ...",
      charCount: 38,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("styleDocs").get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("styleDocs").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("styleDocs").doc("doc_1").delete()
  );
});

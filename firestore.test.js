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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("taEntries").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("diaryEntries").doc("d1").set({
      userId: ALICE_UID,
      date: "2026-12-13",
      tag: "GENERAL",
      location: "NSZ",
      note: "Unauthorized",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid profile create and partial update succeed; ghost/immutable fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Ramesh Kumar",
      nameHindi: "रमेश कुमार",
      desig: "Tech-II (TRD)",
      empid: "12345678",
      payLevel: "L1-5",
      rate: 625,
      basic: "29200",
      payScale: "Level-4 / 2400/-",
      branch: "TRD",
      hq: "SSE/TRD/NSZ",
      division: "BHOPAL",
      activeMonth: "2026-12",
      activeDepotId: "NSZ_DEFAULT",
      fareShift: "DAY",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rate: 1000,
      payLevel: "L6-8",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: TA, Breakdown, Conveyance, Diary, DepotList & ActivityLog CRUD succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // TA Entry (NO @DocumentId id field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_1").set({
      userId: ALICE_UID,
      month: "2026-12",
      date: "2026-12-05",
      km: "45",
      slab: 0.7,
      percent: 70,
      purpose: "OHE MAINTENANCE",
      amount: 437.5,
      outTrain: "DETC150",
      outDep: "08:00",
      outArr: "09:15",
      outFrom: "NSZ",
      outTo: "ODG",
      retTrain: "DETC150",
      retDep: "16:30",
      retArr: "17:45",
      retFrom: "ODG",
      retTo: "NSZ",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Multi-leg (3 journeys in single date) TA Entry succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_multi").set({
      userId: ALICE_UID,
      month: "2026-12",
      date: "2026-12-14",
      km: "35",
      slab: 0.7,
      percent: 70,
      purpose: "OHE MAINTENANCE WORK",
      amount: 437.5,
      outTrain: "VAHAN",
      outDep: "08:00",
      outArr: "09:00",
      outFrom: "ODG",
      outTo: "MIG",
      retTrain: "BUS",
      retDep: "15:00",
      retArr: "17:30",
      retFrom: "BNI",
      retTo: "ODG",
      legs: [
        { train: "VAHAN", dep: "08:00", arr: "09:00", from: "ODG", to: "MIG" },
        { train: "BY FOOT", dep: "09:30", arr: "11:00", from: "MIG", to: "BNI" },
        { train: "BUS", dep: "15:00", arr: "17:30", from: "BNI", to: "ODG" }
      ],
      col11: "PASS NO. 48219",
      col12: "ITEM 20 REF",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can update optional col11/col12 (Pass No.) on existing TA entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_1").update({
      col11: "PASS 99881",
      col12: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized col11 (> 80 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_1").update({
      col11: "X".repeat(85),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject extra `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").doc("ta_2").set({
      id: "ta_2",
      userId: ALICE_UID,
      month: "2026-12",
      date: "2026-12-05",
      km: "45",
      slab: 0.7,
      percent: 70,
      purpose: "OHE",
      amount: 437.5,
      outTrain: "T1",
      outDep: "",
      outArr: "",
      outFrom: "NSZ",
      outTo: "ODG",
      retTrain: "T1",
      retDep: "",
      retArr: "",
      retFrom: "ODG",
      retTo: "NSZ",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Breakdown Entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("breakdownEntries").doc("bd_1").set({
      userId: ALICE_UID,
      month: "2026-12",
      date: "2026-12-06",
      time: "14:20",
      vehicle: "T/W 230051",
      place: "NSZ",
      purpose: "OHE FAULT ATTEND",
      amount: 625.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Conveyance Entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("convEntries").doc("conv_1").set({
      userId: ALICE_UID,
      month: "2026-12",
      date: "2026-12-07",
      fromStn: "NSZ",
      toStn: "CHOPRA",
      mode: "Bus",
      km: "6",
      amount: 40.0,
      purpose: "OHE WORK",
      includeReturn: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Diary Entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diaryEntries").doc("diary_1").set({
      userId: ALICE_UID,
      date: "2026-12-08",
      tag: "BREAKDOWN",
      location: "KM 810/12",
      note: "Insulator replacement completed.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Depot List
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("depotLists").doc("NSZ_DEFAULT").set({
      userId: ALICE_UID,
      title: "NSZ Rate List (Default)",
      baseFrom: "NSZ",
      routes: [{ from: "NSZ", to: "CHOPRA", km: 6, day: 40, night: 50 }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // List queries succeed on own subcollections (including empty)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("taEntries").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("activityLogs").get());
});

test("Cross-user isolation: Alice cannot read or write Bob's profile or subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const now = new Date(Date.now() - 10000);
    await context.firestore().collection("users").doc(BOB_UID).collection("taEntries").doc("bob_ta").set({
      userId: BOB_UID,
      month: "2026-12",
      date: "2026-12-05",
      km: "20",
      slab: 0.7,
      percent: 70,
      purpose: "BOBS WORK",
      amount: 437.5,
      outTrain: "123",
      outDep: "",
      outArr: "",
      outFrom: "NSZ",
      outTo: "ODG",
      retTrain: "123",
      retDep: "",
      retArr: "",
      retFrom: "ODG",
      retTo: "NSZ",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("taEntries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("taEntries").doc("bob_ta").delete());
});

test("Future timestamp tampering is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 120000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("diaryEntries").doc("d_future").set({
      userId: ALICE_UID,
      date: "2026-12-08",
      tag: "GENERAL",
      location: "NSZ",
      note: "Future timestamp attack",
      createdAt: future,
      updatedAt: future,
    })
  );
});

test("HelpDeskConfig: admin can manage Telegram link; regular user can read only", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "RNaman28@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("appConfig").doc("helpDesk").set({
      telegramUrl: "https://t.me/fakegroup",
      telegramHandle: "@fake",
      adminNotice: "hijack",
      updatedBy: "alice@example.com",
      updatedAt: now,
    })
  );

  // Reject phone-number Telegram URLs so admin mobile number stays hidden
  await assertFails(
    adminDb.collection("appConfig").doc("helpDesk").set({
      telegramUrl: "https://t.me/+917566060703",
      telegramHandle: "Private",
      adminNotice: "Should reject phone URL",
      updatedBy: "RNaman28@gmail.com",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("appConfig").doc("helpDesk").set({
      telegramUrl: "https://t.me/RailwayTaHelp",
      telegramHandle: "@RailwayTaHelp",
      adminNotice: "Official Admin Help Desk • Email: RNaman28@gmail.com",
      updatedBy: "RNaman28@gmail.com",
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("appConfig").doc("helpDesk").get());
  await assertFails(aliceDb.collection("appConfig").doc("helpDesk").update({
    telegramUrl: "https://t.me/hijacked",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("HelpFeedback: user can submit advice and read own; admin can read all and reply", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "rnaman28@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("helpFeedback").doc("fb_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      category: "FEATURE",
      message: "Please add automatic night duty allowance helper.",
      status: "NEW",
      adminReply: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot spoof status=PLANNED on create or list all feedback
  await assertFails(
    bobDb.collection("helpFeedback").doc("fb_2").set({
      userId: BOB_UID,
      userName: "Bob",
      userEmail: "bob@example.com",
      category: "FEATURE",
      message: "Test",
      status: "PLANNED",
      adminReply: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("helpFeedback").get());
  await assertFails(bobDb.collection("helpFeedback").doc("fb_1").get());

  // User can query own feedback
  await assertSucceeds(aliceDb.collection("helpFeedback").where("userId", "==", ALICE_UID).get());

  // Admin can list all feedback and post reply/status
  await assertSucceeds(adminDb.collection("helpFeedback").get());
  await assertSucceeds(
    adminDb.collection("helpFeedback").doc("fb_1").update({
      status: "PLANNED",
      adminReply: "Added to next release!",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("BillUnitMembers: staff can save billUnit and query own depot count; admin can list all depots", async () => {
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "RNaman28@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates her profile with billUnit 3603-241
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      nameHindi: "",
      desig: "Tech-II",
      empid: "1111",
      payLevel: "L1-5",
      rate: 625,
      basic: "29200",
      payScale: "Level-4 / 2400/-",
      branch: "TRD",
      hq: "SSE/TRD/BPL",
      division: "BHOPAL",
      billUnit: "3603-241",
      activeMonth: "2026-12",
      activeDepotId: "NSZ_DEFAULT",
      fareShift: "DAY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice and Bob register in billUnitMembers
  await assertSucceeds(
    aliceDb.collection("billUnitMembers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      billUnit: "3603-241",
      hq: "SSE/TRD/BPL",
      division: "BHOPAL",
      lastTaMonth: "2026-12",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("billUnitMembers").doc(BOB_UID).set({
      userId: BOB_UID,
      billUnit: "3603-299",
      hq: "SSE/TRD/ET",
      division: "BHOPAL",
      lastTaMonth: "2026-12",
      updatedAt: now,
    })
  );

  // Alice cannot spoof Bob's billUnitMembers doc
  await assertFails(
    aliceDb.collection("billUnitMembers").doc(BOB_UID).set({
      userId: BOB_UID,
      billUnit: "3603-241",
      hq: "SSE/TRD/BPL",
      division: "BHOPAL",
      lastTaMonth: "2026-12",
      updatedAt: now,
    })
  );

  // Alice can query ONLY her own Bill Unit (3603-241), NOT all or Bob's depot
  await assertSucceeds(aliceDb.collection("billUnitMembers").where("billUnit", "==", "3603-241").get());
  await assertFails(aliceDb.collection("billUnitMembers").where("billUnit", "==", "3603-299").get());
  await assertFails(aliceDb.collection("billUnitMembers").get());

  // Admin can list all depots
  await assertSucceeds(adminDb.collection("billUnitMembers").get());
});

test("HelpDeskPrivateConfig: strictly admin-only read and write; other users and spoofs denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: "RNaman28@gmail.com",
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "RNaman28@gmail.com",
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  // Unauthenticated, regular users, and unverified admin spoofs cannot read or write
  await assertFails(unauthDb.collection("appConfig").doc("helpDeskPrivate").get());
  await assertFails(aliceDb.collection("appConfig").doc("helpDeskPrivate").get());
  await assertFails(spoofAdminDb.collection("appConfig").doc("helpDeskPrivate").get());
  await assertFails(aliceDb.collection("appConfig").doc("helpDeskPrivate").set({
    privateMobile: "+919876543210",
    updatedBy: "alice@example.com",
    updatedAt: now,
  }));
  await assertFails(spoofAdminDb.collection("appConfig").doc("helpDeskPrivate").set({
    privateMobile: "+919876543210",
    updatedBy: "RNaman28@gmail.com",
    updatedAt: now,
  }));

  // Reject invalid mobile format and extra/shadow fields even for admin
  await assertFails(adminDb.collection("appConfig").doc("helpDeskPrivate").set({
    privateMobile: "not-a-number",
    updatedBy: "RNaman28@gmail.com",
    updatedAt: now,
  }));
  await assertFails(adminDb.collection("appConfig").doc("helpDeskPrivate").set({
    privateMobile: "+919876543210",
    updatedBy: "RNaman28@gmail.com",
    updatedAt: now,
    publicVisible: true,
  }));

  // Verified Admin can save, read, and update/clear private mobile number
  await assertSucceeds(adminDb.collection("appConfig").doc("helpDeskPrivate").set({
    privateMobile: "+919876543210",
    updatedBy: "RNaman28@gmail.com",
    updatedAt: now,
  }));
  await assertSucceeds(adminDb.collection("appConfig").doc("helpDeskPrivate").get());

  // Even after creation, regular users cannot read or list appConfig
  await assertFails(aliceDb.collection("appConfig").doc("helpDeskPrivate").get());
  await assertFails(aliceDb.collection("appConfig").get());

  // Admin can update/clear private number
  await assertSucceeds(adminDb.collection("appConfig").doc("helpDeskPrivate").update({
    privateMobile: "",
    updatedBy: "RNaman28@gmail.com",
    updatedAt: new Date(Date.now() - 500),
  }));
});


const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const MANAGER_UID = "manager_uid_001";
const MEMBER_UID = "member_uid_002";
const OUTSIDER_UID = "outsider_uid_999";
const MESS_ID = "mess_alpha_01";
const INVITE_CODE = "MESS26";
const MONTH_KEY = "2026-11";
const DATE_STR = "2026-11-30";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedMessAndTwoMembers() {
  const now = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("inviteCodes").doc(INVITE_CODE).set({
      code: INVITE_CODE,
      messId: MESS_ID,
      messName: "Green Villa Mess",
      creatorUid: MANAGER_UID,
      activeManagerUid: MANAGER_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("messes").doc(MESS_ID).set({
      name: "Green Villa Mess",
      inviteCode: INVITE_CODE,
      activeManagerUid: MANAGER_UID,
      activeManagerName: "Tariq",
      activeMonthKey: MONTH_KEY,
      memberUids: [MANAGER_UID, MEMBER_UID],
      monthlyManagers: { [MONTH_KEY]: "Tariq" },
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("messes").doc(MESS_ID).collection("members").doc(MANAGER_UID).set({
      uid: MANAGER_UID,
      messId: MESS_ID,
      name: "Tariq",
      photoData: "https://example.com/tariq.jpg",
      mealActive: true,
      joinedDateStr: DATE_STR,
      inviteCodeUsed: INVITE_CODE,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      messId: MESS_ID,
      name: "Nabil",
      photoData: "https://example.com/nabil.jpg",
      mealActive: true,
      joinedDateStr: DATE_STR,
      inviteCodeUsed: INVITE_CODE,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedMessAndTwoMembers();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(MANAGER_UID).get());
  await assertFails(unauth.collection("messes").doc(MESS_ID).get());
  await assertFails(unauth.collection("inviteCodes").doc(INVITE_CODE).get());
});

test("User profile PII isolation and partial update", async () => {
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    mgrDb.collection("users").doc(MANAGER_UID).set({
      uid: MANAGER_UID,
      email: "tariq@gmail.com",
      displayName: "Tariq",
      photoData: "data:image/jpeg;base64,abc",
      profileCompleted: true,
      messId: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Another user cannot read or update MANAGER's private user profile
  await assertFails(memberDb.collection("users").doc(MANAGER_UID).get());
  await assertFails(
    memberDb.collection("users").doc(MANAGER_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );

  // Owner partial update succeeds
  await assertSucceeds(
    mgrDb.collection("users").doc(MANAGER_UID).update({
      displayName: "Tariq Hasan",
      messId: MESS_ID,
      updatedAt: pastTime(1000),
    })
  );
});

test("Invite code lookup allows exact get, denies list scraping", async () => {
  await seedMessAndTwoMembers();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  await assertSucceeds(memberDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(memberDb.collection("inviteCodes").get());
});

test("Manager can create deposits, shopping, and meals; regular member cannot", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  // Manager adds deposit
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_1").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 2500.0,
      dateStr: DATE_STR,
      note: "First deposit",
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular member blocked from writing deposit or shopping or meals
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_2").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 5000.0,
      dateStr: DATE_STR,
      recordedByUid: MEMBER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_1").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Rice, Chicken & Vegetables",
      amount: 1200.0,
      buyerUid: MANAGER_UID,
      buyerName: "Tariq",
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_2").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Fake",
      amount: 100.0,
      buyerUid: MEMBER_UID,
      buyerName: "Nabil",
      dateStr: DATE_STR,
      recordedByUid: MEMBER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("meals").doc(`${MONTH_KEY}_${DATE_STR}_${MEMBER_UID}`).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      dateStr: DATE_STR,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      regularMeals: 1.5,
      guestMeals: 1.0,
      halfMeals: 1.0,
      updatedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scoped queries succeed, and so does the unfiltered list: read access now comes
  // from the mess document's live membership, not the per-record memberUids.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MEMBER_UID).get()
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").get()
  );
});

test("App query shapes: month queries succeed for members; outsiders are denied", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_q").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 2500.0,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Legacy query shape (older app builds still ship array-contains filters):
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MEMBER_UID)
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  // Members list (bundle load):
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );

  // List access is granted from the mess document's live membership, so the
  // month-only query and the unfiltered members list both succeed for members.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").get()
  );

  // An outsider borrowing a member's uid in the filter still cannot read.
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MANAGER_UID)
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
});

test("Member can create PENDING meal request; only Manager can approve", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  // Member cannot directly create APPROVED request
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_bad").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      requesterUid: MEMBER_UID,
      memberName: "Nabil",
      requestedAction: "OFF",
      effectiveDateStr: DATE_STR,
      reason: "Going home",
      status: "APPROVED",
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member creates PENDING request
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_1").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      requesterUid: MEMBER_UID,
      memberName: "Nabil",
      requestedAction: "OFF",
      effectiveDateStr: DATE_STR,
      reason: "Going home",
      status: "PENDING",
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member cannot approve their own request
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_1").update({
      status: "APPROVED",
      reviewedByUid: MEMBER_UID,
      updatedAt: pastTime(1000),
    })
  );

  // Manager approves request
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_1").update({
      status: "APPROVED",
      reviewedByUid: MANAGER_UID,
      reviewNote: "Approved",
      updatedAt: pastTime(1000),
    })
  );
});

test("Manager alerts, month report publishing, member review, and Admin transfer", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  // Manager sends low balance alert
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("alerts").doc("alert_1").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Low Mess Balance",
      message: "Balance below 500. Please deposit soon.",
      remainingBalance: 350.0,
      sentByUid: MANAGER_UID,
      sentByName: "Tariq",
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
    })
  );

  // Manager publishes month report
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      managerUid: MANAGER_UID,
      managerName: "Tariq",
      totalDeposits: 5000.0,
      totalShoppingCost: 4200.0,
      totalMeals: 60.0,
      mealRate: 70.0,
      memberSummaries: [
        { uid: MANAGER_UID, name: "Tariq", paid: 2500.0, meals: 30.0, cost: 2100.0, net: 400.0 },
        { uid: MEMBER_UID, name: "Nabil", paid: 2500.0, meals: 30.0, cost: 2100.0, net: 400.0 },
      ],
      memberUids: [MANAGER_UID, MEMBER_UID],
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Member submits rating & review
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).set({
        messId: MESS_ID,
        monthKey: MONTH_KEY,
        reviewerUid: MEMBER_UID,
        memberName: "Nabil",
        rating: 5,
        comment: "Great management this month!",
        memberUids: [MANAGER_UID, MEMBER_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Outsider blocked from reading reports or reviews
  await assertFails(outsiderDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).get());

  // Regular member cannot self-promote to Manager
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).update({
      activeManagerUid: MEMBER_UID,
      activeManagerName: "Nabil",
      updatedAt: pastTime(1000),
    })
  );

  // Active Manager transfers Admin to Member
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).update({
      activeManagerUid: MEMBER_UID,
      activeManagerName: "Nabil",
      monthlyManagers: { [MONTH_KEY]: "Nabil" },
      updatedAt: pastTime(1000),
    })
  );
});

test("Pre-create get() on non-existent meals, monthReports, and reviews succeeds for members and denies outsiders", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const mealDoc = mgrDb.collection("messes").doc(MESS_ID).collection("meals").doc(`${MONTH_KEY}_${DATE_STR}_${MANAGER_UID}`);
  await assertSucceeds(mealDoc.get());
  await assertSucceeds(mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).get());
  await assertSucceeds(memberDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).collection("reviews").doc(MEMBER_UID).get());

  await assertFails(outsiderDb.collection("messes").doc(MESS_ID).collection("meals").doc(`${MONTH_KEY}_${DATE_STR}_${MANAGER_UID}`).get());
});

test("App version metadata (/appConfig/android) allows signed-in get only, denies list and writes; member can update own mess profile", async () => {
  await seedMessAndTwoMembers();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();

  await assertFails(unauthDb.collection("appConfig").doc("android").get());
  await assertSucceeds(memberDb.collection("appConfig").doc("android").get());
  await assertFails(memberDb.collection("appConfig").get());
  await assertFails(
    mgrDb.collection("appConfig").doc("android").set({
      latestVersionCode: 2,
      latestVersionName: "2.0",
      updateUrl: "https://example.com/app.apk",
    })
  );

  // Member updates own name & photo in mess/members/{uid} (three-dot Profile Update)
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      name: "Nabil Updated",
      photoData: "data:image/jpeg;base64,updated",
      updatedAt: pastTime(1000),
    })
  );

  // Member cannot edit another member's profile
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MANAGER_UID).update({
      name: "Tampered",
      updatedAt: pastTime(1000),
    })
  );
});

test("Joining a mess requires the invite code that belongs to that mess", async () => {
  await seedMessAndTwoMembers();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();
  const messRef = outsiderDb.collection("messes").doc(MESS_ID);
  const memberRef = messRef.collection("members").doc(OUTSIDER_UID);

  const memberDoc = (code) => {
    const doc = {
      uid: OUTSIDER_UID,
      messId: MESS_ID,
      name: "Outsider",
      photoData: "data:image/jpeg;base64,abc",
      mealActive: true,
      joinedDateStr: DATE_STR,
      memberUids: [MANAGER_UID, OUTSIDER_UID],
      createdAt: now,
      updatedAt: now,
    };
    if (code !== null) doc.inviteCodeUsed = code;
    return doc;
  };
  const joinBatch = (code) => {
    const batch = outsiderDb.batch();
    batch.set(memberRef, memberDoc(code));
    batch.update(messRef, {
      memberUids: [MANAGER_UID, MEMBER_UID, OUTSIDER_UID],
      updatedAt: now,
    });
    return batch;
  };

  // A made-up code is rejected.
  await assertFails(joinBatch("WRONG1").commit());

  // Omitting the code entirely (older app builds) is rejected too.
  await assertFails(joinBatch(null).commit());

  // Appending yourself to the mess without creating a member record is rejected.
  const noMemberBatch = outsiderDb.batch();
  noMemberBatch.update(messRef, {
    memberUids: [MANAGER_UID, MEMBER_UID, OUTSIDER_UID],
    updatedAt: now,
  });
  await assertFails(noMemberBatch.commit());

  // Creating a member record without being added to the mess is rejected.
  await assertFails(outsiderDb.batch().set(memberRef, memberDoc(INVITE_CODE)).commit());

  // The real invite code works.
  await assertSucceeds(joinBatch(INVITE_CODE).commit());
});

test("Manager can create a mess, member record and invite code in one batch", async () => {
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastTime();
  const newMessId = "mess_beta_02";
  const newCode = "BETA26";

  const batch = mgrDb.batch();
  batch.set(mgrDb.collection("inviteCodes").doc(newCode), {
    code: newCode,
    messId: newMessId,
    messName: "Beta Mess",
    creatorUid: MANAGER_UID,
    activeManagerUid: MANAGER_UID,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(mgrDb.collection("messes").doc(newMessId), {
    name: "Beta Mess",
    inviteCode: newCode,
    activeManagerUid: MANAGER_UID,
    activeManagerName: "Tariq",
    activeMonthKey: MONTH_KEY,
    memberUids: [MANAGER_UID],
    monthlyManagers: { [MONTH_KEY]: "Tariq" },
    createdAt: now,
    updatedAt: now,
  });
  batch.set(mgrDb.collection("messes").doc(newMessId).collection("members").doc(MANAGER_UID), {
    uid: MANAGER_UID,
    messId: newMessId,
    name: "Tariq",
    photoData: "data:image/jpeg;base64,abc",
    mealActive: true,
    joinedDateStr: DATE_STR,
    inviteCodeUsed: newCode,
    memberUids: [MANAGER_UID],
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());
});

test("Membership lists cannot contain duplicates", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastTime();

  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("alerts").doc("alert_dup").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Low Mess Balance",
      message: "Balance below 500. Please deposit soon.",
      remainingBalance: 350.0,
      sentByUid: MANAGER_UID,
      sentByName: "Tariq",
      memberUids: [MANAGER_UID, MANAGER_UID],
      createdAt: now,
    })
  );
});

test("Legacy breakfast fields are tolerated and half meals are range-checked", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastTime();
  const legacyMessId = "mess_legacy_01";
  const legacyCode = "LEGACY";
  const mealId = `${MONTH_KEY}_${DATE_STR}_${MEMBER_UID}`;

  // Records written by older app versions still carry the breakfast fields.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const legacyNow = pastTime(20000);
    await db.collection("inviteCodes").doc(legacyCode).set({
      code: legacyCode,
      messId: legacyMessId,
      messName: "Legacy Mess",
      creatorUid: MANAGER_UID,
      activeManagerUid: MANAGER_UID,
      createdAt: legacyNow,
      updatedAt: legacyNow,
    });
    await db.collection("messes").doc(legacyMessId).set({
      name: "Legacy Mess",
      inviteCode: legacyCode,
      activeManagerUid: MANAGER_UID,
      activeManagerName: "Tariq",
      activeMonthKey: MONTH_KEY,
      breakfastEnabled: true,
      memberUids: [MANAGER_UID],
      monthlyManagers: { [MONTH_KEY]: "Tariq" },
      createdAt: legacyNow,
      updatedAt: legacyNow,
    });
    await db.collection("messes").doc(legacyMessId).collection("members").doc(MANAGER_UID).set({
      uid: MANAGER_UID,
      messId: legacyMessId,
      name: "Tariq",
      photoData: "data:image/jpeg;base64,abc",
      mealActive: true,
      joinedDateStr: DATE_STR,
      memberUids: [MANAGER_UID],
      createdAt: legacyNow,
      updatedAt: legacyNow,
    });
    await db.collection("messes").doc(MESS_ID).collection("meals").doc(mealId).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      dateStr: DATE_STR,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      regularMeals: 1.0,
      guestMeals: 0.0,
      breakfastActive: true,
      updatedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: legacyNow,
      updatedAt: legacyNow,
    });
  });

  // The manager can still update a legacy mess and a legacy meal record.
  await assertSucceeds(
    mgrDb.collection("messes").doc(legacyMessId).update({
      activeMonthKey: "2026-12",
      monthlyManagers: { [MONTH_KEY]: "Tariq", "2026-12": "Tariq" },
      updatedAt: now,
    })
  );
  const mealRef = mgrDb.collection("messes").doc(MESS_ID).collection("meals").doc(mealId);
  await assertSucceeds(
    mealRef.update({
      regularMeals: 2.0,
      guestMeals: 1.0,
      halfMeals: 1.0,
      memberName: "Nabil",
      updatedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );

  // Half meals beyond the allowed range are rejected.
  await assertFails(
    mealRef.update({
      halfMeals: 99.0,
      updatedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );
});

test("Manager can edit and delete deposits and shopping; regular members cannot", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  // Seed one deposit and one shopping entry so update/delete paths can run.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const t = pastTime(20000);
    await db.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_edit").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 1000.0,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_edit").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Rice",
      amount: 500.0,
      buyerUid: MEMBER_UID,
      buyerName: "Nabil",
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: t,
      updatedAt: t,
    });
  });

  const depositRef = mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_edit");
  const shoppingRef = mgrDb.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_edit");

  // Manager edits amount, date, note and reassigns the member.
  await assertSucceeds(
    depositRef.update({
      amount: 1500.0,
      dateStr: DATE_STR,
      note: "Top-up",
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    shoppingRef.update({
      title: "Rice (5kg)",
      amount: 650.0,
      buyerUid: MANAGER_UID,
      buyerName: "Tariq",
      dateStr: DATE_STR,
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );

  // Immutable bookkeeping fields stay frozen even for the manager.
  await assertFails(
    depositRef.update({
      monthKey: "2026-12",
      updatedAt: now,
    })
  );
  await assertFails(
    depositRef.update({
      createdAt: pastTime(99999),
      updatedAt: now,
    })
  );

  // Out-of-range and malformed values are rejected on update, not just on create.
  await assertFails(
    depositRef.update({
      amount: 0,
      updatedAt: now,
    })
  );
  await assertFails(
    shoppingRef.update({
      amount: 1000000.01,
      updatedAt: now,
    })
  );

  // Regular members and outsiders cannot edit or delete money records.
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_edit").update({
      amount: 9999.0,
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_edit").delete()
  );
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_edit").delete()
  );

  // The manager can delete; the member cannot.
  await assertSucceeds(depositRef.delete());
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_edit").delete()
  );
  await assertSucceeds(shoppingRef.delete());
});

test("Manager can republish a month report; only the reviewer can change their review", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  const reportRef = mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY);
  const reviewRef = reportRef.collection("reviews").doc(MEMBER_UID);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const t = pastTime(20000);
    await db.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      managerUid: MANAGER_UID,
      managerName: "Tariq",
      totalDeposits: 5000.0,
      totalShoppingCost: 4200.0,
      totalMeals: 60.0,
      mealRate: 70.0,
      memberSummaries: [
        { uid: MANAGER_UID, name: "Tariq", paid: 2500.0, meals: 30.0, cost: 2100.0, net: 400.0 },
        { uid: MEMBER_UID, name: "Nabil", paid: 2500.0, meals: 30.0, cost: 2100.0, net: 400.0 },
      ],
      memberUids: [MANAGER_UID, MEMBER_UID],
      publishedAt: t,
      updatedAt: t,
    });
    await db.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).set({
        messId: MESS_ID,
        monthKey: MONTH_KEY,
        reviewerUid: MEMBER_UID,
        memberName: "Nabil",
        rating: 5,
        comment: "Great management this month!",
        memberUids: [MANAGER_UID, MEMBER_UID],
        createdAt: t,
        updatedAt: t,
      });
  });

  // Manager republishes corrected totals; publishedAt must stay untouched.
  await assertSucceeds(
    reportRef.update({
      managerUid: MANAGER_UID,
      managerName: "Tariq",
      totalDeposits: 6000.0,
      totalShoppingCost: 4300.0,
      totalMeals: 64.0,
      mealRate: 67.19,
      memberSummaries: [
        { uid: MANAGER_UID, name: "Tariq", paid: 3000.0, meals: 32.0, cost: 2150.08, net: 849.92 },
        { uid: MEMBER_UID, name: "Nabil", paid: 3000.0, meals: 32.0, cost: 2150.08, net: 849.92 },
      ],
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );

  // A regular member cannot alter the published report.
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).update({
      mealRate: 1.0,
      updatedAt: now,
    })
  );

  // The reviewer updates their own rating and comment.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).update({
        rating: 4,
        comment: "Good, but the rate could be lower.",
        memberName: "Nabil",
        updatedAt: now,
      })
  );

  // Not even the manager can rewrite someone else's rating.
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).update({
        rating: 1,
        updatedAt: now,
      })
  );

  // The manager can only backfill the membership list on a review.
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).update({
        memberUids: [MANAGER_UID, MEMBER_UID],
        updatedAt: now,
      })
  );
});

test("Manager can backfill memberUids on alerts and meal requests; members cannot", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const t = pastTime(20000);
    await db.collection("messes").doc(MESS_ID).collection("alerts").doc("alert_backfill").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Low Mess Balance",
      message: "Balance below 500. Please deposit soon.",
      remainingBalance: 350.0,
      sentByUid: MANAGER_UID,
      sentByName: "Tariq",
      memberUids: [MANAGER_UID],
      createdAt: t,
    });
    await db.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_backfill").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      requesterUid: MEMBER_UID,
      memberName: "Nabil",
      requestedAction: "OFF",
      effectiveDateStr: DATE_STR,
      status: "APPROVED",
      reviewedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID],
      createdAt: t,
      updatedAt: t,
    });
  });

  const alertRef = mgrDb.collection("messes").doc(MESS_ID).collection("alerts").doc("alert_backfill");
  const requestRef = mgrDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_backfill");

  // Alerts allow only the memberUids list to change (no other field, no updatedAt).
  await assertSucceeds(alertRef.update({ memberUids: [MANAGER_UID, MEMBER_UID] }));
  await assertFails(alertRef.update({ message: "Edited by manager", memberUids: [MANAGER_UID, MEMBER_UID] }));

  // Meal requests allow only memberUids + updatedAt on an already-reviewed request.
  await assertSucceeds(
    requestRef.update({
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );
  // Status tampering after approval is impossible.
  await assertFails(
    requestRef.update({
      status: "PENDING",
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );

  // Regular members can do neither.
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("alerts").doc("alert_backfill").update({
      memberUids: [MANAGER_UID, MEMBER_UID],
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_backfill").update({
      memberUids: [MANAGER_UID, MEMBER_UID],
      updatedAt: now,
    })
  );
});

test("Members who join later read older records; records cannot smuggle outsider UIDs", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const lateDb = testEnv.authenticatedContext("late_uid_003").firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  // Seed a deposit written before LATE_UID joined — its memberUids array does
  // not contain the new member, and join never backfills old records.
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("messes").doc(MESS_ID).update({
      memberUids: [MANAGER_UID, MEMBER_UID, "late_uid_003"],
      updatedAt: now,
    });
    await db.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_old").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 700.0,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    });
  });

  // The late member's uid is not on the record, but mess membership grants read.
  await assertSucceeds(
    lateDb.collection("messes").doc(MESS_ID).collection("deposits").get()
  );
  await assertSucceeds(
    lateDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertSucceeds(
    lateDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_old").get()
  );
  await assertSucceeds(
    lateDb.collection("messes").doc(MESS_ID).collection("members").get()
  );

  // Outsiders still cannot read, whatever filter they borrow.
  await assertFails(outsiderDb.collection("messes").doc(MESS_ID).collection("deposits").get());

  // A member cannot create a record whose memberUids includes an outsider.
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_smuggle").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      requesterUid: MEMBER_UID,
      memberName: "Nabil",
      requestedAction: "OFF",
      effectiveDateStr: DATE_STR,
      status: "PENDING",
      memberUids: [MANAGER_UID, MEMBER_UID, OUTSIDER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Even the manager cannot inject an outsider into a record's memberUids.
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_smuggle").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 100.0,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID, OUTSIDER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Only the mess's active manager can mint invite codes for it", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  const inviteDoc = (creator) => ({
    code: "NEW26",
    messId: MESS_ID,
    messName: "Green Villa Mess",
    creatorUid: creator,
    activeManagerUid: creator,
    createdAt: now,
    updatedAt: now,
  });

  // The active manager can mint an additional code for their own mess.
  await assertSucceeds(mgrDb.collection("inviteCodes").doc("NEW26").set(inviteDoc(MANAGER_UID)));
  // A regular member cannot mint one.
  await assertFails(memberDb.collection("inviteCodes").doc("MEM26").set(inviteDoc(MEMBER_UID)));
  // An outsider cannot mint one either.
  await assertFails(outsiderDb.collection("inviteCodes").doc("OUT26").set(inviteDoc(OUTSIDER_UID)));
});

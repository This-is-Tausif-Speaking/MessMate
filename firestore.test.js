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
      photoData: "data:image/jpeg;base64,tariq",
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
      photoData: "data:image/jpeg;base64,nabil",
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

  // Both legacy memberUids-scoped and parent-authorized list queries succeed for mess members.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MEMBER_UID).get()
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").get()
  );
});

test("App query shapes: memberUids-scoped month queries succeed, month-only queries fail", async () => {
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

  // The exact query the Android app runs for the live month:
  // memberUids array-contains + monthKey equality.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MEMBER_UID)
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  // Members list (bundle load) with the same scoping.
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );

  // Parent-mess authorization allows legitimate members to list without memberUids filters
  // (preventing newly joined members from missing historical records).
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").get()
  );

  // An outsider borrowing a member's uid in the filter or running month-only queries still fails.
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("memberUids", "array-contains", MANAGER_UID)
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("members").get()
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

test("N-T01/N-T02: memberUids outsider injection and manager omission are rejected", async () => {
  await seedMessAndTwoMembers();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastTime();

  const baseReq = {
    messId: MESS_ID,
    monthKey: MONTH_KEY,
    requesterUid: MEMBER_UID,
    memberName: "Nabil",
    requestedAction: "OFF",
    effectiveDateStr: DATE_STR,
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
  };

  // Injecting outsider UID fails
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_bad1").set({
      ...baseReq,
      memberUids: [MEMBER_UID, MANAGER_UID, OUTSIDER_UID],
    })
  );

  // Omitting active manager fails
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_bad2").set({
      ...baseReq,
      memberUids: [MEMBER_UID],
    })
  );

  // Omitting self fails
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_bad3").set({
      ...baseReq,
      memberUids: [MANAGER_UID],
    })
  );

  // Review injecting outsider fails
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).set({
        messId: MESS_ID,
        monthKey: MONTH_KEY,
        reviewerUid: MEMBER_UID,
        memberName: "Nabil",
        rating: 5,
        comment: "Great",
        memberUids: [MEMBER_UID, MANAGER_UID, OUTSIDER_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  // Outsider still cannot read legitimate subcollection docs
  await assertFails(outsiderDb.collection("messes").doc(MESS_ID).collection("mealRequests").get());
});

test("N-T03: Removed members lose write access to their own member card and past reviews", async () => {
  await seedMessAndTwoMembers();
  const now = pastTime(8000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).set({
        messId: MESS_ID,
        monthKey: MONTH_KEY,
        reviewerUid: MEMBER_UID,
        memberName: "Nabil",
        rating: 5,
        comment: "Good month",
        memberUids: [MANAGER_UID, MEMBER_UID],
        createdAt: now,
        updatedAt: now,
      });
    // Remove MEMBER_UID from parent mess membership
    await db.collection("messes").doc(MESS_ID).update({
      memberUids: [MANAGER_UID],
      updatedAt: now,
    });
  });

  const removedDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  await assertFails(
    removedDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      name: "Defaced",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    removedDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY)
      .collection("reviews").doc(MEMBER_UID).update({
        rating: 1,
        comment: "Revenge",
        memberName: "Nabil",
        updatedAt: pastTime(1000),
      })
  );
});

test("N-T04/N-T05: inviteCodes hijacking and non-member manager transfer are rejected", async () => {
  await seedMessAndTwoMembers();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastTime();

  // Outsider cannot bind a fake invite code to victim's messId
  await assertFails(
    outsiderDb.collection("inviteCodes").doc("HIJACK").set({
      code: "HIJACK",
      messId: MESS_ID,
      messName: "Fake Mess",
      creatorUid: OUTSIDER_UID,
      activeManagerUid: OUTSIDER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager cannot transfer invite code ownership to a non-member UID
  await assertFails(
    mgrDb.collection("inviteCodes").doc(INVITE_CODE).update({
      activeManagerUid: OUTSIDER_UID,
      updatedAt: now,
    })
  );
});

test("N-T06/N-T07/N-T08: Dates, ex-member deposit updates, and meal step checks", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const now = pastTime();

  // Impossible calendar date (Feb 31) rejected
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_feb31").set({
      messId: MESS_ID,
      monthKey: "2026-02",
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 500,
      dateStr: "2026-02-31",
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // dateStr outside monthKey rejected
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("shopping").doc("shop_mismatch").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      title: "Rice",
      amount: 500,
      buyerUid: MANAGER_UID,
      buyerName: "Tariq",
      dateStr: "2026-10-15",
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Deposit attributed to outsider rejected on create
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_outsider").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: OUTSIDER_UID,
      memberName: "Ghost",
      amount: 500,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Manager can still update an ex-member's existing deposit without changing memberUid
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_ex").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: "ex_member_uid",
      memberName: "Ex Member",
      amount: 1000,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: pastTime(9000),
      updatedAt: pastTime(9000),
    });
  });
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_ex").update({
      amount: 1200,
      updatedAt: now,
    })
  );

  // Arbitrary fractional meal count (1.37) rejected; whole/half Kotlin Doubles accepted
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("meals").doc(`${MONTH_KEY}_${DATE_STR}_${MEMBER_UID}`).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      dateStr: DATE_STR,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      regularMeals: 1.37,
      guestMeals: 0.0,
      halfMeals: 0.0,
      updatedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("N-T09/N-T10/N-T11/N-T12/N-T15: monthReports managerUid, photoData schemes, users.messId, next-month mealRequests, and 3rd member history", async () => {
  await seedMessAndTwoMembers();
  const mgrDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const now = pastTime();

  // Spoofed managerUid on monthReport rejected
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      managerUid: OUTSIDER_UID,
      managerName: "Fake",
      totalDeposits: 1000,
      totalShoppingCost: 800,
      totalMeals: 20,
      mealRate: 40,
      memberSummaries: [],
      memberUids: [MANAGER_UID, MEMBER_UID],
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Unbounded report total rejected
  await assertFails(
    mgrDb.collection("messes").doc(MESS_ID).collection("monthReports").doc(MONTH_KEY).set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      managerUid: MANAGER_UID,
      managerName: "Tariq",
      totalDeposits: 999999999,
      totalShoppingCost: 800,
      totalMeals: 20,
      mealRate: 40,
      memberSummaries: [],
      memberUids: [MANAGER_UID, MEMBER_UID],
      publishedAt: now,
      updatedAt: now,
    })
  );

  // Malicious/cleartext photoData rejected
  for (const badPhoto of ["http://evil.example/a.png", "https://evil.example/track.png", "javascript:alert(1)", "not-an-image"]) {
    await assertFails(
      memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
        photoData: badPhoto,
        updatedAt: now,
      })
    );
  }

  // Valid Google avatar photoData accepted
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      photoData: "https://lh3.googleusercontent.com/a/valid_avatar_token",
      updatedAt: now,
    })
  );

  // Invalid users.messId containing slash rejected
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      email: "nabil@example.com",
      displayName: "Nabil",
      photoData: "data:image/jpeg;base64,nabil",
      profileCompleted: true,
      messId: "",
      createdAt: pastTime(8000),
      updatedAt: pastTime(8000),
    });
  });
  await assertFails(
    memberDb.collection("users").doc(MEMBER_UID).update({
      messId: "../evil",
      updatedAt: now,
    })
  );

  // Next-month effectiveDateStr on mealRequest stays valid until Step 4 client cutover (N-06)
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("mealRequests").doc("req_next_month").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      requesterUid: MEMBER_UID,
      memberName: "Nabil",
      requestedAction: "OFF",
      effectiveDateStr: "2026-12-05",
      status: "PENDING",
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Seed historical deposit before 3rd member joins
  await assertSucceeds(
    mgrDb.collection("messes").doc(MESS_ID).collection("deposits").doc("dep_hist").set({
      messId: MESS_ID,
      monthKey: MONTH_KEY,
      memberUid: MEMBER_UID,
      memberName: "Nabil",
      amount: 1500,
      dateStr: DATE_STR,
      recordedByUid: MANAGER_UID,
      memberUids: [MANAGER_UID, MEMBER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3rd member joins using current client's [manager, self] payload and can read historical deposit
  const thirdUid = "member_uid_003";
  const thirdDb = testEnv.authenticatedContext(thirdUid).firestore();
  const joinBatch = thirdDb.batch();
  joinBatch.set(thirdDb.collection("messes").doc(MESS_ID).collection("members").doc(thirdUid), {
    uid: thirdUid,
    messId: MESS_ID,
    name: "Hasan",
    photoData: "data:image/jpeg;base64,hasan",
    mealActive: true,
    joinedDateStr: DATE_STR,
    inviteCodeUsed: INVITE_CODE,
    memberUids: [MANAGER_UID, thirdUid],
    createdAt: now,
    updatedAt: now,
  });
  joinBatch.update(thirdDb.collection("messes").doc(MESS_ID), {
    memberUids: [MANAGER_UID, MEMBER_UID, thirdUid],
    updatedAt: now,
  });
  await assertSucceeds(joinBatch.commit());

  const histSnap = await assertSucceeds(
    thirdDb.collection("messes").doc(MESS_ID).collection("deposits")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  if (histSnap.size !== 1) {
    throw new Error(`Expected 3rd member to see 1 historical deposit, got ${histSnap.size}`);
  }
});

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "superadmin@gymbook.in";
const OWNER_A_UID = "owner_a_uid";
const OWNER_A_EMAIL = "ownera@gymbook.in";
const STAFF_A_UID = "staff_a_uid";
const STAFF_A_EMAIL = "staffa@gymbook.in";
const OWNER_B_UID = "owner_b_uid";
const OWNER_B_EMAIL = "ownerb@gymbook.in";
const STRANGER_UID = "stranger_uid";
const STRANGER_EMAIL = "stranger@gymbook.in";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function daysFromNowTimestamp(days) {
  return new Date(Date.now() + days * 24 * 60 * 60 * 1000);
}

function serverTs() {
  return new Date(Date.now() - 1000);
}

async function seedBaseFixtures({
  gymStatus = "active",
  paidUntilDays = 30,
  includeGymB = false,
} = {}) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("superAdmins").doc(ADMIN_EMAIL).set({ note: "Primary Admin" });

    await db.collection("gyms").doc("gym_a").set({
      name: "Iron Fitness",
      ownerEmail: OWNER_A_EMAIL,
      staffEmails: [STAFF_A_EMAIL],
      status: gymStatus,
      paidUntil: daysFromNowTimestamp(paidUntilDays),
      plan: "yearly",
      createdAt: daysFromNowTimestamp(-30),
      updatedAt: daysFromNowTimestamp(-1),
      brandColor: "blue",
      referralCode: "IRON100",
      referredBy: "",
      notes: "Seeded gym A",
    });

    await db.collection("gymUsers").doc(OWNER_A_EMAIL).set({
      gymId: "gym_a",
      role: "owner",
      createdAt: daysFromNowTimestamp(-30),
      updatedAt: daysFromNowTimestamp(-1),
    });

    await db.collection("gymUsers").doc(STAFF_A_EMAIL).set({
      gymId: "gym_a",
      role: "staff",
      createdAt: daysFromNowTimestamp(-20),
      updatedAt: daysFromNowTimestamp(-1),
    });

    await db.collection("gyms").doc("gym_a").collection("members").doc("mem_1").set({
      name: "Rahul Sharma",
      deleted: false,
      createdAt: daysFromNowTimestamp(-10),
      updatedAt: daysFromNowTimestamp(-1),
    });

    await db.collection("gyms").doc("gym_a").collection("payments").doc("pay_1").set({
      memberId: "mem_1",
      amount: 1000,
      receiptNo: "RCP-0001",
      deleted: false,
      createdAt: daysFromNowTimestamp(-10),
      updatedAt: daysFromNowTimestamp(-10),
    });

    if (includeGymB) {
      await db.collection("gyms").doc("gym_b").set({
        name: "Titan Gym",
        ownerEmail: OWNER_B_EMAIL,
        staffEmails: [],
        status: "active",
        paidUntil: daysFromNowTimestamp(30),
        plan: "monthly",
        createdAt: daysFromNowTimestamp(-10),
        updatedAt: daysFromNowTimestamp(-1),
      });
      await db.collection("gymUsers").doc(OWNER_B_EMAIL).set({
        gymId: "gym_b",
        role: "owner",
        createdAt: daysFromNowTimestamp(-10),
        updatedAt: daysFromNowTimestamp(-1),
      });
    }
  });
}

function authedDb(uid, email, verified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: verified })
    .firestore();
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

test("Unauthenticated caller is denied on all collections", async () => {
  await seedBaseFixtures();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("superAdmins").doc(ADMIN_EMAIL).get());
  await assertFails(unauth.collection("gymUsers").doc(OWNER_A_EMAIL).get());
  await assertFails(unauth.collection("gyms").doc("gym_a").get());
  await assertFails(unauth.collection("gyms").doc("gym_a").collection("members").get());
  await assertFails(unauth.collection("accessRequests").doc(STRANGER_UID).get());
  await assertFails(unauth.collection("config").doc("app").get());
});

test("Email spoofing with email_verified=false is denied", async () => {
  await seedBaseFixtures();
  const spoofAdmin = authedDb(ADMIN_UID, ADMIN_EMAIL, false);
  const spoofOwner = authedDb(OWNER_A_UID, OWNER_A_EMAIL, false);
  await assertFails(spoofAdmin.collection("gyms").get());
  await assertFails(spoofOwner.collection("gymUsers").doc(OWNER_A_EMAIL).get());
  await assertFails(spoofOwner.collection("gyms").doc("gym_a").collection("members").get());
});

test("superAdmins doc: self can get only, cannot list or write", async () => {
  await seedBaseFixtures();
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);

  await assertSucceeds(adminDb.collection("superAdmins").doc(ADMIN_EMAIL).get());
  await assertFails(adminDb.collection("superAdmins").get());
  await assertFails(ownerDb.collection("superAdmins").doc(ADMIN_EMAIL).get());
  await assertFails(ownerDb.collection("superAdmins").doc(OWNER_A_EMAIL).set({ note: "hack" }));
});

test("Super Admin can create/manage gyms, gymUsers, referralCodes, config/app", async () => {
  await seedBaseFixtures();
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertSucceeds(adminDb.collection("gyms").get());
  await assertSucceeds(
    adminDb.collection("gyms").doc("gym_new").set({
      name: "Gold Gym",
      ownerEmail: "gold@gym.in",
      staffEmails: [],
      status: "active",
      paidUntil: daysFromNowTimestamp(30),
      plan: "monthly",
      createdAt: serverTs(),
      updatedAt: serverTs(),
      brandColor: "blue",
      referralCode: "GOLD01",
      referredBy: "",
      notes: "",
    })
  );
  await assertSucceeds(
    adminDb.collection("gymUsers").doc("gold@gym.in").set({
      gymId: "gym_new",
      role: "owner",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDb.collection("referralCodes").doc("GOLD01").set({
      gymId: "gym_new",
      gymName: "Gold Gym",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDb.collection("config").doc("app").set({
      supportWhatsApp: "919999999999",
      trialDays: 7,
      rewardMonths: 1,
      updatedAt: serverTs(),
    })
  );
});

test("CRITICAL PRIVACY: Super Admin CANNOT read or write any gym business subcollection", async () => {
  await seedBaseFixtures();
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("members").get());
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("members").doc("mem_1").get());
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("payments").get());
  await assertFails(
    adminDb.collection("gyms").doc("gym_a").collection("members").doc("mem_hack").set({
      name: "Injected",
      deleted: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
});

test("Gym Owner can update only branding fields; Staff cannot update gym; cross-gym isolated", async () => {
  await seedBaseFixtures({ includeGymB: true });
  const ownerADb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  const staffADb = authedDb(STAFF_A_UID, STAFF_A_EMAIL);
  const ownerBDb = authedDb(OWNER_B_UID, OWNER_B_EMAIL);

  // Owner A updates branding -> succeeds
  await assertSucceeds(
    ownerADb.collection("gyms").doc("gym_a").update({
      name: "Iron Fitness Pro",
      brandColor: "emerald",
      updatedAt: serverTs(),
    })
  );

  // Owner A tries to extend paidUntil or change status -> fails
  await assertFails(
    ownerADb.collection("gyms").doc("gym_a").update({
      paidUntil: daysFromNowTimestamp(3650),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    ownerADb.collection("gyms").doc("gym_a").update({
      status: "suspended",
      updatedAt: serverTs(),
    })
  );

  // Staff A cannot update gym branding
  await assertFails(
    staffADb.collection("gyms").doc("gym_a").update({
      name: "Hacked Name",
      updatedAt: serverTs(),
    })
  );

  // Cross-gym isolation: Owner B cannot read gym_a or gym_a subcollections
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").get());
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").collection("members").get());
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").collection("payments").get());
});

test("License enforcement: active & 5-day grace allowed; suspended & >5-day expired blocked", async () => {
  // Case 1: within 5-day grace (paidUntil = 2 days ago) -> allowed
  await seedBaseFixtures({ gymStatus: "active", paidUntilDays: -2 });
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  await assertSucceeds(ownerDb.collection("gyms").doc("gym_a").collection("members").get());
  await assertSucceeds(
    ownerDb.collection("gyms").doc("gym_a").collection("members").doc("mem_grace").set({
      name: "Grace Member",
      deleted: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Case 2: past 5-day grace (paidUntil = 6 days ago) -> blocked on subcollections
  await testEnv.clearFirestore();
  await seedBaseFixtures({ gymStatus: "active", paidUntilDays: -6 });
  await assertSucceeds(ownerDb.collection("gyms").doc("gym_a").get()); // Can still read license status
  await assertFails(ownerDb.collection("gyms").doc("gym_a").collection("members").get());
  await assertFails(
    ownerDb.collection("gyms").doc("gym_a").collection("members").doc("mem_exp").set({
      name: "Blocked",
      deleted: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Case 3: suspended -> blocked on subcollections
  await testEnv.clearFirestore();
  await seedBaseFixtures({ gymStatus: "suspended", paidUntilDays: 30 });
  await assertSucceeds(ownerDb.collection("gyms").doc("gym_a").get());
  await assertFails(ownerDb.collection("gyms").doc("gym_a").collection("members").get());
});

test("Payments subcollection is append-only (create ok, update/delete denied)", async () => {
  await seedBaseFixtures();
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);

  await assertSucceeds(
    ownerDb.collection("gyms").doc("gym_a").collection("payments").doc("pay_new").set({
      memberId: "mem_1",
      amount: 1200,
      receiptNo: "RCP-0002",
      deleted: false,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    ownerDb.collection("gyms").doc("gym_a").collection("payments").doc("pay_1").update({
      amount: 9999,
    })
  );
  await assertFails(
    ownerDb.collection("gyms").doc("gym_a").collection("payments").doc("pay_1").delete()
  );
});

test("AccessRequests: stranger can submit & edit while pending, cannot self-approve, admin can approve/reject", async () => {
  await seedBaseFixtures();
  const strangerDb = authedDb(STRANGER_UID, STRANGER_EMAIL);
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  // Cannot self-approve on create
  await assertFails(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).set({
      uid: STRANGER_UID,
      name: "Rohan",
      gymName: "Power Zone",
      phone: "9876543210",
      city: "Jaipur",
      email: STRANGER_EMAIL,
      status: "approved",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Valid pending request creation
  await assertSucceeds(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).set({
      uid: STRANGER_UID,
      name: "Rohan",
      gymName: "Power Zone",
      phone: "9876543210",
      city: "Jaipur",
      email: STRANGER_EMAIL,
      referralCode: "",
      status: "pending",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Can update city while pending
  await assertSucceeds(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).update({
      city: "Delhi",
      updatedAt: serverTs(),
    })
  );

  // Cannot list other accessRequests
  await assertFails(strangerDb.collection("accessRequests").get());

  // Super Admin can reject with rejectedAt
  await assertSucceeds(
    adminDb.collection("accessRequests").doc(STRANGER_UID).update({
      status: "rejected",
      rejectionReason: "Duplicate phone",
      rejectedAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // After rejection, user cannot edit
  await assertFails(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).update({
      city: "Mumbai",
      updatedAt: serverTs(),
    })
  );
});

test("Phase 12A: Super Admin atomic approve batch succeeds once, blocks double-approve, normal user denied, reject & reopen work", async () => {
  await seedBaseFixtures();
  const strangerDb = authedDb(STRANGER_UID, STRANGER_EMAIL);
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertSucceeds(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).set({
      uid: STRANGER_UID,
      name: "Vikas Singh",
      gymName: "Metro Barbell",
      phone: "9811122233",
      city: "Lucknow",
      email: STRANGER_EMAIL,
      referralCode: "IRON100",
      status: "pending",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Normal user cannot approve or reject access requests
  await assertFails(
    ownerDb.collection("accessRequests").doc(STRANGER_UID).update({
      status: "approved",
      gymId: "gym_rogue",
      approvedAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertFails(
    strangerDb.collection("accessRequests").doc(STRANGER_UID).update({
      status: "rejected",
      rejectionReason: "hack",
      rejectedAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Super Admin executes atomic approve batch: gyms + referralCodes + gymUsers + accessRequests
  const newGymId = "gym_metro_1";
  const newRefCode = "METR1234";
  const batch = adminDb.batch();
  batch.set(adminDb.collection("gyms").doc(newGymId), {
    name: "Metro Barbell",
    ownerEmail: STRANGER_EMAIL,
    staffEmails: ["staff_metro@gymbook.in"],
    status: "active",
    paidUntil: daysFromNowTimestamp(14),
    plan: "trial",
    brandColor: "blue",
    referralCode: newRefCode,
    referredBy: "gym_a",
    notes: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.set(adminDb.collection("referralCodes").doc(newRefCode), {
    gymId: newGymId,
    gymName: "Metro Barbell",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.set(adminDb.collection("gymUsers").doc(STRANGER_EMAIL), {
    gymId: newGymId,
    role: "owner",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.set(adminDb.collection("gymUsers").doc("staff_metro@gymbook.in"), {
    gymId: newGymId,
    role: "staff",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  batch.update(adminDb.collection("accessRequests").doc(STRANGER_UID), {
    status: "approved",
    approvedAt: serverTs(),
    gymId: newGymId,
    updatedAt: serverTs(),
  });
  await assertSucceeds(batch.commit());

  // Approving twice MUST be blocked
  await assertFails(
    adminDb.collection("accessRequests").doc(STRANGER_UID).update({
      status: "approved",
      gymId: "gym_dup_2",
      approvedAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Reopen flow on a rejected request works cleanly
  const req2Uid = "stranger_uid_2";
  const req2Db = authedDb(req2Uid, "req2@gymbook.in");
  await assertSucceeds(
    req2Db.collection("accessRequests").doc(req2Uid).set({
      uid: req2Uid,
      name: "Amit Patel",
      gymName: "Fit Hub",
      phone: "9922334455",
      city: "Surat",
      email: "req2@gymbook.in",
      referralCode: "",
      status: "pending",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDb.collection("accessRequests").doc(req2Uid).update({
      status: "rejected",
      rejectionReason: "Incomplete details",
      rejectedAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    adminDb.collection("accessRequests").doc(req2Uid).update({
      status: "pending",
      rejectionReason: "",
      updatedAt: serverTs(),
    })
  );

  // Super Admin STILL cannot read newly created gym's business subcollections
  await assertFails(adminDb.collection("gyms").doc(newGymId).collection("members").get());
  await assertFails(adminDb.collection("gyms").doc(newGymId).collection("payments").get());
  await assertFails(adminDb.collection("gyms").doc(newGymId).collection("settings").doc("app").get());
});

test("Phase 11 settings sync: owner can read/write settings/app; staff can read only; Super Admin denied", async () => {
  await seedBaseFixtures();
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  const staffDb = authedDb(STAFF_A_UID, STAFF_A_EMAIL);
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertSucceeds(
    ownerDb.collection("gyms").doc("gym_a").collection("settings").doc("app").set({
      gymName: "Iron Fitness",
      receiptPrefix: "GB-",
      updatedBy: OWNER_A_EMAIL,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(ownerDb.collection("gyms").doc("gym_a").collection("settings").doc("app").get());
  await assertSucceeds(staffDb.collection("gyms").doc("gym_a").collection("settings").doc("app").get());
  await assertFails(
    staffDb.collection("gyms").doc("gym_a").collection("settings").doc("app").set({
      gymName: "Staff Override",
      updatedAt: serverTs(),
    })
  );
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("settings").doc("app").get());
});

test("Multi-Business Phase 1: owner cannot change businessType, Super Admin can change businessType, trial gym can sync", async () => {
  await seedBaseFixtures({ gymStatus: "trial", paidUntilDays: 14 });
  const ownerDb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  // Trial business can read/write subcollections
  await assertSucceeds(
    ownerDb.collection("gyms").doc("gym_a").collection("members").doc("mem_trial").set({
      name: "Trial Member",
      deleted: false,
      updatedBy: OWNER_A_EMAIL,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Owner can update profile/GST fields
  await assertSucceeds(
    ownerDb.collection("gyms").doc("gym_a").update({
      gstNumber: "27ABCDE1234F1Z5",
      gstEnabled: true,
      updatedAt: serverTs(),
    })
  );

  // Owner CANNOT change businessType
  await assertFails(
    ownerDb.collection("gyms").doc("gym_a").update({
      businessType: "pharmacy",
      updatedAt: serverTs(),
    })
  );

  // Super Admin CAN change businessType
  await assertSucceeds(
    adminDb.collection("gyms").doc("gym_a").update({
      businessType: "tuition",
      updatedAt: serverTs(),
    })
  );
});

test("Multi-Business Phase 1: atomic self-signup batch succeeds when autoApprove=true and fails when autoApprove=false or >30d trial", async () => {
  await seedBaseFixtures();
  const newDb = authedDb("new_uid_1", "newbiz@example.in");
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  // 1. Disallowed if trial > 30 days
  const badBatch = newDb.batch();
  badBatch.set(newDb.collection("gyms").doc("biz_self_1"), {
    name: "Sunrise Tuition",
    ownerEmail: "newbiz@example.in",
    staffEmails: [],
    businessType: "tuition",
    status: "trial",
    paidUntil: daysFromNowTimestamp(60),
    plan: "trial",
    referralCode: "SUNR1234",
    referredBy: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  badBatch.set(newDb.collection("gymUsers").doc("newbiz@example.in"), {
    gymId: "biz_self_1",
    role: "owner",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  badBatch.set(newDb.collection("referralCodes").doc("SUNR1234"), {
    gymId: "biz_self_1",
    gymName: "Sunrise Tuition",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  await assertFails(badBatch.commit());

  // 2. Allowed with <= 30d trial when autoApprove is true/unset
  const goodBatch = newDb.batch();
  goodBatch.set(newDb.collection("gyms").doc("biz_self_1"), {
    name: "Sunrise Tuition",
    ownerEmail: "newbiz@example.in",
    staffEmails: [],
    businessType: "tuition",
    status: "trial",
    paidUntil: daysFromNowTimestamp(14),
    plan: "trial",
    referralCode: "SUNR1234",
    referredBy: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  goodBatch.set(newDb.collection("gymUsers").doc("newbiz@example.in"), {
    gymId: "biz_self_1",
    role: "owner",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  goodBatch.set(newDb.collection("referralCodes").doc("SUNR1234"), {
    gymId: "biz_self_1",
    gymName: "Sunrise Tuition",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  await assertSucceeds(goodBatch.commit());

  // 3. When autoApprove = false, new user cannot self-signup
  await assertSucceeds(
    adminDb.collection("config").doc("app").set({
      autoApprove: false,
      trialDays: 14,
      updatedAt: serverTs(),
    })
  );
  const newDb2 = authedDb("new_uid_2", "newbiz2@example.in");
  const blockedBatch = newDb2.batch();
  blockedBatch.set(newDb2.collection("gyms").doc("biz_self_2"), {
    name: "MedPlus Pharma",
    ownerEmail: "newbiz2@example.in",
    staffEmails: [],
    businessType: "pharmacy",
    status: "trial",
    paidUntil: daysFromNowTimestamp(14),
    plan: "trial",
    referralCode: "MEDP1234",
    referredBy: "",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  blockedBatch.set(newDb2.collection("gymUsers").doc("newbiz2@example.in"), {
    gymId: "biz_self_2",
    role: "owner",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  blockedBatch.set(newDb2.collection("referralCodes").doc("MEDP1234"), {
    gymId: "biz_self_2",
    gymName: "MedPlus Pharma",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  await assertFails(blockedBatch.commit());
});

test("Multi-Business Phase A: shop subcollections isolated per tenant and denied to Super Admin", async () => {
  await seedBaseFixtures({ includeGymB: true });
  const ownerADb = authedDb(OWNER_A_UID, OWNER_A_EMAIL);
  const staffADb = authedDb(STAFF_A_UID, STAFF_A_EMAIL);
  const ownerBDb = authedDb(OWNER_B_UID, OWNER_B_EMAIL);
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertSucceeds(
    ownerADb.collection("gyms").doc("gym_a").collection("shopItems").doc("item_1").set({
      name: "Paracetamol 500mg",
      salePrice: 30,
      deleted: false,
      updatedBy: OWNER_A_EMAIL,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(
    ownerADb.collection("gyms").doc("gym_a").collection("shopCustomers").doc("cust_1").set({
      name: "Ramesh Kumar",
      phone: "9876543210",
      currentBalance: 250,
      deleted: false,
      updatedBy: OWNER_A_EMAIL,
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(staffADb.collection("gyms").doc("gym_a").collection("shopItems").get());
  await assertSucceeds(staffADb.collection("gyms").doc("gym_a").collection("shopCustomers").get());

  // Cross-tenant isolation
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").collection("shopItems").get());
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").collection("shopCustomers").get());
  await assertFails(ownerBDb.collection("gyms").doc("gym_a").collection("shopBills").get());

  // Super Admin strictly denied on all shop subcollections
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("shopItems").get());
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("shopCustomers").get());
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("shopBills").get());
  await assertFails(adminDb.collection("gyms").doc("gym_a").collection("shopSuppliers").get());

  // Hard deletes denied
  await assertFails(
    ownerADb.collection("gyms").doc("gym_a").collection("shopItems").doc("item_1").delete()
  );
});

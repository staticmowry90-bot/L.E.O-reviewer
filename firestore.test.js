const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "my-app-491819";
const DATABASE_ID = "ai-studio-android-leorevie-2624d60d-f7fa-4e01-b127-892287ce3ecc";

let testEnv;

function pastTs() {
  return new Date(Date.now() - 1000);
}

describe("L.E.O reviewer Firestore Security Rules", () => {
  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8085,
        rules: fs.readFileSync("firestore.rules", "utf8"),
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  it("denies all unauthenticated reads and writes across sync collections", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
    await assertFails(anonDb.collection("users/alice/devices").where("ownerId", "==", "alice").limit(100).get());
    await assertFails(anonDb.doc("users/alice/dossiers/dos-1").get());
    await assertFails(
      anonDb.doc("users/alice/devices/dev-1").set({
        ownerId: "alice",
        deviceName: "Pixel 9",
        platform: "android",
        createdAt: pastTs(),
        lastSyncedAt: pastTs(),
      })
    );
  });

  it("enforces owner isolation on devices (create, rename update, list, cross-user deny)", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);
    const created = pastTs();

    await assertSucceeds(
      aliceDb.doc("users/alice/devices/dev-android-1").set({
        ownerId: "alice",
        deviceName: "Pixel 9 Pro",
        platform: "android",
        createdAt: created,
        lastSyncedAt: created,
      })
    );

    await assertSucceeds(
      aliceDb
        .collection("users/alice/devices")
        .where("ownerId", "==", "alice")
        .limit(100)
        .get()
    );

    await assertSucceeds(
      aliceDb.doc("users/alice/devices/dev-android-1").update({
        deviceName: "Work Phone",
        lastSyncedAt: pastTs(),
      })
    );

    // Reject immutable createdAt tamper
    await assertFails(
      aliceDb.doc("users/alice/devices/dev-android-1").update({
        deviceName: "Tampered",
        createdAt: new Date(Date.now() - 50000),
      })
    );

    // Reject cross-user read, list, write, delete
    await assertFails(bobDb.doc("users/alice/devices/dev-android-1").get());
    await assertFails(
      bobDb.collection("users/alice/devices").where("ownerId", "==", "alice").limit(100).get()
    );
    await assertFails(bobDb.doc("users/alice/devices/dev-android-1").delete());
  });

  it("validates dossiers with dvChargeDetail, lautenbergFlag, and https:// citation URL", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const ts = pastTs();

    const validDossier = {
      ownerId: "alice",
      fullName: "Jordan A. Brooks",
      badgeNumber: "PPD-418",
      department: "Portland Police Department",
      city: "Portland",
      stateCode: "ME",
      zipCode: "04101",
      rank: "Officer",
      employmentStatus: "DECERTIFIED",
      yearsOfService: 7,
      destination: "local",
      incidentId: "inc-dv-101",
      category: "DOMESTIC_VIOLENCE",
      incidentTitle: "Misdemeanor Domestic Violence Assault Conviction",
      date: "2025-03-14",
      docketNumber: "CUMCD-CR-2025-00412",
      caseStatus: "CONVICTED",
      verificationStatus: "CONVICTED_DECERTIFIED",
      summary: "Convicted of misdemeanor domestic violence assault; permanent PFA entered.",
      dvChargeDetail: "Class D Domestic Violence Assault; Permanent Protection From Abuse (PFA) Order",
      lautenbergFlag: true,
      sourceId: "src-dv-101",
      sourceOrigin: "OFFICIAL_PUBLIC_RECORD",
      sourceTitle: "Maine MCJA Revocation & Unified Criminal Docket",
      sourcePublisher: "Maine Criminal Justice Academy",
      sourceUrl: "https://www.maine.gov/dps/mcja",
      publishedDate: "2025-03-15",
      isCommunitySubmitted: true,
      createdAt: ts,
      updatedAt: ts,
    };

    await assertSucceeds(aliceDb.doc("users/alice/dossiers/off-usr-1").set(validDossier));
    await assertSucceeds(
      aliceDb.collection("users/alice/dossiers").where("ownerId", "==", "alice").limit(100).get()
    );

    // Reject http:// (non-https) citation URL
    await assertFails(
      aliceDb.doc("users/alice/dossiers/off-usr-bad-url").set({
        ...validDossier,
        sourceUrl: "http://insecure.example.com/record",
      })
    );

    // Reject non-boolean lautenbergFlag
    await assertFails(
      aliceDb.doc("users/alice/dossiers/off-usr-bad-flag").set({
        ...validDossier,
        lautenbergFlag: "yes",
      })
    );
  });

  it("validates appendedIncidents, appendedLinks, iceReports, iceVotes, and iceMisconduct", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);
    const ts = pastTs();

    await assertSucceeds(
      aliceDb.doc("users/alice/appendedIncidents/inc-usr-2").set({
        ownerId: "alice",
        officerId: "off-me-01",
        incidentId: "inc-usr-2",
        category: "DOMESTIC_VIOLENCE",
        title: "Temporary Restraining Order & Firearm Surrender",
        date: "2026-01-20",
        docketNumber: "YORK-PA-2026-0091",
        caseStatus: "PENDING",
        verificationStatus: "PENDING_INDICTED",
        summary: "Temporary PFA order issued pending hearing.",
        dvChargeDetail: "Temporary Protection From Abuse Order",
        lautenbergFlag: false,
        sourceId: "src-usr-2",
        sourceOrigin: "OFFICIAL_PUBLIC_RECORD",
        sourceTitle: "York County District Court Docket",
        sourcePublisher: "Maine Judicial Branch",
        sourceUrl: "https://www.courts.maine.gov/",
        publishedDate: "2026-01-21",
        isCommunitySubmitted: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    await assertSucceeds(
      aliceDb.doc("users/alice/appendedLinks/src-usr-3").set({
        ownerId: "alice",
        incidentId: "inc-usr-2",
        origin: "SOCIAL_MEDIA_VIDEO",
        title: "Press Herald Court Coverage",
        publisher: "Portland Press Herald",
        url: "https://www.pressherald.com/",
        publishedDate: "2026-01-22",
        isCommunitySubmitted: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    await assertSucceeds(
      aliceDb.doc("users/alice/iceReports/ice-usr-1").set({
        ownerId: "alice",
        activityType: "CHECKPOINT",
        city: "Portland",
        stateCode: "ME",
        zipCode: "04101",
        neighborhood: "Commercial St",
        latitude: 43.6591,
        longitude: -70.2568,
        timestampMillis: Date.now() - 5000,
        description: "Two unmarked SUVs staged near bus terminal.",
        verificationTier: "COMMUNITY_REPORTED",
        upvotes: 1,
        disputes: 0,
        userVote: 1,
        sourceOrigin: "SOCIAL_MEDIA_VIDEO",
        sourceLabel: "Anonymous Field Report",
        sourceUrl: "",
        isCommunitySubmitted: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    await assertSucceeds(
      aliceDb.doc("users/alice/iceVotes/ice-usr-1").set({
        ownerId: "alice",
        reportId: "ice-usr-1",
        userVote: 1,
        upvotes: 2,
        disputes: 0,
        verificationTier: "COMMUNITY_REPORTED",
        createdAt: ts,
        updatedAt: ts,
      })
    );

    await assertSucceeds(
      aliceDb.doc("users/alice/iceMisconduct/icem-usr-1").set({
        ownerId: "alice",
        division: "ICE_ERO",
        category: "DETENTION_ABUSE_MEDICAL_NEGLECT",
        title: "DHS OIG Unannounced Detention Inspection Findings",
        facilityOrLocation: "Adelanto ICE Processing Center",
        stateCode: "CA",
        docketOrOigNumber: "OIG-24-31",
        date: "2025-05-11",
        verificationStatus: "SUBSTANTIATED_SETTLED",
        summary: "DHS OIG documented medical care delays and segregation violations.",
        sourceUrl: "https://www.oig.dhs.gov/reports",
        sourceTitle: "DHS OIG Inspection Report",
        sourcePublisher: "DHS Office of Inspector General",
        sourceLinksJson: "[]",
        isCommunitySubmitted: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );

    // Query with ownerId + limit(100) succeeds for owner and fails for Bob
    await assertSucceeds(
      aliceDb.collection("users/alice/iceMisconduct").where("ownerId", "==", "alice").limit(100).get()
    );
    await assertFails(
      bobDb.collection("users/alice/iceMisconduct").where("ownerId", "==", "alice").limit(100).get()
    );
    // Reject non-https citation in iceMisconduct
    await assertFails(
      aliceDb.doc("users/alice/iceMisconduct/icem-bad").set({
        ownerId: "alice",
        division: "ICE_ERO",
        category: "EXCESSIVE_FORCE_WARRANTLESS_RAIDS",
        title: "Bad URL Test",
        stateCode: "TX",
        date: "2025-06-01",
        verificationStatus: "VERIFIED_NEWS_ACCUSATION",
        summary: "Should fail because URL is not https.",
        sourceUrl: "http://example.com/bad",
        createdAt: ts,
        updatedAt: ts,
      })
    );
  });
});

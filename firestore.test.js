const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "fdbs862@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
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

function validTitlePayload(createdBy, created = pastDate(5000)) {
  return {
    title: "Karanlık Sular",
    description: "İstanbul Boğazı'nda geçen gizemli polisiye dizi.",
    type: "series",
    category: "Polisiye",
    posterUrl: "https://example.com/poster.jpg",
    bannerUrl: "https://example.com/banner.jpg",
    trailerUrl: "https://example.com/trailer.mp4",
    videoUrl: "https://example.com/ep1.m3u8",
    cast: ["Ahmet Kaya", "Elif Demir"],
    releaseYear: 2026,
    durationMinutes: 52,
    rating: "16+",
    channelId: "ch_primedizi",
    channelName: "PrimeDizi Orijinal",
    viewCount: 0,
    likeCount: 0,
    featured: true,
    trending: true,
    offlineAvailable: true,
    createdBy,
    createdAt: created,
    updatedAt: created,
  };
}

function validChannelPayload(createdBy, created = pastDate(5000)) {
  return {
    name: "PrimeDizi TV",
    description: "7/24 Kesintisiz Dizi ve Film Yayını",
    avatarUrl: "https://example.com/avatar.jpg",
    bannerUrl: "https://example.com/chbanner.jpg",
    subscriberCount: 0,
    liveStreamUrl: "https://example.com/live.m3u8",
    liveNow: true,
    currentProgramTitle: "Gece Kuşağı: Karanlık Sular",
    nextProgramTitle: "Sabah Sineması",
    scheduleSummary: "7/24 Canlı Yayın",
    createdBy,
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated requests are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("titles").get());
  await assertFails(unauth.collection("channels").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("titles").doc("t1").set(validTitlePayload(ADMIN_UID))
  );
});

test("User profile PII isolation and role escalation protection", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();

  const now = pastDate();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      photoUrl: "https://example.com/a.jpg",
      role: "user",
      banned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-escalation to admin must fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "admin",
      banned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user PII read or user list scraping must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Owner can update displayName/photoUrl but not role
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Yıldız",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(400),
    })
  );
});

test("Server-side admin enforcement and email spoofing prevention", async () => {
  const realAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  // Spoofed unverified email and normal user must fail to publish titles
  await assertFails(
    spoofedAdminDb.collection("titles").doc("title_1").set(validTitlePayload("spoof_uid"))
  );
  await assertFails(
    aliceDb.collection("titles").doc("title_1").set(validTitlePayload(ALICE_UID))
  );

  // Real verified admin succeeds
  await assertSucceeds(
    realAdminDb.collection("titles").doc("title_1").set(validTitlePayload(ADMIN_UID))
  );

  // Extra @DocumentId 'id' field must fail
  await assertFails(
    realAdminDb.collection("titles").doc("title_2").set({
      id: "title_2",
      ...validTitlePayload(ADMIN_UID),
    })
  );
});

test("Episodes, atomic likes, view counts, and comments with replies", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true })
    .firestore();

  await assertSucceeds(
    adminDb.collection("titles").doc("title_1").set(validTitlePayload(ADMIN_UID))
  );

  const now = pastDate(3000);
  await assertSucceeds(
    adminDb.collection("titles").doc("title_1").collection("episodes").doc("ep_1").set({
      titleId: "title_1",
      seasonNumber: 1,
      episodeNumber: 1,
      title: "1. Bölüm: Başlangıç",
      description: "İlk bölüm özeti",
      durationMinutes: 48,
      thumbnailUrl: "https://example.com/ep1.jpg",
      videoUrl: "https://example.com/ep1.mp4",
      viewCount: 0,
      offlineAvailable: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot create episode
  await assertFails(
    aliceDb.collection("titles").doc("title_1").collection("episodes").doc("ep_2").set({
      titleId: "title_1",
      seasonNumber: 1,
      episodeNumber: 2,
      title: "Hack Episode",
      description: "",
      durationMinutes: 10,
      thumbnailUrl: "",
      videoUrl: "https://example.com/hack.mp4",
      viewCount: 0,
      offlineAvailable: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // View count increment by +1 succeeds, +100 fails
  await assertSucceeds(
    aliceDb.collection("titles").doc("title_1").update({ viewCount: 1 })
  );
  await assertFails(
    aliceDb.collection("titles").doc("title_1").update({ viewCount: 100 })
  );

  // Standalone likeCount tampering without likes/{uid} fails
  await assertFails(
    aliceDb.collection("titles").doc("title_1").update({ likeCount: 1 })
  );

  // Atomic batch like + likeCount increment succeeds
  const likeBatch = aliceDb.batch();
  likeBatch.set(
    aliceDb.collection("titles").doc("title_1").collection("likes").doc(ALICE_UID),
    { userId: ALICE_UID, createdAt: pastDate(500) }
  );
  likeBatch.update(aliceDb.collection("titles").doc("title_1"), { likeCount: 1 });
  await assertSucceeds(likeBatch.commit());

  // Comment & threaded reply
  await assertSucceeds(
    aliceDb.collection("titles").doc("title_1").collection("comments").doc("c_1").set({
      titleId: "title_1",
      parentCommentId: "",
      userId: ALICE_UID,
      authorName: "Alice",
      authorPhotoUrl: "",
      text: "Harika bir dizi!",
      likeCount: 0,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("titles").doc("title_1").collection("comments").doc("c_2").set({
      titleId: "title_1",
      parentCommentId: "c_1",
      userId: BOB_UID,
      authorName: "Bob",
      authorPhotoUrl: "",
      text: "Kesinlikle katılıyorum!",
      likeCount: 0,
      createdAt: pastDate(400),
      updatedAt: pastDate(400),
    })
  );
  // Bob cannot delete Alice's comment, Admin can
  await assertFails(
    bobDb.collection("titles").doc("title_1").collection("comments").doc("c_1").delete()
  );
  await assertSucceeds(
    adminDb.collection("titles").doc("title_1").collection("comments").doc("c_1").delete()
  );
});

test("Channels, Live TV EPG schedule, live chat, and atomic subscriptions", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true })
    .firestore();

  await assertSucceeds(
    adminDb.collection("channels").doc("ch_1").set(validChannelPayload(ADMIN_UID))
  );
  await assertSucceeds(
    adminDb.collection("channels").doc("ch_1").collection("schedule").doc("prog_1").set({
      channelId: "ch_1",
      title: "Ana Haber Bülteni",
      description: "Günün gelişmeleri",
      startTimeLabel: "19:00",
      endTimeLabel: "20:00",
      category: "Haber",
      sortOrder: 1,
      liveProgram: true,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Live chat
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_1").collection("chat").doc("msg_1").set({
      channelId: "ch_1",
      userId: ALICE_UID,
      authorName: "Alice",
      authorPhotoUrl: "",
      message: "Canlı yayın süper!",
      createdAt: pastDate(500),
    })
  );

  // Atomic subscribe
  const subBatch = aliceDb.batch();
  subBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("ch_1"),
    {
      channelId: "ch_1",
      channelName: "PrimeDizi TV",
      avatarUrl: "https://example.com/avatar.jpg",
      createdAt: pastDate(500),
    }
  );
  subBatch.update(aliceDb.collection("channels").doc("ch_1"), { subscriberCount: 1 });
  await assertSucceeds(subBatch.commit());
});

test("User-scoped subcollections (watchlist, history, playlists, notifications) isolate cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("title_1").set({
      titleId: "title_1",
      titleName: "Karanlık Sular",
      posterUrl: "",
      titleType: "series",
      favorite: true,
      watchLater: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("title_1").set({
      titleId: "title_1",
      episodeId: "ep_1",
      titleName: "Karanlık Sular",
      episodeTitle: "1. Bölüm",
      posterUrl: "",
      videoUrl: "https://example.com/ep1.mp4",
      positionMs: 120000,
      durationMs: 3000000,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      name: "Hafta Sonu Maratonu",
      description: "En sevilen bölümler",
      titleIds: ["title_1"],
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user access must fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watchlist").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
});

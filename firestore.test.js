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
const CHARLIE_UID = "charlie_789";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any Luma collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      username: "alice",
      bio: "",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile creation, update, follower counter increment, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Mercer",
      username: "alicemercer",
      bio: "Golden hour hunter",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner updates bio
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Analog film & architecture",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot increment followersCount without a matching follower doc
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      followersCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can atomically create follower doc and increment Alice's followersCount by +1
  const followBatch = bobDb.batch();
  followBatch.set(
    bobDb.collection("users").doc(ALICE_UID).collection("followers").doc(BOB_UID),
    { followerUid: BOB_UID, createdAt: new Date(Date.now() - 1000) }
  );
  followBatch.update(bobDb.collection("users").doc(ALICE_UID), {
    followersCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(followBatch.commit());

  // Bob cannot jump followersCount by +5 or modify bio
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      followersCount: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Posts & Reels: create, public query, unfiltered list fail, likes & comments atomicity bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorUsername: "alicemercer",
      authorName: "Alice Mercer",
      templateKey: "editorial_arch",
      filterId: "warm",
      caption: "Morning shadows in the courtyard #architecture",
      location: "Lisbon",
      tags: ["architecture", "goldenhour"],
      category: "Architecture",
      likesCount: 0,
      commentsCount: 0,
      mediaType: "POST",
      visibility: "PUBLIC",
      createdAt: past,
    })
  );

  // Aligned list query succeeds, unfiltered list fails
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("posts").get());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("posts").doc("post_future").set({
      authorId: ALICE_UID,
      authorUsername: "alicemercer",
      authorName: "Alice Mercer",
      templateKey: "editorial_arch",
      filterId: "original",
      caption: "Future",
      tags: [],
      category: "Minimal",
      likesCount: 0,
      commentsCount: 0,
      mediaType: "POST",
      visibility: "PUBLIC",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot increment likesCount without creating a matching like record
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({ likesCount: 1 })
  );

  // Bob atomically likes Alice's post and increments counter by +1
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID),
    { userId: BOB_UID, createdAt: past }
  );
  likeBatch.update(bobDb.collection("posts").doc("post_1"), { likesCount: 1 });
  await assertSucceeds(likeBatch.commit());

  // Bob cannot delete Alice's post or jump likesCount
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertFails(bobDb.collection("posts").doc("post_1").update({ likesCount: 10 }));

  // Bob comments and increments commentsCount by +1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      authorId: BOB_UID,
      authorUsername: "bob_photo",
      text: "Stunning light!",
      visibility: "PUBLIC",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({ commentsCount: 1 })
  );
});

test("Stories allow appending own viewerId but block wiping existing viewers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("s_1").set({
      authorId: ALICE_UID,
      authorUsername: "alicemercer",
      templateKey: "editorial_arch",
      caption: "Morning light",
      viewerIds: [],
      visibility: "PUBLIC",
      createdAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("stories").doc("s_1").update({ viewerIds: [BOB_UID] })
  );
  await assertFails(
    bobDb.collection("stories").doc("s_1").update({ viewerIds: [CHARLIE_UID] })
  );
});

test("Private saved posts, notifications, and conversations enforce strict participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice saves a post; Bob cannot read it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved").doc("post_1").set({
      postId: "post_1",
      savedAt: past,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved").get());

  // Bob creates a notification for Alice; Alice reads and marks seen
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorUsername: "bob_photo",
      type: "LIKE",
      targetPostId: "post_1",
      previewText: "liked your post",
      seen: false,
      createdAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({ seen: true })
  );
  await assertFails(charlieDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  // Conversation between Alice and Bob; Charlie cannot read or message
  await assertSucceeds(
    aliceDb.collection("conversations").doc("alice_123_bob_456").set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      participantUsernames: { [ALICE_UID]: "alice", [BOB_UID]: "bob" },
      lastMessageText: "Hey Bob!",
      lastSenderId: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("alice_123_bob_456").get()
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc("alice_123_bob_456").collection("messages").doc("m_1").set({
      senderId: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      text: "Hey Bob!",
      likedBy: [],
      createdAt: past,
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("alice_123_bob_456").collection("messages").where("participantUids", "array-contains", CHARLIE_UID).get()
  );
});

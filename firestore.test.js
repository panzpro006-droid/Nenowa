const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_123";
const VIEWER_UID = "viewer_456";
const OTHER_UID = "other_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function verifiedCtx(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email: email || `${uid}@example.com`,
    email_verified: true,
  });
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

test("Unauthenticated user cannot create live stream or chat message", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    unauth.collection("liveStreams").doc("stream_1").set({
      hostId: HOST_UID,
      hostName: "Host",
      title: "Evening Jam",
      category: "music",
      status: "live",
      cameraMuted: false,
      micMuted: false,
      viewerCount: 0,
      likesCount: 0,
      startedAt: now,
      updatedAt: now,
    })
  );
});

test("Verified creator can start live stream, update controls, and end broadcast", async () => {
  const hostDb = verifiedCtx(HOST_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    hostDb.collection("liveStreams").doc("stream_1").set({
      hostId: HOST_UID,
      hostName: "DJ Nova",
      hostUsername: "djnova",
      hostVerified: false,
      title: "Late Night Afrobeats Set",
      description: "Requests open in live chat",
      category: "music",
      status: "live",
      streamUrl: "https://example.com/live/stream.m3u8",
      cameraMuted: false,
      micMuted: false,
      viewerCount: 0,
      likesCount: 0,
      startedAt: now,
      updatedAt: now,
    })
  );

  // Reject non-HTTPS streamUrl
  await assertFails(
    hostDb.collection("liveStreams").doc("stream_1").update({
      streamUrl: "http://insecure.example.com/stream.m3u8",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host can mute mic and pin message
  await assertSucceeds(
    hostDb.collection("liveStreams").doc("stream_1").update({
      micMuted: true,
      pinnedMessage: "Welcome everyone! Drop your city.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host can end broadcast
  await assertSucceeds(
    hostDb.collection("liveStreams").doc("stream_1").update({
      status: "ended",
      endedAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Viewers can join presence, chat, like, and cannot hijack host fields", async () => {
  const hostDb = verifiedCtx(HOST_UID).firestore();
  const viewerDb = verifiedCtx(VIEWER_UID).firestore();
  const otherDb = verifiedCtx(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    hostDb.collection("liveStreams").doc("stream_2").set({
      hostId: HOST_UID,
      hostName: "Creator",
      title: "Q&A Session",
      category: "talk",
      status: "live",
      cameraMuted: false,
      micMuted: false,
      viewerCount: 0,
      likesCount: 0,
      startedAt: now,
      updatedAt: now,
    })
  );

  // Viewer cannot end someone else's stream
  await assertFails(
    viewerDb.collection("liveStreams").doc("stream_2").update({
      status: "ended",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Viewer can increment viewerCount by 1 and likesCount by up to 25
  await assertSucceeds(
    viewerDb.collection("liveStreams").doc("stream_2").update({
      viewerCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    viewerDb.collection("liveStreams").doc("stream_2").update({
      likesCount: 5,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Excess like spike rejected
  await assertFails(
    viewerDb.collection("liveStreams").doc("stream_2").update({
      likesCount: 500,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Viewer presence
  await assertSucceeds(
    viewerDb.collection("liveStreams").doc("stream_2").collection("viewers").doc(VIEWER_UID).set({
      uid: VIEWER_UID,
      displayName: "Amara",
      photoURL: "",
      joinedAt: now,
      lastPingAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    otherDb.collection("liveStreams").doc("stream_2").collection("viewers").doc(VIEWER_UID).update({
      displayName: "Spoofed",
      lastPingAt: new Date(Date.now() - 400),
    })
  );

  // Live chat create & host moderation delete
  await assertSucceeds(
    viewerDb.collection("liveStreams").doc("stream_2").collection("messages").doc("msg_1").set({
      streamId: "stream_2",
      senderId: VIEWER_UID,
      senderName: "Amara",
      senderPhoto: "",
      senderVerified: false,
      type: "chat",
      text: "Great energy!",
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    otherDb.collection("liveStreams").doc("stream_2").collection("messages").doc("msg_1").delete()
  );
  await assertSucceeds(
    hostDb.collection("liveStreams").doc("stream_2").collection("messages").doc("msg_1").delete()
  );
});

test("Status stories: public rejected, unauth denied, followers/private valid creates enforced", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const hostDb = verifiedCtx(HOST_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const expires = new Date(Date.now() + 24 * 60 * 60 * 1000);

  await assertFails(
    unauthDb.collection("stories").doc("story_unauth").set({
      authorId: HOST_UID,
      authorName: "Nova",
      type: "text",
      text: "Hello",
      bgGradient: "violet",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Public status MUST be rejected
  await assertFails(
    hostDb.collection("stories").doc("story_public_rejected").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "text",
      text: "Public status should fail",
      bgGradient: "violet",
      privacy: "public",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Missing privacy MUST be rejected
  await assertFails(
    hostDb.collection("stories").doc("story_missing_privacy").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "text",
      text: "No privacy should fail",
      bgGradient: "violet",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Valid followers-only text story
  await assertSucceeds(
    hostDb.collection("stories").doc("story_text").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "text",
      text: "Good morning Nenowa followers!",
      bgGradient: "violet",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Empty text story rejected
  await assertFails(
    hostDb.collection("stories").doc("story_empty_text").set({
      authorId: HOST_UID,
      authorName: "Nova",
      type: "text",
      text: "",
      bgGradient: "violet",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Photo story without mediaUrl rejected; with mediaUrl succeeds
  await assertFails(
    hostDb.collection("stories").doc("story_photo_missing").set({
      authorId: HOST_UID,
      authorName: "Nova",
      type: "photo",
      text: "Caption",
      bgGradient: "violet",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );
  await assertSucceeds(
    hostDb.collection("stories").doc("story_photo").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "photo",
      text: "Studio vibe",
      mediaUrl: "https://res.cloudinary.com/demo/image/upload/sample.jpg",
      bgGradient: "ocean",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Video story with initial nonzero viewsCount rejected; valid private video succeeds
  await assertFails(
    hostDb.collection("stories").doc("story_video_bad_views").set({
      authorId: HOST_UID,
      authorName: "Nova",
      type: "video",
      text: "Teaser",
      mediaUrl: "https://example.com/clip.mp4",
      privacy: "followers",
      viewsCount: 10,
      expiresAt: expires,
      createdAt: now,
    })
  );
  await assertSucceeds(
    hostDb.collection("stories").doc("story_video").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "video",
      text: "Stage clip",
      mediaUrl: "https://example.com/clip.mp4",
      bgGradient: "sunset",
      privacy: "private",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );
});

test("Status stories: followers can read/view, non-followers denied, owner edit/delete enforced", async () => {
  const hostDb = verifiedCtx(HOST_UID).firestore();
  const viewerDb = verifiedCtx(VIEWER_UID).firestore();
  const otherDb = verifiedCtx(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  const expires = new Date(Date.now() + 24 * 60 * 60 * 1000);

  // VIEWER follows HOST; OTHER does not
  await assertSucceeds(
    viewerDb.collection("follows").doc(`${VIEWER_UID}_${HOST_UID}`).set({
      followerId: VIEWER_UID,
      followingId: HOST_UID,
      createdAt: now,
    })
  );

  await assertSucceeds(
    hostDb.collection("stories").doc("story_live").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "text",
      text: "Followers only update",
      bgGradient: "violet",
      privacy: "followers",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  await assertSucceeds(
    hostDb.collection("stories").doc("story_secret").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorPhoto: "",
      type: "text",
      text: "Only me note",
      bgGradient: "sunset",
      privacy: "private",
      viewsCount: 0,
      expiresAt: expires,
      createdAt: now,
    })
  );

  // Unauthenticated, non-follower, and private reads denied
  await assertFails(unauthDb.collection("stories").doc("story_live").get());
  await assertFails(otherDb.collection("stories").doc("story_live").get());
  await assertFails(otherDb.collection("stories").where("authorId", "==", HOST_UID).where("privacy", "==", "followers").get());
  await assertFails(viewerDb.collection("stories").doc("story_secret").get());

  // Owner and follower can read followers-only story
  await assertSucceeds(hostDb.collection("stories").doc("story_live").get());
  await assertSucceeds(hostDb.collection("stories").doc("story_secret").get());
  await assertSucceeds(viewerDb.collection("stories").doc("story_live").get());
  await assertSucceeds(viewerDb.collection("stories").where("authorId", "==", HOST_UID).where("privacy", "==", "followers").get());

  // Owner cannot update story back to public
  await assertFails(
    hostDb.collection("stories").doc("story_live").update({
      text: "Trying public",
      privacy: "public",
      bgGradient: "violet",
    })
  );

  // Viewer cannot edit caption
  await assertFails(
    viewerDb.collection("stories").doc("story_live").update({
      text: "Hijacked",
    })
  );

  // Owner can edit caption, privacy, and gradient
  await assertSucceeds(
    hostDb.collection("stories").doc("story_live").update({
      text: "Updated followers status",
      privacy: "followers",
      bgGradient: "emerald",
    })
  );

  // Non-follower cannot record view or bump viewsCount
  await assertFails(
    otherDb.collection("stories").doc("story_live").collection("viewers").doc(OTHER_UID).set({
      uid: OTHER_UID,
      displayName: "Stranger",
      photoURL: "",
      viewedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    otherDb.collection("stories").doc("story_live").update({
      viewsCount: 1,
    })
  );

  // Follower records view receipt + increments viewsCount by 1
  await assertSucceeds(
    viewerDb.collection("stories").doc("story_live").collection("viewers").doc(VIEWER_UID).set({
      uid: VIEWER_UID,
      displayName: "Amara",
      photoURL: "",
      viewedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    viewerDb.collection("stories").doc("story_live").update({
      viewsCount: 1,
    })
  );
  await assertFails(
    viewerDb.collection("stories").doc("story_live").update({
      viewsCount: 99,
    })
  );

  // Only story owner can list viewers
  await assertSucceeds(
    hostDb.collection("stories").doc("story_live").collection("viewers").get()
  );
  await assertFails(
    otherDb.collection("stories").doc("story_live").collection("viewers").get()
  );

  // Only owner can delete
  await assertFails(otherDb.collection("stories").doc("story_live").delete());
  await assertSucceeds(hostDb.collection("stories").doc("story_live").delete());
});

test("Posts composer: valid post with hashtags & audience succeeds; invalid visibility fails", async () => {
  const hostDb = verifiedCtx(HOST_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    hostDb.collection("posts").doc("post_1").set({
      authorId: HOST_UID,
      authorName: "Nova",
      authorUsername: "nova",
      authorPhoto: "",
      authorVerified: false,
      type: "photo",
      text: "New drop #nenowa #creators",
      mediaUrl: "https://res.cloudinary.com/demo/image/upload/sample.jpg",
      mediaTitle: "Cover Art",
      soundUrl: "",
      soundTitle: "",
      linkUrl: "",
      hashtags: ["nenowa", "creators"],
      visibility: "followers",
      status: "published",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    hostDb.collection("posts").doc("post_bad_vis").set({
      authorId: HOST_UID,
      authorName: "Nova",
      type: "text",
      text: "Invalid visibility",
      visibility: "friends_only",
      status: "published",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

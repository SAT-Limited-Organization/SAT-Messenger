const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_sat_123";
const BOB_UID = "bob_sat_456";
const CHARLIE_UID = "charlie_sat_789";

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

test("Unauthenticated user: cannot read users profile", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Authenticated user: can create their own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Smith",
      email: "alice@satlimited.com",
      statusMessage: "Senior Solutions Architect",
      isOnline: true,
      createdAt: new Date(),
    })
  );
});

test("Authenticated user: cannot forge someone else's profile", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Imposter",
      email: "fake@satlimited.com",
      createdAt: new Date(),
    })
  );
});

test("Chat membership: member can read chat, non-member cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("chats").doc("chat_1").set({
      id: "chat_1",
      type: "direct",
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("chats").doc("chat_1").get());

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());
});

test("Chat messages: member can create message, non-member cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      id: "msg_1",
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hello team SAT!",
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      createdAt: new Date(),
    })
  );

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_2").set({
      id: "msg_2",
      chatId: "chat_1",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Trespassing message",
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    })
  );
});

test("Chat messages: member can send sticker and gif messages, invalid type denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").collection("messages").doc("msg_sticker").set({
      id: "msg_sticker",
      chatId: "chat_media",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Ship It",
      type: "sticker",
      attachmentUrl: "sat_sticker://sat_rocket",
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      deleted: false,
      createdAt: new Date(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").collection("messages").doc("msg_gif").set({
      id: "msg_gif",
      chatId: "chat_media",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "",
      type: "gif",
      attachmentUrl: "sat_gif://gif_rocket_launch",
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      deleted: false,
      createdAt: new Date(),
    })
  );

  await assertFails(
    aliceDb.collection("chats").doc("chat_media").collection("messages").doc("msg_bad_type").set({
      id: "msg_bad_type",
      chatId: "chat_media",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Bad type",
      type: "executable",
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    })
  );
});

test("Chat messages: member can add emoji reactions, non-member cannot", async () => {
  const msgDate = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      id: "msg_1",
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hello team SAT!",
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      createdAt: msgDate,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      "reactions.bob_sat_456": "👍",
    })
  );

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      "reactions.charlie_sat_789": "❤️",
    })
  );
});

test("Flexible Channels: follower can post only when allowFollowerPosts is true and subscribed", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("channels").doc("chan_broadcast").set({
      id: "chan_broadcast",
      name: "Exec Broadcast",
      category: "Announcements",
      isPublic: true,
      allowFollowerPosts: false,
      allowReactions: true,
      inviteCode: "CHN-EXEC01",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      subscriberIds: [ALICE_UID, BOB_UID],
      followerCount: 2,
      createdAt: new Date(),
    });
    await db.collection("channels").doc("chan_open").set({
      id: "chan_open",
      name: "Open Engineering",
      category: "Engineering",
      isPublic: false,
      allowFollowerPosts: true,
      allowReactions: true,
      inviteCode: "CHN-ENG002",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      subscriberIds: [ALICE_UID, BOB_UID],
      followerCount: 2,
      createdAt: new Date(),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Bob is follower, NOT admin -> denied on admin-only broadcast channel
  await assertFails(
    bobDb.collection("channels").doc("chan_broadcast").collection("posts").doc("p1").set({
      id: "p1",
      channelId: "chan_broadcast",
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Unauthorized broadcast",
      reactions: {},
      createdAt: new Date(),
    })
  );

  // Bob is follower on open channel -> allowed to post
  await assertSucceeds(
    bobDb.collection("channels").doc("chan_open").collection("posts").doc("p2").set({
      id: "p2",
      channelId: "chan_open",
      authorId: BOB_UID,
      authorName: "Bob",
      text: "Engineering status update!",
      reactions: {},
      createdAt: new Date(),
    })
  );

  // Charlie is NOT following open channel -> denied to post
  await assertFails(
    charlieDb.collection("channels").doc("chan_open").collection("posts").doc("p3").set({
      id: "p3",
      channelId: "chan_open",
      authorId: CHARLIE_UID,
      authorName: "Charlie",
      text: "Not subscribed",
      reactions: {},
      createdAt: new Date(),
    })
  );

  // Bob cannot update channel settings
  await assertFails(
    bobDb.collection("channels").doc("chan_open").update({
      allowFollowerPosts: false,
    })
  );
});

test("Invite Links: non-member can join chatRoom only via active invite link", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("invites").doc("GRP-ACTIVE").set({
      code: "GRP-ACTIVE",
      targetType: "group",
      targetId: "room_invited",
      targetName: "SAT Mission Room",
      creatorId: ALICE_UID,
      active: true,
      usesCount: 0,
      createdAt: new Date(),
    });
    await db.collection("chatRooms").doc("room_invited").set({
      id: "room_invited",
      name: "SAT Mission Room",
      inviteCode: "GRP-ACTIVE",
      memberIds: [ALICE_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: new Date(),
      updatedAt: new Date(),
    });
    await db.collection("chatRooms").doc("room_no_invite").set({
      id: "room_no_invite",
      name: "Private Vault",
      memberIds: [ALICE_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Charlie can look up invite document by code
  await assertSucceeds(charlieDb.collection("invites").doc("GRP-ACTIVE").get());
  // Charlie cannot list invites created by Alice
  await assertFails(charlieDb.collection("invites").get());

  // Charlie cannot join a room without an active invite
  await assertFails(
    charlieDb.collection("chatRooms").doc("room_no_invite").update({
      memberIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Charlie CAN add ONLY himself to room_invited because GRP-ACTIVE is active
  await assertSucceeds(
    charlieDb.collection("chatRooms").doc("room_invited").update({
      memberIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );
});

test("Voice messages: chat member can send audio clip with durationSeconds, non-member or invalid duration denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_voice").collection("messages").doc("voice_1").set({
      id: "voice_1",
      chatId: "chat_voice",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Voice message",
      type: "audio",
      attachmentUrl: "data:audio/mp4;base64,AAAAIGZ0eXBpc29t",
      fileName: "Voice_1.m4a",
      fileSize: 2048,
      durationSeconds: 12,
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      deleted: false,
      createdAt: new Date(),
    })
  );

  // Invalid duration (> 600s) is rejected
  await assertFails(
    aliceDb.collection("chats").doc("chat_voice").collection("messages").doc("voice_bad").set({
      id: "voice_bad",
      chatId: "chat_voice",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Voice message",
      type: "audio",
      attachmentUrl: "data:audio/mp4;base64,AAAAIGZ0eXBpc29t",
      durationSeconds: 999,
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    })
  );

  // Non-member cannot send voice message
  await assertFails(
    charlieDb.collection("chats").doc("chat_voice").collection("messages").doc("voice_2").set({
      id: "voice_2",
      chatId: "chat_voice",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Voice message",
      type: "audio",
      attachmentUrl: "data:audio/mp4;base64,AAAAIGZ0eXBpc29t",
      durationSeconds: 5,
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    })
  );
});

test("Contacts & Availability: user can sync valid availabilityStatus and manage friends, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const pastDate = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Smith",
      email: "alice@satlimited.com",
      availabilityStatus: "In a Meeting",
      isOnline: true,
      lastSeen: pastDate,
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Invalid availabilityStatus is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      availabilityStatus: "On Mars",
    })
  );

  // Alice can bookmark Bob as a friend in her contacts subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUserId: BOB_UID,
      relationship: "friend",
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Bob cannot read or modify Alice's saved contacts subcollection
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").doc(CHARLIE_UID).set({
      contactUserId: CHARLIE_UID,
      relationship: "friend",
      createdAt: pastDate,
    })
  );
});

test("Group Room Admin Promotion: creator/admin can promote and dismiss admins, non-admin and creator demotion denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("chatRooms").doc("room_admins").set({
      id: "room_admins",
      name: "Mission Control",
      memberIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: new Date(),
      updatedAt: new Date(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Non-admin Bob cannot promote himself
  await assertFails(
    bobDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice promotes Bob to admin
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Promoted Admin Bob cannot remove Creator Alice from adminIds
  await assertFails(
    bobDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Promoted Admin Bob can promote Charlie
  await assertSucceeds(
    bobDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice can dismiss Bob back to standard member
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Demoted Bob can no longer alter adminIds
  await assertFails(
    bobDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );
  // Existing admin Charlie can still manage admins
  await assertSucceeds(
    charlieDb.collection("chatRooms").doc("room_admins").update({
      adminIds: [ALICE_UID],
      updatedAt: new Date(),
    })
  );
});

test("Channel Admin Promotion: creator/admin can update adminIds, creator stays protected, non-admin denied", async () => {
  const createdAt = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("channels").doc("chan_admins").set({
      id: "chan_admins",
      name: "Engineering Dispatch",
      category: "Engineering",
      isPublic: true,
      allowFollowerPosts: false,
      allowReactions: true,
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      subscriberIds: [ALICE_UID, BOB_UID],
      followerCount: 2,
      createdAt,
      updatedAt: createdAt,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Follower Bob cannot promote himself
  await assertFails(
    bobDb.collection("channels").doc("chan_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice promotes Bob to Channel Admin
  await assertSucceeds(
    aliceDb.collection("channels").doc("chan_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Admin Bob cannot demote Creator Alice
  await assertFails(
    bobDb.collection("channels").doc("chan_admins").update({
      adminIds: [BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice can dismiss Bob
  await assertSucceeds(
    aliceDb.collection("channels").doc("chan_admins").update({
      adminIds: [ALICE_UID],
      updatedAt: new Date(),
    })
  );
});

test("Community Admin Promotion: creator/admin can promote/dismiss admins, non-admin and creator removal denied", async () => {
  const createdAt = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("communities").doc("comm_admins").set({
      id: "comm_admins",
      name: "SAT Orbital Ops",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      memberIds: [ALICE_UID, BOB_UID],
      subgroupChatIds: [],
      createdAt,
      updatedAt: createdAt,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Member Bob cannot self-promote
  await assertFails(
    bobDb.collection("communities").doc("comm_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice promotes Bob
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_admins").update({
      adminIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Promoted Admin Bob cannot remove Creator Alice
  await assertFails(
    bobDb.collection("communities").doc("comm_admins").update({
      adminIds: [BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Creator Alice dismisses Bob
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_admins").update({
      adminIds: [ALICE_UID],
      updatedAt: new Date(),
    })
  );
});

test("Video media messages: chat member can send type video attachment, non-member denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_video").collection("messages").doc("vid_1").set({
      id: "vid_1",
      chatId: "chat_video",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Flight telemetry video",
      type: "video",
      attachmentUrl: "data:video/mp4;base64,AAAAIGZ0eXBpc29t",
      fileName: "telemetry_clip.mp4",
      fileSize: 4096,
      memberIds: [ALICE_UID, BOB_UID],
      status: "sent",
      deleted: false,
      createdAt: new Date(),
    })
  );

  await assertFails(
    charlieDb.collection("chats").doc("chat_video").collection("messages").doc("vid_2").set({
      id: "vid_2",
      chatId: "chat_video",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Unauthorized video",
      type: "video",
      attachmentUrl: "data:video/mp4;base64,AAAAIGZ0eXBpc29t",
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: new Date(),
    })
  );
});

test("Usernames: valid primary/secondary usernames accepted, daily count > 3 rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const pastDate = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Smith",
      email: "alice@satlimited.com",
      primaryUsername: "alice",
      secondaryUsername: "alice_sat",
      secondaryUsernameLower: "alice_sat",
      secondaryUsernameDayKey: "2026-11-27",
      secondaryUsernameChangesInDay: 2,
      secondaryUsernameLastChangedAtMs: Date.now(),
      isOnline: true,
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      secondaryUsernameChangesInDay: 4,
    })
  );
});

test("Status updates: viewer can update viewerIds only, non-owner cannot edit text", async () => {
  const createdAt = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("statuses").doc("status_1").set({
      id: "status_1",
      userId: ALICE_UID,
      userName: "Alice",
      text: "Orbital telemetry online",
      viewerIds: [],
      createdAt,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_1").update({
      viewerIds: [BOB_UID],
    })
  );

  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({
      text: "Tampered caption",
    })
  );
});

test("Friend requests: sender creates pending, recipient accepts, third party denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const pairId = [ALICE_UID, BOB_UID].sort().join("_");
  const pastDate = new Date(Date.now() - 1000);

  // Checking non-existent friend request doc before sending must succeed (exists === false)
  const preCheckSnap = await assertSucceeds(aliceDb.collection("friendRequests").doc(pairId).get());
  assert.equal(preCheckSnap.exists, false);

  // Sender cannot create an already accepted friend request
  await assertFails(
    aliceDb.collection("friendRequests").doc(pairId).set({
      id: pairId,
      fromUserId: ALICE_UID,
      fromUserName: "Alice",
      toUserId: BOB_UID,
      toUserName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      status: "accepted",
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Alice sends pending friend request to Bob
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(pairId).set({
      id: pairId,
      fromUserId: ALICE_UID,
      fromUserName: "Alice",
      toUserId: BOB_UID,
      toUserName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      status: "pending",
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Alice (sender) cannot accept her own outgoing request
  await assertFails(
    aliceDb.collection("friendRequests").doc(pairId).update({
      status: "accepted",
      updatedAt: new Date(),
    })
  );

  // Charlie cannot read or accept Alice/Bob's friend request
  await assertFails(charlieDb.collection("friendRequests").doc(pairId).get());
  await assertFails(
    charlieDb.collection("friendRequests").doc(pairId).update({
      status: "accepted",
      updatedAt: new Date(),
    })
  );

  // Bob (recipient) declines first, Alice re-sends pending, then Bob accepts
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(pairId).update({
      status: "declined",
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(pairId).update({
      status: "pending",
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(pairId).update({
      status: "accepted",
      updatedAt: new Date(),
    })
  );

  // Either participant can delete/unfriend
  await assertSucceeds(aliceDb.collection("friendRequests").doc(pairId).delete());
});

test("Profile, Group, Channel, and Community icons: authorized users can set and clear iconUrl/avatarUrl", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const sampleIcon = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Smith",
      email: "alice@satlimited.com",
      isOnline: true,
      createdAt: pastDate,
      updatedAt: pastDate,
    });
    await db.collection("chatRooms").doc("room_icons").set({
      id: "room_icons",
      name: "Launch Ops",
      memberIds: [ALICE_UID, BOB_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
    });
    await db.collection("channels").doc("chan_icons").set({
      id: "chan_icons",
      name: "SAT Updates",
      category: "News",
      isPublic: true,
      allowFollowerPosts: false,
      allowReactions: true,
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      subscriberIds: [ALICE_UID, BOB_UID],
      followerCount: 2,
      createdAt: pastDate,
      updatedAt: pastDate,
    });
    await db.collection("communities").doc("comm_icons").set({
      id: "comm_icons",
      name: "SAT Ops",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      memberIds: [ALICE_UID, BOB_UID],
      subgroupChatIds: [],
      createdAt: pastDate,
      updatedAt: pastDate,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Profile avatar set & clear
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: null,
      updatedAt: new Date(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      avatarUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );

  // Group chat room icon set & clear
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_icons").update({
      iconUrl: null,
      updatedAt: new Date(),
    })
  );
  await assertFails(
    charlieDb.collection("chatRooms").doc("room_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );

  // Channel icon set & clear (admin only)
  await assertSucceeds(
    aliceDb.collection("channels").doc("chan_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("channels").doc("chan_icons").update({
      iconUrl: null,
      updatedAt: new Date(),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc("chan_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );

  // Community icon set & clear (admin only)
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_icons").update({
      iconUrl: null,
      updatedAt: new Date(),
    })
  );
  await assertFails(
    bobDb.collection("communities").doc("comm_icons").update({
      iconUrl: sampleIcon,
      updatedAt: new Date(),
    })
  );
});

test("Chat Sessions: owner can pin and unpin chats via isPinned, non-owner denied, invalid type rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Owner Alice pins a chat session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatSessions").doc("chat_1").set({
      chatId: "chat_1",
      isPinned: true,
      pinnedAtMs: 1700000000000,
      updatedAt: new Date(),
    })
  );

  // Owner Alice unpins the chat session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatSessions").doc("chat_1").set({
      chatId: "chat_1",
      isPinned: false,
      pinnedAtMs: null,
      updatedAt: new Date(),
    })
  );

  // Non-boolean isPinned fails validation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatSessions").doc("chat_1").set({
      chatId: "chat_1",
      isPinned: "true",
      updatedAt: new Date(),
    })
  );

  // Non-owner Bob cannot read or modify Alice's pinned chat sessions
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chatSessions").doc("chat_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chatSessions").doc("chat_1").set({
      chatId: "chat_1",
      isPinned: true,
      updatedAt: new Date(),
    })
  );
});

test("Users directory: signed-in user can list registered users; unauthenticated list denied", async () => {
  const pastDate = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@satlimited.com",
      isOnline: true,
      createdAt: pastDate,
    });
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@satlimited.com",
      isOnline: false,
      createdAt: pastDate,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(aliceDb.collection("users").get());
  await assertFails(unauthDb.collection("users").get());
});

test("Secondary usernames: /usernames reservations enforce ownership, format, no list, and /users consistency", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Seed legacy Alice profile without createdAt to confirm update still works cleanly
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@satlimited.com",
      isOnline: true,
    });
  });

  // Invalid format or mismatched lowercase on /users rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      secondaryUsername: "bad..name",
      secondaryUsernameLower: "bad..name",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      secondaryUsername: "Alice_Cmd",
      secondaryUsernameLower: "Alice_Cmd",
    })
  );

  // Valid update on legacy user doc succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      secondaryUsername: "Alice_Cmd",
      secondaryUsernameLower: "alice_cmd",
      updatedAt: new Date(),
    })
  );

  // Alice reserves /usernames/alice_cmd
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_cmd").set({
      usernameLower: "alice_cmd",
      username: "Alice_Cmd",
      userId: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Non-lowercase key or invalid format fails
  await assertFails(
    bobDb.collection("usernames").doc("Bob_Handle").set({
      usernameLower: "Bob_Handle",
      username: "Bob_Handle",
      userId: BOB_UID,
      createdAt: pastDate,
    })
  );

  // Bob can get single reservation to check availability, but cannot list /usernames
  await assertSucceeds(bobDb.collection("usernames").doc("alice_cmd").get());
  await assertFails(bobDb.collection("usernames").get());

  // Bob cannot overwrite or delete Alice's reservation
  await assertFails(
    bobDb.collection("usernames").doc("alice_cmd").set({
      usernameLower: "alice_cmd",
      username: "alice_cmd",
      userId: BOB_UID,
      createdAt: pastDate,
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_cmd").delete());

  // Alice can delete her own reservation
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_cmd").delete());
});

test("Calls & ICE candidates: participants can ring, exchange SDP/ICE, accept/decline/end; terminal states locked and outsiders denied", async () => {
  const pastDate = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_789").firestore();

  // Carol cannot spoof callerId as Alice
  await assertFails(
    carolDb.collection("calls").doc("call_spoof").set({
      id: "call_spoof",
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      callType: "video",
      status: "ringing",
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Alice starts a video call to Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      id: "call_1",
      chatId: "chat_alice_bob",
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: BOB_UID,
      calleeName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      callType: "video",
      status: "ringing",
      mutedParticipantIds: [],
      videoDisabledParticipantIds: [],
      durationSeconds: 0,
      startedAt: pastDate,
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Alice attaches SDP offer
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      offerType: "offer",
      updatedAt: new Date(),
    })
  );

  // Carol (non-participant) cannot read call, query all calls, or add ICE candidate
  await assertFails(carolDb.collection("calls").doc("call_1").get());
  await assertFails(carolDb.collection("calls").get());
  await assertFails(
    carolDb.collection("calls").doc("call_1").collection("candidates").doc("cand_bad").set({
      id: "cand_bad",
      callId: "call_1",
      senderId: "carol_789",
      role: "caller",
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.1 5000 typ host",
      participantIds: [ALICE_UID, BOB_UID, "carol_789"],
      createdAt: pastDate,
    })
  );

  // Filtered query matching Kotlin CallRepository succeeds for Bob
  await assertSucceeds(
    bobDb.collection("calls").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Alice adds caller ICE candidate & queries filtered candidates
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_a1").set({
      id: "cand_a1",
      callId: "call_1",
      senderId: ALICE_UID,
      role: "caller",
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.10 54321 typ host",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("candidates")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );

  // Bob accepts the call with answer SDP
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "active",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      answerType: "answer",
      answeredAt: pastDate,
      updatedAt: new Date(),
    })
  );

  // Both can toggle mute state while active
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      mutedParticipantIds: [BOB_UID],
      videoDisabledParticipantIds: [],
      updatedAt: new Date(),
    })
  );

  // Bob ends active call
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ended",
      endedBy: BOB_UID,
      endedAt: pastDate,
      durationSeconds: 42,
      updatedAt: new Date(),
    })
  );

  // Terminal state locking: ended call cannot transition back to active
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "active",
      updatedAt: new Date(),
    })
  );

  // Participant can delete finished call history item
  await assertSucceeds(aliceDb.collection("calls").doc("call_1").delete());
});

test("Custom Stickers Vault: owner can save, list, and delete customStickers, cross-user denied", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_wa_1").set({
      id: "stk_wa_1",
      userId: ALICE_UID,
      label: "WhatsApp Wave",
      imageUrl: "data:image/webp;base64,UklGRh4AAABXRUJQVlA4TBEAAAAvAAAAAAfQ//73v/+BiOh/AAA=",
      sourceType: "whatsapp",
      linkedPhoneNumber: "+15551234567",
      createdAt: pastDate,
    })
  );

  // List own custom stickers succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customStickers").get()
  );

  // Invalid sourceType is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_bad_source").set({
      id: "stk_bad_source",
      userId: ALICE_UID,
      label: "Bad Source",
      imageUrl: "data:image/webp;base64,UklGRg==",
      sourceType: "remote_scrape",
      createdAt: pastDate,
    })
  );

  // Bob cannot read, create, or delete Alice's custom stickers
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customStickers").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_bob").set({
      id: "stk_bob",
      userId: BOB_UID,
      label: "Hijack",
      imageUrl: "data:image/webp;base64,UklGRg==",
      sourceType: "whatsapp",
      createdAt: pastDate,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_wa_1").delete()
  );

  // Updates are immutable (delete + re-create instead)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_wa_1").update({
      label: "Renamed",
    })
  );

  // Alice can delete her own custom sticker
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customStickers").doc("stk_wa_1").delete()
  );
});

test("Group & Community creation + joining linked announcements/subgroups", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Alice creates a 1-member group room (with 0 extra members selected upfront) and invite doc
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_solo").set({
      id: "room_solo",
      name: "Core Design",
      inviteCode: "GRP-SOLO01",
      memberIds: [ALICE_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      lastMessageText: "Alice created group room",
      lastSenderId: ALICE_UID,
      lastSenderName: "Alice",
      isTyping: {},
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    })
  );

  // Alice adds Bob as a member later from Chat Details
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_solo").update({
      memberIds: [ALICE_UID, BOB_UID],
      updatedAt: new Date(),
    })
  );

  // Alice creates a Community with announcementsChatId + subgroupChatIds + invites
  await assertSucceeds(
    aliceDb.collection("invites").doc("GRP-SUB01").set({
      code: "GRP-SUB01",
      targetType: "group",
      targetId: "room_ann_1",
      targetName: "SAT Announcements",
      creatorId: ALICE_UID,
      active: true,
      usesCount: 0,
      createdAt: pastDate,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_ann_1").set({
      id: "room_ann_1",
      name: "SAT Engineering - Announcements",
      inviteCode: "GRP-SUB01",
      memberIds: [ALICE_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    })
  );
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_eng_1").set({
      id: "comm_eng_1",
      name: "SAT Engineering",
      description: "Engineering org hub",
      inviteCode: "COM-ENG01",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      memberIds: [ALICE_UID],
      subgroupChatIds: ["room_ann_1"],
      announcementsChatId: "room_ann_1",
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Charlie joins the community and its linked subgroup room via inviteCode
  await assertSucceeds(
    charlieDb.collection("communities").doc("comm_eng_1").update({
      memberIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );
  await assertSucceeds(
    charlieDb.collection("chatRooms").doc("room_ann_1").update({
      memberIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Charlie can now post in the Announcements room
  await assertSucceeds(
    charlieDb.collection("chatRooms").doc("room_ann_1").collection("messages").doc("msg_ann_1").set({
      id: "msg_ann_1",
      chatId: "room_ann_1",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Glad to join!",
      memberIds: [ALICE_UID, CHARLIE_UID],
      status: "sent",
      createdAt: pastDate,
    })
  );
  // Non-member Bob cannot read the community's announcements room
  await assertFails(bobDb.collection("chatRooms").doc("room_ann_1").get());
});

test("Group & Community calls: start, multi-member join, local decline, leave without killing call, and end", async () => {
  const pastDate = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext("outsider_999").firestore();

  // Alice starts a community video call where calleeId is communityId (not in participantIds)
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_comm_1").set({
      id: "call_comm_1",
      chatId: "room_ann_1",
      callScope: "community",
      groupTitle: "SAT Engineering",
      communityId: "comm_eng_1",
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeId: "comm_eng_1",
      calleeName: "SAT Engineering",
      participantIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      activeParticipantIds: [ALICE_UID],
      declinedParticipantIds: [],
      callType: "video",
      status: "ringing",
      mutedParticipantIds: [],
      videoDisabledParticipantIds: [],
      durationSeconds: 0,
      startedAt: pastDate,
      createdAt: pastDate,
      updatedAt: pastDate,
    })
  );

  // Outsider cannot read or join the community call
  await assertFails(outsiderDb.collection("calls").doc("call_comm_1").get());

  // Charlie declines locally while ringing -> call stays ringing for Bob!
  await assertSucceeds(
    charlieDb.collection("calls").doc("call_comm_1").update({
      declinedParticipantIds: [CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Bob joins -> status becomes active and activeParticipantIds contains Alice & Bob
  await assertSucceeds(
    bobDb.collection("calls").doc("call_comm_1").update({
      status: "active",
      activeParticipantIds: [ALICE_UID, BOB_UID],
      answeredAt: pastDate,
      updatedAt: new Date(),
    })
  );

  // Charlie later joins the ongoing active call from Community banner
  await assertSucceeds(
    charlieDb.collection("calls").doc("call_comm_1").update({
      status: "active",
      activeParticipantIds: [ALICE_UID, BOB_UID, CHARLIE_UID],
      declinedParticipantIds: [],
      updatedAt: new Date(),
    })
  );

  // Bob leaves the active call -> call stays active for Alice and Charlie
  await assertSucceeds(
    bobDb.collection("calls").doc("call_comm_1").update({
      activeParticipantIds: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(),
    })
  );

  // Alice ends the call when concluding
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_comm_1").update({
      status: "ended",
      activeParticipantIds: [],
      endedBy: ALICE_UID,
      endedAt: pastDate,
      durationSeconds: 120,
      updatedAt: new Date(),
    })
  );
});

test("Self-chat & Admin-only Group/Community Settings Editing", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice creates a single-member "Message yourself" direct chat
  await assertSucceeds(
    aliceDb.collection("chats").doc(`self_${ALICE_UID}`).set({
      id: `self_${ALICE_UID}`,
      type: "direct",
      name: "Alice (You)",
      memberIds: [ALICE_UID],
      lastMessageText: "Message yourself",
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    })
  );

  // Non-owner Bob cannot read Alice's self-chat
  await assertFails(bobDb.collection("chats").doc(`self_${ALICE_UID}`).get());

  // Seed Group Room and Community where Alice is admin and Bob is a regular member
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("chatRooms").doc("room_settings_1").set({
      id: "room_settings_1",
      name: "Alpha Ops",
      description: "Initial charter",
      memberIds: [ALICE_UID, BOB_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    });
    await db.collection("communities").doc("comm_settings_1").set({
      id: "comm_settings_1",
      name: "SAT Orbital",
      description: "Org hub",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      memberIds: [ALICE_UID, BOB_UID],
      subgroupChatIds: [],
      createdAt: pastDate,
      updatedAt: pastDate,
    });
  });

  // Regular member Bob cannot edit group room settings (name / description)
  await assertFails(
    bobDb.collection("chatRooms").doc("room_settings_1").update({
      name: "Hijacked Group",
      description: "Unauthorized edit",
      updatedAt: new Date(),
    })
  );

  // Admin Alice CAN edit group room settings
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_settings_1").update({
      name: "Alpha Flight Ops",
      description: "Updated mission charter",
      updatedAt: new Date(),
    })
  );

  // Regular member Bob cannot edit community settings (name / description)
  await assertFails(
    bobDb.collection("communities").doc("comm_settings_1").update({
      name: "Hijacked Community",
      description: "Unauthorized description",
      updatedAt: new Date(),
    })
  );

  // Admin Alice CAN edit community settings
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_settings_1").update({
      name: "SAT Orbital Division",
      description: "Official aerospace mission community",
      updatedAt: new Date(),
    })
  );
});

test("Message editing: only sender can edit non-deleted message text, non-sender cannot", async () => {
  const pastDate = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("chats").doc("chat_edit_1").set({
      id: "chat_edit_1",
      type: "direct",
      memberIds: [ALICE_UID, BOB_UID],
      lastMessageText: "Original message",
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    });
    await db.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_edit_1").set({
      id: "msg_edit_1",
      chatId: "chat_edit_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Original message",
      type: "text",
      memberIds: [ALICE_UID, BOB_UID],
      deleted: false,
      edited: false,
      createdAt: pastDate,
    });
    await db.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_deleted_1").set({
      id: "msg_deleted_1",
      chatId: "chat_edit_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "This message was deleted",
      type: "text",
      memberIds: [ALICE_UID, BOB_UID],
      deleted: true,
      edited: false,
      createdAt: pastDate,
    });
    await db.collection("chatRooms").doc("room_edit_1").set({
      id: "room_edit_1",
      name: "Engineering",
      memberIds: [ALICE_UID, BOB_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    });
    await db.collection("chatRooms").doc("room_edit_1").collection("messages").doc("room_msg_1").set({
      id: "room_msg_1",
      chatId: "room_edit_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Initial room update",
      type: "text",
      memberIds: [ALICE_UID, BOB_UID],
      deleted: false,
      createdAt: pastDate,
    });
  });

  // Other chat member Bob cannot edit Alice's direct message
  await assertFails(
    bobDb.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_edit_1").update({
      text: "Bob hijacked text",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Other chat member Bob can still react to Alice's message
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_edit_1").update({
      reactions: { [BOB_UID]: "👍" },
    })
  );

  // Sender Alice cannot set empty text when editing
  await assertFails(
    aliceDb.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_edit_1").update({
      text: "",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice cannot edit an already deleted message
  await assertFails(
    aliceDb.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_deleted_1").update({
      text: "Revived",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice CAN edit her direct message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_edit_1").collection("messages").doc("msg_edit_1").update({
      text: "Edited message text",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Other group member Bob cannot edit Alice's group room message
  await assertFails(
    bobDb.collection("chatRooms").doc("room_edit_1").collection("messages").doc("room_msg_1").update({
      text: "Unauthorized group edit",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Sender Alice CAN edit her group room message
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_edit_1").collection("messages").doc("room_msg_1").update({
      text: "Updated room update",
      edited: true,
      editedAt: new Date(),
    })
  );
});

test("Polls: creation, single/multi voting, UID isolation, creator close, and non-member rejection", async () => {
  const pastDate = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("chats").doc("chat_poll_1").set({
      id: "chat_poll_1",
      type: "direct",
      memberIds: [ALICE_UID, BOB_UID],
      lastMessageText: "Conversation started",
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    });
    await db.collection("chatRooms").doc("room_poll_1").set({
      id: "room_poll_1",
      name: "SAT Mission Planning",
      memberIds: [ALICE_UID, BOB_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
      lastTimestamp: pastDate,
    });
  });

  // Invalid poll (<2 options) fails
  await assertFails(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_bad").set({
      id: "poll_bad",
      chatId: "chat_poll_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Only one option?",
      type: "poll",
      pollQuestion: "Only one option?",
      pollOptions: ["Yes"],
      pollVotes: {},
      pollAllowMultiple: false,
      pollClosed: false,
      memberIds: [ALICE_UID, BOB_UID],
      deleted: false,
      createdAt: pastDate,
    })
  );

  // Valid single-choice poll in direct chat succeeds
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").set({
      id: "poll_single",
      chatId: "chat_poll_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Launch window?",
      type: "poll",
      pollQuestion: "Launch window?",
      pollOptions: ["09:00 UTC", "14:00 UTC", "18:00 UTC"],
      pollVotes: {},
      pollAllowMultiple: false,
      pollClosed: false,
      status: "sent",
      readBy: { [ALICE_UID]: true },
      reactions: {},
      memberIds: [ALICE_UID, BOB_UID],
      deleted: false,
      createdAt: pastDate,
    })
  );

  // Member Bob can cast a single vote on poll_single
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      [`pollVotes.${BOB_UID}`]: ["1"],
    })
  );

  // Member Bob cannot cast multiple votes on single-choice poll_single
  await assertFails(
    bobDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      [`pollVotes.${BOB_UID}`]: ["0", "1"],
    })
  );

  // Member Bob cannot tamper with Alice's vote map key
  await assertFails(
    bobDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      [`pollVotes.${ALICE_UID}`]: ["2"],
    })
  );

  // Non-member Charlie cannot vote
  await assertFails(
    charlieDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      [`pollVotes.${CHARLIE_UID}`]: ["0"],
    })
  );

  // Poll question/options cannot be mutated after creation
  await assertFails(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      pollQuestion: "Changed question?",
    })
  );

  // Poll cannot be text-edited like a plain text message
  await assertFails(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      text: "Edited poll",
      edited: true,
      editedAt: new Date(),
    })
  );

  // Non-creator Bob cannot close Alice's poll
  await assertFails(
    bobDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      pollClosed: true,
    })
  );

  // Creator Alice CAN close poll_single
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      pollClosed: true,
    })
  );

  // Voting after poll is closed fails
  await assertFails(
    aliceDb.collection("chats").doc("chat_poll_1").collection("messages").doc("poll_single").update({
      [`pollVotes.${ALICE_UID}`]: ["0"],
    })
  );

  // Group chat room multi-choice poll creation & multi-vote succeeds
  await assertSucceeds(
    aliceDb.collection("chatRooms").doc("room_poll_1").collection("messages").doc("poll_multi").set({
      id: "poll_multi",
      chatId: "room_poll_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Topics for standup?",
      type: "poll",
      pollQuestion: "Topics for standup?",
      pollOptions: ["Orbital Link", "Security", "UI Polish"],
      pollVotes: {},
      pollAllowMultiple: true,
      pollClosed: false,
      status: "sent",
      readBy: { [ALICE_UID]: true },
      reactions: {},
      memberIds: [ALICE_UID, BOB_UID],
      deleted: false,
      createdAt: pastDate,
    })
  );

  await assertSucceeds(
    bobDb.collection("chatRooms").doc("room_poll_1").collection("messages").doc("poll_multi").update({
      [`pollVotes.${BOB_UID}`]: ["0", "2"],
    })
  );
});

test("Scoped statuses: channel & community admin-only, subgroup/group open to all members, non-member denied", async () => {
  const pastDate = new Date(Date.now() - 1000);
  const expiresAt = new Date(Date.now() + 24 * 60 * 60 * 1000);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("chatRooms").doc("sub_room_1").set({
      id: "sub_room_1",
      name: "Flight Ops Subgroup",
      memberIds: [ALICE_UID, BOB_UID],
      adminIds: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: pastDate,
      updatedAt: pastDate,
    });
    await db.collection("communities").doc("comm_status_1").set({
      id: "comm_status_1",
      name: "SAT Engineering",
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      memberIds: [ALICE_UID, BOB_UID],
      subgroupChatIds: ["sub_room_1"],
      createdAt: pastDate,
      updatedAt: pastDate,
    });
    await db.collection("channels").doc("chan_status_1").set({
      id: "chan_status_1",
      name: "SAT Announcements",
      category: "News",
      isPublic: true,
      allowFollowerPosts: false,
      allowReactions: true,
      creatorId: ALICE_UID,
      adminIds: [ALICE_UID],
      subscriberIds: [ALICE_UID, BOB_UID],
      followerCount: 2,
      createdAt: pastDate,
      updatedAt: pastDate,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Subgroup/group status: non-admin member Bob CAN post
  await assertSucceeds(
    bobDb.collection("statuses").doc("grp_st_1").set({
      id: "grp_st_1",
      userId: BOB_UID,
      userName: "Bob",
      scopeType: "group",
      targetId: "sub_room_1",
      targetName: "Flight Ops Subgroup",
      text: "Telemetry window opens at 14:00",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Subgroup/group status: non-member Charlie CANNOT post
  await assertFails(
    charlieDb.collection("statuses").doc("grp_st_bad").set({
      id: "grp_st_bad",
      userId: CHARLIE_UID,
      userName: "Charlie",
      scopeType: "group",
      targetId: "sub_room_1",
      targetName: "Flight Ops Subgroup",
      text: "Sneaking in",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Community status: non-admin member Bob CANNOT post
  await assertFails(
    bobDb.collection("statuses").doc("comm_st_bad").set({
      id: "comm_st_bad",
      userId: BOB_UID,
      userName: "Bob",
      scopeType: "community",
      targetId: "comm_status_1",
      targetName: "SAT Engineering",
      text: "Unauthorized community status",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Community status: admin Alice CAN post
  await assertSucceeds(
    aliceDb.collection("statuses").doc("comm_st_1").set({
      id: "comm_st_1",
      userId: ALICE_UID,
      userName: "Alice",
      scopeType: "community",
      targetId: "comm_status_1",
      targetName: "SAT Engineering",
      text: "Community town hall at 16:00",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Channel status: non-admin follower Bob CANNOT post
  await assertFails(
    bobDb.collection("statuses").doc("chan_st_bad").set({
      id: "chan_st_bad",
      userId: BOB_UID,
      userName: "Bob",
      scopeType: "channel",
      targetId: "chan_status_1",
      targetName: "SAT Announcements",
      text: "Unauthorized channel status",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Channel status: admin Alice CAN post
  await assertSucceeds(
    aliceDb.collection("statuses").doc("chan_st_1").set({
      id: "chan_st_1",
      userId: ALICE_UID,
      userName: "Alice",
      scopeType: "channel",
      targetId: "chan_status_1",
      targetName: "SAT Announcements",
      text: "Release 3.2 is live",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Invalid scopeType or missing targetId for scoped status is rejected
  await assertFails(
    aliceDb.collection("statuses").doc("bad_scope").set({
      id: "bad_scope",
      userId: ALICE_UID,
      userName: "Alice",
      scopeType: "channel",
      text: "Missing targetId",
      viewerIds: [],
      createdAt: pastDate,
      expiresAt,
    })
  );

  // Scope and targetId are immutable after creation
  await assertFails(
    bobDb.collection("statuses").doc("grp_st_1").update({
      scopeType: "channel",
      targetId: "chan_status_1",
    })
  );

  // Bob can mark Alice's channel status viewed, cannot delete it
  await assertSucceeds(
    bobDb.collection("statuses").doc("chan_st_1").update({
      viewerIds: [BOB_UID],
    })
  );
  await assertFails(
    bobDb.collection("statuses").doc("chan_st_1").delete()
  );

  // Alice (author/admin) can delete channel status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("chan_st_1").delete()
  );
});



const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { onDocumentCreated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions");
const {
  buildMessageFcmData,
  buildFriendRequestFcmData,
  buildCallFcmData
} = require("./lib/payloadBuilder");

const FIRESTORE_DATABASE_ID = "ai-studio-android-satmesse-2423b8c9-1094-4512-95d3-2d86ce7471be";
const REGION = "us-central1";

initializeApp();
const db = getFirestore(FIRESTORE_DATABASE_ID);
const messaging = getMessaging();

async function isBlocked(recipientUid, senderUid) {
  if (!recipientUid || !senderUid) return false;
  const blockedSnap = await db
    .collection("users")
    .doc(recipientUid)
    .collection("blocked")
    .doc(senderUid)
    .get();
  return blockedSnap.exists;
}

async function getActiveFcmToken(recipientUid) {
  if (!recipientUid) return null;
  const snap = await db
    .collection("users")
    .doc(recipientUid)
    .collection("settings")
    .doc("fcm")
    .get();
  if (!snap.exists) return null;
  const data = snap.data() || {};
  if (data.notificationsEnabled === false) return null;
  const token = typeof data.token === "string" ? data.token.trim() : "";
  return token || null;
}

async function sendHighPriorityDataPush(recipientUid, dataPayload, senderUid = "") {
  if (!recipientUid || recipientUid === senderUid) return false;
  if (await isBlocked(recipientUid, senderUid)) return false;

  const token = await getActiveFcmToken(recipientUid);
  if (!token) return false;

  try {
    await messaging.send({
      token,
      data: dataPayload,
      android: {
        priority: "high",
        ttl: 3600 * 1000
      }
    });
    return true;
  } catch (err) {
    const code = err && err.code ? String(err.code) : "";
    if (
      code === "messaging/registration-token-not-registered" ||
      code === "messaging/invalid-registration-token"
    ) {
      await db
        .collection("users")
        .doc(recipientUid)
        .collection("settings")
        .doc("fcm")
        .set({ token: "", notificationsEnabled: false }, { merge: true });
    } else {
      logger.error("FCM dispatch failed", { recipientUid, code, message: err.message });
    }
    return false;
  }
}

exports.onDirectMessageCreated = onDocumentCreated(
  {
    document: "chats/{chatId}/messages/{messageId}",
    database: FIRESTORE_DATABASE_ID,
    region: REGION
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const message = snap.data() || {};
    if (message.deleted === true) return;

    const { chatId, messageId } = event.params;
    const chatSnap = await db.collection("chats").doc(chatId).get();
    const chatData = chatSnap.exists ? chatSnap.data() || {} : {};
    const memberIds = Array.isArray(message.memberIds) && message.memberIds.length
      ? message.memberIds
      : Array.isArray(chatData.memberIds)
        ? chatData.memberIds
        : [];

    const payload = buildMessageFcmData({
      chatId,
      chatData,
      messageId,
      message,
      isGroup: chatData.type === "group"
    });

    await Promise.all(
      memberIds
        .filter((uid) => uid && uid !== message.senderId)
        .map((uid) => sendHighPriorityDataPush(uid, payload, message.senderId))
    );
  }
);

exports.onGroupMessageCreated = onDocumentCreated(
  {
    document: "chatRooms/{roomId}/messages/{messageId}",
    database: FIRESTORE_DATABASE_ID,
    region: REGION
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const message = snap.data() || {};
    if (message.deleted === true) return;

    const { roomId, messageId } = event.params;
    const roomSnap = await db.collection("chatRooms").doc(roomId).get();
    const roomData = roomSnap.exists ? roomSnap.data() || {} : {};
    const memberIds = Array.isArray(message.memberIds) && message.memberIds.length
      ? message.memberIds
      : Array.isArray(roomData.memberIds)
        ? roomData.memberIds
        : [];

    const payload = buildMessageFcmData({
      chatId: roomId,
      chatData: roomData,
      messageId,
      message,
      isGroup: true
    });

    await Promise.all(
      memberIds
        .filter((uid) => uid && uid !== message.senderId)
        .map((uid) => sendHighPriorityDataPush(uid, payload, message.senderId))
    );
  }
);

exports.onFriendRequestWritten = onDocumentWritten(
  {
    document: "friendRequests/{requestId}",
    database: FIRESTORE_DATABASE_ID,
    region: REGION
  },
  async (event) => {
    const after = event.data && event.data.after;
    if (!after || !after.exists) return;
    const req = after.data() || {};
    if (req.status !== "pending") return;

    const beforeData = event.data.before && event.data.before.exists
      ? event.data.before.data() || {}
      : null;
    if (beforeData && beforeData.status === "pending") {
      // Avoid duplicate notification on metadata-only writes while already pending
      const prevTs = beforeData.updatedAt && beforeData.updatedAt.toMillis
        ? beforeData.updatedAt.toMillis()
        : 0;
      const nextTs = req.updatedAt && req.updatedAt.toMillis
        ? req.updatedAt.toMillis()
        : 0;
      if (prevTs === nextTs) return;
    }

    const payload = buildFriendRequestFcmData({
      requestId: event.params.requestId,
      request: req
    });
    await sendHighPriorityDataPush(req.toUserId, payload, req.fromUserId);
  }
);

exports.onCallCreated = onDocumentCreated(
  {
    document: "calls/{callId}",
    database: FIRESTORE_DATABASE_ID,
    region: REGION
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;
    const call = snap.data() || {};
    if (String(call.status || "").toLowerCase() !== "ringing") return;

    const payload = buildCallFcmData({
      callId: event.params.callId,
      call
    });
    await sendHighPriorityDataPush(call.calleeId, payload, call.callerId);
  }
);

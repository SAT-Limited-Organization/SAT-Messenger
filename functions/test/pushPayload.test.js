const test = require("node:test");
const assert = require("node:assert/strict");
const {
  formatMessagePreview,
  buildMessageFcmData,
  buildFriendRequestFcmData,
  buildCallFcmData
} = require("../lib/payloadBuilder");

test("formatMessagePreview handles media and voice note types", () => {
  assert.equal(formatMessagePreview({ type: "image", text: "" }), "📷 Photo");
  assert.equal(formatMessagePreview({ type: "video", text: "Demo" }), "🎥 Demo");
  assert.equal(formatMessagePreview({ type: "sticker", text: "" }), "🎭 Sticker");
  assert.equal(formatMessagePreview({ type: "sticker", text: "Ship It" }), "🎭 Ship It");
  assert.equal(formatMessagePreview({ type: "gif", text: "" }), "🎞️ GIF");
  assert.equal(formatMessagePreview({ type: "gif", text: "Rocket Launch" }), "🎞️ Rocket Launch");
  assert.equal(formatMessagePreview({ type: "file", fileName: "spec.pdf" }), "📎 spec.pdf");
  assert.equal(formatMessagePreview({ type: "audio" }), "🎤 Voice message");
  assert.equal(formatMessagePreview({ type: "text", text: "Hello team" }), "Hello team");
});

test("buildMessageFcmData produces string-only FCM data payload matching Android worker keys", () => {
  const data = buildMessageFcmData({
    chatId: "room_42",
    chatData: { name: "SAT Engineering" },
    messageId: "msg_7",
    message: {
      senderId: "alice_1",
      senderName: "Alice",
      type: "text",
      text: "Push test"
    },
    isGroup: true
  });

  assert.deepEqual(data, {
    type: "message",
    chatId: "room_42",
    chatTitle: "SAT Engineering",
    senderId: "alice_1",
    senderName: "Alice",
    messageId: "msg_7",
    messageText: "Push test",
    isGroup: "true"
  });
});

test("buildFriendRequestFcmData and buildCallFcmData map required keys", () => {
  const reqData = buildFriendRequestFcmData({
    requestId: "a_b",
    request: { fromUserId: "a", fromUserName: "Alice" }
  });
  assert.equal(reqData.type, "friend_request");
  assert.equal(reqData.requestId, "a_b");
  assert.equal(reqData.fromUserId, "a");
  assert.equal(reqData.fromUserName, "Alice");

  const callData = buildCallFcmData({
    callId: "call_99",
    call: { callerId: "a", callerName: "Alice", callType: "video" }
  });
  assert.deepEqual(callData, {
    type: "call",
    callId: "call_99",
    senderId: "a",
    callerName: "Alice",
    isVideoCall: "true"
  });
});

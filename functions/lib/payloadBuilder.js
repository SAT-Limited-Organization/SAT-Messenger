const MAX_FIELD_LEN = 800;

function clip(value, maxLen = MAX_FIELD_LEN) {
  if (value == null) return "";
  const str = String(value).trim();
  return str.length > maxLen ? `${str.slice(0, maxLen - 1)}…` : str;
}

function formatMessagePreview(message = {}) {
  const type = String(message.type || "text").toLowerCase();
  const text = clip(message.text || "", 400);
  switch (type) {
    case "image":
      return text ? `📷 ${text}` : "📷 Photo";
    case "video":
      return text ? `🎥 ${text}` : "🎥 Video clip";
    case "sticker":
      return text ? `🎭 ${text}` : "🎭 Sticker";
    case "gif":
      return text ? `🎞️ ${text}` : "🎞️ GIF";
    case "file":
      return `📎 ${clip(message.fileName || "Document", 120)}`;
    case "audio":
      return "🎤 Voice message";
    default:
      return text || "New message";
  }
}

function buildMessageFcmData({ chatId, chatData = {}, messageId, message = {}, isGroup = false }) {
  const senderId = String(message.senderId || "");
  const senderName = clip(message.senderName || "SAT Member", 100);
  const chatTitle = isGroup
    ? clip(chatData.name || "Group Room", 120)
    : clip(
        (chatData.participantNames && chatData.participantNames[senderId]) || senderName,
        120
      );

  return {
    type: "message",
    chatId: String(chatId || message.chatId || ""),
    chatTitle,
    senderId,
    senderName,
    messageId: String(messageId || message.id || ""),
    messageText: formatMessagePreview(message),
    isGroup: isGroup ? "true" : "false"
  };
}

function buildFriendRequestFcmData({ requestId, request = {} }) {
  return {
    type: "friend_request",
    requestId: String(requestId || request.id || ""),
    fromUserId: String(request.fromUserId || ""),
    fromUserName: clip(request.fromUserName || "SAT Member", 100),
    messageId: `fr_${String(requestId || request.id || "")}_${Date.now()}`
  };
}

function buildCallFcmData({ callId, call = {} }) {
  const callType = String(call.callType || "audio").toLowerCase();
  return {
    type: "call",
    callId: String(callId || call.id || ""),
    senderId: String(call.callerId || ""),
    callerName: clip(call.callerName || "SAT Member", 100),
    isVideoCall: callType === "video" ? "true" : "false"
  };
}

module.exports = {
  formatMessagePreview,
  buildMessageFcmData,
  buildFriendRequestFcmData,
  buildCallFcmData
};

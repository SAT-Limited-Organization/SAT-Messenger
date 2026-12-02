from datetime import datetime, timezone
from typing import Any


def to_rfc3339(dt: datetime) -> str:
    if dt.tzinfo is None:
        dt = dt.replace(tzinfo=timezone.utc)
    else:
        dt = dt.astimezone(timezone.utc)
    return dt.strftime("%Y-%m-%dT%H:%M:%S.%fZ")


def parse_rfc3339_ms(value: Any) -> int:
    if isinstance(value, (int, float)):
        return int(value)
    if isinstance(value, datetime):
        dt = value if value.tzinfo else value.replace(tzinfo=timezone.utc)
        return int(dt.timestamp() * 1000)
    if isinstance(value, str) and value.strip():
        text = value.strip()
        if text.endswith("Z"):
            text = text[:-1] + "+00:00"
        try:
            dt = datetime.fromisoformat(text)
            if dt.tzinfo is None:
                dt = dt.replace(tzinfo=timezone.utc)
            return int(dt.timestamp() * 1000)
        except ValueError:
            return 0
    return 0


def format_timestamp_short(value: Any) -> str:
    ms = parse_rfc3339_ms(value)
    if ms <= 0:
        return ""
    dt = datetime.fromtimestamp(ms / 1000.0, tz=timezone.utc).astimezone()
    now = datetime.now().astimezone()
    if dt.date() == now.date():
        return dt.strftime("%H:%M")
    return dt.strftime("%b %d %H:%M")


def to_firestore_value(value: Any) -> dict[str, Any]:
    if value is None:
        return {"nullValue": None}
    if isinstance(value, bool):
        return {"booleanValue": value}
    if isinstance(value, int):
        return {"integerValue": str(value)}
    if isinstance(value, float):
        return {"doubleValue": value}
    if isinstance(value, datetime):
        return {"timestampValue": to_rfc3339(value)}
    if isinstance(value, str):
        return {"stringValue": value}
    if isinstance(value, (list, tuple)):
        return {"arrayValue": {"values": [to_firestore_value(item) for item in value]}}
    if isinstance(value, dict):
        return {
            "mapValue": {
                "fields": {str(k): to_firestore_value(v) for k, v in value.items()}
            }
        }
    return {"stringValue": str(value)}


def from_firestore_value(fs_value: Any) -> Any:
    if not isinstance(fs_value, dict):
        return fs_value
    if "nullValue" in fs_value:
        return None
    if "booleanValue" in fs_value:
        return bool(fs_value["booleanValue"])
    if "integerValue" in fs_value:
        try:
            return int(fs_value["integerValue"])
        except (TypeError, ValueError):
            return 0
    if "doubleValue" in fs_value:
        return float(fs_value["doubleValue"])
    if "timestampValue" in fs_value:
        return str(fs_value["timestampValue"])
    if "stringValue" in fs_value:
        return str(fs_value["stringValue"])
    if "referenceValue" in fs_value:
        return str(fs_value["referenceValue"])
    if "arrayValue" in fs_value:
        values = (fs_value.get("arrayValue") or {}).get("values") or []
        return [from_firestore_value(item) for item in values]
    if "mapValue" in fs_value:
        fields = (fs_value.get("mapValue") or {}).get("fields") or {}
        return {k: from_firestore_value(v) for k, v in fields.items()}
    return None


def dict_to_fields(payload: dict[str, Any]) -> dict[str, Any]:
    return {str(k): to_firestore_value(v) for k, v in payload.items()}


def doc_to_dict(doc: dict[str, Any]) -> dict[str, Any]:
    if not isinstance(doc, dict):
        return {}
    name = str(doc.get("name") or "")
    doc_id = name.rsplit("/", 1)[-1] if "/" in name else ""
    fields = doc.get("fields") or {}
    decoded = {k: from_firestore_value(v) for k, v in fields.items()}
    if doc_id and not decoded.get("id"):
        decoded["_docId"] = doc_id
    else:
        decoded["_docId"] = decoded.get("id") or doc_id
    if doc.get("createTime") and "createdAt" not in decoded:
        decoded["createdAt"] = doc["createTime"]
    if doc.get("updateTime") and "updatedAt" not in decoded:
        decoded["updatedAt"] = doc["updateTime"]
    return decoded

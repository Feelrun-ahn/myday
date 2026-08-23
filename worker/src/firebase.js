/**
 * Firebase 관리자 권한을 Workers 에서 흉내내는 최소 구현.
 *
 * Cloud Functions 를 안 쓰기로 했으므로 두 가지를 직접 해야 한다.
 *   1. 클라이언트가 보낸 Firebase ID 토큰 검증 (누가 부른 건지)
 *   2. 서비스 계정으로 Firestore·FCM 호출 (보안 규칙을 우회하는 권한)
 */

const JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

let jwkCache = { keys: null, fetchedAt: 0 };

function b64urlToBytes(s) {
  const pad = s.length % 4 === 0 ? "" : "=".repeat(4 - (s.length % 4));
  const b64 = (s + pad).replace(/-/g, "+").replace(/_/g, "/");
  const raw = atob(b64);
  return Uint8Array.from(raw, (c) => c.charCodeAt(0));
}

function decodeJwtPart(part) {
  return JSON.parse(new TextDecoder().decode(b64urlToBytes(part)));
}

/** 클라이언트 ID 토큰을 검증하고 uid 를 돌려준다. 실패하면 null. */
export async function verifyIdToken(token, projectId) {
  if (!token) return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;

  const [headerB64, payloadB64, signatureB64] = parts;
  let header, payload;
  try {
    header = decodeJwtPart(headerB64);
    payload = decodeJwtPart(payloadB64);
  } catch {
    return null;
  }

  const now = Math.floor(Date.now() / 1000);
  if (payload.aud !== projectId) return null;
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) return null;
  if (!payload.sub) return null;
  if (payload.exp <= now) return null;
  if (payload.iat > now + 60) return null;

  // 공개키는 1시간 캐시
  if (!jwkCache.keys || Date.now() - jwkCache.fetchedAt > 3600_000) {
    const res = await fetch(JWK_URL);
    if (!res.ok) return null;
    jwkCache = { keys: (await res.json()).keys, fetchedAt: Date.now() };
  }

  const jwk = jwkCache.keys.find((k) => k.kid === header.kid);
  if (!jwk) return null;

  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const ok = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    b64urlToBytes(signatureB64),
    new TextEncoder().encode(`${headerB64}.${payloadB64}`)
  );

  return ok ? payload.sub : null;
}

/* ─────────────── 서비스 계정 액세스 토큰 ─────────────── */

let tokenCache = { token: null, expiresAt: 0 };

function pemToPkcs8(pem) {
  const body = pem
    .replace(/-----BEGIN PRIVATE KEY-----/, "")
    .replace(/-----END PRIVATE KEY-----/, "")
    .replace(/\\n/g, "")
    .replace(/\s/g, "");
  return Uint8Array.from(atob(body), (c) => c.charCodeAt(0));
}

function bytesToB64url(bytes) {
  let s = "";
  for (const b of new Uint8Array(bytes)) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

export async function getAccessToken(env) {
  if (tokenCache.token && Date.now() < tokenCache.expiresAt - 60_000) {
    return tokenCache.token;
  }

  const now = Math.floor(Date.now() / 1000);
  const header = { alg: "RS256", typ: "JWT" };
  const claims = {
    iss: env.SERVICE_ACCOUNT_EMAIL,
    scope: [
      "https://www.googleapis.com/auth/datastore",
      "https://www.googleapis.com/auth/firebase.messaging",
    ].join(" "),
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  };

  const encoder = new TextEncoder();
  const unsigned =
    bytesToB64url(encoder.encode(JSON.stringify(header))) +
    "." +
    bytesToB64url(encoder.encode(JSON.stringify(claims)));

  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToPkcs8(env.SERVICE_ACCOUNT_PRIVATE_KEY),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    encoder.encode(unsigned)
  );

  const jwt = `${unsigned}.${bytesToB64url(signature)}`;

  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });
  if (!res.ok) throw new Error("access token 발급 실패");

  const data = await res.json();
  tokenCache = {
    token: data.access_token,
    expiresAt: Date.now() + data.expires_in * 1000,
  };
  return tokenCache.token;
}

/* ─────────────── Firestore REST ─────────────── */

const FS = "https://firestore.googleapis.com/v1";

function docBase(projectId) {
  return `${FS}/projects/${projectId}/databases/(default)/documents`;
}

/** Firestore 의 타입 래핑을 평범한 JS 값으로 편다. */
export function unwrap(fields) {
  if (!fields) return {};
  const out = {};
  for (const [k, v] of Object.entries(fields)) {
    out[k] = unwrapValue(v);
  }
  return out;
}

function unwrapValue(v) {
  if ("stringValue" in v) return v.stringValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return v.doubleValue;
  if ("booleanValue" in v) return v.booleanValue;
  if ("nullValue" in v) return null;
  if ("timestampValue" in v) return new Date(v.timestampValue).getTime();
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(unwrapValue);
  if ("mapValue" in v) return unwrap(v.mapValue.fields);
  return null;
}

export function wrap(value) {
  if (value === null || value === undefined) return { nullValue: null };
  if (typeof value === "string") return { stringValue: value };
  if (typeof value === "boolean") return { booleanValue: value };
  if (typeof value === "number")
    return Number.isInteger(value)
      ? { integerValue: String(value) }
      : { doubleValue: value };
  if (value instanceof Date) return { timestampValue: value.toISOString() };
  if (Array.isArray(value))
    return { arrayValue: { values: value.map(wrap) } };
  return {
    mapValue: { fields: Object.fromEntries(Object.entries(value).map(([k, v]) => [k, wrap(v)])) },
  };
}

export async function fsGet(env, path) {
  const token = await getAccessToken(env);
  const res = await fetch(`${docBase(env.FIREBASE_PROJECT_ID)}/${path}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Firestore GET 실패 ${res.status}`);
  const doc = await res.json();
  return { name: doc.name, data: unwrap(doc.fields) };
}

export async function fsList(env, path) {
  const token = await getAccessToken(env);
  const res = await fetch(`${docBase(env.FIREBASE_PROJECT_ID)}/${path}?pageSize=300`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!res.ok) return [];
  const body = await res.json();
  return (body.documents || []).map((d) => ({ name: d.name, data: unwrap(d.fields) }));
}

/** merge = true 면 updateMask 로 지정한 필드만 덮어쓴다. */
export async function fsWrite(env, path, obj, { create = false } = {}) {
  const token = await getAccessToken(env);
  const keys = Object.keys(obj);
  const mask = keys.map((k) => `updateMask.fieldPaths=${encodeURIComponent(k)}`).join("&");
  const url = create
    ? `${docBase(env.FIREBASE_PROJECT_ID)}/${path}?currentDocument.exists=false`
    : `${docBase(env.FIREBASE_PROJECT_ID)}/${path}?${mask}`;

  const res = await fetch(url, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      fields: Object.fromEntries(keys.map((k) => [k, wrap(obj[k])])),
    }),
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(`Firestore WRITE 실패 ${res.status} ${text}`);
  }
  return res.json();
}

/** 배열 필드에 값 추가 — REST 에는 arrayUnion 이 transform 으로만 있다. */
export async function fsArrayUnion(env, path, field, value) {
  const token = await getAccessToken(env);
  const res = await fetch(`${docBase(env.FIREBASE_PROJECT_ID)}:commit`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      writes: [
        {
          transform: {
            document: `${docBase(env.FIREBASE_PROJECT_ID)}/${path}`,
            fieldTransforms: [
              { fieldPath: field, appendMissingElements: { values: [wrap(value)] } },
            ],
          },
        },
      ],
    }),
  });
  if (!res.ok) throw new Error(`arrayUnion 실패 ${res.status}`);
}

/* ─────────────── FCM ─────────────── */

export async function sendFcm(env, tokens, title, body) {
  if (!tokens.length) return;
  const accessToken = await getAccessToken(env);
  await Promise.all(
    tokens.map((t) =>
      fetch(
        `https://fcm.googleapis.com/v1/projects/${env.FIREBASE_PROJECT_ID}/messages:send`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: { token: t, notification: { title, body } },
          }),
        }
      ).catch(() => null)
    )
  );
}

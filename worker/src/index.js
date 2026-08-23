import { cacheKeyFor, cachedFetch, ttlFor } from "./cache.js";
import {
  handleRoomCreate, handleRoomJoin, handleRoomLeave,
  handleRoomKick, handleRoomNotify,
} from "./rooms.js";
import {
  verifyIdToken,
  fsGet,
  fsList,
  fsWrite,
  fsArrayUnion,
  sendFcm,
} from "./firebase.js";

/**
 * 학교 시간표 앱 백엔드.
 *
 *   GET  /neis/:service        NEIS 프록시 (인증키를 앱에 넣지 않기 위함)
 *   POST /invite/create        학생이 6자리 보호자 코드 생성
 *   POST /invite/redeem        보호자가 코드 입력 → 양쪽 연결
 *   POST /routine/completed    오늘 루틴 완료 확인 후 보호자에게 알림
 *
 * /invite/*, /routine/* 은 Authorization: Bearer <Firebase ID 토큰> 필요.
 */

const NEIS_BASE = "https://open.neis.go.kr/hub/";
const ALLOWED_NEIS = new Set([
  "schoolInfo",
  "elsTimetable",
  "misTimetable",
  "hisTimetable",
  "spsTimetable",
  "mealServiceDietInfo",
  "SchoolSchedule",
]);

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8" },
  });

// 혼동하기 쉬운 글자(0/O, 1/I)를 뺀 6자리
const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const makeCode = () => {
  const bytes = crypto.getRandomValues(new Uint8Array(6));
  return Array.from(bytes, (b) => ALPHABET[b % ALPHABET.length]).join("");
};

async function requireUid(request, env) {
  const header = request.headers.get("Authorization") || "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : null;
  return verifyIdToken(token, env.FIREBASE_PROJECT_ID);
}

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    const path = url.pathname;

    try {
      if (path.startsWith("/neis/")) return handleNeis(request, env, url, ctx);
      if (path === "/invite/create") return handleCreateInvite(request, env);
      if (path === "/invite/redeem") return handleRedeemInvite(request, env);
      if (path === "/routine/completed") return handleRoutineCompleted(request, env);
      if (path === "/notice/send") return handleNoticeSend(request, env);

      // 공유 캘린더 — 전부 로그인 필요
      if (path.startsWith("/room/")) {
        const uid = await requireUid(request, env);
        if (!uid) return json({ error: "unauthenticated" }, 401);
        if (path === "/room/create") return handleRoomCreate(request, env, uid);
        if (path === "/room/join") return handleRoomJoin(request, env, uid);
        if (path === "/room/leave") return handleRoomLeave(request, env, uid);
        if (path === "/room/kick") return handleRoomKick(request, env, uid);
        if (path === "/room/notify") return handleRoomNotify(request, env, uid);
      }
      return json({ error: "not_found" }, 404);
    } catch (e) {
      return json({ error: "internal", message: String(e.message || e) }, 500);
    }
  },
};

/* ─────────────── NEIS 프록시 ─────────────── */

/**
 * 인증키 목록. 앞에서부터 쓰고, 한도가 차면 다음 키로 넘어간다.
 *
 * 무작위로 나눠 쓰지 않는 이유: 세 키가 동시에 소진된다.
 * 순차로 쓰면 1번이 죽어도 2·3번이 온전히 남아서 그날을 버틸 수 있다.
 */
function neisKeys(env) {
  return [env.NEIS_KEY, env.NEIS_KEY_2, env.NEIS_KEY_3].filter(Boolean);
}

/**
 * 한도 초과인지 판별한다.
 *
 * 아무 오류에나 다음 키로 넘기면 안 된다 — 파라미터가 틀린 경우까지 키를 바꿔가며
 * 재시도하게 되고, 진짜 문제를 못 보고 지나친다. 한도 관련 코드만 잡는다.
 */
const QUOTA_CODES = new Set([
  "INFO-300",    // 인증키 만료
  "ERROR-290",   // 인증키가 유효하지 않음
  "ERROR-337",   // 일일 트래픽 제한 초과
  "ERROR-500",   // 서버 오류(과부하 시 나오기도 한다)
]);

function quotaExceeded(body) {
  try {
    const parsed = JSON.parse(body);
    const codes = [];
    if (parsed.RESULT?.CODE) codes.push(parsed.RESULT.CODE);
    for (const value of Object.values(parsed)) {
      if (!Array.isArray(value)) continue;
      for (const part of value) {
        if (part?.RESULT?.CODE) codes.push(part.RESULT.CODE);
      }
    }
    return codes.some((c) => QUOTA_CODES.has(c));
  } catch {
    return false;
  }
}

async function handleNeis(request, env, url, ctx) {
  const service = url.pathname.slice("/neis/".length);
  if (!ALLOWED_NEIS.has(service)) return json({ error: "unknown_service" }, 400);

  // 같은 반 친구들이 같은 질의를 던지면 캐시 키가 같아지도록 정규화한다.
  const key = cacheKeyFor(service, url.searchParams);

  // 사용자가 직접 새로고침하면 캐시를 건너뛴다.
  // 학교가 시간표를 나중에 채워 넣으면 캐시 TTL 동안 빈 칸이 남기 때문이다.
  const bypass = url.searchParams.get("fresh") === "1";

  return cachedFetch({
    key,
    bypass,
    ttl: ttlFor(service),
    kv: env.NEIS_CACHE,
    ctx,
    fetchFresh: async () => {
      const keys = neisKeys(env);
      if (keys.length === 0) {
        return { body: JSON.stringify({ RESULT: { CODE: "ERROR-290" } }), status: 200 };
      }

      let last = null;
      for (const apiKey of keys) {
        const upstream = new URL(NEIS_BASE + service);
        for (const [k, v] of url.searchParams) {
          if (k.toUpperCase() === "KEY") continue;   // 클라이언트가 키를 넘기지 못하게
          if (k === "fresh") continue;               // 우리 쪽 표시라 NEIS 에 보내지 않는다
          upstream.searchParams.set(k, v);
        }
        upstream.searchParams.set("KEY", apiKey);
        upstream.searchParams.set("Type", "json");

        const res = await fetch(upstream.toString());
        const body = await res.text();
        last = { body, status: res.status };

        // 한도 문제일 때만 다음 키로. 그 밖의 응답은 그대로 돌려준다.
        if (!quotaExceeded(body)) return last;
      }
      return last;
    },
  });
}

/* ─────────────── 안내 알림 ─────────────── */

/**
 * 안내를 보낸 뒤 상대에게 FCM 을 쏜다.
 *
 * 클라이언트가 보낸 문구를 그대로 믿지 않고 Firestore 에서 다시 읽는다 —
 * 남의 이름으로 아무 알림이나 보낼 수 있으면 안 되니까.
 */
async function handleNoticeSend(request, env) {
  const uid = await requireUid(request, env);
  if (!uid) return json({ error: "unauthenticated" }, 401);

  const body = await request.json().catch(() => ({}));
  const studentUid = String(body.studentUid || "");
  const noticeId = String(body.noticeId || "");
  if (!studentUid || !noticeId) return json({ error: "invalid_argument" }, 400);

  const [notice, student] = await Promise.all([
    fsGet(env, `users/${studentUid}/notices/${noticeId}`),
    fsGet(env, `users/${studentUid}`),
  ]);
  if (!notice) return json({ error: "not_found" }, 404);

  // 실제로 이 사람이 보낸 안내인지 확인
  if (notice.data.fromUid !== uid) return json({ error: "forbidden" }, 403);

  const guardians = student?.data?.linkedGuardians || [];
  // 학생이 보냈으면 보호자 전원에게, 보호자가 보냈으면 학생에게
  const recipients =
    notice.data.from === "student" ? guardians : [studentUid];

  const tokens = [];
  for (const recipientUid of recipients) {
    if (recipientUid === uid) continue;
    const doc = await fsGet(env, `users/${recipientUid}`);
    tokens.push(...((doc?.data?.fcmTokens) || []));
  }
  if (tokens.length === 0) return json({ ok: true, notified: false });

  const title = notice.data.from === "student" ? "자녀가 알려왔어요" : "보호자 안내";
  await sendFcm(env, tokens, `${notice.data.fromName || title}`, notice.data.text);

  return json({ ok: true, notified: true, count: tokens.length });
}

/* ─────────────── 루틴 완료 알림 ─────────────── */

/**
 * 클라이언트가 "다 했어요" 라고 알려도 그대로 믿지 않는다.
 * Firestore 를 다시 읽어서 실제로 오늘 루틴이 전부 완료됐을 때만 보낸다.
 */
async function handleRoutineCompleted(request, env) {
  const uid = await requireUid(request, env);
  if (!uid) return json({ error: "unauthenticated" }, 401);

  const body = await request.json().catch(() => ({}));
  const day = String(body.day || "");
  if (!/^\d{8}$/.test(day)) return json({ error: "invalid_day" }, 400);

  const [logDoc, routines, studentDoc] = await Promise.all([
    fsGet(env, `users/${uid}/routineLogs/${day}`),
    fsList(env, `users/${uid}/routines`),
    fsGet(env, `users/${uid}`),
  ]);

  const completed = logDoc?.data?.completed || [];
  const total = routines.length;

  // 항목마다 알리면 감시처럼 느껴진다. 전부 끝냈을 때만.
  if (total === 0 || completed.length < total) {
    return json({ ok: true, notified: false });
  }

  // 하루 한 번만
  if (logDoc?.data?.notifiedAt) {
    return json({ ok: true, notified: false, reason: "already_notified" });
  }

  const guardians = studentDoc?.data?.linkedGuardians || [];
  if (!guardians.length) return json({ ok: true, notified: false });

  const tokens = [];
  for (const guardianUid of guardians) {
    const g = await fsGet(env, `users/${guardianUid}`);
    tokens.push(...(g?.data?.fcmTokens || []));
  }

  await sendFcm(
    env,
    tokens,
    "오늘 루틴 완료",
    `${studentDoc?.data?.displayName || "자녀"}가 오늘 루틴을 모두 마쳤어요.`
  );

  await fsWrite(env, `users/${uid}/routineLogs/${day}`, { notifiedAt: new Date() });

  return json({ ok: true, notified: true });
}

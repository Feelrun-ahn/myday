/**
 * 공유 캘린더 방.
 *
 * 방 코드는 **숫자 4자리**다. 보호자 초대 코드(영숫자 6자리)와 형식을 일부러 다르게 뒀다 —
 * 사용자가 어디에 넣는 코드인지 헷갈리지 않게 하고, 저장소도 완전히 분리한다.
 *   보호자  invites/{ABC123}
 *   방      roomCodes/{4821}
 */
import { fsGet, fsWrite, fsList, fsArrayUnion, sendFcm } from "./firebase.js";

const MAX_MEMBERS = 50;

const json = (data, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8" },
  });

const makeRoomCode = () => {
  const n = crypto.getRandomValues(new Uint32Array(1))[0] % 10000;
  return String(n).padStart(4, "0");
};

const DEFAULT_TAGS = [
  { id: "assessment", name: "수행평가", color: "#FF9E80" },
  { id: "exam", name: "시험", color: "#FFD75E" },
  { id: "meetup", name: "모임", color: "#7BD88F" },
  { id: "etc", name: "기타", color: "#8BA4FF" },
];

export async function handleRoomCreate(request, env, uid) {
  const body = await request.json().catch(() => ({}));
  const name = String(body.name || "").trim().slice(0, 30);
  const nickname = String(body.nickname || "").trim().slice(0, 12);
  if (!name) return json({ error: "invalid_name" }, 400);
  if (!nickname) return json({ error: "invalid_nickname" }, 400);

  const roomId = crypto.randomUUID();

  // 코드가 겹치지 않을 때까지 몇 번 뽑는다. 4자리라 1만 개.
  let code = null;
  for (let i = 0; i < 8; i++) {
    const candidate = makeRoomCode();
    try {
      await fsWrite(env, `roomCodes/${candidate}`, { roomId }, { create: true });
      code = candidate;
      break;
    } catch {
      // 이미 쓰는 코드 — 다시 뽑는다
    }
  }
  if (!code) return json({ error: "code_generation_failed" }, 500);

  await fsWrite(env, `rooms/${roomId}`, {
    name,
    code,
    ownerUid: uid,
    memberUids: [uid],
    bannedUids: [],
    tags: DEFAULT_TAGS,
    createdAt: new Date(),
  });
  await fsWrite(env, `rooms/${roomId}/members/${uid}`, {
    nickname,
    notifyOnAdd: true,
    notifyMorning: true,
    joinedAt: new Date(),
  });
  await fsArrayUnion(env, `users/${uid}`, "joinedRooms", roomId);

  return json({ roomId, code });
}

export async function handleRoomJoin(request, env, uid) {
  const body = await request.json().catch(() => ({}));
  const code = String(body.code || "").replace(/\D/g, "");
  const nickname = String(body.nickname || "").trim().slice(0, 12);
  if (code.length !== 4) return json({ error: "invalid_code" }, 400);
  if (!nickname) return json({ error: "invalid_nickname" }, 400);

  const mapping = await fsGet(env, `roomCodes/${code}`);
  if (!mapping) return json({ error: "not_found" }, 404);

  const roomId = mapping.data.roomId;
  const room = await fsGet(env, `rooms/${roomId}`);
  if (!room) return json({ error: "not_found" }, 404);

  const members = room.data.memberUids || [];
  const banned = room.data.bannedUids || [];

  if (banned.includes(uid)) return json({ error: "banned" }, 403);
  if (members.includes(uid)) return json({ roomId, already: true });
  if (members.length >= MAX_MEMBERS) return json({ error: "room_full" }, 409);

  await fsArrayUnion(env, `rooms/${roomId}`, "memberUids", uid);
  await fsWrite(env, `rooms/${roomId}/members/${uid}`, {
    nickname,
    notifyOnAdd: true,
    notifyMorning: true,
    joinedAt: new Date(),
  });
  await fsArrayUnion(env, `users/${uid}`, "joinedRooms", roomId);

  return json({ roomId });
}

export async function handleRoomLeave(request, env, uid) {
  const body = await request.json().catch(() => ({}));
  const roomId = String(body.roomId || "");
  const room = await fsGet(env, `rooms/${roomId}`);
  if (!room) return json({ error: "not_found" }, 404);

  // 방장이 나가면 방이 주인 없이 남는다. 다음 사람에게 넘긴다.
  const members = (room.data.memberUids || []).filter((m) => m !== uid);
  const patch = { memberUids: members };
  if (room.data.ownerUid === uid) {
    if (members.length === 0) {
      // 아무도 없으면 코드를 풀어준다
      await fsWrite(env, `roomCodes/${room.data.code}`, { roomId: null });
    } else {
      patch.ownerUid = members[0];
    }
  }
  await fsWrite(env, `rooms/${roomId}`, patch);
  return json({ ok: true });
}

export async function handleRoomKick(request, env, uid) {
  const body = await request.json().catch(() => ({}));
  const roomId = String(body.roomId || "");
  const targetUid = String(body.targetUid || "");
  const ban = body.ban === true;

  const room = await fsGet(env, `rooms/${roomId}`);
  if (!room) return json({ error: "not_found" }, 404);
  if (room.data.ownerUid !== uid) return json({ error: "forbidden" }, 403);
  if (targetUid === uid) return json({ error: "cannot_kick_self" }, 400);

  const members = (room.data.memberUids || []).filter((m) => m !== targetUid);
  const patch = { memberUids: members };
  if (ban) {
    patch.bannedUids = [...new Set([...(room.data.bannedUids || []), targetUid])];
  }
  await fsWrite(env, `rooms/${roomId}`, patch);
  return json({ ok: true, banned: ban });
}

/**
 * 일정이 올라오면 방 사람들에게 알린다.
 * 올린 사람 본인과 알림을 끈 사람은 뺀다.
 */
export async function handleRoomNotify(request, env, uid) {
  const body = await request.json().catch(() => ({}));
  const roomId = String(body.roomId || "");
  const itemId = String(body.itemId || "");

  const [room, item] = await Promise.all([
    fsGet(env, `rooms/${roomId}`),
    fsGet(env, `rooms/${roomId}/items/${itemId}`),
  ]);
  if (!room || !item) return json({ error: "not_found" }, 404);
  if (item.data.authorUid !== uid) return json({ error: "forbidden" }, 403);
  if (!(room.data.memberUids || []).includes(uid)) return json({ error: "forbidden" }, 403);

  const members = await fsList(env, `rooms/${roomId}/members`);
  const tokens = [];
  for (const m of members) {
    const memberUid = m.name.split("/").pop();
    if (memberUid === uid) continue;
    if (m.data.notifyOnAdd === false) continue;
    const doc = await fsGet(env, `users/${memberUid}`);
    tokens.push(...((doc?.data?.fcmTokens) || []));
  }
  if (tokens.length === 0) return json({ ok: true, notified: false });

  await sendFcm(
    env,
    tokens,
    room.data.name,
    `${item.data.authorNick} · ${item.data.title}`
  );
  return json({ ok: true, notified: true, count: tokens.length });
}

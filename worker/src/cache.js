/**
 * NEIS 호출량 줄이기.
 *
 * 문제: 3학년 15반이 30명이면 아침마다 같은 시간표를 30번 불러온다. 급식은 학교 전체가
 * 같은 값이라 더 심하다. NEIS 인증키는 하루 한도가 있어서 이대로면 금방 막힌다.
 *
 * 해결: 요청을 정규화해서 같은 질의는 한 번만 NEIS 로 나간다.
 *
 *   1) 요청 병합  — 같은 isolate 안에서 동시에 들어온 같은 질의는 하나로 합친다
 *   2) Cache API  — 같은 지역(colo) 안에서 재사용. 가장 빠름
 *   3) KV         — 전 세계 공유. 다른 도시 친구가 불러도 여기서 맞는다
 *   4) stale 허용 — TTL 이 지나도 백그라운드로 갱신하고 옛 값을 즉시 준다
 *
 * 같은 반 30명이면 NEIS 호출은 하루 1~4회로 떨어진다.
 */

/** 데이터 성격에 따라 캐시 수명을 달리 잡는다. */
const TTL = {
  schoolInfo: { fresh: 60 * 60 * 24 * 30, stale: 60 * 60 * 24 * 90 },   // 학교 정보는 안 바뀐다
  timetable: { fresh: 60 * 60 * 6, stale: 60 * 60 * 24 * 2 },           // 시간표 변경은 하루 단위
  meal: { fresh: 60 * 60 * 12, stale: 60 * 60 * 24 * 3 },               // 급식은 월 단위로 미리 확정
  schedule: { fresh: 60 * 60 * 24, stale: 60 * 60 * 24 * 7 },           // 학사일정은 학기 단위
  empty: { fresh: 60 * 60 * 2, stale: 60 * 60 * 6 },                    // 결과 없음(방학·주말)
};

export function ttlFor(service) {
  if (service === "schoolInfo") return TTL.schoolInfo;
  if (service === "mealServiceDietInfo") return TTL.meal;
  if (service === "SchoolSchedule") return TTL.schedule;
  return TTL.timetable;
}

/**
 * 질의를 정규화한다. 파라미터 순서가 달라도, pIndex 가 있어도 같은 키가 나오게 한다.
 * 이게 안 되면 캐시가 사실상 동작하지 않는다.
 */
export function cacheKeyFor(service, searchParams) {
  const entries = [];
  for (const [k, v] of searchParams) {
    const key = k.toUpperCase();
    if (key === "KEY" || key === "TYPE") continue;
    if (!v) continue;
    entries.push([key, v.trim()]);
  }
  entries.sort(([a], [b]) => (a < b ? -1 : a > b ? 1 : 0));
  const query = entries.map(([k, v]) => `${k}=${v}`).join("&");
  return `${service}?${query}`;
}

/** 결과 없음(INFO-200)인지. 방학·주말에 반복 호출되는 걸 막으려고 따로 잡는다. */
export function isEmptyResult(body) {
  try {
    const parsed = JSON.parse(body);
    if (parsed.RESULT?.CODE === "INFO-200") return true;
    for (const value of Object.values(parsed)) {
      if (!Array.isArray(value)) continue;
      for (const part of value) {
        if (part?.RESULT?.CODE === "INFO-200") return true;
      }
    }
    return false;
  } catch {
    return false;
  }
}

// 같은 isolate 안의 동시 요청 병합
const inFlight = new Map();

/**
 * @param {object} opts
 * @param {string} opts.key        정규화된 캐시 키
 * @param {object} opts.ttl        { fresh, stale }
 * @param {KVNamespace} opts.kv    KV 바인딩 (없으면 건너뜀)
 * @param {Function} opts.fetchFresh  실제 NEIS 호출. { body, status } 를 돌려줘야 함
 * @param {ExecutionContext} opts.ctx
 */
export async function cachedFetch({ key, ttl, kv, fetchFresh, ctx, bypass = false }) {
  const cacheUrl = new URL(`https://neis-cache.internal/${encodeURIComponent(key)}`);
  const cacheKeyRequest = new Request(cacheUrl.toString());
  const edgeCache = caches.default;

  // 0) 사용자가 직접 새로고침한 경우 — 캐시를 건너뛰고 받아온 값으로 갱신한다.
  //    학교가 시간표를 나중에 채워 넣으면 TTL(6시간) 동안 빈 칸이 남기 때문이다.
  if (bypass) {
    const { body } = await fetchFresh();
    const effective = isEmptyResult(body) ? TTL.empty : ttl;
    if (kv) {
      ctx?.waitUntil(
        kv.put(key, JSON.stringify({ body, storedAt: Date.now() }), {
          expirationTtl: Math.max(effective.stale, 60),
        })
      );
    }
    const res = jsonResponse(body, "BYPASS");
    if (ctx) ctx.waitUntil(edgeCache.put(cacheKeyRequest, stamp(res.clone())));
    return res;
  }

  // 1) 같은 colo 의 엣지 캐시
  const edgeHit = await edgeCache.match(cacheKeyRequest);
  if (edgeHit) {
    const age = Number(edgeHit.headers.get("x-cache-age") || 0);
    if (Date.now() - age < ttl.fresh * 1000) {
      return withHeader(edgeHit, "HIT-edge");
    }
  }

  // 2) 전 세계 공유 KV
  let kvEntry = null;
  if (kv) {
    kvEntry = await kv.get(key, { type: "json" });
  }

  if (kvEntry) {
    const age = Date.now() - kvEntry.storedAt;
    if (age < ttl.fresh * 1000) {
      const res = jsonResponse(kvEntry.body, "HIT-kv");
      if (ctx) ctx.waitUntil(edgeCache.put(cacheKeyRequest, stamp(res.clone())));
      return res;
    }
    // 3) 지났지만 아주 오래되진 않았으면 옛 값을 주고 뒤에서 갱신한다.
    //    사용자는 기다리지 않고 NEIS 호출은 한 번만 나간다.
    if (age < ttl.stale * 1000) {
      if (ctx) ctx.waitUntil(refresh({ key, ttl, kv, fetchFresh, edgeCache, cacheKeyRequest }));
      return jsonResponse(kvEntry.body, "STALE");
    }
  }

  // 4) 진짜 없음 — 동시 요청은 하나로 묶는다
  if (inFlight.has(key)) {
    const body = await inFlight.get(key);
    return jsonResponse(body, "COALESCED");
  }

  const promise = (async () => {
    const { body } = await fetchFresh();
    const effective = isEmptyResult(body) ? TTL.empty : ttl;
    if (kv) {
      await kv.put(key, JSON.stringify({ body, storedAt: Date.now() }), {
        expirationTtl: Math.max(effective.stale, 60),
      });
    }
    return body;
  })();

  inFlight.set(key, promise);
  try {
    const body = await promise;
    const res = jsonResponse(body, "MISS");
    if (ctx) ctx.waitUntil(edgeCache.put(cacheKeyRequest, stamp(res.clone())));
    return res;
  } finally {
    inFlight.delete(key);
  }
}

async function refresh({ key, ttl, kv, fetchFresh, edgeCache, cacheKeyRequest }) {
  try {
    const { body } = await fetchFresh();
    const effective = isEmptyResult(body) ? TTL.empty : ttl;
    if (kv) {
      await kv.put(key, JSON.stringify({ body, storedAt: Date.now() }), {
        expirationTtl: Math.max(effective.stale, 60),
      });
    }
    await edgeCache.put(cacheKeyRequest, stamp(jsonResponse(body, "REFRESH")));
  } catch {
    // 갱신 실패해도 옛 값이 남아 있으니 조용히 넘어간다
  }
}

function jsonResponse(body, status) {
  return new Response(body, {
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "X-Cache": status,
      "Cache-Control": "public, max-age=300",
    },
  });
}

function stamp(res) {
  const headers = new Headers(res.headers);
  headers.set("x-cache-age", String(Date.now()));
  return new Response(res.body, { headers });
}

function withHeader(res, status) {
  const headers = new Headers(res.headers);
  headers.set("X-Cache", status);
  return new Response(res.body, { headers });
}

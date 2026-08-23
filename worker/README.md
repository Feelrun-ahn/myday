# myday-api (Cloudflare Workers)

Cloud Functions 대신 쓰는 백엔드입니다. **Firebase 를 Spark(무료) 플랜 그대로 둘 수 있습니다** —
Functions 만 Blaze 를 요구하기 때문입니다.

## 하는 일

| 경로 | 인증 | 설명 |
|---|---|---|
| `GET /neis/:service` | 불필요 | NEIS 프록시. 인증키가 앱에 들어가지 않게 함 |
| `POST /invite/create` | 필요 | 학생이 6자리 보호자 코드 생성 (24시간) |
| `POST /invite/redeem` | 필요 | 보호자가 코드 입력 → 양쪽 연결 |
| `POST /routine/completed` | 필요 | 오늘 루틴 전부 완료면 보호자에게 FCM |

인증이 필요한 경로는 `Authorization: Bearer <Firebase ID 토큰>` 을 받고,
Worker 가 Google 공개키로 직접 검증합니다.

## 배포

1. Firebase 콘솔 → 프로젝트 설정 → 서비스 계정 → **새 비공개 키 생성**.
   받은 JSON 에서 `client_email` 과 `private_key` 를 씁니다.

2. `wrangler.toml` 의 `FIREBASE_PROJECT_ID` 를 채웁니다.

3. NEIS 응답 캐시용 KV 를 만듭니다.
   ```bash
   wrangler kv namespace create NEIS_CACHE
   ```
   나온 `id` 를 `wrangler.toml` 의 `[[kv_namespaces]]` 에 붙여넣습니다.

4. 비밀 3개를 넣습니다.
   ```bash
   wrangler secret put NEIS_KEY
   wrangler secret put SERVICE_ACCOUNT_EMAIL
   wrangler secret put SERVICE_ACCOUNT_PRIVATE_KEY   # PEM 전체, -----BEGIN 부터 -----END 까지
   ```

5. 배포.
   ```bash
   npm install && wrangler deploy
   ```

6. 나온 주소를 앱의 `local.properties` 에 넣습니다.
   ```
   WORKER_BASE=https://myday-api.<계정>.workers.dev
   ```

## NEIS 호출량

인증키에 하루 한도가 있는데, 3학년 15반이 30명이면 아침마다 같은 시간표를 30번 부릅니다.
급식은 학교 전체가 같은 값이라 더 심합니다. 그래서 4단계로 막습니다.

| 단계 | 범위 | 역할 |
|---|---|---|
| 요청 병합 | 같은 isolate | 동시에 들어온 같은 질의를 하나로 합침 |
| Cache API | 같은 지역(colo) | 가장 빠른 재사용 |
| KV | 전 세계 | 다른 도시 친구가 불러도 여기서 맞음 |
| stale 허용 | — | TTL 이 지나도 옛 값을 즉시 주고 뒤에서 갱신 |

캐시 키는 파라미터 순서·대소문자·`pIndex` 차이를 정규화해서 만듭니다.
이게 안 되면 같은 질의가 다른 키로 갈려서 캐시가 사실상 동작하지 않습니다.

수명은 데이터 성격에 맞췄습니다.

| 데이터 | 신선 | stale 허용 |
|---|---|---|
| 학교 검색 | 30일 | 90일 |
| 시간표 | 6시간 | 2일 |
| 급식 | 12시간 | 3일 |
| 학사일정 | 24시간 | 7일 |
| 결과 없음(방학·주말) | 2시간 | 6시간 |

### 예비 인증키

NEIS 키에 하루 한도가 있어서 예비 키를 최대 2개 더 넣을 수 있습니다.

```bash
wrangler secret put NEIS_KEY_2
wrangler secret put NEIS_KEY_3
```

앞에서부터 쓰다가 **한도 초과 응답이 오면 그때만** 다음 키로 넘어갑니다.
무작위로 나눠 쓰면 세 키가 동시에 소진되지만, 순차로 쓰면 1번이 죽어도
2·3번이 온전히 남아 그날을 버틸 수 있습니다.

아무 오류에나 넘기지 않고 한도 관련 코드(`ERROR-337`, `INFO-300` 등)만 잡습니다.
파라미터가 틀린 경우까지 키를 바꿔가며 재시도하면 진짜 문제를 못 보고 지나칩니다.

**결과 없음을 따로 잡는 게 중요합니다.** NEIS 는 수업이 없는 날 빈 응답을 주는데,
이걸 캐시하지 않으면 방학 내내 앱이 계속 헛되이 두드립니다.

같은 반 30명 기준으로 NEIS 호출이 하루 수백 회에서 **1~4회**로 떨어집니다.
응답 헤더의 `X-Cache` 로 확인할 수 있습니다 (`HIT-kv` / `STALE` / `MISS` / `COALESCED`).

## Cloud Functions 와 다른 점 하나

Functions 에는 Firestore 트리거(`onDocumentWritten`)가 있어서 문서가 바뀌면 서버가
알아서 반응했습니다. **Workers 에는 그게 없습니다.**

그래서 루틴 완료 알림은 앱이 체크한 뒤 `/routine/completed` 를 직접 부르는 방식입니다.
다만 Worker 가 클라이언트 말을 그대로 믿지 않고 Firestore 를 다시 읽어서
정말 전부 완료됐는지 확인한 뒤에만 보냅니다. 알림이 하루 한 번만 가도록
`notifiedAt` 도 기록합니다.

호출이 유실될 수 있는 경우(앱이 바로 종료되는 등)는 알림이 안 갈 수 있습니다.
이게 마음에 걸리면 Cron Trigger 로 하루 몇 번 훑는 방식을 얹으면 됩니다.

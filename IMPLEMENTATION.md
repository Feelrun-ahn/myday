# 구현 노트 — 학교 시간표 앱

`handoff/` 문서를 Kotlin + Jetpack Compose 안드로이드 앱으로 옮긴 결과입니다.
README 의 권장 순서 **1~10단계를 전부** 구현했습니다. targetSdk 는 Android 16(API 36)입니다.

## 무엇이 들어 있나

| 단계 | 상태 | 파일 |
|---|---|---|
| 1. 디자인 토큰 → Compose 테마 | 완료 | `core/design/Tokens.kt` `Type.kt` `Theme.kt` `Subject.kt` |
| 2. NEIS 레포지토리 + Room 캐시 | 완료 | `data/neis/*` `data/local/*` `data/repo/*` |
| 3. 온보딩 → DataStore | 완료 | `ui/onboarding/*` `data/prefs/SettingsStore.kt` |
| 4. 오늘 화면 | 완료 | `ui/today/*` |
| 5. 주간 시간표 + 변경 감지 | 완료 | `ui/timetable/*` |
| 6. 급식 (주간/월간) | 완료 | `ui/meal/*` |
| 7. Glance 위젯 **8종** | 완료 | `widget/Widgets.kt` `widget/ExtraWidgets.kt` |
| 8. Firebase Auth + 할 일 | 완료 | `data/auth/*` `data/cloud/TodoRepository.kt` `ui/auth/*` `ui/todo/*` |
| 9. 루틴 + 보호자 연동 + FCM | 완료 | `data/cloud/*` `data/push/*` `ui/routine/*` `worker/src/index.js` |
| 10. 설정 (교시 시간 · 과목별 선생님 포함) | 완료 | `ui/settings/*` |

> 코드 점검 결과와 남은 위험은 **`REVIEW.md`** 에 따로 정리했습니다. 출시 전에 꼭 읽어 보세요.

> 단계별로 무엇을 해야 하는지는 **`SETUP.md`** 에 순서대로 정리했습니다.
> 아래는 구조 설명이고, 실제 작업은 그쪽을 보세요.

## 실행 방법

1. Android Studio 로 루트 폴더를 엽니다.
2. `local.properties` 에 NEIS 키를 추가합니다 (`local.properties.example` 참고).
   ```
   NEIS_KEY=발급받은_키
   ```
   키는 `BuildConfig` 로만 주입되고 소스에 하드코딩되지 않습니다.
3. `res/font/` 에 Pretendard 정적 웨이트 4종을 넣습니다.
   파일 이름은 `pretendard_regular / medium / semibold / bold`.
   **없어도 빌드는 됩니다** — 시스템 산세리프로 떨어집니다.
4. Firebase 설정 — `firebase/README.md`. `google-services.json` 을 `app/` 에 넣고,
   Firestore 규칙을 배포하고, Google 로그인용 SHA-1 을 등록합니다.
5. 백엔드 배포 — `worker/README.md`. 나온 주소를 `local.properties` 의 `WORKER_BASE` 에 넣습니다.
6. 실행.

## 문서와 다르게 간 곳 (3가지)

**1. Retrofit + Moshi 대신 OkHttp + JSONObject**
NEIS 응답이 `{ "misTimetable": [ {head}, {row:[...]} ] }` 라는 위치 기반 배열인데,
결과가 없으면 아예 형태가 다른 `{ "RESULT": {...} }` 로 옵니다. 타입 어댑터로 감싸면
서비스마다 DTO 가 두 벌씩 필요해서 오히려 깨지기 쉽습니다. `NeisService` 안에서
봉투를 흡수하고 바깥에는 항상 `List<JSONObject>` 만 넘깁니다 — 결과 없음은 빈 리스트.

**2. 위젯을 `SizeMode.Responsive` 하나가 아니라 리시버 3개로 분리**
WIDGETS.md 의 예시는 한 위젯이 세 크기를 담당하지만, 그러면 사용자가 홈 화면에서
"다음 수업"과 "주간 전체"를 **동시에** 놓을 수 없습니다. 세 개를 각각 등록해서
원하는 걸 골라 놓게 했습니다. 레이아웃 스펙 자체는 문서 그대로입니다.

**3. 시간표 주 이동 스와이프 범위를 ±26주로 제한**
바깥 탭 페이저와 안쪽 주간 페이저가 같은 좌우 제스처를 씁니다. 안쪽이 무한이면
시간표 탭에서는 탭 전환 스와이프가 영영 안 먹습니다. 양 끝에서 바깥으로 넘어가도록
범위를 잘랐습니다. **여기는 실제로 만져 보고 결정할 부분입니다** — 스와이프로 주를
넘기는 걸 포기하고 `‹ ›` 버튼만 두는 쪽이 더 나을 수도 있습니다.

## 문서에 답이 없어서 임의로 정한 것

- **교시 시각**: `scriptable-timetable.js` 의 값(09:00 / 09:55 / 10:50 / 11:45 /
  13:30 / 14:25 / 15:20 / 16:15, 점심 12:30–13:30)이 **기본값**이고,
  **설정 → 교시 시간** 에서 바꿉니다 (`core/util/PeriodTimes.kt`, `ui/settings/PeriodTimesScreen.kt`).
  값은 DataStore 에 한 줄로 저장되고 홈·시간표·위젯이 모두 같은 값을 씁니다.
  저장하면 위젯도 즉시 다시 그립니다.
- **D-day 판정 키워드**: 학사일정 이름에 고사·시험·수행·평가·지필이 들어가면
  수행평가로 봅니다 (`ScheduleRepository.ASSESSMENT_KEYWORDS`).
- **월간 급식 달력**: 일요일 시작 7열 그리드로 그렸습니다.

## Android 16 (API 36) 대응

`targetSdk`/`compileSdk` 를 36 으로 올리면서 함께 손본 것들입니다. 숫자만 바꾸면 안 되는
항목이 몇 개 있습니다.

- **edge-to-edge 옵트아웃이 사라짐** — 이미 `enableEdgeToEdge()` 와 `WindowInsets` 로
  짜여 있어서 그대로 통과합니다. 시스템 바 뒤로 그려지고 인셋을 직접 먹입니다.
- **예측형 뒤로가기** — `android:enableOnBackInvokedCallback="true"` 를 켜고,
  설정·로그인 화면은 `BackHandler` 로 명시적으로 받습니다.
- **대화면 방향 고정 무시** — 원래 방향을 고정하지 않아 영향 없습니다.
- **AGP·Kotlin 버전** — compileSdk 36 은 AGP 8.9 이상이 필요해서 8.11.1 / Kotlin 2.2.0 /
  KSP 2.2.0-2.0.2 로 올렸습니다. **이 조합은 검증하지 못했으니** 처음 열 때 Android Studio 의
  AGP Upgrade Assistant 가 제안하는 버전을 따르는 편이 안전합니다.

## Firebase 붙인 방식

- **인증** — 이메일/비밀번호 + Google(Credential Manager). `data/auth/AuthRepository.kt`.
  Firebase 예외 메시지를 한국어로 바꿔서 내보냅니다.
- **오프라인 지속성** — `persistentCacheSettings` 를 켰습니다. 비행기 모드에서 할 일을
  체크해도 나중에 동기화됩니다. 체크는 낙관적 업데이트라 화면이 먼저 바뀝니다.
- **준비물 마이그레이션** — 비로그인 때 Room 에 쌓인 준비물을 로그인 시 Firestore 로
  한 번 옮기고 로컬에서 지웁니다 (`data/repo/SupplyMigration.kt`). 두 소스가 겹치지 않게
  오늘 화면은 로그인 여부에 따라 한쪽만 봅니다.
- **보호자 연동** — 6자리 코드는 Worker 가 만들고 소모합니다. 클라이언트가 `invites` 를
  직접 읽을 수 있으면 6자리를 무작위로 돌려 남의 코드를 긁을 수 있어서 규칙에서 아예 막았습니다.
- **알림** — 항목 하나하나가 아니라 **오늘 루틴을 전부 마쳤을 때만** 보호자에게 보냅니다.
  매번 보내면 감시처럼 느껴집니다 (README §4.8 의 의도).

## 백엔드를 Cloud Functions 가 아니라 Cloudflare Workers 로 한 이유

Functions 만 Blaze(종량제) 플랜을 요구합니다. 그것 하나 때문에 Firebase 전체를
유료 플랜으로 올리고 카드를 등록해야 합니다. Worker 는 무료 티어로 충분하고,
NEIS 프록시도 같은 Worker 에 얹을 수 있어서 백엔드가 하나로 정리됩니다.

`worker/` 가 하는 일 네 가지:

| 경로 | 설명 |
|---|---|
| `GET /neis/:service` | NEIS 프록시 + 캐시 — 인증키 보호와 호출량 절감 |
| `POST /invite/create` | 보호자 코드 생성 (24시간) |
| `POST /invite/redeem` | 코드 소모 + 양쪽 연결 |
| `POST /routine/completed` | 완료 확인 후 FCM 발송 |

인증이 필요한 경로는 Firebase ID 토큰을 Bearer 로 받고, Worker 가 Google 공개키(JWK)로
직접 검증합니다. Firestore·FCM 호출은 서비스 계정 JWT 로 액세스 토큰을 받아서 REST 로 합니다.

### NEIS 호출량 절감

인증키에 하루 한도가 있는데, 같은 반 30명이 아침마다 같은 시간표를 각자 부르면 금방 막힙니다.
Worker 에서 네 겹으로 막습니다 — 요청 병합(같은 isolate) → Cache API(같은 지역) →
KV(전 세계 공유) → stale 허용(TTL 이 지나도 옛 값을 주고 뒤에서 갱신).

핵심은 **캐시 키 정규화**입니다. 파라미터 순서·대소문자·`pIndex` 차이를 없애야
같은 질의가 같은 키로 모입니다. 이게 안 되면 캐시가 있으나 마나예요.

수명은 데이터 성격에 맞췄습니다 — 학교 검색 30일, 시간표 6시간, 급식 12시간,
학사일정 24시간, **결과 없음(방학·주말) 2시간**. 마지막 게 중요한데, 빈 응답을
캐시하지 않으면 방학 내내 앱이 계속 헛되이 두드립니다.

같은 반 30명 기준 NEIS 호출이 하루 수백 회에서 1~4회로 떨어집니다.
응답 헤더 `X-Cache` 로 확인할 수 있습니다.

**대신 잃는 것이 하나 있습니다.** Functions 에는 Firestore 트리거가 있어서 문서가 바뀌면
서버가 알아서 반응하지만 Workers 에는 그게 없습니다. 그래서 루틴 완료 알림은 앱이 체크한 뒤
`/routine/completed` 를 직접 부르는 방식입니다. Worker 가 클라이언트 말을 그대로 믿지 않고
Firestore 를 다시 읽어서 정말 전부 완료됐는지 확인한 뒤에만 보내고, `notifiedAt` 을 기록해
하루 한 번만 갑니다. 다만 그 호출이 유실되면(앱이 바로 종료되는 등) 알림이 안 갈 수 있습니다.
신경 쓰이면 Cron Trigger 로 하루 몇 번 훑는 방식을 얹으면 됩니다.

## 개인정보 — Play 심사에서 물어볼 것들

- 학교·학년·반은 **Firestore 에 올리지 않습니다.** DataStore(기기)에만 있습니다.
- 광고 ID 미사용 — 매니페스트에서 `AD_ID` 권한을 `tools:node="remove"` 로 제거했습니다.
- Analytics 의 AD_ID / SSAID 수집도 꺼 뒀습니다.
- 데이터 보안 양식에 신고할 것은 **이메일 · 이름 · 사용자 생성 콘텐츠(할 일·루틴)** 뿐입니다.

## 지킨 것 확인

- 오프라인 우선 — 모든 화면이 Room Flow 를 먼저 구독하고, 네트워크는 그 위에 덮어씁니다.
- 빈 배열을 오류로 취급하지 않음 — `INFO-200` 은 빈 리스트로 흡수.
- 과목 색 고정 — `SubjectGroup` 에만 있고 사용자가 바꿀 수 없습니다.
- 색은 시간표 셀과 과목 태그에만.
- 체크박스 터치 영역 48dp (시각 19dp).
- 학교·학년·반은 DataStore 에만 저장, 서버 전송 없음.
- 위젯은 Room 만 읽고 네트워크를 치지 않음.

## 빌드 전 확인이 필요한 부분

안드로이드 SDK 없이 작성해서 **컴파일은 아직 돌려 보지 못했습니다.**
손이 갈 가능성이 높은 순서대로:

1. **AGP / Kotlin / 라이브러리 버전 조합** — 위에 적은 이유로 검증 불가. 가장 먼저 깨질 곳입니다.
2. **Glance API 시그니처** — `glance-appwidget:1.1.1` 기준으로 썼습니다.
3. **Firestore KTX import** — `firestoreSettings`, `persistentCacheSettings` 는 BOM
   버전에 따라 패키지 경로가 다를 수 있습니다.
4. **Worker 의 서비스 계정 서명** — WebCrypto 로 PKCS8 를 임포트하는 부분은 PEM 의
   줄바꿈 처리에 민감합니다. `wrangler secret put` 으로 넣을 때 `-----BEGIN` 부터
   `-----END` 까지 통째로 붙여넣으세요.

나머지 Compose 코드는 표준 API 만 씁니다.

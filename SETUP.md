# 내가 할 일 — 순서대로

위에서부터 하나씩. **앞 단계를 끝내야 다음이 되는 순서**로 짰습니다.
중간에 막히면 그 단계 번호를 알려주세요.

전체 소요: 손 움직이는 시간 2~3시간 + 기다리는 시간 약 3주(비공개 테스트).

---

> **앱 이름: 마이데이 / 패키지: `kr.myday.app`** 로 확정했습니다.
> 패키지 이름은 한 번 출시하면 영영 못 바꾸니 Firebase 등록 전에 확인하세요.

## 0단계 · 준비물 확인

- [ ] Android Studio 설치 (최신 버전)
- [ ] 성인 명의 Google 계정 — Play 개발자 계정은 만 18세 이상만 만들 수 있습니다
- [ ] Cloudflare 계정 (무료)
- [ ] Node.js 20 이상

---

## 1단계 · NEIS 인증키 받기

1. [open.neis.go.kr](https://open.neis.go.kr) 가입
2. 인증키 신청 → 발급 (무료, 보통 즉시)
3. 키를 메모장에 복사해 둡니다. **아직 어디에도 붙여넣지 마세요.** 3단계에서 씁니다.

> 키 없이 호출하면 결과가 5건으로 잘립니다. 시간표가 5교시까지만 나오면 이걸 의심하세요.

---

## 2단계 · Firebase 프로젝트 만들기

Blaze(유료) 플랜은 **필요 없습니다.** Spark 무료 그대로 갑니다.

1. [console.firebase.google.com](https://console.firebase.google.com) → 프로젝트 추가
2. Google 애널리틱스는 **끄세요.** 아동 대상 앱이라 안 켜는 게 심사에 유리합니다.
3. 프로젝트 만들어지면 → Android 앱 추가
   - 패키지 이름: `kr.myday.app` (정확히 이대로)
4. `google-services.json` 다운로드 → 프로젝트의 **`app/` 폴더**에 넣기
   - `app/src/`가 아니라 `app/` 바로 아래입니다
5. 왼쪽 메뉴 Authentication → 시작하기 → 로그인 방법에서 두 개 켜기
   - 이메일/비밀번호
   - Google
6. 왼쪽 메뉴 Firestore Database → 데이터베이스 만들기
   - 위치는 `asia-northeast3` (서울)
   - **프로덕션 모드**로 시작 (테스트 모드로 하면 30일 뒤 다 막힙니다)

### 2-1. SHA-1 등록 (Google 로그인용)

이거 빼먹으면 이메일 로그인은 되는데 **Google 버튼만 조용히 실패**합니다. 원인 찾기 제일 어려운 부분이에요.

프로젝트 폴더에서:

```bash
./gradlew signingReport
```

출력에서 `Variant: debug` 아래의 `SHA1:` 값을 복사 →
Firebase 콘솔 → 프로젝트 설정 → 내 앱 → 디지털 지문 추가

> Play 출시할 때 한 번 더 해야 합니다. Play가 앱을 재서명하기 때문에 로컬 키와 다릅니다.
> 8단계에서 다시 안내합니다.

---

## 3단계 · Cloudflare Worker 배포

```bash
cd worker
npm install
npx wrangler login
```

### 3-1. 캐시용 KV 만들기

```bash
npx wrangler kv namespace create NEIS_CACHE
```

출력에 나온 `id = "..."` 를 `worker/wrangler.toml` 의 `[[kv_namespaces]]` 에 붙여넣습니다.

### 3-2. 프로젝트 ID 넣기

`worker/wrangler.toml` 의 `FIREBASE_PROJECT_ID` 를 Firebase 프로젝트 ID로 바꿉니다.
(Firebase 콘솔 → 프로젝트 설정 맨 위)

### 3-3. 서비스 계정 키 받기

Firebase 콘솔 → 프로젝트 설정 → **서비스 계정** 탭 → 새 비공개 키 생성 → JSON 다운로드

이 JSON 안에 `client_email` 과 `private_key` 가 있습니다.

### 3-4. 비밀값 3개 넣기

```bash
npx wrangler secret put NEIS_KEY
# 1단계에서 받은 키 붙여넣기

npx wrangler secret put SERVICE_ACCOUNT_EMAIL
# JSON 의 client_email 값

npx wrangler secret put SERVICE_ACCOUNT_PRIVATE_KEY
# JSON 의 private_key 값 — "-----BEGIN PRIVATE KEY-----" 부터
# "-----END PRIVATE KEY-----" 까지 통째로
```

> 세 번째가 제일 자주 깨집니다. JSON 안에서는 줄바꿈이 `\n` 문자로 들어있는데,
> 그대로 복사해서 붙여넣으면 됩니다. 코드가 두 형태 다 처리합니다.

### 3-5. 배포

```bash
npx wrangler deploy
```

나온 주소(`https://myday-api.○○○.workers.dev`)를 복사해 둡니다.

### 3-6. 잘 되는지 확인

```bash
curl "https://myday-api.○○○.workers.dev/neis/schoolInfo?SCHUL_NM=목운중학교"
```

학교 정보가 나오면 성공. 같은 명령을 한 번 더 치고 응답 헤더의 `X-Cache` 를 보면
`MISS` → `HIT-kv` 로 바뀌어 있어야 합니다. 그러면 캐시가 도는 겁니다.

---

## 4단계 · Firestore 보안 규칙 배포

```bash
npm install -g firebase-tools
firebase login
firebase deploy --only firestore:rules
```

프로젝트 루트에 `firebase.json` 이 없다고 하면 `firebase init firestore` 를 먼저 실행하고,
규칙 파일 경로를 `firebase/firestore.rules` 로 지정하세요.

> 이 규칙이 중요한 이유: `invites` 컬렉션을 클라이언트가 못 읽게 막습니다.
> 안 막으면 6자리 코드를 무작위로 돌려서 남의 보호자 코드를 가로챌 수 있습니다.

---

## 5단계 · 앱에 주소 연결하기

프로젝트 루트에 `local.properties` 파일을 만들고 (이미 있으면 아래 줄만 추가):

```
WORKER_BASE=https://myday-api.○○○.workers.dev
NEIS_KEY=
```

`NEIS_KEY` 는 비워 두세요. Worker가 대신 들고 있습니다.

이 파일은 `.gitignore` 에 이미 들어 있어서 커밋되지 않습니다.

---

## 6단계 · 폰트 넣기 (선택)

`res/font/` 에 Pretendard 정적 웨이트 4종을 넣습니다.
파일명은 `pretendard_regular` / `medium` / `semibold` / `bold`.

**안 넣어도 빌드는 됩니다.** 시스템 기본 폰트로 떨어질 뿐이에요.
디자인대로 나오게 하려면 넣는 걸 권합니다.

---

## 7단계 · 실행해보기

Android Studio에서 프로젝트 열고 실행.

첫 실행 순서:
1. 학교 검색 → 목운중학교 선택
2. 3학년 15반 선택
3. 오늘 화면에 시간표가 뜨는지 확인

### 교시 시간 맞추기

기본값은 09:00 시작으로 넣어놨는데, 이건 제가 임의로 정한 값입니다.
실제 학교 시간과 다르면:

**설정 → 교시 시간** 에서 고치세요. 숫자만 쳐도 `0900` → `09:00` 으로 자동 정리됩니다.
저장하면 위젯의 "다음 수업"도 바로 반영됩니다.

---

## 8단계 · Play Console 등록

여기부터 성인 명의가 필요합니다.

1. [play.google.com/console](https://play.google.com/console) → 개발자 계정 만들기
   - 등록비 $25 (일회성)
   - 본인 확인에 며칠 걸릴 수 있습니다
2. 앱 만들기 → 이름, 언어(한국어), 무료
3. **타겟 사용자층 및 콘텐츠** 설문
   - 대상 연령에 13세 미만 포함 → Families 정책 적용
   - 광고 없음 선택
4. **데이터 보안** 양식 — 신고할 항목은 세 개뿐입니다
   - 이메일 주소 (계정 관리 목적)
   - 이름 (계정 관리 목적)
   - 사용자 생성 콘텐츠 (앱 기능 목적)
   - 학교·학년·반은 기기에만 저장하므로 **신고 대상이 아닙니다**
5. 개인정보처리방침 URL 필수 — GitHub Pages에 한 장 올려도 됩니다
6. 스토어 등록정보
   - 아이콘 512×512
   - 피처 그래픽 1024×500
   - 스크린샷 2장 이상

### 8-1. 릴리스 키 만들기

Android Studio → Build → Generate Signed App Bundle → Create new keystore

**`.jks` 파일과 비밀번호는 절대 잃어버리면 안 됩니다.** 잃으면 그 앱은 영영 업데이트 못 합니다.
백업 두 군데 이상 해두세요.

### 8-2. Play 앱 서명 SHA-1을 Firebase에 추가

AAB 업로드하면 Play Console → 설정 → 앱 서명 에서 SHA-1이 나옵니다.
이걸 **Firebase 콘솔에 추가로 등록**해야 출시 버전에서 Google 로그인이 됩니다.
(2-1에서 등록한 debug SHA-1과 별개입니다)

---

## 9단계 · 비공개 테스트 12명 × 14일

새로 만든 개인 개발자 계정이면 이걸 통과해야 프로덕션 출시가 열립니다.

1. Play Console → 테스트 → 비공개 테스트 → 트랙 만들기
2. AAB 업로드
3. 테스터 이메일 12명 이상 추가
4. **옵트인 링크를 각자에게 보내야 합니다.** 이메일만 추가하면 0명으로 잡힙니다.
   각자 링크 열고 → "테스터 되기" → Play 스토어에서 설치
5. 14일 연속 유지 → 프로덕션 접근 권한 신청

### 여기서 사람들이 떨어지는 이유

인원 미달이 아니라 **참여도 부족**입니다. 설치만 하고 안 여는 사람은 소용없어요.

- 넉넉하게 **14~15명** 받으세요. 중간에 빠지면 시계가 리셋됩니다
- 전부 같은 집·같은 와이파이면 의심 신호로 잡힙니다. 반 친구들로 흩어서 받으세요
- 테스터가 알려준 버그를 고치고 업데이트하는 기록이 남으면 심사에 유리합니다

---

## 10단계 · 프로덕션 출시

프로덕션 접근 권한이 나오면 (보통 7일 이내) 프로덕션 트랙에 올리고 심사 대기.

---

# 막히면 자주 나오는 것들

| 증상 | 원인 |
|---|---|
| 시간표가 5교시까지만 나옴 | NEIS 키가 안 실림 → Worker의 `NEIS_KEY` secret 확인 |
| Google 로그인만 실패 | SHA-1 미등록 (2-1, 8-2) |
| 로그인은 되는데 할 일이 안 저장됨 | Firestore 규칙 미배포 (4단계) |
| 보호자 코드 생성 실패 | `SERVICE_ACCOUNT_PRIVATE_KEY` 형식 문제 (3-4) |
| 시간표가 비어 있음 | 방학·주말이면 정상. 학기(SEM) 자동 재시도가 있으니 평일에 다시 확인 |
| `X-Cache` 가 계속 MISS | KV namespace id 를 `wrangler.toml` 에 안 넣음 (3-1) |

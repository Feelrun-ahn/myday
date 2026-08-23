# 지금부터 할 일 — 하나씩

NEIS 키는 받았으니 그다음부터입니다.
**앞 단계를 끝내야 다음이 됩니다.** 막히면 단계 번호를 알려주세요.

손 움직이는 시간 약 1시간 30분.

---

## 1단계 · 압축 풀고 열기 (5분)

1. `myday-android.zip` 을 압축 풉니다.
2. Android Studio → **Open** → 압축 푼 **폴더 자체**를 선택합니다.
   (`app` 폴더 말고 그 위 폴더입니다.)
3. 오른쪽 아래에 Gradle 동기화 진행 표시가 뜹니다. 몇 분 걸립니다.

**여기서 빨간 오류가 뜰 겁니다.** 정상입니다 — 아직 `google-services.json` 이 없어서요.
2단계를 끝내고 다시 동기화하면 사라집니다.

---

## 2단계 · Firebase 프로젝트 (20분)

### 2-1. 프로젝트 만들기

1. [console.firebase.google.com](https://console.firebase.google.com) 접속
   → **부모님 계정으로 로그인** (나중에 Play 개발자 계정과 같은 계정이면 편합니다)
2. **프로젝트 추가** → 이름은 아무거나 (예: `myday`)
3. **Google 애널리틱스는 "사용 안 함" 으로 끄세요.**
   아동 대상 앱이라 안 켜는 게 심사에 유리합니다.
4. 만들기 → 1분쯤 기다리면 완료

### 2-2. Android 앱 등록

1. 프로젝트 화면 가운데 **Android 아이콘** 클릭
2. Android 패키지 이름에 정확히 입력:
   ```
   kr.myday.app
   ```
   **오타가 나면 앱이 Firebase에 못 붙습니다.** 복사해서 붙여넣으세요.
3. 앱 닉네임: `마이데이` (아무거나 상관없음)
4. **디버그 서명 인증서 SHA-1 은 지금 비워두고** 다음으로 넘어갑니다. 2-4에서 넣습니다.
5. **google-services.json 다운로드**

### 2-3. 파일 넣기

받은 `google-services.json` 을 프로젝트의 **`app/` 폴더** 안에 넣습니다.

```
myday-android/
├── app/
│   ├── google-services.json   ← 여기
│   ├── build.gradle.kts
│   └── src/
├── worker/
└── settings.gradle.kts
```

`app/src/` 가 아니라 `app/` 바로 아래입니다.

넣었으면 Android Studio 에서 **Sync Now** 를 누릅니다. 아까 빨갛던 오류가 사라져야 합니다.

### 2-4. SHA-1 등록 (건너뛰지 마세요)

**이걸 안 하면 이메일 로그인은 되는데 Google 로그인 버튼만 아무 반응 없이 실패합니다.**
원인 찾기 가장 어려운 문제라 지금 해두세요.

Android Studio 아래쪽 **Terminal** 탭에서:

```bash
./gradlew signingReport
```

(윈도우면 `gradlew signingReport`)

출력이 길게 나오는데, 그중 이 부분을 찾습니다:

```
Variant: debug
Config: debug
Store: ...
Alias: AndroidDebugKey
MD5: ...
SHA1: A1:B2:C3:...        ← 이 줄을 복사
SHA-256: ...
```

Firebase 콘솔 → **⚙️ 프로젝트 설정** → 아래로 스크롤 → 내 앱 →
**디지털 지문 추가** → 붙여넣기.

### 2-5. 로그인 방법 켜기

Firebase 콘솔 왼쪽 메뉴 → **Authentication** → 시작하기 →
**Sign-in method** 탭에서 두 개를 켭니다:

- **이메일/비밀번호** → 사용 설정 → 저장
- **Google** → 사용 설정 → 프로젝트 지원 이메일 선택 → 저장

### 2-6. Firestore 만들기

왼쪽 메뉴 → **Firestore Database** → 데이터베이스 만들기

- 위치: **asia-northeast3 (서울)** ← 나중에 못 바꿉니다
- 모드: **프로덕션 모드로 시작**
  (테스트 모드로 하면 30일 뒤 모든 접근이 막힙니다)

---

## 3단계 · Firestore 보안 규칙 배포 (10분)

기본 규칙은 모든 접근을 막고 있어서, 우리 규칙을 올려야 앱이 동작합니다.

Terminal 에서:

```bash
npm install -g firebase-tools
firebase login
```

브라우저가 열리면 Firebase 와 **같은 계정**으로 로그인합니다.

그다음 프로젝트 폴더에서:

```bash
firebase init firestore
```

물어보는 것들:
- **Use an existing project** → 방금 만든 프로젝트 선택
- Firestore rules 파일 이름 → `firebase/firestore.rules` 입력
- 기존 파일을 덮어쓸지 → **N** (우리 규칙을 지켜야 합니다)
- indexes 파일 → 기본값 그대로 엔터

```bash
firebase deploy --only firestore:rules
```

> **왜 중요한가:** 이 규칙이 `invites` 컬렉션을 클라이언트에서 못 읽게 막습니다.
> 안 막으면 누가 6자리 코드를 무작위로 돌려서 남의 보호자 코드를 가로챌 수 있습니다.

---

## 4단계 · Cloudflare Worker 배포 (25분)

### 4-1. 서비스 계정 키 받기

Firebase 콘솔 → ⚙️ 프로젝트 설정 → **서비스 계정** 탭 →
**새 비공개 키 생성** → JSON 파일이 다운로드됩니다.

이 JSON 을 열면 안에 이런 게 있습니다:

```json
{
  "client_email": "firebase-adminsdk-xxxxx@....iam.gserviceaccount.com",
  "private_key": "-----BEGIN PRIVATE KEY-----\nMIIEv...
}
```

이 두 값을 4-4에서 씁니다. **이 파일은 절대 GitHub 에 올리면 안 됩니다.**

### 4-2. 로그인과 KV 만들기

```bash
cd worker
npm install
npx wrangler login
```

브라우저가 열리면 Cloudflare 계정으로 로그인합니다. (없으면 무료 가입)

```bash
npx wrangler kv namespace create NEIS_CACHE
```

출력에 이런 게 나옵니다:

```
[[kv_namespaces]]
binding = "NEIS_CACHE"
id = "a1b2c3d4e5f6..."
```

이 `id` 값을 복사해서 `worker/wrangler.toml` 을 열고
`id = "여기에-kv-namespace-id"` 부분을 바꿉니다.

### 4-3. 프로젝트 ID 넣기

같은 `wrangler.toml` 에서:

```toml
FIREBASE_PROJECT_ID = "여기에-firebase-프로젝트-id"
```

Firebase 콘솔 → ⚙️ 프로젝트 설정 → 맨 위 **프로젝트 ID** 를 복사해서 넣습니다.
(프로젝트 이름이 아니라 **ID** 입니다. 보통 `myday-a1b2c` 같은 모양)

### 4-4. 비밀값 3개 넣기

```bash
npx wrangler secret put NEIS_KEY
```
→ 물어보면 NEIS 인증키를 붙여넣고 엔터

```bash
npx wrangler secret put SERVICE_ACCOUNT_EMAIL
```
→ JSON 의 `client_email` 값

```bash
npx wrangler secret put SERVICE_ACCOUNT_PRIVATE_KEY
```
→ JSON 의 `private_key` 값. **`-----BEGIN PRIVATE KEY-----` 부터
`-----END PRIVATE KEY-----\n` 까지 통째로** 붙여넣습니다.

> 여기가 가장 자주 깨집니다. JSON 안에서 줄바꿈이 `\n` 문자로 들어있는데,
> 그대로 복사해서 넣으면 됩니다. 코드가 두 형태 다 처리합니다.

### 4-5. 배포

```bash
npx wrangler deploy
```

마지막 줄에 주소가 나옵니다:

```
https://myday-api.○○○.workers.dev
```

이 주소를 복사해 둡니다.

### 4-6. 잘 되는지 확인

```bash
curl -i "https://myday-api.○○○.workers.dev/neis/schoolInfo?SCHUL_NM=목운중학교"
```

학교 정보 JSON 이 나오면 성공입니다.

**같은 명령을 한 번 더 치고** 응답 위쪽 헤더를 봅니다:

```
X-Cache: MISS      ← 첫 번째
X-Cache: HIT-kv    ← 두 번째
```

`HIT-kv` 로 바뀌면 캐시가 도는 겁니다. 같은 반 친구 30명이 써도
NEIS 호출은 하루 몇 번으로 끝납니다.

---

## 5단계 · 앱에 주소 연결 (2분)

프로젝트 루트(= `settings.gradle.kts` 가 있는 폴더)에 **`local.properties`** 파일을
만들고 이렇게 씁니다:

```
WORKER_BASE=https://myday-api.○○○.workers.dev
NEIS_KEY=
```

- `WORKER_BASE` 는 4-5에서 나온 주소
- `NEIS_KEY` 는 **비워둡니다.** Worker 가 대신 들고 있으니까요

이 파일은 `.gitignore` 에 이미 들어 있어서 GitHub 에 올라가지 않습니다.

Android Studio 에서 **Sync Now** 한 번 더.

---

## 6단계 · 빌드하고 실행 (여기가 진짜 시작)

폰을 USB 로 연결하거나 에뮬레이터를 켜고 ▶︎ 실행.

**오류가 나올 가능성이 높습니다.** 제가 컴파일을 한 번도 못 돌려봤거든요.
빨간 글씨가 나오면 **그대로 복사해서 붙여주세요.** 바로 고쳐드립니다.

가장 나올 만한 곳은 세 군데입니다:
1. Gradle 플러그인 버전 조합
2. Glance(위젯) API 이름
3. Firestore 설정 함수 위치

### 실행되면 확인할 것

**학생으로:**
1. 로고 애니메이션 (마 → 이 → 데 → 이 순서로 들어오는지)
2. 설명 3장 넘기기 — 아래 점이 스르륵 늘어나는지
3. **누가 쓰나요? → 학생이에요**
4. 학교 검색 → 목운중학교 → 3학년 15반
5. 오늘 화면에 시간표가 뜨는지
6. 설정 → 교시 시간 → 실제 학교 시간에 맞추기
7. 홈 화면 길게 눌러 위젯 올려보기

**보호자 연동 테스트 (기기 2대 필요):**
1. 학생 폰: 할 일 탭 → 로그인 → 설정 → 보호자 연동 → **코드 만들기**
2. 보호자 폰: 마이데이 설치 → **누가 쓰나요? → 보호자예요**
3. 로그인 → 6자리 코드 입력 → 연결
4. 보호자 화면에 자녀 이름과 오늘 루틴이 뜨는지

> 기기가 하나뿐이면 에뮬레이터를 하나 더 띄워서 테스트하면 됩니다.

---

## 7단계 · GitHub + 개인정보처리방침 (15분)

Play 심사에 **개인정보처리방침 URL 이 필수**입니다.

### 7-1. 올리기 전 확인

```bash
git init
git status
```

이 목록에 **`local.properties`** 와 **`app/google-services.json`** 이
**안 보여야 합니다.** 보이면 멈추고 알려주세요.

### 7-2. 문의처 채우기

`docs/privacy.html` 을 열어서 맨 아래 **9. 문의처** 를 찾습니다:

```html
<li>개인정보 보호책임자: <strong>[이름]</strong></li>
<li>이메일: <code>[연락받을 이메일 주소]</code></li>
```

**두 곳 다 채워야 합니다. 비워두면 반려됩니다.**
실제로 메일을 확인할 수 있는 주소여야 합니다.

### 7-3. 올리고 Pages 켜기

1. GitHub 에서 새 저장소 만들기
2. 푸시
3. 저장소 → **Settings** → **Pages**
4. Source: `main` 브랜치, 폴더는 **`/docs`** 선택 → Save
5. 몇 분 뒤 주소가 생깁니다:
   ```
   https://<계정>.github.io/<저장소>/privacy.html
   ```
6. 브라우저로 열어서 제대로 보이는지 확인

---

## 8단계 · Play Console (여기부터 부모님 명의)

1. [play.google.com/console](https://play.google.com/console) → 개발자 계정 만들기
   - 등록비 $25 (한 번만)
   - 본인 확인에 며칠 걸릴 수 있습니다
2. 앱 만들기 → 이름 `마이데이`, 한국어, 무료
3. **앱 콘텐츠** 에서 채울 것:
   - 개인정보처리방침 URL → 7-3에서 만든 주소
   - 타겟 사용자층 → 13세 미만 포함 (Families 정책 적용)
   - 광고 → **없음**
   - 데이터 보안 → 신고할 건 **이메일 · 이름 · 사용자 생성 콘텐츠** 세 개뿐
     (학교·학년·반은 기기에만 저장하므로 신고 대상 아님)
4. 스토어 등록정보
   - 아이콘 512×512 → `play-icon-512.png` 사용
   - 피처 그래픽 1024×500 → 만들어야 합니다
   - 스크린샷 2장 이상 → 실행해서 캡처

### 8-1. 릴리스 키 만들기

Build → Generate Signed App Bundle → **Create new keystore**

**`.jks` 파일과 비밀번호는 절대 잃어버리면 안 됩니다.**
잃으면 그 앱은 영영 업데이트할 수 없습니다. 백업 두 군데 이상 해두세요.

### 8-2. Play 서명 SHA-1 을 Firebase 에 추가

AAB 를 업로드하면 Play Console → 설정 → **앱 서명** 에서 SHA-1 이 나옵니다.
이걸 Firebase 콘솔에 **추가로** 등록해야 출시 버전에서 Google 로그인이 됩니다.
(2-4에서 넣은 debug SHA-1 과 별개입니다. 둘 다 있어야 합니다.)

---

## 9단계 · 비공개 테스트 12명 × 14일

1. Play Console → 테스트 → 비공개 테스트 → 트랙 만들기
2. AAB 업로드
3. 테스터 이메일 **14~15명** 추가 (12명이 최소라 여유를 둡니다)
4. **옵트인 링크를 각자에게 보내야 합니다.** 이메일만 추가하면 0명으로 잡힙니다.
5. 14일 연속 유지 → 프로덕션 접근 권한 신청

떨어지는 이유는 인원 미달이 아니라 **참여도 부족**입니다.
설치만 하고 안 여는 사람은 소용없고, 전부 같은 집·같은 와이파이면 의심 신호로 잡힙니다.

---

## 막히면 볼 표

| 증상 | 원인 | 어디 |
|---|---|---|
| Gradle 동기화 실패 | `google-services.json` 없음 | 2-3 |
| 시간표가 5교시까지만 | NEIS 키가 안 실림 | 4-4 |
| Google 로그인만 실패 | SHA-1 미등록 | 2-4, 8-2 |
| 로그인은 되는데 저장 안 됨 | 보안 규칙 미배포 | 3단계 |
| 보호자 코드 만들기 실패 | private key 형식 | 4-4 |
| `X-Cache` 가 계속 MISS | KV id 미입력 | 4-2 |
| 시간표가 비어 있음 | 방학·주말이면 정상 | — |

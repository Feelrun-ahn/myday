# Firebase 설정

**Spark(무료) 플랜으로 충분합니다.** Blaze 를 요구하는 건 Cloud Functions 뿐인데,
그 역할을 Cloudflare Worker(`worker/`)가 대신하기 때문입니다.

1. Firebase 콘솔에서 프로젝트를 만들고 Android 앱을 추가합니다.
   패키지 이름은 `kr.myday.app`.
2. `google-services.json` 을 받아 **`app/` 폴더**에 넣습니다. 커밋하지 마세요.
3. Authentication → 로그인 방법에서 **이메일/비밀번호**와 **Google** 을 켭니다.
4. Google 로그인을 쓰려면 SHA-1 을 등록해야 합니다. 빼먹으면 이메일 로그인은 되는데
   Google 버튼만 조용히 실패합니다.
   ```
   ./gradlew signingReport
   ```
   나온 debug SHA-1 을 Firebase 콘솔 → 프로젝트 설정에 추가합니다.
   Play 출시 때는 Play Console 의 **앱 서명 키 SHA-1** 도 함께 등록해야 합니다
   (Play 가 재서명하므로 로컬 키와 다릅니다).
5. Firestore 를 만들고(리전 `asia-northeast3`) 규칙을 배포합니다.
   ```
   firebase deploy --only firestore:rules
   ```
6. 백엔드는 `worker/README.md` 를 따라 배포합니다.

## 아동 대상이라 반드시 지킬 것

- 학교·학년·반은 Firestore 에 올리지 않습니다. DataStore(기기)에만 있습니다.
- 광고 ID 를 쓰지 않습니다. 매니페스트에서 `AD_ID` 권한을 명시적으로 제거했습니다.
- 위치·연락처를 수집하지 않습니다.
- Play Console 데이터 보안 양식에는 **이메일 주소, 이름, 사용자 생성 콘텐츠(할 일·루틴)** 만
  신고하면 됩니다.

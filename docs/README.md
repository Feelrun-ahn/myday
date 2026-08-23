# 공개 페이지

이 폴더를 GitHub Pages 로 띄우면 두 페이지가 생깁니다.

| 파일 | 주소 | 용도 |
|---|---|---|
| `privacy.html` | `.../privacy.html` | 개인정보처리방침 (Play 심사 필수) |
| `admin.html` | `.../admin.html` | 신고 관리 (운영자 전용) |
| `join.html` | `.../join?r=4821` | 초대 링크 (QR·링크 공유가 여기로 온다) |

## 초대 링크 페이지

`join.html` 이 초대 링크를 받습니다. 앱에 넘기려면 GitHub Pages 주소가
`InviteLink.kt` 의 `WEB_BASE` 와 같아야 합니다.

```kotlin
const val WEB_BASE = "https://feelrun-ahn.github.io/myday"
```

저장소 이름이 `myday` 가 아니면 두 곳을 같이 고쳐야 합니다.
- `InviteLink.kt` 의 `WEB_BASE`
- `AndroidManifest.xml` 의 `android:pathPrefix="/myday/join"`

**링크를 앱으로 바로 보내지 않고 웹 페이지를 거치는 이유:** 앱이 없는 사람이
링크를 눌렀을 때 아무 일도 일어나지 않으면 안 되기 때문입니다. 부모님이
아직 앱을 안 깔았을 수 있습니다.

## 신고 관리 페이지

`admin.html` 안의 `firebaseConfig` 두 곳을 채워야 합니다.
Firebase 콘솔 → 프로젝트 설정 → 내 앱 → **웹 앱 추가**(없으면 만들기) 에서 받습니다.

- `apiKey`
- `appId`

**웹 API 키는 비밀이 아닙니다.** 주소창에 노출돼도 괜찮습니다.
실제 방어는 Firestore 보안 규칙이 합니다 — `reports` 컬렉션은 운영자 uid 만 읽을 수 있고,
다른 사람이 이 페이지를 열어도 로그인 단계에서 막힙니다.

운영자 uid 를 바꾸려면 두 곳을 같이 고쳐야 합니다.
- `admin.html` 의 `ADMIN_UID`
- `firebase/firestore.rules` 의 `isAdmin()`

# 개인정보처리방침 페이지

Play Console 은 개인정보처리방침 **URL** 을 요구합니다. 이 폴더를 GitHub Pages 로 띄우면 됩니다.

## 올리는 법

1. 이 프로젝트를 GitHub 저장소에 올립니다 (`local.properties` 와 `google-services.json` 은
   `.gitignore` 에 있어서 올라가지 않습니다).
2. 저장소 → Settings → Pages → Source 를 `main` 브랜치의 `/docs` 폴더로 지정합니다.
3. 몇 분 뒤 주소가 생깁니다.
   ```
   https://<계정>.github.io/<저장소>/privacy.html
   ```
4. 이 주소를 Play Console → 앱 콘텐츠 → 개인정보처리방침 에 넣습니다.

## 올리기 전에 반드시 채울 것

`privacy.html` 맨 아래 **9. 문의처** 의 두 곳이 자리표시자로 비어 있습니다.

- `[이름]` — 개인정보 보호책임자 (개발자 계정 명의자)
- `[연락받을 이메일 주소]`

**비워 두면 Play 심사에서 반려됩니다.** 실제로 확인 가능한 이메일이어야 합니다.

## 정확한지 확인할 것

이 문서는 현재 코드가 실제로 하는 일을 기준으로 썼습니다. 나중에 기능을 추가하면
내용도 같이 고쳐야 합니다. 특히 아래를 바꾸면 반드시 갱신하세요.

- 광고를 넣는 경우 (지금은 "광고 없음" 으로 명시돼 있음)
- 애널리틱스를 켜는 경우
- 학교·학년·반을 서버에 올리는 경우 (지금은 기기에만 저장한다고 명시)
- 새로운 권한을 요청하는 경우

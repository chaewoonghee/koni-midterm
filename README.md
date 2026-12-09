# koni — 간판에서 시작하는 여행 한국어

중간고사 프로젝트. 한국 여행을 준비하거나 여행 중인 외국인이 간판을 읽고, 현장에서 쓸 한국어 표현을 익히는 앱입니다. Android 앱과 브라우저에서 체험할 수 있는 버전을 포함합니다.

## 주요 기능

- **간판 학습:** 100개 간판·표현 카드에서 뜻, 발음, 예문을 확인하고 스와이프와 문장 빈칸 퀴즈로 복습합니다.
- **사진 읽기:** 간판을 촬영하거나 저장된 사진을 선택해 글자를 인식하고 뜻을 확인합니다.
- **여행 수첩:** 가볼 곳과 다녀온 곳을 관리하고, 개인 메모와 음식점에서 쓸 표현을 확인합니다.
- **공개 후기와 오프라인 복습:** 장소·표현의 공개 후기를 확인하고, 학습 자료를 HTML 파일로 내려받습니다.
- **다국어:** 한국어, 영어, 일본어, 중국어 간체·번체, 베트남어를 지원합니다.

## 화면

| 간판 학습 | 사진 읽기 | 여행 수첩 |
| --- | --- | --- |
| ![간판 학습](docs/screenshots/01-learn-signs.png) | ![사진 읽기](docs/screenshots/02-photo-reader.png) | ![여행 수첩](docs/screenshots/04-trip-notebook.png) |

## 실행

**웹:** Node.js 22 이상에서 아래 명령을 실행하고 브라우저에서 http://127.0.0.1:4173 을 엽니다.

```sh
node build.mjs
node server.mjs
```

`node build.mjs`로 단일 HTML을 다시 생성할 수 있습니다. 사진 글자 인식처럼 네트워크가 필요한 기능도 있습니다. 외부 장소 검색을 연결할 경우 키는 서버 환경변수로 별도 설정합니다.

**Android:** JDK 17과 Android SDK Platform 36을 설치한 뒤 Android Studio에서 `android/` 폴더를 열어 실행합니다. Windows 터미널에서는 아래 명령으로 디버그 APK를 만들 수 있습니다.

```powershell
cd android
.\gradlew.bat :app:assembleDebug
```

## 코드와 문서

- `android/` — Kotlin·Jetpack Compose 앱, 학습 로직, Android 연동 및 테스트
- `src/`, `locales/`, `assets/` — 웹 화면, 번역 및 학습 자료
- `server.mjs`, `community.mjs` — 로컬 웹 서버와 공개 후기 API 구현
- [요구사항](PRD-SRS.md) · [Android 개발 안내](android/README.md) · [공개 후기 구현](docs/community-reviews.md) · [이미지 출처](assets/PROVENANCE.md)


# koni Android

Kotlin/Compose 네이티브 앱입니다. **Phase 1~24 자동 검증 완료**이며 구조·DI·학습/복습·퀴즈·6개 언어·음성·OCR·여행 수첩·식당 회화·주변 검색·외부 지도 길찾기를 연결합니다. 촬영 사진은 자동 저장하고, 선택 사진은 사용자가 저장할 때 보관합니다. 개인 수첩은 학습 사진 장면을 묶고 방문 상태를 관리합니다. 단계별 기록은 [구현 계획](../IMPLEMENTATION-PLAN.md) 및 각 Phase 보고서를 참고합니다.

앱 후보 버전은 `0.24.0-phase24`입니다. 서명 정보가 제공되지 않아 release variant는 unsigned이며 로컬 debug 서명 APK만 기기 설치 검증에 사용했습니다. 주변 검색과 지도 capability 확인의 HTTPS 서버 주소는 `-PnearbyApiBaseUrl=https://...`로 주입합니다. Kakao/TMAP 비밀키는 서버 환경변수(`KAKAO_REST_API_KEY`, `TMAP_APP_KEY`)로만 설정합니다. 실제 외부 endpoint의 키·장소 결과·지도 앱 설치 여부에 따른 동작은 운영 주소가 준비된 뒤 별도 확인해야 합니다. 검증 기록은 APK 빌드, JVM 검사, 실제 기기 자동 검사와 운영 연동 검증을 구분합니다.

## 구성

| 모듈 | 역할 |
|---|---|
| app | Activity, Compose, 타입 route, ViewModel, di 조립부 |
| core | Android 없는 Kotlin 모델·포트·유스케이스 |
| adapters | 포트 구현, Android/SDK 경계 |
| testkit | 테스트에서만 사용하는 고정 시계·seed 난수·순차 ID·fake |

`app/di`만 구체 어댑터를 조립합니다. UI·ViewModel은 core에 의존합니다. Room, DataStore와 Android SDK 접근은 adapters 경계에 둡니다. Kotlin core에는 불필요한 Android 의존성을 넣지 않습니다.

## 개발 환경

- JDK 17, Python 3.12 이상, Node.js 22 이상, Android SDK Platform 36 / Build Tools 35.0.0 / Platform Tools.
- Gradle 8.13 Wrapper·AGP 8.13.2·Kotlin 2.2.21·Compose BOM 2025.12.00을 고정했습니다. 최신 버전이라는 주장은 아닙니다.
- 앱 minSdk 26, compile/target SDK 36. `com.koni.app`은 개발용 패키지명이며 배포 시 확정합니다.
- `JAVA_HOME`은 JDK 17, `ANDROID_HOME`은 SDK로 지정합니다. 또는 무시되는 `local.properties`에 `sdk.dir`을 설정합니다.
- Windows 한글 프로젝트 경로에 대해 `android.overridePathCheck=true`를 적용했습니다. 도구별 호환성은 빌드·기기 보고서와 구분합니다. 에뮬레이터의 SDK/AVD는 ASCII 경로 사용을 권장합니다.
- JDK17의 Windows launcher 인수파일 호환성을 위해 Gradle daemon에 `file.encoding=UTF-8`을 강제하지 않습니다. Java 소스 컴파일 인코딩은 별도로 UTF-8을 지정했습니다.
- 개인 SDK·JDK·Gradle cache·서명 파일·local.properties는 커밋하지 않습니다. 이 작업의 로컬 도구는 루트 `.local-tools/`에만 준비했습니다.

## 검증

이 디렉터리에서 실행합니다. Windows는 `./gradlew` 대신 `.\gradlew.bat`를 사용합니다.

```sh
python -m unittest discover -s tools/tests -v
python tools/check_architecture.py
./gradlew verifyPhase1
./gradlew verifyPhase2
./gradlew verifyPhase3
./gradlew verifyPhase8
./gradlew verifyPhase11
./gradlew verifyPhase13
./gradlew :app:assembleDebugAndroidTest :adapters:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest :adapters:connectedDebugAndroidTest
```

`verifyPhase9`은 Phase 1~9 구조·콘텐츠·JVM 단위검사·APK·lint와 기기 테스트 APK 빌드를 실행합니다. `connectedDebugAndroidTest` 명령은 실제 USB 디버깅 기기 또는 부팅한 에뮬레이터가 있어야 합니다. Phase 9는 Galaxy SM-G973N / Android 11에서 앱 20개, adapters 17개 검사가 통과했습니다. 자세한 범위와 제한은 [Phase 9 검증 기록](../docs/android-phase9-report.md)을 참조하세요.

`verifyPhase14`는 Phase 1~14 구조·콘텐츠·JVM 단위검사·debug/release APK·lint와 Android 테스트 APK 빌드를 실행합니다. 기기 검증은 `:adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest`를 이어서 실행합니다. Phase 14의 Room 수첩 검사는 [Phase 14 기록](../docs/android-phase14-report.md)을 참조하세요.

`verifyPhase15`는 Phase 1~15 전체 검증을 실행합니다. 후기·메모 DB v4→v5 마이그레이션 및 개인 기록 저장은 [Phase 15 기록](../docs/android-phase15-report.md)을 참조하세요.

`verifyPhase16`는 Phase 1~16 구조·콘텐츠·JVM 테스트·debug/release APK·lint와 기기 테스트 APK 검증을 실행합니다. 실제 기기 회화 UI, 6개 언어, 오디오 미지원 상태는 [Phase 16 기록](../docs/android-phase16-report.md)을 참조하세요.

`verifyPhase17`는 Phase 1~17 구조·콘텐츠·JVM 테스트·debug/release APK·lint와 기기 테스트 APK 검증을 실행합니다. 주변 검색은 [Phase 17 기록](../docs/android-phase17-report.md)을 참조하세요. 실제 장소 결과를 시험하려면 HTTPS proxy URL이 필요하며, 미설정 상태에서는 가짜 결과 대신 지도 직접 검색 대안을 표시합니다.

`verifyPhase18`은 Phase 1~18 전체 자동 검증을 실행합니다. 지도별 도보·대중교통·자동차 URL과 TMAP capability 분기는 [Phase 18 기록](../docs/android-phase18-report.md)을 참조하세요. USB 기기 계측 테스트는 `:adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest`로 추가 실행합니다.

`verifyPhase19`는 더보기·설정·출처·초기화의 자동 검증을 포함합니다. 학습 초기화는 학습·퀴즈·버튼 배치만 초기화하고 사진·수첩·후기·메모·언어는 보존합니다. 실제 기기 UI 확인은 USB 기기에서 `:adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest`를 실행합니다.

`verifyPhase20`은 독립 HTML 오프라인 복습 자료의 입력 이스케이프·범위 필터·APK·lint·테스트 APK를 확인합니다. 실제 기기 저장 화면은 USB 기기에서 앱 계측 테스트와 시스템 파일 선택기로 검증합니다. 저장 완료는 URI 선택 후 쓰기·flush·close가 성공했을 때만 표시합니다.

Phase 20의 Galaxy 결과와 수동검수 제한은 [검증 기록](../docs/android-phase20-report.md)을 참조하세요. HTML은 데이터·사진·상호작용을 내장하며 앱 데이터와 개인 사진·메모·음원은 포함하지 않습니다.

`verifyPhase21`은 Room schema v1~v4 업그레이드와 손상된 학습 기록 복구 회귀를 포함합니다. 복구는 확인 후 진도·세션·퀴즈를 초기화하고 여행 수첩·후기·메모·사진은 보존합니다. [Phase 21 검증 기록](../docs/android-phase21-report.md)을 참조하세요.

`verifyPhase22`는 320/360/390/430dp 및 6개 언어의 화면 접근성 회귀, 큰 글꼴 학습 흐름, 반복 OCR 계측을 추가합니다. Galaxy SM-G973N에서 앱 29개와 adapter 34개 계측 테스트를 실행했습니다. 자세한 측정 및 미검증 범위는 [Phase 22 검증 기록](../docs/android-phase22-report.md)을 참조하세요.

`verifyPhase23`는 Phase 22 전체 검증 후 앱/adapter의 연결된 기기 계측 테스트를 실행합니다. 실제 기기와 USB 디버깅이 필요하며 전체 100개 학습·결과·재개, OCR·사진·Room·음성 통합 흐름의 결과와 외부 서비스/시스템 설정 차단 항목은 [Phase 23 인수 기록](../docs/android-phase23-report.md)에 있습니다.

`verifyPhase24`는 Phase 23 인수에 release APK와 release lint를 추가합니다. 설치 파일/권한/복구/서명 한계는 [Phase 24 인수 기록](../docs/android-phase24-report.md)에 있습니다. 프로젝트 내 unsigned release 파일은 Play Store 제출용이 아닙니다.

`python`/`node` 명령이 다르면 `-PpythonExecutable=/absolute/path/to/python`, `-PnodeExecutable=/absolute/path/to/node`으로 주입합니다. 기기 검사는 USB 디버깅 기기 또는 부팅한 API 26+ 에뮬레이터가 필요합니다. 기기가 없을 때 테스트 APK 빌드를 기기 검사 통과로 표시하지 않습니다.

루트 웹 데이터 변경 후 `node tools/export-catalog.mjs`로 Android 번들 metadata를 갱신합니다. 원본 웹/HTML은 수정하지 않습니다. 일반 APK 빌드에도 `--check` 검증을 연결했으며, 사진·음원은 기존 저장소 assets/에서 SHA-256을 확인한 뒤 build/로 복사합니다. `verifyPhase2`는 Phase 1 검사와 콘텐츠 추출 회귀 검사를 함께 실행합니다. 생성한 APK만 전달하면 네트워크 없이 번들 이미지와 자료를 읽을 수 있습니다.

Android SDK 없이 core/testkit만 구성하는 경로:

```sh
./gradlew -PcoreOnly=true :core:test :testkit:test
./gradlew -PcoreOnly=true verifyPhase3Core
```

단위 테스트는 시간·난수·ID·포트를 대체합니다. 구조 검사 자체에도 허용/위반 fixture 테스트를 둡니다. `verifyPhase1`은 구조 검사·구조 검사의 테스트·core/testkit/app 단위 테스트·debug APK·lint를 묶습니다.

## 설치와 기기 검사

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.koni.app/.MainActivity
```

기기 테스트는 하단 5탭 이동, 학습/퀴즈 화면, 6개 언어, 번들 음원 재생과 중단, TTS 사용 불가 안내, OCR 호환성 탐색을 확인합니다. OCR 검사는 흰 바탕에 그린 ‘안녕’을 한국어 번들 모델로 읽는 호환성 확인이며 자연 간판·세로 글자·100개 콘텐츠의 인식 정확도를 인증하지 않습니다. 번들 한국어 TTS는 기기에서 오프라인 음성이 제공될 때만 사용합니다.

## 재현 가능한 의존성

Wrapper ZIP SHA-256, 버전 카탈로그, Gradle dependency lock과 SHA-256 verification metadata를 사용합니다. 버전 변경 때만 공식 저장소를 확인하고 명시적으로 lock/검증 자료를 갱신합니다. 검증 실패를 피하기 위해 verification을 끄지 않습니다.

CI: [android-phase1.yml](../.github/workflows/android-phase1.yml). JVM·구조·빌드/lint 작업과 Linux 가속 에뮬레이터의 별도 기기 작업을 정의합니다. 로컬 실행 결과와 아직 실행되지 않은 원격 CI 결과를 구분합니다.

## 근거

- [AGP 8.13 호환성](https://developer.android.com/build/releases/agp-8-13-0-release-notes)
- [Compose December 2025 BOM](https://android-developers.googleblog.com/2025/12/whats-new-in-jetpack-compose-december.html)
- [한국어 ML Kit Android](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)
- [설계서](../IMPLEMENTATION-DESIGN.md), [검증 기록](../docs/android-phase1-report.md)
- [Phase 2 데이터·저장 범위와 검증 기록](../docs/android-phase2-report.md)
- [Phase 3 순수 학습·복습 규칙과 검증 기록](../docs/android-phase3-report.md)
- [공개 후기: 표현·실제 지점별 공유, 서버 배포 및 앱 연결](../docs/community-reviews.md) — 운영 서버를 배포하고 앱에 주소를 연결했습니다.

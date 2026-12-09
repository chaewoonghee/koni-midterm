# Android Phase 1 구현·검증 기록

기준일: 2026-10-21. 기준 요구/설계/계획은 저장소 루트의 PRD-SRS.md, IMPLEMENTATION-DESIGN.md, IMPLEMENTATION-PLAN.md다.

## 구현 범위

- Kotlin/JVM core, Android adapters/app, testkit의 4모듈과 고정 버전 Gradle Wrapper.
- 생성자 주입, AppContainer/Factory 조립부, application info 포트/유스케이스와 Shell ViewModel.
- 시간·난수·ID·dispatcher 주입 기반 및 고정 시계·seed 난수·순차 ID·fake.
- Compose 네이티브 5탭·타입 route·현재 프로토타입 기반 색상·시스템 inset·화면 재생성 검사.
- 구조 경계/허용·위반 fixture 검사, 소스 기본 형식 검사, Android lint·단위 테스트·APK와 CI.
- 한국어 번들 OCR의 기기 호환성 탐색 테스트. 실제 간판 인식 기능은 아직 구현하지 않음.

각 탭은 ‘개발용 미리보기·기능 준비 중’ 상태다. 현재 웹의 100개 간판·학습·퀴즈·사진·수첩이 네이티브에 이식되었다고 표시하지 않는다.

## TDD 근거

1. 구조 검사 테스트를 먼저 작성하고 검사기 부재로 실패 확인.
2. 허용/금지 import·FQ SDK 접근·의존 방향·cycle·운영 testkit·GlobalScope fixture를 구현하여 11개 통과.
3. Kotlin core/testkit 테스트를 먼저 작성하고 ApplicationInfo/GetApplicationInfo/MutableClock/SeededRandomSource/SequenceIdSource 미구현으로 컴파일 실패 확인.
4. 최소 core·포트·testkit·주입 ViewModel 구현 후 단위 테스트 7개 통과(실패/오류/skip 0).

원시 로그와 HTML/XML 테스트 결과는 무시된 test-results/ 및 android/**/build/에 보관한다. 아래 기기 결과와 JVM 테스트를 구분한다.

## 환경 이슈와 해결

- 기존 PC의 Java 11/25 대신 체크섬 검증한 Temurin JDK17, Gradle8.13 사용. SDK36·BuildTools35.0.0 준비.
- Windows 한글 프로젝트 경로의 AGP 검사에는 overridePathCheck 적용.
- 강제로 UTF-8을 적용한 JDK17 daemon이 Windows MS949 launcher 인수파일과 충돌하여 GradleWorkerMain을 못 찾는 현상을 재현했다. native charset으로 만든 인수파일에서 클래스 로딩이 되는 것을 확인하고 daemon의 강제 file.encoding을 제거했다. 소스 JavaCompile 인코딩은 UTF-8로 명시했다.
- 8GB PC에서 작업 수2·Gradle heap1536MB·Kotlin heap512MB로 제한했다.
- 가상화 드라이버가 없으며, 일반/ASCII 경로·그래픽 비활성 소프트웨어 에뮬레이터 시도는 정상 부팅되지 않아 종료했다. 시스템 드라이버/Windows 기능은 변경하지 않았다.
- USB 디버깅을 허용한 Galaxy S10(SM-G973N), Android 11(API30)에서 설치·기기 검사를 완료했다. 유심은 필요하지 않다.
- minSdk26에서 API27 전용 windowLightNavigationBar 리소스가 lint 오류를 일으켜 제거하고 Activity의 호환 EdgeToEdge 설정으로 처리했다.
- 아이콘 추가 후 증분 빌드의 오래된 리소스 ID 때문에 첫 실기기 실행이 종료되는 문제를 확인했다. clean 빌드로 리소스를 재생성한 뒤 cold start·기기 검사를 통과했다. Startup provider를 제거하는 우회는 하지 않았다.
- Windows에서 생성한 의존성 검증 자료에 Linux CI용 AAPT2가 누락되지 않도록 별도 고정 configuration으로 실제 아티팩트를 resolve하고 체크섬·lock을 기록했다. 최종 실행은 검증 자료 자동 갱신 옵션 없이 수행했다.

## 검증 현황

| 항목 | 결과 |
|---|---|
| 구조 검사기의 단위 테스트 | 리뷰 보완 후 15개 통과 |
| 실제 프로젝트의 구조 경계 | 통과 |
| Kotlin core | 3개 통과 |
| Kotlin testkit | 3개 통과 |
| Shell ViewModel | 1개 통과 |
| 단위 테스트 Gradle 실행 | BUILD SUCCESSFUL |
| 최종 소스 검사·debug APK·lint | 통과, lint 오류 0·경고 2 |
| 실제폰 5탭·재생성·반복 선택/뒤로 가기 | 3개 통과 |
| 실제폰 한국어 OCR 호환성 | 1개 통과 (‘안녕’ 생성 이미지) |
| 기존 웹 단위 테스트 | 24개 통과, index.html SHA-256 불변 |
| 원격 CI | workflow 작성, 원격 실행 결과 없음 |

최종 verifyPhase1 및 두 모듈의 connectedDebugAndroidTest 묶음이 BUILD SUCCESSFUL로 끝났다. Android SDK를 제외한 coreOnly 경로도 통과했다. 기기 cold start는 Status ok였으며, 5탭·시스템 영역 배치는 스크린샷으로 확인했다. 원격 CI와 API26/최신 Android의 기기별 검증은 아직 수행하지 않았다. lint 경고는 minSdk와 중복되는 v26 리소스 qualifier 및 monochrome launcher icon 미지정이다.

OCR 모델을 포함한 debug APK는 약 58MB, debug 모델을 제외한 unsigned release 빌드는 약 8.4MB였다. 이는 Phase 1 탐색 빌드 기준이며 최종 앱 크기가 아니다.

## 외부 준비와 다음 범위

- 이번 기기 검사는 연결한 갤럭시로 완료했다. 이후에도 기기 검사 시 USB 디버깅/PC 허용이 필요하다.
- Phase 17~18 전에 운영 HTTPS 지도 프록시·제공자 키/계정 준비. 앱에는 키를 포함하지 않음.
- 배포 패키지명·서명은 공개 배포 전에 확정. 현재 com.koni.app은 개발용.
- OCR 코퍼스·세로 간판 정확도는 Phase 11에서 별도 검수. 현재 controlled greeting 탐색을 정확도 인증으로 사용하지 않음.
- Phase 2의 콘텐츠 이식은 아직 시작하지 않았다. 기존 index.html·src·assets 실행 동작은 변경하지 않았다.

## 커밋 후 리뷰

구현 커밋 `5bec190` 이후 실행 경로·내비게이션 복원·주입/의존 경계·CI·기기 테스트 자원 수명을 검토했다. 현재 화면 실행에서 추가로 재현한 오류는 없었으나, 앞으로 규칙 위반 코드를 놓칠 수 있는 구조 검사 결함 3개를 확인했다.

| 결함 | 재현과 수정 |
|---|---|
| main 소스만 검사 | src/debug의 UI가 구체 어댑터를 import해도 통과했다. 테스트 소스를 제외한 운영 source set 전체를 검사한다. |
| 모든 /di/ 경로를 조립부로 허용 | ui/di 아래에서도 어댑터 import가 통과했다. com/koni/app/di와 정확한 KoniApplication 경로만 조립부로 허용한다. |
| 버전 카탈로그 별칭 미해석 | libs.platform이 Room을 가리켜도 core 빌드 검사가 통과했다. TOML library 별칭을 실제 모듈 좌표로 해석해 SDK 의존성을 검사한다. |

먼저 회귀 테스트를 추가했을 때 14개 중 위 3개가 실패했다(Red). 검사기를 수정하고 테스트 소스의 정상 예외 검사도 추가하여 15개가 통과했다(Green). 실제 프로젝트 경계·소스 형식 검사도 통과했다. 이 검사는 현재 Gradle/Kotlin 소스 관례를 위한 정적 검사이며 임의의 Gradle 프로그램 전체를 분석하는 도구는 아니다.

리뷰 수정 후 verifyPhase1 전체 묶음도 다시 BUILD SUCCESSFUL로 확인했다. 이번 수정은 Python 검사기와 문서에 한정되며, 직전에 통과한 Android 기기 테스트 대상 APK의 코드는 바뀌지 않았다. 현재 확인한 범위에서 추가로 재현되는 명백한 실행 오류는 없다. 모든 Android 버전·후속 기능에 버그가 없다는 보장은 아니다.

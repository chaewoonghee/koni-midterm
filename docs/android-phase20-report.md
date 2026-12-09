# Android Phase 20 — 독립 HTML 오프라인 복습 자료

**상태: 구현 및 자동·어댑터·화면 검증 완료.** 2026-10-22

## 구현

- 전체, 기본 분류(음식점·매장·교통·생활 장소·안내), 마지막 판단이 `다시 복습`인 간판 범위를 제공한다. 선택 범위가 비어 있으면 빈 파일을 만들지 않고 안내한다.
- 선택 언어의 한국어 표현·읽는 법·뜻·설명·여행 팁·말하기 표현·비교 표현을 넣고, 번들 간판 사진을 Base64 데이터 URI로 포함한다. 실제 사진의 출처·라이선스와 AI 예시 표기도 함께 넣는다.
- 생성 파일에는 자체 CSS·JavaScript만 사용한다. 파일 내용은 자체 포함하고 브라우저 localStorage에는 파일별 판단/취소 기록만 저장한다. 그 기록은 앱과 합쳐지지 않는다. 앱 사용자 사진·후기·메모·음원·OCR·지도 데이터는 export 대상이 아니다.
- Android `CreateDocument`로 저장 위치를 고른다. 파일 준비 뒤 카드 수와 크기를 보여주며, 취소는 성공으로 표시하지 않는다. UTF-8 write·flush·close가 완료된 후에만 저장 성공을 알리고, 저장 실패에는 재시도 가능한 파일 준비 상태를 유지한다.
- 현재 앱 버전은 `0.20.0-phase20`이다.

## 재현·수정 기록

- 최초 테스트 컴파일에서 suspend 빌더를 코루틴 없이 호출하는 테스트 오류가 재현됐다. 테스트를 `runBlocking`으로 감싸 수정했고 코어 테스트를 재실행해 통과했다.
- 셸에서 누락된 `LearningSnapshot` import로 앱 컴파일이 실패했다. import를 추가한 뒤 앱과 계측 테스트 컴파일이 통과했다.
- 갤럭시 테스트에서 초기화 후 온보딩·학습 화면·홈 탭 전환을 테스트가 너무 빨리 눌러 실패하는 순서 문제가 재현됐다. 각 화면이 실제 나타날 때까지 기다리도록 수정한 후 27개 전체를 통과했다.

## 검증 결과

- `./gradlew verifyPhase20 --offline --no-daemon`: **BUILD SUCCESSFUL**. 콘텐츠·아키텍처·core/testkit/adapters/app JVM 테스트, debug/release APK, lint, debug Android 테스트 APK를 포함한다.
- `:app:connectedDebugAndroidTest --offline --no-daemon`: Galaxy **SM-G973N / Android 11**, **27/27 통과**. 음식점 분류에서 HTML 생성 후 포함 카드 수·파일 크기와 저장 단계를 표시하는지 확인했다.
- `:adapters:connectedDebugAndroidTest --offline --no-daemon`: Galaxy **SM-G973N / Android 11**, **31/31 통과**. 기존 Room 테스트와 UTF-8 파일 저장 후 재열기, 잘못된 URI에서 실패 반환을 포함한다. 임시 Downloads 테스트 파일은 테스트 종료 때 삭제한다.
- `git diff --check`: 통과.

## 인수 제한

내보낸 전체 파일을 Chrome/Edge에서 비행기 모드로 직접 열고 시각 확인하는 단계는 이번 실행에서 하지 않았다. 따라서 파일 생성·데이터 포함·저장 어댑터는 검증했지만, 특정 휴대폰 브라우저의 `file://` localStorage 정책 및 실제 화면 배치는 아직 수동 확인이 아니다. 이 항목을 Phase 23~24 기기 인수검사에 남긴다. 화면 안내에는 비행기 모드 사전 확인과 JavaScript 지원 브라우저 사용을 포함했다.

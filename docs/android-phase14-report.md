# Android Phase 14 — 여행 수첩·방문 상태

**상태: 구현 및 자동 검증 완료 (2026-10-22).** Room v3→v4 마이그레이션과 앱 계측 테스트를 Galaxy SM-G973N(Android 11)에서 확인했다.

## 구현 내용

- `NotebookPlace`, `TravelNotebookPort`, `SaveNotebookPlace`로 저장 계약과 장면 식별 규칙을 추가했다. 프로토타입에는 상점 실주소/Place ID가 없어 학습 사진 경로(`imagePath`)를 장면 키로 사용한다. 동일 사진에 속한 표현은 한 장면으로 묶고 주변 검색 결과는 수첩에 저장하지 않는다.
- Room v4 `travel_notebook` 테이블 및 v3→v4 마이그레이션, 장면별 고유 키, 방문 상태와 갱신 시각을 추가했다.
- 학습 카드 하트가 저장/해제를 수행하며, 수첩 화면은 가볼 곳·다녀온 곳 탭, 간판 사진·표현·뜻, 방문 상태 이동 및 개별 삭제를 제공한다. 여섯 언어 문구를 제공한다.
- 코어 계약 단위 테스트와 Room 실제 데이터베이스 마이그레이션 테스트를 추가했다.

## 재현·수정·재검증

- Gradle 검증을 재현하는 과정에서 `verifyPhase14`가 프로젝트의 Kotlin serialization 플러그인 ID를 찾지 못하는 설정 오류가 확인됐다. Kotlin 플러그인 구현 모듈 직접 매핑은 serialization ID를 제공하지 않아 제거하고 표준 플러그인 마커 해석으로 복구했다. 이후 `gradlew help`가 성공했다.
- 저장된 Gradle 검증 목록에 누락된 Maven Central POM/모듈/JAR이 확인됐다. 각 파일을 Maven Central에서 따로 받아 로컬 캐시와 SHA-256을 비교해 일치한 항목만 `verification-metadata.xml`에 추가했다. 기존 체크섬을 교체하거나 검증을 우회하지 않았다.
- 컴파일에서 `AppContainer`의 `TravelNotebookViewModel` import 누락과 코어 테스트의 `kotlin.test`/`coroutines-test` 의존성 누락이 재현됐다. import 및 테스트 의존성·잠금 정보를 보완하고 재검증했다.
- Galaxy 계측 테스트에서 미래 스키마 보호 테스트가 실패했다. 해당 테스트가 데이터베이스 현재 버전(4)을 미래 버전으로 간주하고 있었으므로 시험 DB 버전을 5로 올려 재현 시나리오를 바로잡았다. 재실행에서 통과했다.

## 검증 결과

- `gradlew verifyPhase14`: 성공. Phase 1~14 자동 검증, 코어/앱 컴파일, JVM 단위 테스트, debug/release APK, debug lint 및 release lint vital 포함.
- JVM 단위 테스트: 128개 통과 (core 69, app 41, testkit 18), 실패 0.
- `:adapters:connectedDebugAndroidTest`: Galaxy SM-G973N, Android 11에서 26개 통과, 실패 0. Room 수첩 테이블과 v3→v4 마이그레이션 포함.
- `:app:connectedDebugAndroidTest`: 같은 기기에서 22개 통과, 실패 0.
- lint는 오류 없이 통과했다. 기존 리소스 경고와 `AndroidPronunciation` deprecated override 경고는 남아 있다.

## 알려진 범위

장면 키는 사진 파일 경로이므로 같은 실제 장소를 다른 사진으로 저장하면 별도 장면으로 보인다. 프로토타입 데이터에 실주소/Place ID가 없어 의도한 제한이다. Galaxy 검증은 Android 11 한 기기에서 완료했다.

## 추가 재검증 (2026-10-22)

- 공유된 과거 TLS/체크섬 차단은 현재 의존성 캐시 기준 `verifyPhase14 --offline`에서 재현되지 않았다. 빌드가 외부 Maven 연결 없이 완료되어 검증 메타데이터 변경은 필요하지 않았다.
- Phase 18 지도 URL 구현이 코어에 `java.net.URLEncoder`를 끌어들인 아키텍처 위반은 `verifyPhase14` 첫 실행에서 재현됐다. 표준 UTF-8 바이트 기반 RFC 3986 인코더로 대체했고 같은 전체 검증이 통과했다.
- 재실행: `verifyPhase14 --offline --no-daemon` 성공. adapters 28개와 app 25개 계측 테스트도 Galaxy SM-G973N(Android 11)에서 모두 통과했다.

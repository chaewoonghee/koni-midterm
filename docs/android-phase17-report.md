# Android Phase 17 — 위치·주변 장소 검색

**상태: 구현 및 자동 검증 완료 (2026-10-22).** 주변 검색 흐름, 결과 필터링과 지도 직접 검색 대안을 구현했다. 지도 proxy endpoint는 아직 운영 URL로 설정되지 않았으므로 실제 Kakao 장소 응답은 미검증이며, 앱은 이 경우 임의 장소를 만들지 않고 직접 검색 대안을 표시한다.

## 구현 내용

- `GeoPoint`, `NearbyPlaceProfile`, `NearbyPlace`, `CurrentLocationPort`, `NearbySearchPort`, `SearchNearbyPlaces`를 추가해 위치와 provider 계약을 core에 두었다. 학습 프로토타입에서 지원하는 장소 profile과 브랜드 검색만 연결하고, 모르는 표현은 추측하지 않는다.
- 결과는 좌표·이름·ID·provider 거리값을 검증한 뒤 위치에서의 직선거리를 다시 계산한다. 20km 초과 결과, 오염값과 중복 ID를 제거하고 거리순으로 최대 15곳만 표시한다.
- Android coarse/fine 위치 권한을 요청하고 허용된 정밀도에서 현재 위치를 한 번 조회한다. 꺼짐·권한 거부·위치 시간 초과를 구분한다. 좌표는 영구 저장하지 않으며 화면 종료 시 검색 상태도 초기화한다.
- HTTPS로만 호출하는 Kakao proxy adapter를 추가했다. 주소는 Gradle `nearbyApiBaseUrl` 속성으로 주입하며, 키는 APK에 포함하지 않는다. 주소 미설정·오프라인·429·provider 오류는 실제 결과처럼 보이는 샘플을 노출하지 않고 설명과 지도 직접 검색 버튼을 표시한다. 진행 중 화면이 닫히면 요청 연결을 끊는다.
- 홈의 오늘의 간판(지원 profile일 때)과 학습 카드에서 주변 장소 화면으로 이동한다. 카카오맵·네이버지도·Google 지도 검색 대안을 제공하고 결과의 Kakao 장소 ID를 Google ID인 것처럼 전달하지 않는다.
- 웹 proxy의 입력 allowlist에서 병원 카테고리 `HP8`가 빠진 결함을 발견해 테스트로 재현한 뒤 추가했다.

## 재현·수정 기록

- 재현: `node --test tests/nearby-api.test.mjs`에 병원 `HP8` 계약 검사를 추가했더니 400 응답을 반환해 200 기대값과 불일치했다.
- 수정: proxy category allowlist에 `HP8`를 추가하고 Android 도메인 검사도 동일하게 허용했다.
- 재검증: proxy 테스트 6개 모두 통과했다. 처음 제한 실행에서 Android 구현 전 계약 테스트가 컴파일되지 않는 것도 확인했고, 구현 후 코어·어댑터·ViewModel 테스트가 통과했다.
- 코드 검토: 중복 ID가 있을 때 거리 정렬보다 먼저 중복 제거해 더 먼 좌표를 남길 수 있었다. 정렬 후 중복 제거로 바꾸고, 가장 가까운 좌표를 보존하는 회귀 테스트를 추가해 통과시켰다.

## 검증 결과

- `verifyPhase17` 성공: 카탈로그 5개, 구조 경계 15개, JVM 테스트 총 142개, debug/release APK 빌드 및 debug lint 성공.
- Galaxy SM-G973N / Android 11 계측 테스트: adapters 28개, app 24개 모두 성공. 새 UI 테스트는 proxy 미설정 상태의 정확한 안내, 가짜 결과 미표시, 6개 언어 지도 대안을 확인했다.
- `node --test tests/nearby-api.test.mjs`: 6/6 성공. proxy 서버 키 비노출·오류 정규화·병원 profile 입력을 확인했다.
- USB 기기에서 주변 장소 화면의 계측 UI를 검증했다. 실제 위치 권한 팝업 승인/영구 거부, GPS fix 및 외부 지도의 실제 검색은 이 실행에서 직접 조작하지 않았다. proxy 운영 주소가 설정되지 않아 실제 Kakao 장소 목록은 아직 검증할 수 없다.

## 운영 연결 조건

실제 검색을 사용하려면 HTTPS로 배포한 기존 `server.mjs`의 base URL을 빌드할 때 전달하고, `KAKAO_REST_API_KEY`는 서버 환경변수로만 설정해야 한다. Phase 18에서 운영 연결, 길찾기 이동 수단과 지도 앱 동작을 이어서 검증한다.

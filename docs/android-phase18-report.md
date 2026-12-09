# Android Phase 18 — 운영 프록시·지도 연결

**상태: 클라이언트 구현 및 자동 검증 완료 (2026-10-22).** 서버 endpoint, Kakao/TMAP 운영 키가 이 환경에 제공되지 않아 실서비스 검색과 실제 외부 지도 앱 실행은 확인하지 않았다.

## 구현 내용

- 도보·대중교통·자동차 이동수단을 선택해 Kakao Map, Google Maps, Naver Map 경로로 연결한다. Naver 앱 scheme 호출에 실패하면 웹 지도 검색 주소로 대체한다.
- Kakao 경로에 공식 경로 토큰(`walk`, `traffic`, `car`)을 적용했다. Google은 공식 Maps URL의 `api=1`, origin/destination 좌표와 travelmode를 사용한다. Naver 앱 URL은 `appname`을 포함한다.
- TMAP은 HTTPS로 조회한 `/api/map-services`가 `tmap: true`일 때만 자동차 모드에서 표시한다. 키는 Android APK에 넣지 않고 HTTPS `/maps/tmap` 서버 redirect에 맡긴다.
- TMAP 미설정, capability 조회 실패, HTTPS base URL 미설정은 TMAP 버튼을 숨기고 Kakao·Google·Naver 선택지는 유지한다. 목적지의 한글·특수문자를 RFC 3986 형식으로 인코딩한다.
- 테스트를 통해 core에서 `java.net`을 import하면 아키텍처 검사가 실패하는 것을 재현했다. 코어 경계에 맞춰 UTF-8 바이트 기반 percent encoder를 구현하고 검증했다.

## 검증 결과

- `verifyPhase18 --offline --no-daemon`: 성공. Phase 1~18 구조·콘텐츠·JVM 테스트, debug/release APK, lint, Android 계측 APK 컴파일을 포함한다.
- `node --test tests/nearby-api.test.mjs`: 6/6 성공. Kakao/TMAP 서버 API 키 요구, 입력 검증, 오류 응답 정규화, 비밀 키 미노출을 확인했다.
- Galaxy SM-G973N / Android 11: adapters 계측 테스트 28개, app 계측 테스트 25개 성공.
- 공식 규격 대조: [Google Maps URLs](https://developers.google.com/maps/documentation/urls/get-started), [Naver Map URL Scheme](https://guide.ncloud-docs.com/docs/application-maps-url-scheme-vpc), [Kakao Map REST API의 경로 링크 예시](https://developers.kakao.com/docs/ko/kakaomap/rest-api).

## 운영 확인이 남은 부분

`-PnearbyApiBaseUrl=https://<운영 호스트>`에 해당하는 HTTPS 서비스 주소와 서버 환경변수 `KAKAO_REST_API_KEY`, 선택적 `TMAP_APP_KEY`가 준비되지 않았다. 따라서 이 검증은 서비스 endpoint의 실장소 검색 결과, 운영 TLS 인증서, 키 활성 상태, TMAP 실제 redirect 및 기기에 설치된 지도 앱의 실행까지 보장하지 않는다. 운영 설정 후 실기기 인수 테스트가 필요하다. 설정값이 없는 상태에서 임의 장소나 작동하는 키를 꾸며내지 않았다.

# Android Phase 23 — 전체 기능·83개 테스트 인수

**상태: 자동·Galaxy 기기 검증 완료, 외부 환경 의존 사례는 Blocked로 남김 (2026-10-23).** Galaxy SM-G973N / Android 11.

## 실행 결과

- `:app:connectedDebugAndroidTest :adapters:connectedDebugAndroidTest --no-daemon`: **BUILD SUCCESSFUL**. 앱 **30/30**, adapters **34/34** 계측 테스트 통과.
- Phase 22에서 `verifyPhase22 --offline --no-daemon`: **BUILD SUCCESSFUL**. 구조·콘텐츠·아키텍처 검사, JVM 단위 테스트, debug/release APK, lint, 계측 APK 빌드 통과.
- 새 E2E: Galaxy UI에서 전체 100개 표현을 각각 판단하고 결과의 100개 완료 수·퀴즈 진입 콜백을 확인했다. 다음 라운드에서 한 장 판단 후 나갔다가 이어하기를 선택해 위치와 기존 100개 progress가 보존되는지 검증했다.
- 이미지/음성/사진 라이브러리/Room 마이그레이션·복구/번역 응답 계약/퀴즈/주변 검색 대안은 Android 계측 및 JVM 테스트에서 실행했다.
- release APK 정적 manifest 검사: package `com.koni.app`, versionCode 22 / `0.22.0-phase22`, target SDK 36. 요청 권한은 INTERNET, COARSE_LOCATION, FINE_LOCATION이며 카메라·전체 외부 저장소 권한은 없다. `allowBackup=false`, cleartext traffic 비허용.
- 제품 코드의 재현 결함은 발견되지 않았다. 새 E2E 작성 중 테스트 코드의 세션 프로퍼티명과 콜백 인자 연결·문자열 matcher 오류를 먼저 재현해 고친 뒤 같은 기기에서 통과시켰다.

## 83개 TC 추적 상태

`PASS`는 기대 결과를 직접 검사하는 자동/기기 테스트가 통과했다는 뜻이다. `BLOCKED`는 일부 mock·단위 경로는 통과했더라도 TC에 적힌 실제 촬영/외부 서비스/OS 조건을 이 기기와 설정에서 완전히 실행하지 않았다는 뜻이다. 83개 모두 아래에 각각 포함되며, 미검증을 성공으로 셈하지 않았다.

| 상태 | TC ID | 검증 근거 또는 차단 이유 |
|---|---|---|
| PASS | TC-CT-01~10 | 카탈로그 100개·6개 번역·읽는 법/음원·출처, locale fallback, 학습/퀴즈 언어 변경, 특수 문자·101번째 fixture를 검증하는 catalog/core/device 테스트 |
| PASS | TC-LR-01~13 | 학습 일정·scope 전체 포함·자기평가·동시성·실패/재시도·Undo·사진 skip 규칙의 core/Room/UI 테스트 |
| PASS | TC-LR-15~20 | 버튼 배치·제스처·이전 제한 세션/삭제된 ID·시계 변경·재판단·reset epoch 계약 및 Room 회귀 테스트 |
| BLOCKED | TC-LR-14 | 회전/화면 재생성은 일부 검사했으나 강제 프로세스 종료 직후 commit 경합과 백그라운드 전환을 전체 UI 세션에서 조합해 시험하지 않음 |
| PASS | TC-QZ-01~09 | 학습 0/1/2/최대 후보, 보기 구성·ID 정답·중복응답 잠금·오답 재시도·언어 변경·Room 재실행/손상 정리 core/adapter/device 테스트 |
| PASS | TC-OC-01~04 | 입력 형식/서명·12MB/24MP 제한·EXIF/영역 좌표·등록 사진 매칭 및 번들 이미지 실제 파일 검사 |
| PASS | TC-OC-08~10 | 이전 사진 늦은 OCR 응답 차단, 확인 글자 경로, UTF-8 제한의 ViewModel/core 테스트 |
| PASS | TC-OC-12~13 | 오래된 번역 응답 무시, 언어별 캐시 및 오류 재시도 core/adapter/ViewModel 테스트 |
| PASS | TC-OC-15~16 | 이름 경계와 PREPARING/READY 사진 파일 일관성·재시작 복구 adapter/core 테스트 |
| BLOCKED | TC-OC-05~07 | 통제 이미지 `안녕`, `성신여대입구`, 빈 이미지 및 반복 `약국` OCR은 실기기 통과. 자연 간판 사진 코퍼스(혼합·반사·흐림)와 실제 ML Kit 처리 취소·지연 회귀 검증은 미실행 |
| BLOCKED | TC-OC-11 | HTTP 클라이언트의 성공/429/서버오류/잘못된 응답은 MockWebServer 테스트 통과. 외부 번역 서비스의 실네트워크·실한도는 환경상 호출하지 않음 |
| BLOCKED | TC-OC-14 | 사진 선택/카메라 화면과 저장 정책, adapter 저장소는 테스트. 실제 OEM 카메라 앱 반환·권한 거부와 picker URI 권한 만료를 실기기에서 조작하진 않음 |
| BLOCKED | TC-OC-17~18 | 삭제/다른 사진 보존·잘못된 URI는 검사. 파일 삭제 중 강제종료, 실제 저장공간 부족 및 URI 권한 회수 조건은 재현하지 않음 |
| PASS | TC-TR-01~04 | 여행 수첩 고유 항목·방문 상태·개인 후기/메모·초기화 보존을 Room/core/ViewModel 테스트에서 검증 |
| PASS | TC-TR-06 | 주변 검색 응답 수/범위/순서/오류 및 미설정 대안의 core·ViewModel·Compose 테스트 |
| PASS | TC-TR-08~11 | TMAP capability 분기·음성 재생/정지·HTML 자료 범위와 UTF-8 쓰기·식당 회화 6언어 기기 테스트 |
| BLOCKED | TC-TR-05 | 위치 거부 등 오류 문구와 비저장 정책은 ViewModel/화면 테스트. Android 시스템 위치 권한 팝업과 정확/대략/꺼짐·timeout 조합은 실기기에서 직접 선택하지 않음 |
| BLOCKED | TC-TR-07 | 지도 링크 생성·웹 대안 계약은 확인. Google/카카오/네이버/TMAP 앱 설치 조합 및 실제 외부 지도 핸드오프는 실행하지 않음 |
| BLOCKED | TC-TR-12~13 | HTML 생성·URI write/flush·잘못된 URI 처리는 검사. 실제 저장공간 부족/부분 쓰기와 저장 파일을 시스템 브라우저에서 비행기 모드로 여는 확인은 안 함 |
| BLOCKED | TC-AN-01 | 320/360/390/430dp, 6개 언어, 320dp/1.8 글꼴에서 의미·탭·버튼 접근 자동 검사 통과. 네 폭 각각의 실물 캡처와 모든 텍스트 clipping 시각 검수는 미실행 |
| BLOCKED | TC-AN-02 | Galaxy의 현재 안전 영역과 safeDrawing 적용은 캡처. 노치·IME·회전·제스처/3버튼 시스템 설정 전체 조합은 미실행 |
| BLOCKED | TC-AN-03 | 클릭 컨트롤 라벨 누락을 자동 스캔해 설정 라디오 접근성 결함을 수정했다. TalkBack 실제 포커스/발화, reduced motion, 색각 대체 표시는 별도 환경에서 확인하지 않음 |
| BLOCKED | TC-AN-04 | top-level 탐색·Activity 재생성·중복 back stack은 테스트. 모든 Dialog/사진 확대/상세/학습 중 back 우선순위의 실사용 조합은 미완료 |
| BLOCKED | TC-AN-05 | 불필요 카메라/저장소 권한이 없는 APK와 촬영·선택 UI 확인. 카메라 미설치/취소/시스템 picker 오류는 실기기 실행하지 않음 |
| PASS | TC-AN-06~10 | 손상 데이터 안전 복구·schema 전 버전 migration·APK 권한/백업 설정·아키텍처 경계·Fake/Room 계약 검사 통과 |
| BLOCKED | TC-AN-11~12 | OCR 8회 반복은 PSS 74,909→87,770KB(+12,861KB)로 64MiB guard 통과. 저메모리 kill, 큰 자연 사진 OCR, 비행기 모드 재실행 전체 흐름은 미실행 |

요약은 **PASS 64 / BLOCKED 19 / FAIL 0**이다. 여기서 BLOCKED는 실제 사용에서 실패했다는 뜻이 아니라 필요한 외부 서비스·하드웨어·OS 조건을 아직 실증하지 못했다는 뜻이다. 고정 API 자격 증명이나 위치 정보는 로그/산출물에 저장하지 않았다.

## 후속 인수

Phase 24에서는 설치본/릴리스 체크와 개발·복구 문서를 마무리하고, 가능한 실기기 시나리오를 반복한다. 외부 지도·번역 서비스와 시스템 상태가 준비되지 않은 차단 항목은 조건과 재현 절차를 계속 명시하고, 검증을 통과한 것으로 바꾸지 않는다.

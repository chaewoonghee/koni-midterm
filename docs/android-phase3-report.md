# Android Phase 3 구현·검증 기록

기준일: 2026-10-21. 구현 계획 Phase3, FR-02~04/08~11, TC-LR-01~05/11~13/16~19의 순수 규칙 범위다.

## 구현 범위

- 의미값 Rating(REVIEW_AGAIN/KNOWN), ReviewProgress, Session/Answer/Undo/Target/Snapshot와 불변 조건.
- 전체·5종류·브랜드의 전체 큐, next<=now 포함, 같은 시각은 catalog 순서, due→unseen→future, 자유 연습 모드.
- REVIEW_AGAIN 600초, KNOWN 연속 1/3/7/14/14일. 하루는 86,400초이며 지역 자정으로 예약하지 않는다.
- 뜻을 봤는지와 관계없이 판단한다. 이전 행 snapshot으로 Undo하고 신규 행은 제거하며 결과에서도 마지막 카드로 돌아간다.
- 사진 오류 skip은 progress/count/오답을 만들지 않는다. 모든 사진이 실패하면 excluded를 가진 결과를 유지한다.
- 중단·이어하기·명시적 재시작, 옛10장 세션의 뒤에 나머지 유효 ID를 한 번만 추가. 완료/제외/Undo/기존 진도 보존.
- retired/미등록 콘텐츠 제거, 커서 앞/현재/뒤·전체 삭제, 분류 변경 시 완료 답변 보존과 남은 대상 재정리.
- Clock/IdSource 생성자 주입, Instant 비교, 덧셈/날짜 범위 오류 시 입력 snapshot 불변.
- sessionId/signId/revision target을 확인해 오래된 판단이 다음 카드에 적용되지 않게 한다.
- core의 초안 저장 포트와 testkit의 Mutex/CAS 메모리 fake를 사용한 시작→판단→중단→재개→Undo 흐름. 실패/충돌 후 게시된 상태는 바뀌지 않는다.

## 범위 구분

메모리 fake는 **운영 앱에 연결하지 않았다.** Android UI와 기존 웹 앱의 기능·모양은 Phase2 상태를 유지한다. Phase3에서 Room 영속 저장·앱 종료 후 복원·operationId receipt·응답 유실 재시도·epoch reset이 완성됐다고 표시하지 않는다. 해당 원자적 저장 계약은 Phase4에서 구현하고 카드/제스처 연결은 Phase5 이후다. 현재 revision 검사는 순수 전이와 fake의 충돌 방어이며 운영 중복 처리의 완성 증거가 아니다.

## TDD와 회귀 근거

1. 새 학습 규칙 테스트를 먼저 작성하고 모델·정책 미구현에 따른 컴파일 실패(Red)를 확인했다.
2. 최소 모델/큐/전이 구현 후 core/testkit 검사 통과(Green).
3. 기존 src/model.js가 실제 계산한 일정14개를 TSV로 추출해 Kotlin 결과와 대조한다. verifyLearningReference는 웹 규칙 변경으로 기준 자료가 오래됐는지 검사한다.
4. seed20개 × 행동150회 = 3,000회 행동열에서 커서·답변·제외 집합·이전 snapshot·revision 불변 조건을 검사한다. 실패 시 같은 seed로 재현할 수 있다.
5. Android SDK를 제외한 -PcoreOnly=true verifyPhase3Core 경로로 순수 규칙과 구조 경계를 확인한다.

## 검증 결과

| 검사 | 결과 |
|---|---|
| Kotlin 단위 | 리뷰 보완 후 core28 + testkit8 + 앱 ViewModel4 = 40개 통과 |
| 학습 규칙 신규 검사 | 20개 및 메모리 흐름/격리5개 통과 |
| 기존 웹 일정과 대조 | 14개 기준 사례 일치 |
| 행동열 불변 조건 | seed20개, 합계3,000회 통과 |
| 구조 fixture/프로젝트 경계 | 15개 통과/경계 통과 |
| 콘텐츠/기존 웹 회귀 | 콘텐츠4개·기존 웹24개 통과 |
| verifyPhase3 | BUILD SUCCESSFUL, 1분45초; APK·lint 통과 |
| coreOnly verifyPhase3Core | Android 모듈을 제외한 경로 통과 |
| 기기/원격 CI | 이 단계의 새 기기 기능 없음; 원격 CI는 정의만 갱신 |

원시 로그와 XML은 무시된 test-results/ 및 android/**/build/에 보관한다. 원격 CI의 실행 성공을 로컬 설정 변경으로 대신 주장하지 않는다. 기존 index.html의 SHA-256 `9dfefec91503123e5ac872aabac1969502f5f70180fae3b4aff6e668c8bf4983`과 src/assets/locales는 변경되지 않았다.

경계 테스트를 추가하면서 ‘옛 자유 연습 세션에 미학습 콘텐츠를 확장해도 practice로 남는’ 문제를 재현했다(28개 core 검사 중 해당1개 실패). 신규 due/unseen이 추가되면 learn으로 바꾸되 기존 기록/답변/제외/Undo는 보존하도록 고쳐 통과했다. SRS FR-04의 자유 연습 조건을 적용한 것이며, 웹 파일을 수정한 것은 아니다.

## 커밋 후 코드 리뷰

구현 커밋 `596a070` 이후 전이·취소·확장/정리 경계·시계·오버플로·초안 저장 충돌을 다시 검토했다. 메모리 fake가 호출자 소유의 mutable map/list를 그대로 보관·반환해, 외부 수정이 revision/commit 없이 저장 상태를 바꾸는 결함을 2개 회귀 테스트로 재현했다(8개 testkit 검사 중2개 실패).

초기화·replace·read 경계에서 컬렉션을 복사하여 snapshot을 분리했다. ReviewProgress/Answer/Undo의 값 자체는 불변이므로 해당 값들의 불필요한 재생성은 하지 않는다. 이 수정은 테스트 fake의 계약 신뢰성을 위한 것으로 운영 DB 원자성을 구현했다는 뜻이 아니다. 보완 후 순수 검사는 BUILD SUCCESSFUL(23초), 전체 verifyPhase3는 BUILD SUCCESSFUL(55초)로 확인했다. 최종 Kotlin40개·구조15개·콘텐츠4개와 웹 일정 기준14개가 통과했다. 확인한 범위에서 추가로 재현되는 명백한 오류는 발견하지 못했다.

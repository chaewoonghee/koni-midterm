# Android Phase 4 구현·검증 기록

기준일: 2026-10-21. 구현 계획 Phase 4, FR-07/09/10, AND-07, LR-07~12/14/19/20, AN-10.

## 구현

- Android를 모르는 core의 LearningStore, StoredLearning, LearningCommit, CommitReceipt와 typed 결과.
- 입력을 한 번 계산한 명령의 operationId·epoch·기대 revision·기대 session·변경안을 재시도에서 그대로 사용한다.
- 명령 준비에서 여러 순수 전이를 하나의 저장 revision으로 정리한다. 설정/온보딩도 동일 revision을 사용한다.
- 메모리 fake와 Room에 동일한 계약 검사: 저장 도중 실패/응답 유실/같은 ID와 다른 payload/빠른 중복/Undo와 재판단/초기화 경쟁/관찰.
- 운영 조립부에 실제 Room 저장소와 온보딩 어댑터를 주입한다. 메모리 fake는 앱에 연결하지 않는다.
- Room schema v1: learning_state, review_progress, learning_session, session_items, session_answers, session_excluded, command_receipts. 현재 하나의 세션에 속하는 Undo는 learning_session.undoJson에 codecVersion 1로 보관한다. 미래 분리 필요 시 명시적 migration을 추가한다.
- progress/세션/답변/제외/Undo/상태/receipt를 한 트랜잭션에 쓴다. 관찰도 트랜잭션 snapshot을 읽으므로 중간 progress만 공개하지 않는다.
- Instant의 나노초를 문자열로 보존한다. receipt는 정렬된 payload의 SHA-256만 저장하여 매번 전체 학습 기록을 중복 보관하지 않는다.
- 초기화는 epoch를 올리고 진도/세션/온보딩/선택 종류/판단 배치를 초기값으로 복원한다. 이전 epoch의 지연 명령은 충돌로 거부한다. 이미 완료한 명령의 receipt 재조회는 상태를 다시 쓰지 않는다.
- Phase 2의 koni_bootstrap.db는 읽기 전용으로 가져와 Room 생성 트랜잭션에 한 번만 반영한다. 초기화/재실행 후 재수입하지 않으며 원본 DB를 삭제하지 않는다. 언어 저장은 독립 상태로 유지한다.
- schema JSON·의존성 잠금·SHA-256 검증을 버전 관리한다. destructive migration fallback은 없다.

## TDD·검증 기록

- phase4-contract-red.log: 17개 중 2개 실패. 복합 전이의 저장 revision 및 공백 session ID 분류를 실제 재현했다.
- Kotlin 단위 49개(core28/testkit17/app4) 통과. 기존 웹 일정14개 대조, seed 행동3,000회, 구조 fixture15개, catalog exporter4개와 파일/번역 검증도 통과했다.
- `verifyPhase4 :adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest` 엄격한 의존성 검증으로 통과(4분32초). 갤럭시 S10/API30에서 DB4개+번들/OCR2개와 기존 UI5개, 총11개가 모두 통과했다.
- 실제 DB4개는 공통 계약/정확한 시각 및 Undo 재실행/기존 온보딩 이전·재수입 방지/지원하지 않는 스키마에서 원본 보존이다. rollback은 progress 갱신 직후 실패를 주입해 관찰/재조회에서 부분 상태가 남지 않는지 확인했다.
- lint 오류0개, 기존 경고6개. `git diff --check` 통과. 웹 원본·index.html은 변경하지 않았다.
- 새 라이브러리: [공식 Room 릴리스](https://developer.android.com/jetpack/androidx/releases/room), [공식 KSP 릴리스](https://github.com/google/ksp/releases). Room 2.8.4와 Kotlin 2.2.21 대응 KSP 2.2.21-2.0.5를 고정했다.

## 범위

학습 판단 UI·제스처는 Phase 5에서 연결한다. 현재 DB 계약은 테스트 명령으로 검증하며 기존 홈/언어/종류 화면은 유지한다. DB close/reopen, 트랜잭션 안의 실패, commit 직후 응답 유실은 구분해서 검사한다. 실제 전원 차단을 수행했다고 표시하지 않는다. Quiz/개인 장소/사진 테이블은 해당 Phase에서 명시적 schema migration으로 추가한다.

## 커밋 후 코드 리뷰

- 구현 커밋 c5648df를 리뷰하여 손상된 Undo JSON/알 수 없는 codecVersion이 내부 예외로 전파되는 문제를 발견했다.
- 실제 DB 재현 검사에서 `IllegalArgumentException: Unsupported undo codec` 실패를 먼저 확인했다(phase4-review-red.log).
- 읽기 경계에서 enum/모델 불변 조건·날짜·JSON 오류를 core의 LearningReadFailed(CORRUPT)로 변환하고, commit은 Failed(CORRUPT)를 반환한다. 손상된 원본을 지우거나 receipt/다음 상태를 쓰지 않는다.
- 수정 후 core/testkit 단위45개, 앱 빌드, 구조·소스 검사와 실기기 어댑터7개가 통과했다(phase4-review-green.log, 1분38초). 최초 기존 UI5개 통과를 합치면 Phase 4의 실제 기기 검증은 12개다. 실제 전원 차단·API별 전체 호환성은 이후 단계의 검증 범위다.

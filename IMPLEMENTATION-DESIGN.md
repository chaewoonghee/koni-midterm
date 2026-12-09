# koni Android 앱 구현 설계서

- 버전: 1.0 / 작성일: 2026-10-21
- 대상: **Kotlin 기반 Android 네이티브 앱**
- 요구사항: [PRD-SRS.md](PRD-SRS.md) v1.1
- 화면·동작 기준: [index.html](index.html), 콘텐츠 기준 커밋 `917c563`
- 기준 HTML SHA-256: `9dfefec91503123e5ac872aabac1969502f5f70180fae3b4aff6e668c8bf4983`
- 상태: **구현 전 설계 기준선**. Android 구현 및 테스트 통과 보고서가 아니다.

## 1. 목적과 구현 준수 원칙

현재 프로토타입의 기능·디자인을 Kotlin 네이티브 앱으로 옮긴다. **경량 헥사고날 구조, 생성자 기반 의존성 주입(DI), TDD는 구현 시 반드시 준수한다.** 기존 소스를 WebView로 감싸는 방식은 채택하지 않는다. HTML은 화면과 상호작용의 참고 구현이며, 사진·음원·콘텐츠 ID·출처는 보존한다.

설계만으로 결함이 전혀 없음을 보장할 수는 없다. 규칙 자동 검증, 장애 복구, 테스트 선행, 출시 게이트로 결함을 예방·발견·차단한다. 통과하지 않은 Android 실기기 검사나 OCR 정확도를 완료로 표시하지 않는다.

| 판단 대상 | 기준 |
|---|---|
| 기능·수량·학습 규칙 | PRD v1.1과 현재 최종 콘텐츠 |
| 색상·캐릭터·레이아웃·스크롤·버튼 | 기준 HTML. Android 시스템 영역은 네이티브에 맞춤 |
| 모듈·DI·상태·저장·테스트 | 본 설계서 |
| 문서/프로토타입 불일치 | 이슈로 기록하고 요구·설계·테스트를 함께 갱신. 임의 기능 축소 금지 |

기존 최대 10장 학습, 뜻 확인 후 판단 제한은 적용하지 않는다. **학습은 선택 종류 전체, 퀴즈는 한 회 최대 10문제**다. 아이폰 외곽 프레임·가상 9:41·홈 바는 앱에 구현하지 않는다. 브라우저 기록이 앱으로 자동 이전된다고 가정하지 않는다.

## 2. 기술 결정

Android·Kotlin·네이티브·경량 헥사고날·DI·TDD는 사용자 확정 사항이다. 아래 세부 기술은 그 범위 안에서 선정한 기본 설계안이다. 변경할 때는 ADR(아키텍처 결정 기록)과 회귀 검사를 남긴다.

| 항목 | 기본 결정 | 이유·제약 |
|---|---|---|
| UI | Jetpack Compose, 단일 Activity, ViewModel + StateFlow | 선언적 UI와 단방향 상태 흐름, 컴포넌트 검사 |
| 내비게이션 | Compose용 Jetpack 내비게이션, 타입이 있는 목적지 | ID만 전달, 대용량 객체/사진 전달 금지 |
| 비동기 | Kotlin Coroutines/Flow | 취소·작업 수명·테스트 스케줄러 제어 |
| 최소 지원 | minSdk 26을 초기 기준으로 선정 | 범위를 단순화. 다른 기기 요구 시 ADR로 조정 |
| SDK·라이브러리 버전 | 착수 시 호환되는 안정 버전 확인 후 Version Catalog로 고정 | 동적 버전 금지, 의존성 잠금/검증. 최신 번호나 배포 정책을 추정해 적지 않음 |
| 구조화 저장 | Room | 학습·퀴즈·개인 기록 트랜잭션과 migration |
| 언어 설정 | DataStore | 학습 초기화와 독립인 언어만 저장. 학습 데이터 이중 저장 금지 |
| DI | 생성자 주입 + 수동 AppContainer/Factory | 작은 앱에 프레임워크를 강제하지 않으면서 테스트 대체 가능 |
| 촬영 | 시스템 카메라 Activity Result + FileProvider 출력 URI | 현재 사진 촬영 UX. 실시간 카메라 미리보기는 범위 밖 |
| 선택·저장 | 시스템 Photo Picker/문서 선택·문서 생성 계약 | 광범위한 사진·파일 접근 권한을 기본 요구하지 않음 |
| OCR | 한국어 ML Kit 번들 어댑터 우선 검증 | 기기 내 인식, 모델 준비 의존성 축소. 코퍼스 품질 통과 후 채택 완료 |
| 음성 | 효은 내장 음원 + Android 한국어 TTS | 68개 음원, 나머지 32개 대체 규칙 유지 |
| HTTP | OkHttp 기반 어댑터 + 명시적 DTO 직렬화 | 취소/시간 제한/오류·모의 서버 검사, core에 HTTP 타입 노출 금지 |
| 비밀 키 | 운영 서버에만 보관 | 지도 제공자/Typecast 생성 키를 APK·Git에 넣지 않음 |
| OS 백업 | 첫 버전은 개인 기록·사진의 클라우드/기기 이전 백업 제외 | 개인 기기 저장 안내와 일치. Manifest·백업 규칙·실기기 검사 필요 |
| 콘텐츠 갱신 | 앱 번들 콘텐츠 기준 | 원격 콘텐츠 다운로드는 후속 범위 |

UI 단방향 흐름과 DI의 기술적 근거는 [Android 공식 아키텍처 권고](https://developer.android.com/topic/architecture/recommendations)를 참고한다. 모듈 규모와 구체 경계는 본 앱에 맞춰 결정한 사항이다.

## 3. 경량 헥사고날 구조

### 3.1 모듈과 의존 방향

기능마다 Gradle 모듈을 늘리지 않고 4개로 시작한다. 다음은 **향후 만들 프로젝트 구조**이며 현재 생성된 Android 파일을 의미하지 않는다.

```text
android/
  app/          # Activity, Compose, ViewModel, navigation, di 조립부
  core/         # Kotlin/JVM: 모델, 순수 규칙, 유스케이스, 입출력 포트
  adapters/     # Android library: Room, 파일, HTTP, OCR, 음성, 플랫폼 구현
  testkit/      # test 전용: fake 포트, 고정 시계, seed 난수, fixtures
  gradle/libs.versions.toml
  config/       # 정적 분석·구조 검사 설정
```

```mermaid
flowchart LR
  User[사용자] --> UI[Compose / ViewModel]
  UI --> UC[Core 유스케이스]
  UC --> Rule[Core 순수 규칙]
  UC --> Port[Core 출력 포트]
  Adapter[Room / OCR / TTS / HTTP / 파일 어댑터] -. 구현 .-> Port
  Root[AppContainer 조립부] --> UI
  Root --> UC
  Root --> Adapter
  Fake[Test Fake] -. 구현 .-> Port
```

컴파일 의존은 `app → core`, `app → adapters → core`, `testkit → core`다. 운영 코드가 testkit에 의존하지 않는다. **app의 di 패키지만** 구체 어댑터를 참조한다. 화면·ViewModel은 core 포트/유스케이스에 의존한다.

### 3.2 반드시 지킬 경계

1. core에 Android/Compose/ViewModel/Room/HTTP/ML Kit/TTS/Context를 import하지 않는다. Kotlin/JVM 표준과 코루틴·Flow는 허용한다.
2. 학습 간격·큐·퀴즈 정답·삭제 ID 정리·입력 한도를 Composable/DAO/HTTP 응답 처리에 넣지 않는다.
3. DTO/Room Entity/SDK 객체는 어댑터에서 core 모델로 변환한다. core에 Uri/Bitmap/Location/HTTP Response를 노출하지 않는다.
4. 포트는 교체해야 할 외부 경계에만 만든다. 모든 클래스마다 인터페이스나 단순 getter용 유스케이스를 만들지 않는다.
5. 거대 Manager·전역 EventBus·BaseRepository/BaseUseCase·Service Locator를 도입하지 않는다. 모듈 순환을 금지한다.
6. 유스케이스는 DB/SDK/client/시계/난수/dispatcher를 직접 생성하지 않고 생성자로 받는다.
7. UI 상태는 불변 값으로 전달하고, UI는 그리기와 사용자 행동 전달만 한다. 저장·통신을 Composable에서 실행하지 않는다.
8. 어댑터 교체로 학습 규칙 테스트까지 바뀌면 경계 위반을 점검한다.

## 4. 책임과 포트 계약

core 내부는 `learning`, `quiz`, `content`, `capture`, `notebook`, `nearby`, `settings`, `export` 기능 패키지로 나눈다. 입력 유스케이스는 외부 행동을 조합하고, 값 계산은 순수 정책 객체가 담당한다.

| 영역 | 주요 유스케이스/정책 | 책임 |
|---|---|---|
| 학습 | StartOrResumeLearning, RateCard, UndoRating, PauseLearning, SkipBrokenPhoto, QueuePolicy | 큐·일정·세션·저장 명령 |
| 콘텐츠 | LoadCatalog, ValidateCatalog, MigrateContentReferences | 최종 콘텐츠와 안정 ID·진도·이전 |
| 퀴즈 | StartQuiz, AnswerQuiz, AdvanceQuiz, RetryWrongQuiz | 학습 pool·출제·ID 판정·진행 |
| 촬영 | PreparePhoto, RecognizePhoto, ConfirmText, TranslateText | 입력/좌표·근거·확인·오래된 응답 차단 |
| 보관 | SavePhoto, RenamePhoto, OpenPhoto, DeletePhoto | 파일·메타데이터 일관성과 이름 보존 |
| 수첩 | ToggleBookmark, ToggleVisit, SaveReview, SaveNote | 개인 기록 검증·갱신 |
| 지도 | FindNearbyPlaces, BuildMapDestination | 단발 위치·주변 검색·구조화한 지도 목적지 |
| 설정 | SetLanguage, SetRatingLayout, ResetLearning | 언어·방향·초기화 |
| 기타 | PlayPronunciation, StopPlayback, ExportStudyPack | 음성 수명·독립 복습 파일 |

읽기만 하는 기능은 Query/observe 포트로 제공할 수 있다. 버튼마다 유스케이스를 늘리지 않는다.

| 출력 포트 | 계약 | 운영 어댑터 / 테스트 대체 |
|---|---|---|
| CatalogPort | 버전·최종 카드·좌표·번역 조회 | BundledCatalog / FixtureCatalog |
| LearningStore | 일관 snapshot, revision 확인 원자 commit, 관찰 | RoomLearningStore / InMemoryLearningStore |
| QuizStore | 진행·답변 원자 갱신, 명령 중복 방지 | RoomQuizStore / FakeQuizStore |
| NotebookPort | 장소·후기·메모 관찰/갱신 | RoomNotebook / FakeNotebook |
| SettingsPort | 언어 읽기/저장 | DataStoreSettings / FakeSettings |
| PhotoStore | 준비/완료/삭제 상태가 있는 파일·메타데이터 | LocalPhotoStore / FaultInjectingPhotoStore |
| ImagePreparationPort | 제한 크기 decode·방향·crop 변환 | AndroidImage / FixtureImage |
| OcrPort | ImageRef·방향 → 글자·영역·근거·후보 | MlKitKorean / FakeOcr |
| TranslationPort | 확인한 글자·목표 언어 → 결과/오류 | MyMemory / FakeTranslator |
| LocationPort | 단발 전경 위치, 권한 상태·오류 | AndroidLocation / FakeLocation |
| NearbyPort | 위치·검색어 → 검증된 장소 | HttpsNearby / FakeNearby |
| MapLauncherPort | 검증 목적지 실행/실패 | AndroidMapLauncher / RecordingMapLauncher |
| PronunciationPort | 음원 우선·한국어 TTS 대체·중지/해제 | AndroidAudio / RecordingAudio |
| ExportPort | snapshot을 선택 문서에 저장, 완료/취소/오류 | HtmlDocumentExporter / FakeExporter |
| Clock/RandomSource/IdSource | Instant·날짜/난수/명령·세션 ID | System 구현 / 고정 시계·seed 난수·순차 ID |

Activity 권한/선택기 요청은 UI 호스트가 실행하고 결과를 ViewModel에 전달한다. URI 접근 수명은 어댑터가 책임진다. core는 PhotoId/ImageRef/GeoPoint/MapDestination 등만 안다.

### 4.1 저장 계약의 설계용 Kotlin 예시

```kotlin
interface LearningStore {
    suspend fun snapshot(): LearningSnapshot
    suspend fun commit(command: LearningCommit): CommitResult
    fun observe(): Flow<LearningSnapshot>
}
data class LearningCommit(
    val operationId: OperationId,
    val sessionId: SessionId,
    val expectedEpoch: Long,
    val expectedRevision: Long,
    val changes: LearningChanges
)
sealed interface CommitResult {
    data class Applied(val receipt: CommitReceipt) : CommitResult
    data class AlreadyApplied(val receipt: CommitReceipt) : CommitResult
    data object Conflict : CommitResult
    data class Failed(val error: StorageError) : CommitResult
}
```

Room과 fake는 같은 계약을 지킨다. 트랜잭션에서 operation ID 조회 → payload/revision 확인 → progress/session/undo/receipt 갱신을 처리하고, **트랜잭션 완료 후에만** 성공을 반환한다. 타입 이름은 구현 시 구체화하되 이 계약을 낮추지 않는다.

## 5. DI·비동기·수명 관리

`KoniApplication`이 AppContainer를 소유한다. 여기에서 DB·DataStore·client·어댑터를 만들고 유스케이스와 ViewModel Factory로 전달한다. Composable이 컨테이너에서 임의 서비스를 꺼내 쓰지 않는다. 테스트 Factory에는 fake를 넣는다.

| 수명 | 객체 | 주의 |
|---|---|---|
| Application | DB, catalog, 설정 저장소, HTTP client | Activity/Composable 참조 보관 금지 |
| 화면/내비게이션 ViewModel | 유스케이스 조합, StateFlow, 작업 상태 | viewModelScope 종료·화면 이탈 취소 규칙 |
| 인식 작업 | decode·SDK 요청·임시 결과 | 작업 ID 변경/취소 시 결과 폐기·리소스 해제 |
| Activity | 권한/선택기/외부 앱 실행 | Activity를 application singleton에 보관 금지 |
| 재생 세션 | 음원·TTS | 카드/화면 이탈·백그라운드·오디오 포커스 상실 시 중지 |

Hilt는 초기 필수가 아니다. 나중에 도입해도 조립부만 바꾸고 core에 프레임워크 annotation을 넣지 않는다. I/O/CPU dispatcher는 주입하고 테스트에는 같은 scheduler의 TestDispatcher를 사용한다. GlobalScope·무관한 전역 scope·sleep 기반 테스트를 금지한다. CancellationException은 일반 오류로 삼키지 않는다. SDK 취소가 늦더라도 요청 세대 번호로 결과 적용을 차단한다.

## 6. 도메인 모델과 콘텐츠 계약

| 모델 | 주요 값 | 불변 조건 |
|---|---|---|
| Sign | SignId, 한국어, CategoryId, PhotoId, region, reading | ID/표현 고유, 기본 분류 하나, 브랜드는 모음 태그 |
| LocalizedSign | signId, AppLanguage, meaning/context/tip | 한국어와 번역 분리, fallback 명시 |
| PhotoCredit | 실사/생성·출처·저자·라이선스/생성 prompt | 실제와 생성 구분, 링크 검증 |
| ReviewProgress | count, Rating, streak, nextReviewAt | 비음수, 시각은 Instant |
| LearningSession | scope, ordered IDs, cursor, answers, excluded, mode/status, revision, undo | 중복 없음, cursor/answers 경계와 완료 상태 일치 |
| UndoSnapshot | 이전 progress 유무/내용, 커서, 답변 | 마지막 한 건, 복원 후 제거 |
| QuizSession | 정답/보기 ID, 답변, cursor/status/revision | 최대10·보기2~4·정답 포함·중복 없음 |
| PhotoRecord | id, relativePath, name/source, text/translation, status/timestamps | 앱 전용 경로, 사용자 이름 보존 |
| PlaceRecord | placeId, savedAt/visitedAt, note/review | 사진/장소 단위, 실제 검색 지점과 구분 |
| OcrResult | raw/normalized text, boxes, evidence, alternatives, incomplete | 등록 글자와 OCR 출처 구분, 강제 치환 금지 |

`Rating.REVIEW_AGAIN/KNOWN`은 의미 값이다. LEFT/RIGHT는 UI 방향이므로 데이터의 학습 의미로 사용하지 않는다. HTML 규칙을 이식할 때만 left/right를 변환한다. 기본 Category는 5개이며 ALL/BRANDS는 SessionScope로 별도 표현한다.

### 6.1 콘텐츠 기준

- 고유 표현100: food23 / shops20 / transport22 / places15 / notices20. 브랜드 모음16은 중복 합산하지 않는다.
- 영수증·일방통행 포함. mask-word/ramen-word/fixed-price-sign/brand-muji-word/food-sampling-sign은 retired ID다.
- 6개 언어 ko/en/ja/zh-CN/zh-TW/vi. 학습 원문·예문·퀴즈 문장은 한국어 유지.
- 효은 음원은 manifest 기준68개, 나머지32개 기기 한국어 TTS 대체.
- 초기 카드 배열만 복사하지 않는다. 추가 사진 metadata 병합·사진별 분류 정규화·sign notes 적용 후 **최종 카드**를 추출한다.
- 한국어 설명은 최종 카드와 sign notes가 원본이다. 기존 `locales/ko.json`의 signs가 다른 언어처럼 100개를 갖는다고 가정하지 않고, 최종 카드에서 한국어 레코드를 구성한다. 나머지 5개 언어는 locale 자료를 ID로 결합한다.
- CatalogValidator는 중복·파일/해시·정규 좌표·6언어 의미/설명/팁·읽는 법·문장 빈칸 한 개·비교 대상·음원 참조·출처를 빌드 시 검사한다.
- 100은 현재 콘텐츠 버전의 수용 조건이다. 런타임의 총수·진도·큐는 상수100 대신 catalog에서 계산한다.

## 7. 학습·퀴즈 전이와 원자성

```mermaid
stateDiagram-v2
    [*] --> NoSession
    NoSession --> Active: 시작 저장 성공
    Active --> Saving: 판단
    Saving --> Active: commit 성공·다음 카드
    Saving --> Result: commit 성공·마지막 카드
    Saving --> SaveFailed: 저장 실패
    SaveFailed --> Saving: 동일 명령 재시도
    SaveFailed --> Active: 판단 취소
    Active --> Paused: 닫기·중단
    Paused --> Active: 이어하기
    Active --> Active: 마지막 판단 취소 저장
    Result --> Active: 마지막 판단 취소 저장
```

Saving/SaveFailed는 UI 작업 상태다. DB의 세션 상태와 구분하고 저장 성공 전에 progress/커서를 낙관적으로 확정하지 않는다. commit 직후 UI 갱신 전에 종료되어도 DB를 읽으면 정확한 다음 카드가 보인다.

### 7.1 큐·일정·취소

1. scope에 맞는 대상만 선택한다. `next <= now`인 복습 대상 → 미학습 → 이후 복습 순이다. 예정 시각 동률은 catalog 순서로 고정한다.
2. 모든 대상을 한 번씩 포함한다. 기한 경과/미학습이 모두 없으면 practice다. 자유 연습도 일정을 갱신한다.
3. REVIEW_AGAIN은 streak0, next=now+600초. KNOWN 새 streak1/2/3/4이상은 1/3/7/14일이다. 1일은 HTML과 같은86,400초다.
4. count+1·이전 progress snapshot·답변·cursor·revision을 함께 저장한다. 뜻 스크롤 여부는 판단 조건이 아니다.
5. Undo는 이전 행이 없으면 삭제, 있으면 그대로 복원한다. 답변·커서도 복원하고 undo를 제거한다. skip은 count/오답을 만들지 않는다.
6. 오늘의 간판 날짜만 Asia/Seoul을 사용하고 복습은 Instant 비교다. 시스템 시계 변화는 조회 시 반영하되 과거 기록을 임의 수정하지 않는다.

### 7.2 중복 클릭·재시도

- Rate 접수 시 operationId와 기대 revision을 만든다. 실패 후 재시도는 같은 ID/payload를 재사용한다.
- 대상 signId·epoch·판단 시각·기대 revision과 계산된 변경안을 최초 요청에 고정한다. 재시도에서 새 시각이나 다음 카드로 변경안을 다시 계산하지 않는다. 프로세스 재실행 후에는 DB 상태/receipt를 먼저 확인하고 이전 입력을 자동 재생하지 않는다.
- Room은 operationId 고유 키와 revision CAS를 같은 트랜잭션에서 검사한다. 같은 명령은 기존 receipt 반환, 같은 ID/다른 payload는 InvalidCommand다.
- 다른 ID의 빠른 중복 입력도 같은 이전 revision이라 한 건만 적용된다. UI 비활성화만으로 안전성을 보장하지 않는다.
- Conflict면 최신 snapshot을 다시 읽고 화면을 갱신한다. 명령을 다음 카드에 자동 재적용하지 않는다.
- Undo 후 재판단에는 새 operationId를 쓴다. cursor만으로 ID를 만들지 않는다.
- Reset은 store epoch를 갱신해 이전 화면에서 늦게 도착한 명령을 무효화한다.

### 7.3 퀴즈

count>0이고 문장이 있는 표현만 pool로 삼는다. pool<2는 시작 차단, 문제 수는 min(10,pool 수), 오답 재시도는 틀린 ID의 부분집합이다. seed 제어 가능한 셔플을 사용한다. 같은 분류 오답을 우선하고 부족하면 다른 분류로 채운다.

정답/보기는 ID로 저장·판정한다. 번역 문자열을 비교하지 않는다. 한 문제에 한 번만 응답하고 응답 전 Next는 차단한다. 재실행 시 답변·정오 표시를 복원한다. 마지막 Advance에서 결과로 간다. 퀴즈는 학습 progress/일정을 갱신하지 않는다.

빈칸은 공백+밑줄과 접근성 label을 사용한다. 답하기 전 답 자리 안에 ‘빈칸’을 쓰지 않는다. 언어를 바꿔도 문제/보기 순서·ID·답변을 다시 만들지 않는다.

## 8. UI·상태·제스처

| 그룹 | 상태 소유 | 보존할 경험 |
|---|---|---|
| Intro/Home | HomeViewModel | 로고·캐릭터·오늘의 간판·종류 직접 진입 |
| Learn/Lesson/Result | LearningViewModel | 7선택지·전체 학습·작은 진도·옆 카드 더미·고정 판단 |
| Quiz | QuizViewModel | 한국어 빈칸·선택 언어 해설·최대10 |
| Capture/Selection | CaptureViewModel | 영역/보정/방향·후보·확인·수정·번역 |
| Archive | ArchiveViewModel | 저장·이름·재열기·확인 후 삭제 |
| Notebook/Review/Note | NotebookViewModel | 가볼곳/다녀온곳·하트·후기·메모 |
| Nearby/Guide | NearbyViewModel/GuideViewModel | 현재 주변 검색·식당 회화 |
| More/Settings/Export/Credits | SettingsViewModel/ExportViewModel | 언어·배치·출처·파일·초기화 |

UiState는 불변 값, 작업 상태는 Loading/Ready/RecoverableError로 명시한다. ViewModel의 StateFlow를 UI 수명에 맞춰 수집한다. `UI action → 유스케이스 → 포트/저장 → state 관찰 → UI` 흐름을 따른다. 거대 ViewModel 하나에 모든 기능을 합치지 않는다.

- 영속: DB의 세션/답변/기록. SavedStateHandle만으로 프로세스 종료를 대비하지 않는다.
- 임시 복원: 목적지 ID·탭·스크롤·초안 키. Bitmap/사진 본문을 saved state/route에 넣지 않는다.
- 초안: 메모/후기/이름은 저장 실패·언어 변경·화면 복귀로 덮지 않는다. 프로세스 종료까지 보호할 초안은 별도 draft 저장을 사용한다.
- 권한/선택기/지도 effect는 request ID로 소비 완료 처리한다. 재구독 때 두 번 열지 않고 재시작 후 사용자 의사 없이 자동 재호출하지 않는다.

세로 스크롤과 가로 판단을 구분한다. 초기 기준은 가로72dp 이상·가로/세로비1.4 이상으로 두고 실기기 조정한다. 영역 선택·확대·버튼 조작은 학습 swipe를 차단한다. 반대 배치는 방향→Rating 매핑만 바꾼다.

현재 표현/사진 뒤로 뜻·읽는 법·음성·팁·비교를 자연스럽게 스크롤한다. 여행 팁 보기 옆에 표현 비교를 둔다. 지도/하트/후기는 카드 위 도구 영역이다. 뒷카드 최대9장은 장식으로 접근성에서 제외한다. 아이콘은 배경 중앙에 둔다.

Android inset·키보드·큰 글꼴을 고려한다. back은 dialog/확대 → 상세 진입 경로 → 상위 탭 순이다. 학습 이탈 시 저장하고 외부 지도 복귀 시 현재 카드를 유지한다. 잘못된 route ID는 오류·상위 복귀를 제공한다.

## 9. 저장·파일·마이그레이션

### 9.1 Room 스키마

| 테이블 | 주요 필드 | 제약 |
|---|---|---|
| learning_state | epoch, onboarded, selectedScope, ratingLayout | singleton, 초기화와 원자 처리 |
| review_progress | signId PK, count/rating/streak/nextAt | 비음수·ID 정책 |
| learning_session | sessionId, scope/cursor/mode/status/revision/catalogVersion | 활성 하나·커서 경계 |
| session_items/answers/excluded | sessionId + ordinal/ID, rating | 순서/답변 고유 |
| undo_snapshot | sessionId, 이전 progress/cursor | 버전 있는 codec, 마지막 한 건 |
| quiz_session/questions/answers | question/options/choice ID, cursor/status/revision | 유효 보기·중복 응답 차단 |
| command_receipts | operationId PK, payloadHash, epoch/sessionId, receipt | commit 중복 방지 |
| bookmarks/reviews/notes | placeId, savedAt/visitedAt, rating/text | 후기1~5점·5~500자, 메모2,000자 |
| photo_records | id/path/status/name/source/text/translation/timestamps | PREPARING/READY/DELETING/FAILED |
| content_state | installedContentVersion, schemaVersion, hash | 이전 재적용 안전 |

Entity와 core 모델을 분리한다. options/undo 등 JSON은 codecVersion과 파싱 오류 복구를 둔다. catalog 자체는 번들 assets가 원본이며 동적 FK를 가정하지 않는다. 이름1~80자·OCR글자2,000자·후기/메모 한도는 기존 JS와 같은 UTF-16 길이를 기준으로 검사하고 번역의 UTF-8바이트와 구분한다.

### 9.2 트랜잭션과 초기화

Rate/Undo는 progress/session/answers/undo/receipt를 함께 저장한다. Reset은 epoch·학습/세션/퀴즈/관련 ledger·온보딩/선택/배치를 한 Room 트랜잭션에서 초기화하고 장소/후기/메모/사진은 보존한다. 언어는 독립 DataStore에 있어 유지된다. 동일 상태를 Room/DataStore 양쪽에 쓰지 않는다.

### 9.3 파일과 DB의 장애 일관성

1. photoId 발급 → PREPARING 행 생성 → 앱 전용 임시 파일에 제한 크기로 복사·검증.
2. 최종 경로로 안전하게 이동 → DB READY 갱신 → 그 후에 저장 성공 표시.
3. 시작 시 PREPARING/FAILED와 파일을 대조하여 마무리·재시도·정리. orphan 정리는 앱이 소유한 정확한 디렉터리에만 제한.
4. 삭제는 DELETING → 파일 삭제 → 행 삭제. 중간 종료 후 재시도 가능. 파일이 이미 없으면 메타데이터 정리를 완료.
5. 이름 수정과 OCR 저장은 photo revision을 검사한다. nameSource=CUSTOM이면 OCR로 이름을 덮지 않는다.
6. 보관 결정 시 Picker URI 내용을 앱 전용 파일에 복사해 단기 URI 권한에 의존하지 않는다. 취소/decode 실패로 이전 사진을 지우지 않는다.

### 9.4 이전과 복구

Room schema JSON을 버전 관리하고 실제 DB migration 검사로 보존을 확인한다. destructive migration fallback은 금지한다. 오류 시 원본 보존·복구 안내를 제공한다.

콘텐츠 이전은 catalog 검증 후 세션 화면을 열기 전에 적용한다. retired를 큐/답변/excluded에서 제거하고, 이전 cursor 앞의 유효 항목 수로 새 cursor를 계산한다. 삭제 ID 관련 Undo는 제거, 유효 완료 답변은 보존, 빈 세션은 해제한다. 옛 제한 세션은 미포함·비제외 항목을 뒤에 붙인다. retired가 정답/보기인 퀴즈는 퀴즈만 무효화한다.

동일 이전 재적용은 같은 결과여야 한다. 사라진 장소의 개인 기록은 무조건 전체 삭제하지 않고 분리 보관/안내하며 활성 목록에는 유효 항목만 노출한다. HTML localStorage 자동 수입은 이번 범위 밖이다.

## 10. OCR·번역·음성·지도

### 10.1 OCR 파이프라인과 품질 게이트

한국어 ML Kit 번들 어댑터를 초기 선택한다. 번들/다운로드 모델과 입력 품질에 대한 기술 근거는 [공식 Android OCR 가이드](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)를 따른다. 세로 간판 정확도는 검증해야 하며 선정만으로 완료가 아니다.

```text
입력 검증 → 방향/크기 보정 → 표시/원본 좌표 변환 → crop/대비/회전
→ 기기 내 OCR → 원문/영역/순서/누락 평가 → 확실/불확실/후보 표시
→ 사용자 확인/직접 수정 → 등록 뜻 또는 일반 번역
```

- 12MB·24MP를 decode 전 헤더/크기로 검사하고 작업 사진은 최대변1800px 수준으로 줄인다. BMP는 디코더 fixture로 실제 지원을 확인한다.
- 좌표 변환은 순수 함수로 분리한다. EXIF·letterbox·회전·확대/crop round-trip을 검사한다.
- 등록 글자 경로는 사진 해시/버전·검수 영역이 맞을 때만 사용하고 ‘등록된 글자’로 표시한다. 순수 OCR 성공으로 집계하지 않는다.
- SDK가 신뢰 점수를 제공하지 않을 때 임의 정확도 백분율을 만들지 않는다. 한글 비율·영역·방향 합의·정확 일치·누락 근거를 자체 평가하고 불확실성을 숨기지 않는다.
- 세로/역순·회전·대비는 제한된 시도/시간 안에서 처리한다. 유사도만으로 잘못 읽힌 글자를 사전 단어로 강제 치환하지 않는다.
- OCR120초/영역60초를 초기 상한으로 사용하고 실기기 측정 후 조정한다. 취소가 늦어도 옛 결과는 적용하지 않는다.
- 코퍼스: 기존100 검수 영역, ‘안녕’ 촬영, 세로 ‘성신여대입구’, 복수 줄·회전·반사·저해상도·혼합·미등록 표현·무문자 이미지. 개인 촬영물은 동의/비식별 원칙으로 수집한다.
- 등록 조회는100개 전부 일치해야 한다. 순수 OCR은 문자 오류율(CER), 표현 완전 일치율, 누락, 잘못된 확신, 시간으로 별도 보고한다. OCR 전체 임계값은 코퍼스 측정 뒤 ADR로 확정하며 기준 미확정/미달을 완료로 처리하지 않는다. 필요 시 OcrPort 구현을 교체한다.

### 10.2 오래된 응답 차단

요청 키는 `photoId + imageRevision + cropRevision + textRevision + localeRevision + requestId`다. 결과 적용 전에 현재 키와 비교한다. 사진·글자·언어 변경 시 revision을 올리고 Job을 취소한다. 취소만으로 경쟁 상태가 해결된다고 가정하지 않는다.

불확실 OCR은 확인 전 번역하지 않는다. 직접 입력/확인한 글자만 번역한다. 알려진 표현은 저장 사전 우선, 일반 번역의 ko UI는 en으로 대체하고 나머지는 선택 언어다.

### 10.3 네트워크와 지도

| 연동 | 데이터/계약 | 제한·오류 |
|---|---|---|
| MyMemory | 확인한 한국어+목표언어, 사진 없음 | UTF-8 500바이트·20초·429/한도/5xx/오염JSON/빈값 구분 |
| HTTPS nearby proxy | `/api/nearby?lat&lng&query&category` → places | 15초·미설정/권한/연결/결과없음 구분 |
| Map capabilities | `/api/map-services` → tmap 준비여부 | 실패 시 TMAP 준비 안내, 다른 지도 유지 |
| TMAP | 서버 `/maps/tmap`, 검증된 검색/목적지 | 설정 있을 때만, 길안내는 자동차 |

반경20km·유효 좌표·직선거리순·최대15개로 검증한다. 위치는 단발 전경만 사용하고 저장/로그에 남기지 않는다. 운영 HTTPS URL이 필요하며 localhost나 Node 서버를 APK에 포함한다고 가정하지 않는다. 미설정 상태는 직접 지도 검색 대안을 제공하고 연결 완료로 표시하지 않는다.

번역 캐시는 `(text,targetLanguage,providerVersion)`로 분리하여 메모리 최대100개·성공만 저장한다. 오류는 사용자 재시도 경로를 제공한다. CancellationException을 삼키지 않고 일반 오류는 core의 typed error로 변환한다. raw SDK/HTTP 예외를 UI에 노출하지 않는다.

지도 목적지는 구조화하고 허용 서비스 URI/HTTPS로 인코딩한다. 외부 응답을 실행 URI로 그대로 쓰지 않는다. 카카오/Google/네이버 연결과 앱 미설치/실행 실패 웹 대안을 제공하며 복귀 화면을 유지한다.

### 10.4 음성

manifest 음원을 먼저 재생하고 없거나 실패하면 한국어 TextToSpeech, 불가하면 안내한다. TTS 초기화·한국어 설치/사용 가능 여부·오프라인 지원을 검사한다. 다른 언어 음성을 강제 대체하지 않는다. 카드 이동·화면 이탈·백그라운드·전화/포커스 상실 시 재생을 중지/해제한다. 녹음/마이크 권한은 없다.

## 11. 권한·내보내기·개인정보

시스템 카메라 위임 방식에는 앱 내부 카메라 API를 사용하지 않으므로 CAMERA 권한을 기본 선언하지 않는다. 카메라 앱 부재·출력 URI 실패·촬영 취소를 처리한다. CameraX 등 내장 카메라 도입 시 별도 권한 ADR이 필요하다.

사진 선택은 시스템 Photo Picker, 지원 불가 환경/형식은 문서 선택 대안을 사용한다. 전체 미디어 권한을 요구하지 않는다. 선택기 기술 근거: [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker).

위치는 주변 검색 버튼에서 요청하고 정확/대략/거부/영구거부/위치 꺼짐을 구분한다. 영구거부는 설정 안내와 직접 검색을 제공한다. 마이크·연락처·백그라운드 위치·광범위 파일 권한은 선언하지 않는다.

HTML 복습 내보내기는 네이티브 앱이 **독립 문서**를 생성하는 기능으로, 앱 자체 WebView 구현이 아니다. 번들 템플릿/독립 JS에 사진·한국어·선택 언어 뜻/설명/팁·읽는 법·비교·출처를 안전 삽입한다. JSON의 `<`·script 종료 문자 등을 이스케이프한다. 사용자 사진/메모/후기/음원은 넣지 않는다.

범위는 전체/현재 기본 종류/마지막 REVIEW_AGAIN이다. 시스템 문서 생성으로 저장 위치를 고르고 취소·공간부족·부분쓰기 오류를 구분한다. 완성 전 성공 안내 금지. 실패 문서는 권한 범위 내 정리한다. 파일 기록은 앱과 동기화하지 않는다. 실행 가능한 브라우저에서 비행기 모드로 검수한다.

DB·사진 백업 제외, 로그의 사진/위치/글자/키 제거, 실제 전송 필드와 안내 문구 일치를 릴리스 검사한다. 앱 데이터 삭제 시 기록 소실 안내를 제공한다. 사진 업로드·공개 후기·추적 SDK는 추가하지 않는다.

## 12. TDD 절차와 테스트 계층

### 12.1 구현 의무: Red → Green → Refactor

1. 요구/TC ID와 기대 동작을 정하고 실패 테스트를 먼저 작성·실행한다. 컴파일 오류 단계를 지나 실제 기대 불일치 Red를 확인한다.
2. fake를 통해 최소 구현으로 Green을 만든다. 실제 SDK보다 규칙을 먼저 완성한다.
3. 중복/이름/경계를 Refactor하고 관련 묶음을 다시 통과시킨다.
4. 어댑터 계약·실환경 통합·UI 검사를 추가한다. fake만 통과한 기능을 완료하지 않는다.
5. 버그는 재현 테스트 실패를 먼저 확인한 뒤 수정한다. assertion 삭제·무조건 skip/retry로 통과시키지 않는다.
6. PR에 요구 ID·Red 확인·Green 결과·실기기/외부 의존 검증 범위를 기록한다.

| 계층 | 환경/도구 | 검증 |
|---|---|---|
| Core unit | JVM JUnit·고정 Clock·seed Random·fake | 큐·일정·정답·migration 불변 조건 |
| 속성 기반 | 생성한 유효 행동열, 실패 seed 기록 | 중복없음·커서/답변 일치·Undo 대칭·증가한 콘텐츠 |
| ViewModel | kotlinx-coroutines-test·Flow 검사 | loading/error/retry·취소·지연응답·중복입력 |
| Port contract | 공통 시나리오를 fake/운영에 각각 적용 | commit·관찰·삭제·오류 계약 일치 |
| DB/파일 | Android emulator/device·실제 Room/파일 | 원자성·동시성·migration·종료 복구 |
| HTTP | 모의 서버·고정 JSON | 상태코드·지연·취소·오염응답·전송필드 |
| Compose UI | instrumentation·semantic tag | 클릭/스크롤/back·상태·입력·접근성 |
| 실기기/SDK | API별 emulator + 실기기 | 카메라·OCR·TTS·권한·지도·저메모리 |
| 화면 검수 | 6언어·작은화면·큰글꼴 | HTML 의도·중앙정렬·가림/잘림 |

DAO mock만으로 DB 원자성/migration을 검증하지 않는다. 근거: [Room 테스트 안내](https://developer.android.com/training/data-storage/room/testing-db). core의 로컬 단위 테스트는 외부 의존을 교체하고 Android 없이 실행한다. 근거: [Android 로컬 단위 테스트](https://developer.android.com/training/testing/local-tests).

Activity 재생성과 실제 프로세스 종료/재실행은 별도 검사다. 기기 테스트에서 저장 완료 전·후 종료를 각각 주입한다. 기록 결과뿐 아니라 관찰 스트림에 부분 저장 상태가 노출되지 않는지도 확인한다. 성능은 목표 기기에서 시작 시간·프레임 지연·사진 반복 처리 메모리·OCR 지연의 p50/p95를 측정하고, 측정 전 임의 수치 달성을 주장하지 않는다.

### 12.2 TDD 예시 (향후 구현할 테스트의 설계용 API)

```kotlin
@Test
fun `저장 실패 재시도는 판단을 한번만 적용한다`() = runTest {
    val fixture = learningFixture(clock = fixedClock, store = faultStore)
    val command = fixture.rateCommand(Rating.KNOWN)
    faultStore.failNextCommit()
    assertIs<RateResult.StorageFailure>(fixture.rate(command))
    assertEquals(0, fixture.snapshot().currentProgressCount())
    assertIs<RateResult.Applied>(fixture.rate(command))
    assertIs<RateResult.AlreadyApplied>(fixture.rate(command))
    assertEquals(1, fixture.snapshot().currentProgressCount())
    assertEquals(1, fixture.snapshot().session.cursor)
}
```

‘commit 성공 후 응답 유실’도 같은 ID로 재시도해 한 번만 적용되는지 검사한다. 위 코드는 아직 빌드/실행된 Android 테스트가 아니다.

## 13. 상세 테스트 명세

U=core 단위, V=ViewModel, C=계약/통합, I=Android UI·실기기. 각 행은 하나 이상의 독립 테스트이며 입력 변형은 parameterized case로 검사한다. TC ID를 실패 보고·PR·요구 추적에 사용한다.

### 13.1 콘텐츠·언어 (CT)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-CT-01 | 최종 catalog | 100 unique ID/표현·분류23/20/22/15/20·브랜드16 | U |
| TC-CT-02 | 파일누락·해시불일치·좌표음수/초과 | 번들 검증 실패·배포 차단 | U/C |
| TC-CT-03 | 100개 × 6언어 | 의미/설명/팁 누락 없음·한국어 불변 | U |
| TC-CT-04 | 읽는법/음원 manifest | 읽는법100·음원68 유효·32개 대체 경로 | U/C |
| TC-CT-05 | ko/en/ja/zh 지역/미지원 기기언어 | 초기 locale·영어 fallback 정확 | U/V |
| TC-CT-06 | 학습/퀴즈 중 6언어 순환 | 카드/문제/답변/개인원문 보존·표시만 변경 | V/I |
| TC-CT-07 | 긴 번역·fallback 키·특수문자 | 안전한 텍스트·줄바꿈·기능 유지 | U/I |
| TC-CT-08 | 한국 자정 전후·기기/UTC시간대 차이 | 오늘의 간판7개 순환·한국 날짜에만 변경 | U |
| TC-CT-09 | 실제/생성 사진·라이선스 | 유형 구분·유효 출처/라이선스·생성prompt 보존 | U/I |
| TC-CT-10 | 101번째 fixture 추가 | 런타임 수/진도/큐가 동적으로101 반영 | U/V |

### 13.2 학습·복습·동시성 (LR)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-LR-01 | due/unseen/later 혼합·due==now | 순서/동률 안정·중복 없음 | U |
| TC-LR-02 | 전체·5종류·브랜드 시작 | 해당 전체 ID만 포함·10장 제한 없음 | U/V |
| TC-LR-03 | 모두 future·빈 scope | practice/시작불가·정상 빈 상태 | U/V |
| TC-LR-04 | REVIEW_AGAIN | streak0·next+600초·count+1 | U |
| TC-LR-05 | KNOWN 연속1/2/3/4/5회 | 1/3/7/14/14일 | U |
| TC-LR-06 | 뜻 스크롤 전 판단 | 한번의 버튼/swipe로 저장·reveal 조건 없음 | V/I |
| TC-LR-07 | 빠른두클릭·버튼/swipe 동시 | 한카드 판단1회·다음카드 잔여명령 미적용 | V/C/I |
| TC-LR-08 | 저장전실패·재시도·취소 | 실패 시 커서/기록 불변·성공1회 | U/C |
| TC-LR-09 | commit성공·응답유실·동일op 재요청 | AlreadyApplied·중복count 없음 | C |
| TC-LR-10 | 동일op 다른payload·stale revision | InvalidCommand/Conflict·기록불변 | C |
| TC-LR-11 | 신규/기존progress 판단 뒤Undo | 행없음/이전값 정확복원·Undo소진 | U/C |
| TC-LR-12 | 마지막판단 완료 뒤Undo | Result에서 이전카드 Active | U/I |
| TC-LR-13 | 사진오류·skip·모든사진오류 | 오답/count없음·excluded/결과 안내 | U/V |
| TC-LR-14 | 회전·종료·백그라운드·commit직후종료 | DB 기준 카드/답변 복원·재생중지 | C/I |
| TC-LR-15 | 표준/반대배치·세로스크롤·영역선택 | 방향/의미일치·비학습조작 무판단 | V/I |
| TC-LR-16 | 옛10장세션·완료/제외있음 | 완료보존·남은 유효ID만 뒤에 추가 | U/C |
| TC-LR-17 | retired가 커서앞/현재/뒤/전체 | 커서/답변 정리·Undo제거·빈세션해제 | U/C |
| TC-LR-18 | 시계앞/뒤변경·동률·시간대변경 | Instant비교·안정순서·이력불변 | U |
| TC-LR-19 | Undo 후 같은카드 재판단 | 새op 정상반영·옛receipt와 혼동없음 | U/C |
| TC-LR-20 | Reset과 저장/늦은응답 경합 | epoch 뒤 옛명령 거부·개인기록보존 | C/V |

### 13.3 퀴즈 (QZ)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-QZ-01 | 학습0/1/2/9/10/100개 | 0/1차단·나머지min(10,n) | U/V |
| TC-QZ-02 | seed고정·모든 생성문제 | 보기2~4·고유·정답1개·학습pool 안 | U |
| TC-QZ-03 | 같은분류 오답부족 | 다른분류 보충·단어/ID중복없음 | U |
| TC-QZ-04 | 정답/오답·번역변경 | ID판정일치·한국어문장·빈칸공백 | U/I |
| TC-QZ-05 | 중복응답·보기외ID·응답전Next | 상태변경없음 | U/V |
| TC-QZ-06 | 답변후종료·다음전복구·마지막완료 | 응답/정오복원·점수정확 | C/I |
| TC-QZ-07 | 오답1개/복수/0개 | 틀린ID만재출제·0개면재시도숨김 | U/I |
| TC-QZ-08 | 퀴즈전과정 | 학습count/streak/next 불변 | U/C |
| TC-QZ-09 | retired정답/보기·codec오류 | 퀴즈만정리·학습기록보존 | U/C |

### 13.4 사진·OCR·번역 (OC)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-OC-01 | JPG/PNG/WebP/BMP·가짜확장자·decode실패 | 실제내용검증·지원입력만처리 | C/I |
| TC-OC-02 | 12MB/24MP 경계±1·과대한헤더 | 경계적용·OOM회피·오류안내 | U/C |
| TC-OC-03 | EXIF회전4방향·letterbox·확대crop | 원본좌표/crop·등록매칭정확 | U/C |
| TC-OC-04 | 등록100영역·경계선택·다른이미지버전 | 올바른등록만확정·OCR성공위장없음 | U/C |
| TC-OC-05 | 안녕·세로성신여대입구·복수줄·혼합 | 코퍼스대조·후보/누락·읽는순서수정 | C/I |
| TC-OC-06 | 무문자·반사·흐림·미등록표현 | 강제치환없음·불확실/직접입력 | U/C/I |
| TC-OC-07 | OCR120초/영역60초·사용자취소 | loading종료·재시도·늦은결과차단 | V/C |
| TC-OC-08 | A인식중 B선택·A응답지연 | B에 A결과미적용 | V |
| TC-OC-09 | 불확실·후보선택·직접수정 | 확인전번역차단·확인후현재글자사용 | U/V/I |
| TC-OC-10 | UTF-8 0/499/500/501바이트·이모지 | 빈값/초과차단·바이트기준 | U |
| TC-OC-11 | 번역200/429/5xx/빈값/오염JSON/timeout | 오류구분·사진전송없음 | C |
| TC-OC-12 | 번역중 언어/글자/crop변경·이탈 | 옛응답무시·언어별캐시 | V/C |
| TC-OC-13 | 같은글자/다른언어·오류재요청 | 성공만캐시·오류재시도가능 | U/C |
| TC-OC-14 | 촬영자동저장·선택사진저장 | 촬영만자동·선택은명시·저장오류별도 | V/I |
| TC-OC-15 | 이름1/80/81·공백·OCR갱신경합 | 한도검증·사용자이름보존 | U/C |
| TC-OC-16 | 파일이동/READY전후종료 | PREPARING복구·파일/행일관 | C/I |
| TC-OC-17 | 삭제취소·삭제중종료·파일없음 | 다른사진보존·재시도/정리일관 | C/I |
| TC-OC-18 | 공간부족·URI권한상실·재실행 | 거짓성공없음·보관사진재열기 | C/I |

### 13.5 여행 기능·음성·내보내기 (TR)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-TR-01 | 같은장면 여러표현 하트 | 장소1개·토글/방문전환유지 | U/C/I |
| TC-TR-02 | 후기4/5/500/501자·평점0/1/5/6 | 경계검증·예시/개인구분 | U/I |
| TC-TR-03 | 메모0/2000/2001·저장실패·언어변경 | 빈저장삭제·초안/원문보존 | U/V/I |
| TC-TR-04 | 학습초기화·재시작 | 학습/퀴즈/배치초기화·수첩/사진/언어유지 | C/I |
| TC-TR-05 | 정확/대략위치·거부/영구거부/꺼짐/timeout | 단발요청·오류/직접검색 | V/I |
| TC-TR-06 | nearby0/15/16·범위초과·NaN·429/503 | 검증/정렬/제한·미설정대안 | U/C |
| TC-TR-07 | 지도미설치·실행실패·특수문자목적지 | 인코딩·웹대안·화면복귀 | U/I |
| TC-TR-08 | TMAP설정유무·도보/교통/차량 | 준비된자동차만길안내·오표시없음 | U/I |
| TC-TR-09 | 내장68·미보유32·깨진음원·TTS없음 | 음원→한국어TTS→안내 | C/I |
| TC-TR-10 | 카드이동·전화·백그라운드·포커스상실 | 중지/해제·이중재생없음 | C/I |
| TC-TR-11 | 팩전체/분류/복습0·N | 범위/수량/번역/비교/출처정확 | U/C |
| TC-TR-12 | 내보내기취소·공간부족·부분쓰기실패 | 거짓성공없음·재시도 | C/I |
| TC-TR-13 | HTML파일비행기모드·스크립트문자 | 독립복습·안전삽입·개인기록/음원없음 | C/I |
| TC-TR-14 | 식당/비식당·6언어·TTS불가 | 적절한노출·회화/응답·오류안내 | U/I |

### 13.6 Android·구조·품질 (AN)

| ID | 입력/상황 | 기대 결과 | 레벨 |
|---|---|---|---|
| TC-AN-01 | 320/360/390/430dp·기본/큰글꼴·6언어 | 가로넘침/뜻잘림/하단가림없음 | I |
| TC-AN-02 | 제스처/3버튼·노치·키보드·회전 | inset·입력접근·상태보존 | I |
| TC-AN-03 | TalkBack·모션감소·색각차이 | label/진도/정오접근·장식제외·대체버튼 | I |
| TC-AN-04 | back: dialog/확대/상세/학습/최상위 | 우선순위·저장·복귀정확 | I |
| TC-AN-05 | 촬영취소·카메라없음·선택기대안 | 불필요권한없음·기존사진보존 | I |
| TC-AN-06 | 깨진snapshot·migration실패 | 파괴적초기화없음·원본보호 | C/I |
| TC-AN-07 | 지원이전schema 각각upgrade | 기록/필드보존·이전재적용안전 | C |
| TC-AN-08 | manifest·백업·로그·APK검사 | 키/개인사진/위치로그·불필요권한없음 | C/I |
| TC-AN-09 | core의존·UI import·test의존 | SDK유입/어댑터직접참조/순환차단 | 정적/U |
| TC-AN-10 | fake/Room 동일commit계약 | 중복/conflict/실패/observe일치 | C |
| TC-AN-11 | 저메모리·큰사진/인식취소반복 | 리소스해제·응답성·미처리예외없음 | I |
| TC-AN-12 | 네트워크차단 후재실행 | 기본100/퀴즈/기록/음원유지·온라인기능안내 | C/I |

총 83개 TC ID를 정의했다. 경계값·언어·지원 API·기기 조합을 펼친 실제 실행 사례 수는 이보다 많다. 테스트가 현재 실행·통과했다는 의미는 아니다.

## 14. 요구사항 추적

다음 TC 접두어는 `TC-`를 생략한 표기다.

| PRD 요구 | 책임 | 주요 TC |
|---|---|---|
| FR-01~04 | Home/StartOrResume/Queue | CT-01, LR-01~03, AN-04 |
| FR-05~11 | Learning/Rate/Undo/commit | LR-04~20, AN-12 |
| FR-12~16 | Catalog/Lesson/RegisteredText/Audio | CT-02~09, OC-03~06, TR-09/10 |
| FR-17~19 | QuizPolicy/QuizStore/UI | QZ-01~09 |
| FR-20~26 | Capture/OCR/Translation/PhotoStore | OC-01~18, AN-05 |
| FR-27~30 | Notebook/Guide | TR-01~04/14 |
| FR-31~33 | Location/Nearby/MapLauncher | TR-05~08 |
| FR-34 | Settings/Localized model | CT-03/05~07, OC-12/13 |
| FR-35~37 | Bundle/Export | TR-11~13, AN-12 |
| FR-38 | Reset/epoch/Settings | LR-20, TR-04 |
| AND-01/02/10 | Compose/inset/back/semantics | AN-01~04 |
| AND-03/04/05/08 | Activity 계약/Location/Map | TR-05~08, AN-05/08 |
| AND-06/07/11 | audio/transaction/OCR | LR-07~20, OC-05~18, TR-09/10, AN-11 |
| AND-09/12 | Export/environment/release | TR-11~13, AN-08/12 |
| NFR-01~08 | 전계층의 보존/접근성/성능/보안 | LR-08~20, OC-07~18, AN-01~12 |

기능 변경 시 요구/설계/TC를 함께 수정한다. 코드 검토자는 누락된 연결과 검증 범위를 확인한다.

## 15. CI와 완료 게이트

| 시점 | 필수 검사 |
|---|---|
| 매 변경 | 포맷/정적분석·의존경계·catalog·core/ViewModel/HTTP 계약 |
| PR | 위 검사 + Android debug빌드·Room migration/원자성·핵심Compose·lint |
| 릴리스 후보 | API26·중간·최신지원버전 조합, 실기기최소2종의 권한/촬영/OCR/TTS/지도/오프라인/종료복원 |

핵심 정책·명령 처리 분기 커버리지90% 이상을 초기 게이트로 둔다. 수치만 맞추지 않고 일정 경계·중복/충돌·Undo·저장 실패 변이 검사를 추가한다. 전역100%를 위해 구현을 그대로 따라 쓰는 테스트를 만들지 않는다.

필수검사 전부 성공, 미해결 crash/데이터유실/오답판정/중복판단 결함0건을 요구한다. 불안정 테스트는 seed·원인·담당을 기록해 해결하고 retry/skip으로 숨기지 않는다. 실제 API 연결과 모의 응답 검사, PC 검증과 Android 실기기 검증을 별도 보고한다.

향후 Gradle 실행 경로는 `:core:test`, `:app:testDebugUnitTest`, `:adapters:connectedDebugAndroidTest`, `:app:connectedDebugAndroidTest`, `lint`, catalog/architecture 검사로 구성한다. 정확한 태스크 이름은 플러그인 구성 후 확정한다. 현재 저장소에 해당 태스크가 존재한다는 뜻은 아니다.

기존 JS 검사는 큐·간격·퀴즈 fixture와 콘텐츠 비교 기준으로 재사용한다. CSS px를 Android dp로 그대로 강제하지 않고 화면 의미·배치·조작 가능성을 검수한다. PRD AC-01~11과 TC 실행 결과를 연결한 인수 보고서를 남긴다.

## 16. TDD 기반 구현 순서

| 단계 | 먼저 작성할 검사 | 구현 | 인수 조건 |
|---|---|---|---|
| 1. 골격/콘텐츠 | CT-01~04, AN-09 | 모듈/DI/포트/최종catalog 추출 | core독립·100개·키없음 |
| 2. 규칙 | LR-01~20, QZ단위 | 큐/일정/판단/Undo/퀴즈·fake | 경계/중복/실패통과 |
| 3. 저장 | AN-07/10, LR-08~20 | Room/receipt/epoch/migration | 실제DB동시성·종료복구 |
| 4. 기본화면 | AN-01~04, CT-05~07 | 홈/학습/결과/퀴즈/언어/설정 | HTML경험·전체학습·반대배치 |
| 5. 기록/음성 | TR-01~04/09/10/14 | 수첩/후기/메모/회화/오디오 | 초기화범위·원문·재생수명 |
| 6. 촬영 | OC-01~18, AN-05/11 | 사진/좌표/OCR/수정/번역/보관 | 코퍼스보고·파일일관성 |
| 7. 외부연결/파일 | TR-05~08/11~13 | 위치/지도/proxy/HTML저장 | 미설정/미설치/실패대안 |
| 8. 출시검증 | 전체AC·AN-06~12 | 접근성/migration/성능/권한/배포 | 필수게이트·실기기근거 |

한 기능의 core → fake → adapter → UI를 얇게 완성한다. 모든 화면을 먼저 만들고 테스트를 마지막에 몰지 않는다.

## 17. 외부 입력과 변경 관리

설계서 작성에 필요한 추가 답변은 없다. 다음은 실제 통합·배포 시 확정할 외부 값이다.

| 항목 | 기본 처리 | 확정 시점 |
|---|---|---|
| 운영proxy 주소·제공자계정/키 | 미설정상태·직접검색·fake개발 | 실제주변검색 통합 전 |
| 패키지명·서명·배포계정 | 임시namespace·키저장소밖 | 프로젝트/배포준비 |
| 대상 실기기 | min26부터 검사·기기확보 | 촬영/OCR 인수 전 |
| 추가32 효은음원 | 한국어기기TTS대체 | 제작결정 시 |
| OCR임계값/엔진최종승인 | 코퍼스측정·실패보고 | OCR인수 전 |
| 클라우드/브라우저기록이전 | 이번범위제외 | 별도PRD변경 시 |

기술 변경 ADR에는 이유·대안·영향 포트·이전·회귀 검사를 기록한다. OCR 교체는 OcrPort 어댑터/코퍼스 계약에서 다루고 학습·퀴즈 규칙은 유지한다. 지도 제공자도 동일한 방식으로 교체한다.

## 18. 구현 준수 체크리스트

- [ ] core에 Android/SDK/Room/HTTP 의존없음·UI의 어댑터 직접 접근없음·순환없음.
- [ ] 외부의존·시간·난수·dispatcher 생성자 주입, 테스트에서 교체 가능.
- [ ] 변경마다 Red → Green → Refactor, 버그는 재현 테스트부터.
- [ ] Rate/Undo/Reset 원자성·중복안전·파괴적migration 금지.
- [ ] 100개·6언어·68음원/32대체·브랜드16 검증.
- [ ] 오래된응답·언어변경·권한거부·강제종료·공간부족 검사.
- [ ] 개인기록/사진/위치/비밀키 처리와 안내문구 일치.
- [ ] HTML의 현재 UI/동작 유지·가상아이폰프레임 제외.
- [ ] Android에서 사진/OCR/TTS/지도/내보내기·오프라인 확인.
- [ ] PRD AC와 TC 결과·미해결 제한을 기록한 뒤 완료 선언.

## 19. 작성 근거와 원본 보존

PRD v1.1과 HTML에 내장된 Learning/SignQuiz/KoniI18n/KoreanOCR/PhotoArchive 및 해당 src 구현을 대조했다. 공식 기술 문서는 각 관련 절에 연결했다. 기술 선택은 본 설계의 결정이며 서비스 제공자의 성능 보증으로 해석하지 않는다.

이번 산출물은 설계서다. 앱 소스·HTML·기존 커밋을 변경하지 않으며 Android 코드 생성·의존성 설치·공개 배포·새 커밋을 포함하지 않는다.

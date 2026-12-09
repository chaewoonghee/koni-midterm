# Android Phase 8 구현·검증 기록

기준일: 2026-10-22. Phase 8, 6개 언어 저장/표시와 한국어 음성 연결.

## 구현

- 언어 설정을 DataStore에 저장하고, 기존 `koni_language` SharedPreferences 값은 최초 실행 시 마이그레이션한다. 언어 저장소를 학습 Room 데이터베이스와 분리해 학습 기록 초기화가 언어 선택을 지우지 않는다. 기기 언어에서 지원 언어를 고르는 기존 fallback을 유지한다.
- 홈의 오늘의 간판, 학습 카드, 퀴즈 해설에 발음 재생 버튼을 연결했다. 학습·퀴즈 중 언어를 바꿔도 현재 간판, 답변, 학습 진도는 유지된다. 오류가 나면 저장 실패 안내를 화면에 표시한다.
- 저장소와 분리된 `PronunciationPort` 및 `PlayPronunciation`을 추가했다. 68개 기존 WAV를 먼저 재생하고, 음원이 없거나 재생할 수 없으면 기기의 오프라인 한국어 TTS를 시도한다. 음성 버튼을 누를 때 마이크 권한은 사용하지 않는다.
- Android 어댑터가 `MediaPlayer`, `TextToSpeech`, 오디오 포커스와 수명주기를 관리한다. 빠른 연속 입력, 취소, 15/20초 제한 시간, 포커스 상실 후 늦게 도착하는 콜백을 세대 번호로 차단한다. TTS 서비스 패키지 조회를 Manifest에 선언했고 WAV는 압축하지 않고 APK에 담는다.
- 발음 버튼은 56dp 파란 원형 영역의 가운데에 놓인다. 사용할 수 있는 오프라인 음성이 없으면 현재 언어로 안내한다. 앱 버전은 `0.8.0-phase8`이다.

## TDD·검증

- 먼저 core 발음 규칙, DataStore 마이그레이션, 오디오 어댑터의 중단/포커스/실제 재생, ViewModel의 빠른 입력 검사를 작성한 뒤 구현했다.
- `verifyPhase8` 통과: Phase 1~8 구조/콘텐츠 검사, Android core 41개, testkit 18개, app JVM 27개, APK 빌드와 lint를 확인했다. 총 JVM 검사는 86개다.
- 실기기 Galaxy SM-G973N / Android 11에서 adapters 14개와 app UI 19개가 모두 통과했다. 총 33개 기기 검사를 포함해 전체 119개 JVM/기기 테스트를 확인했다.
- 기기에서 기존 68개 WAV의 디코딩을 확인하고 WAV 한 개를 실제 재생했다. `RECORD_AUDIO`가 거부된 상태에서도 재생 검사가 통과했다. 재생 중단 뒤 재시작, 파일 오류, 오디오 포커스 상실, 언어 저장/재실행, 학습 카드의 6개 언어 전환과 진도 보존을 검사했다.
- 연결한 갤럭시에는 오프라인 한국어 TTS 음성이 없어 TTS 결과가 `UNAVAILABLE`이었다. 앱은 예외 없이 기기 설정에서 오프라인 한국어 음성을 확인하라는 안내를 표시하도록 연결했다. 이 기기에서 32개 음원 미등록 표현의 실제 TTS 음성이 재생되었다고 주장하지 않는다.
- 실제 기기 화면을 [학습 카드 음성 버튼 캡처](../test-results/phase8-pronunciation.png)에서 확인했다. 화면에는 약국 사진과 발음 버튼이 카드 내용과 함께 보이고, 버튼이 단어/발음 오른쪽 중앙에 배치됐다.
- Android lint는 오류 없이 통과했고 경고 6개가 남아 있다(불필요한 v26 리소스 qualifier, 사용되지 않는 문자열 4개, adaptive launcher icon monochrome 항목). 원격 GitHub Actions 실행은 이 로컬 검증에 포함하지 않았다.

검증 명령:

```powershell
.\gradlew.bat verifyPhase8
.\gradlew.bat :adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest
```

실제 실행은 JDK 17, 잠금된 Gradle 의존성과 SHA-256 검증을 사용했다.

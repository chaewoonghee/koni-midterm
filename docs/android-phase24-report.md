# Android Phase 24 인수 검증 기록

**일자:** 2026-10-23

**상태:** 자동·실기기 검증 완료. 정식 배포 서명 및 이전 버전 데이터 업그레이드 검증은 차단/미실행.

## 변경 사항

- Android 후보 버전을 `versionCode 24`, `versionName 0.24.0-phase24`로 올렸다. 앱 메타데이터 어댑터 테스트도 이 버전을 확인한다.
- `verifyPhase24`를 추가해 이전 단계 전체 검증, release APK 빌드, debug/release lint, Galaxy instrumentation을 묶었다.
- 앱과 adapters의 Gradle 의존성 잠금 파일에 실제 `releaseUnitTest` lint 모델이 요구하는 선택 의존성 구성을 기록했다. 버전이나 dependency verification 체크섬은 바꾸지 않았다.
- 설치·시연·서명 준비 안내를 [android-phase24-handoff.md](android-phase24-handoff.md)에 기록했다.

## 재현 및 수정 확인

- 최초 `verifyPhase24`는 앱 테스트와 APK 빌드까지 진행한 뒤, `:adapters:generateReleaseUnitTestLintModel`이 release unit-test 구성의 ML Kit/AndroidX 전이 의존성이 잠금 상태에 없다고 실패했다.
- `:adapters:dependencies --configuration releaseUnitTestCompileClasspath --write-locks --offline`로 Gradle이 이미 사용 중인 버전만 잠갔다. 재실행에서 adapters lint 모델은 통과했으나, 동일 원인이 `:app:releaseUnitTestRuntimeClasspath`에서 재현됐다.
- 해당 앱 구성도 `:app:dependencies --configuration releaseUnitTestRuntimeClasspath --write-locks --offline`로 잠근 뒤 `verifyPhase24 --offline --no-daemon`을 재실행했고 전체 성공했다. 체크섬 검증을 끄거나 메타데이터를 우회하지 않았다.

## 검증 결과

- 실행 명령: `android` 디렉터리에서 `gradlew.bat verifyPhase24 --offline --no-daemon` (JDK 17).
- 결과: **BUILD SUCCESSFUL**, 275 actionable tasks (15 executed, 260 up-to-date).
- 카탈로그 100개, 6개 언어·출처·읽기·퀴즈·OCR 자료 검증 통과; learning reference 14/14; architecture 15/15; 전체 프로젝트 JVM·lint·debug/release assemble 통과.
- Galaxy SM-G973N / Android 11: adapters instrumentation **34/34**, app UI/integration instrumentation **30/30** 통과.
- 연결 기기에서 `adb install -r` 성공. 기기 앱은 이 설치 명령 전에 이미 `versionCode=24`, `versionName=0.24.0-phase24`였으며, 이는 instrumentation이 테스트 APK를 설치한 결과다. 따라서 이 별도 명령은 동일 버전 재설치이고, 이전 versionCode에서의 업그레이드/데이터 승계 테스트로 간주하지 않는다. 강제 종료 후 실행했고 프로세스 PID가 확인됐으며, 최근 logcat에서 `FATAL EXCEPTION`/`AndroidRuntime` 치명 오류는 발견되지 않았다.
- release APK badging: `com.koni.app`, versionCode 24, `0.24.0-phase24`, minSdk 26, targetSdk 36.
- 권한 점검: 앱 선언 권한은 인터넷, 대략적/정밀 위치 및 번들 라이브러리의 network state다. Camera와 이미지/외부저장소 접근 권한은 선언되지 않았다. 매니페스트는 `allowBackup=false`, `fullBackupContent=false`, `usesCleartextTraffic=false`다. TTS 서비스는 intent query로만 조회한다.
- debug APK는 Android Debug 인증서로 서명됨을 확인했다. release `app-release-unsigned.apk`에서 `apksigner verify`가 `DOES NOT VERIFY / Missing META-INF/MANIFEST.MF`를 반환해 unsigned 상태를 확인했다.

## APK 산출물

빌드 출력은 저장소의 무시 대상 `android/app/build/outputs/apk/` 아래에 있다.

| 파일 | 크기 | SHA-256 | 사용 범위 |
|---|---:|---|---|
| `debug/app-debug.apk` | 96,253,445 bytes | `85F0DD0C8E7BF06D28675794A478FFCE61A2FCB4A943674781F62BF209A19EA3` | 로컬 테스트·시연 설치용, Android Debug 서명 |
| `release/app-release-unsigned.apk` | 91,477,193 bytes | `9853F0786B1DEC0812360ED779EB41777BC5929A886A82A7F2891D2051F68035` | 빌드 후보 검토용, 미서명·설치/스토어 제출 불가 |

## 미완료 게이트

- release signingConfig, keystore, 키 비밀값, 최종 배포 applicationId가 제공되지 않아 정식 서명 APK, 인증서 지문 비교, 서명 APK의 업데이트 설치를 검증할 수 없다. 비밀 키를 만들거나 저장소에 추가하지 않았다.
- instrumentation 실행이 기기에 후보 버전을 설치했기 때문에, 이전 versionCode에서 시작하는 데이터 보존 업데이트와 사용자의 실제 기록 승계는 미검증이다.
- 외부 지도/번역 서비스 실키·운영 endpoint, 자연 촬영 OCR 코퍼스, 다른 Android 버전·제조사 기기 검증은 별도 운영 환경에서 진행해야 한다. 이 결과는 확인하지 않은 서비스를 통과로 표시하지 않는다.

Phase 24의 코드·자동 테스트·현재 연결된 Galaxy 검사 기준은 완료했다. 공개 배포 준비는 소유자가 패키지명과 서명 수단을 확정한 뒤 별도의 서명·업그레이드 검증이 필요하다.

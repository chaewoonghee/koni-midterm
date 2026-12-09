# koni Android 후보 빌드·시연 안내

기준 후보: `0.24.0-phase24`, applicationId `com.koni.app`, minSdk 26 / targetSdk 36. 이 문서에서 말하는 후보는 기능 인수 후보이며 Android 서명이 된 배포본이라는 뜻이 아니다.

## 빌드

프로젝트의 `android` 폴더에서 JDK 17을 사용해 실행한다.

```powershell
.\gradlew.bat verifyPhase24 --offline --no-daemon
```

생성 파일:

- `android/app/build/outputs/apk/debug/app-debug.apk`: 로컬 Android debug key로 서명. 개발·기기 테스트에 사용한다.
- `android/app/build/outputs/apk/release/app-release-unsigned.apk`: 최적화 release 후보지만 서명되지 않았다. 이 파일은 기기 배포나 스토어 업로드용이 아니다.

## Galaxy 설치·업데이트

USB 디버깅을 허용한 상태에서 저장소 루트의 PowerShell에서 실행한다.

```powershell
& '.local-tools/android-sdk/platform-tools/adb.exe' devices -l
& '.local-tools/android-sdk/platform-tools/adb.exe' install -r 'android/app/build/outputs/apk/debug/app-debug.apk'
```

`-r`은 같은 서명 인증서의 기존 앱을 업데이트하고 앱 데이터를 보존한다. 설치 오류가 나더라도 데이터가 필요한 휴대폰에서 `adb uninstall` 또는 앱 데이터 삭제를 하지 않는다. 설치 후 앱 목록에서 koni를 열고, 설정에서 현재 앱 버전과 학습 기록을 확인한다.

## 발표 시연 흐름

1. 처음 실행에서 언어를 선택하고 온보딩을 완료한다.
2. 홈이나 학습에서 전체 간판을 선택해 진행률이 100개 전체를 기준으로 잡히는지 보여준다.
3. 한국어 간판·읽는 법·뜻·여행 팁·발음 버튼을 확인하고 자기평가한다. 마지막에 학습 결과를 보여준다.
4. 학습한 표현이 2개 이상일 때 빈칸 퀴즈를 열고 정답/오답 피드백과 결과를 시연한다.
5. 사진 읽기 화면의 사진 선택/OCR, 여행 수첩, 6개 표시 언어 중 필요한 흐름을 선택해 보여준다.

외부 번역·주변 검색 서버가 준비되지 않은 시연 환경에서는 직접 지도 검색 대안과 번들 콘텐츠를 사용한다. 사진 속 실제 상점 위치, 자연 촬영물 OCR의 완전한 정확도, 현재 영업 여부를 보장하는 기능으로 소개하지 않는다.

## 배포 서명 준비

현재 저장소에는 release signingConfig, keystore, 최종 applicationId가 없다. 출시 전 소유자가 실제 조직/배포용 applicationId를 확정하고, 전용 서명 keystore를 저장소 바깥의 관리된 비밀 저장소와 별도 암호화 백업 위치에 보관해야 한다. 비밀번호와 파일 경로는 CI secret 또는 로컬 비밀 환경변수로만 공급하고 저장소에 커밋하지 않는다. 그 후 서명된 release APK의 인증서 지문, 업데이트/복구 절차와 배포 대상 테스트를 별도로 승인·검증한다.

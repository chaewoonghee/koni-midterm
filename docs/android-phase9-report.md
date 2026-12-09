# Android Phase 9 구현·검증 기록

기준일: 2026-10-22. 촬영·사진 선택과 사진 입력 준비.

## 구현

- `PhotoId`, `ImageRef`, `ImagePreparationPort`, `PreparePhotoInput`을 순수 Kotlin core에 추가했다. 파일 ID는 `IdSource`에서 생성자 주입하며, 입력 포트와 시간·코루틴 컨텍스트도 composition root에서 연결한다.
- `AndroidImagePreparation`은 content URI의 바이트 시그니처(JPEG/PNG/WEBP)를 확인해 확장자 위장을 거른다. 12MB 초과, 24MP 초과, 빈 크기, 미지원 형식을 이미지 디코딩 전에 거부한다. 기기 OEM에 따라 BitmapFactory의 MIME 보고가 비어 있을 수 있어 시그니처를 컨테이너 형식의 근거로 사용하고, 양수 해상도와 실제 샘플 디코딩을 추가 확인한다.
- 메모리 사용을 제한하기 위해 디코딩 결과를 4MP 이하, 긴 변 최대 2560px로 샘플링한다. EXIF 회전·반전을 픽셀에 적용하고, 투명 PNG는 흰 바탕에 합성해 JPEG 미리보기로 만든다.
- `adapters` 모듈의 비공개 FileProvider를 통해 시스템 카메라에 임시 URI를 제공한다. Photo Picker 계약은 플랫폼에서 지원하지 않을 때 문서 선택 경로를 사용한다. 카메라 권한이나 전체 저장소 권한은 요청하지 않는다.
- 사진 읽기 탭을 여섯 언어로 연결했다. 기존 미리보기가 있는 동안 새 입력을 준비하고, 새 사진이 준비된 뒤에만 기존 파일을 교체한다. 선택 취소·잘못된 파일·실패 시 기존 미리보기는 유지한다. 화면 회전/프로세스 재생성 후 캐시 파일이 남아 있으면 복원하고, 만료되어 사라진 경우 다시 선택하도록 안내한다.
- 사진은 앱 비공개 cache에 임시 보관하며 48시간 지난 파일은 다음 앱 시작 때 정리한다. 현재 Phase에서는 사진 보관함 영구 저장, OCR, 글자 영역 선택을 완료했다고 안내하지 않는다. 저장/자동 보관은 Phase 13, OCR과 영역 기능은 후속 Phase 범위다.

## TDD·검증

- core의 6개 사진 정책 테스트에서 허용 경계, 12MB/24MP 초과, 지원 형식, 잘못된 출처, 준비 파일 소멸, 취소 전파를 확인했다. 앱 ViewModel의 4개 테스트에서 교체 순서, 실패/취소 뒤 기존 사진 유지, 취소한 카메라 임시 파일 정리, 재생성 복원을 확인했다.
- `verifyPhase9` 엄격 검증 통과: 구조 검사 15개, 카탈로그 검사 4개, 기존 기준 참조 14개, core 47개·testkit 18개·app 31개 JVM 테스트, 앱 APK, Android lint, 두 기기 테스트 APK가 성공했다. JVM 테스트 총 96개.
- 실기기 Galaxy SM-G973N / Android 11에서 adapters 17개와 앱 UI 20개가 모두 통과했다. 기기 테스트 총 37개, JVM·기기 검사 합계 133개.
- 기기 사진 검사에서 실제 JPEG 바이트, 12MB 이하 입력 준비, JPEG 확장자를 붙인 텍스트 거부, EXIF 90도 회전, 내부 미리보기의 해상도와 삭제를 확인했다. 앱 UI 테스트는 카메라/사진 선택 버튼, 임시 보관 안내와 넓은 저장소/카메라 권한 미요청을 확인했다.
- Android lint는 오류 0개, 경고 6개다. 기존의 v26 리소스 qualifier, 사용하지 않는 문자열 4개, adaptive launcher icon의 monochrome 항목 경고가 남아 있다.
- 실기기 테스트는 FileProvider가 발급한 실제 URI로 파일을 작성·처리하는 adapter 검증과 사진 읽기 화면 검증을 포함하지만, Samsung 카메라 앱과 Photo Picker를 화면에서 직접 열어 촬영하고 선택 완료까지 수동 수행한 것은 아니다. 실제 기기·앱 조합별 외부 화면 동작은 해당 기기에서 한 번 더 확인할 여지가 있다. 원격 GitHub Actions 결과는 로컬 검증과 구분한다.

검증 명령:

```powershell
.\gradlew.bat verifyPhase9
.\gradlew.bat :adapters:connectedDebugAndroidTest :app:connectedDebugAndroidTest
```

실행 환경은 JDK 17과 잠금된 Gradle 의존성 및 SHA-256 의존성 검증이다. 상세 테스트 결과는 `android/**/build/reports/` 및 `android/**/build/outputs/androidTest-results/connected/`에 있다.

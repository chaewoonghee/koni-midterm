# 공개 후기 연결

## 구현 범위

- 학습 카드에서는 `expression:<sign ID>`별로 사용 경험·학습 팁을 공유합니다. 실제 매장이 없어도 사용할 수 있습니다.
- 주변 장소 검색 결과에서는 `place:kakao:<장소 ID>`별로 방문 후기를 공유합니다. 이름이 같은 다른 지점과 분리됩니다.
- 익명 작성자 이름, 본문, 별점, 언어, 작성 시각만 공개합니다. 기기 내부의 기존 후기와 메모는 자동으로 보내지 않습니다.
- 같은 작성자는 같은 대상에 후기 하나를 등록·수정할 수 있습니다. 삭제는 작성 기기만 가능합니다.
- 계정 로그인 대신 앱 설치 시 생성하는 비밀 토큰으로 관리합니다. 앱 삭제·데이터 초기화 시 기존 공개 후기에 대한 수정·삭제 권한을 복구할 수 없습니다. 정식 계정·로그인·계정 복구는 이 구현에 포함되지 않습니다.
- 다른 사람의 후기 신고와 관리자 숨김 API를 제공합니다. 운영자가 신고를 확인해야 합니다.
- 공개 후기는 원문을 표시합니다. 자동 번역은 하지 않습니다.
- 현재 Android 후기 화면은 공개 후기와 나의 메모로 구성됩니다. 기기에 저장하는 개인 후기 입력·수정·삭제 영역은 제거했으며, 이전 개인 후기 데이터는 보존합니다.

## 현재 배포 상태

2026-10-26 Sites에 후기 전용 서버와 Cloudflare D1 영구 데이터베이스를 배포했습니다. 기존 연결 계정을 사용했으므로 별도 클라우드 회원가입은 하지 않았습니다.

- 서버 주소: https://koni-community-reviews.garden-boot-9725.chatgpt.site
- 상태 확인: https://koni-community-reviews.garden-boot-9725.chatgpt.site/api/community/health
- Site ID: `appgprj_6adf2a5143488191886b4890aa9e0552`
- 서버 소스: `community-cloud/` (독립 Git 저장소)
- 배포 버전: 1 / 소스 커밋 `2c55077305d4e965f849756a081de9b294d5788e`
- 앱 연결: `android/gradle.properties`의 `communityApiBaseUrl`에 주소를 저장해 이후 빌드에도 유지합니다.
- 운영 관리자 비밀 값은 Sites의 비밀 환경 변수에만 저장했습니다. APK·소스·보고서에 넣지 않습니다.

실제 HTTPS 서버에서 두 익명 작성자로 등록, 조회, 수정 반영, 타인 글 삭제 차단을 확인했고 확인용 글은 모두 삭제했습니다. 독립된 실제 휴대폰 두 대로 하는 검수는 아직 진행하지 않았습니다.

관리자는 Sites 배포 도구에서 프로젝트를 조회하고, `community-cloud/`에서 수정한 서버를 같은 Site ID로 배포합니다. D1의 적용된 마이그레이션은 수정하지 않고 새 마이그레이션을 추가합니다. 운영 데이터는 로컬 Node.js의 SQLite 파일과 별개입니다.

아래 Node.js/Docker 절차는 자체 호스팅 대안입니다. 현재 운영 서버는 이 방식이 아닌 Sites/D1을 사용합니다.

## 서버 실행

Node.js 24 LTS와 디스크가 유지되는 실행 환경이 필요합니다. 외부 서비스 의존 패키지는 없습니다.

```powershell
$env:HOST='127.0.0.1'
$env:PORT='4173'
$env:COMMUNITY_DB_PATH='C:\koni-data\community.sqlite'
node server.mjs
```

개발 중에는 API 테스트 전용 임시 DB를 사용합니다. 운영 DB 파일을 테스트에 사용하지 마세요.

클라우드에는 `Dockerfile.community`로 컨테이너를 만들고 `/data`에 영구 디스크를 연결합니다. 프록시에서 HTTPS를 제공하고 외부 주소를 할당합니다. 데이터가 사라지는 임시 컨테이너 디스크만으로 운영하지 마세요. 서버를 여러 개 실행할 때는 동일 SQLite 파일을 네트워크 파일시스템으로 공유하지 말고, 별도 데이터베이스로 전환해야 합니다.

서버의 `COMMUNITY_ADMIN_TOKEN`에는 충분히 긴 별도 비밀 값을 설정하세요. 앱·소스·APK에 넣지 않습니다. `/data`는 운영자만 접근하도록 관리하고 SQLite의 일관된 백업 기능으로 주기적으로 백업합니다.

상태 확인: `GET https://서버주소/api/community/health`가 `{"status":"ok"}`를 반환해야 합니다.

## 앱 연결

서버 주소가 정해지면 다음 옵션으로 APK를 다시 빌드합니다.

```powershell
.\android\gradlew.bat -p android :app:assembleDebug -PcommunityApiBaseUrl=https://서버주소 --offline --console=plain
```

연결 주소는 서버 루트이며 `/api/community`는 앱에서 붙입니다. Android는 HTTPS만 허용하며 비밀 서버 키는 필요하지 않습니다. 연결된 새 APK를 각 기기에 설치합니다.

두 휴대폰에서 같은 표현을 열어 A에서 공개 등록 → B에서 새로고침으로 표시되는지 확인합니다. B가 A의 후기를 수정·삭제할 수 없는지, A의 수정·삭제가 B에 반영되는지, 개인 메모가 전송되지 않는지도 확인합니다. 서로 다른 실제 지점에는 후기가 섞이지 않아야 합니다.

## API

- `GET /api/community/reviews?kind=expression&subject=pull-door`: 공개 목록, 본인 후기, 다음 페이지 커서. 페이지당 20개.
- `PUT /api/community/reviews`: `{subject:{kind,id,title,address},text,rating,language}`로 등록·수정. 본문 5~500자, 별점 1~5.
- `DELETE /api/community/reviews/:id`: 본인 후기 삭제.
- `POST /api/community/reviews/:id/report`: `{reason:"spam"|"abuse"|"other"}`로 신고. 중복 신고는 한 건으로 저장.
- `GET /api/community/moderation`: 관리자 신고 목록.
- `DELETE /api/community/moderation/:id`: 관리자 숨김. 숨김 처분은 일반 작성자가 재등록으로 해제할 수 없습니다.

앱의 설치 비밀 값은 `Authorization: Bearer ...`로 보냅니다. 서버는 해시만 저장합니다. 관리자 API에는 별도 관리자 토큰을 사용합니다. 토큰을 URL이나 로그에 기록하지 마세요.

## 검증

```powershell
node --test tests/community.test.mjs
```

독립 작성자 간 공유, 본인 권한, 표현과 지점 구분, 재시작 후 보존, 페이지 이동, 비밀 값·개인 메모 비공개, 신고와 관리자 숨김을 검사합니다.

2026-10-26 구현 검증 결과: 공개 후기와 기존 주변검색 서버 검사 10개, 앱 단위 검사 58개, core 검사 87개 통과. 앱 빌드와 모듈 경계 검사도 통과했습니다. 기존 초기화 검사에 남아 있던 최초 실행·버튼 배치 복원 기대는 현재 요구사항인 설정 보존에 맞게 수정했습니다. Android 기기는 연결되지 않아 실기기 화면·실제 인터넷 공유 검수는 진행하지 못했습니다.

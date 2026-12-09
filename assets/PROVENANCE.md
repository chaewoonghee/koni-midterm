# Prototype image provenance

Created on 2026-10-07 with the built-in `image_gen` tool. These are synthetic Korean street scenes, not documentary photos of actual businesses. Korean lettering was visually checked for the prototype. Production requires independently reviewed photographic content and recorded rights, as described in PRD-SRS.md.

## restaurant.png

Photorealistic natural editorial travel photograph, portrait 3:4 composition, straight-on close view of a charming small Korean neighborhood restaurant facade at late afternoon. Cream plaster, warm terracotta brick, brushed metal door, cozy amber interior, tiny potted plant. The dominant shop fascia in upper quarter has ONLY clear large Korean text '분식'. On the glass door center a large white paper sign with exact crisp Korean text '포장 가능'. A smaller red door sign lower right reads exactly '영업 중'. All three Korean signs must be legible and correctly spelled, face camera, uncluttered. No other text, no English, no people, no watermarks. Realistic slightly analog travel photography, muted warm tones, tactile details, beautiful but believable South Korea side street. Full facade, all three signs within central 80% of photograph. Prototype educational asset.

## station.png

Photorealistic natural editorial photograph, portrait 3:4, straight-on eye level view inside a clean Korean metro passage. Cream tile walls, pale sage structural accents, stainless steel surfaces, natural fluorescent light. Three clearly separated readable signs: upper central hanging dark navy sign with exact large white Korean '출구' and a right arrow; middle left wall white sign with exact Korean '화장실' plus simple male/female pictograms; middle right wall light gray sign with exact Korean '엘리베이터' plus elevator pictogram. No English and no other lettering, no numbers, no people, no watermarks. All three signs large, unobstructed and within central 80 percent. Elegant quiet documentary travel photography, realistic Korean architecture, enough surrounding context to understand place. Prototype educational asset.

## laundry.png

Photorealistic natural editorial travel photograph, portrait 3:4, straight-on close view of a small Korean neighborhood laundry storefront. Muted mint painted frame, aged cream tiles, pale blue roller shade, warm natural daylight. Large upper horizontal fascia reads exactly '세탁소' in dark teal Korean letters. Left window has large clear Korean lettering '수선'. Center glass door has white paper with exact large Korean text '오늘 휴무'. Right window has small cream sign with exact Korean text '현금 결제'. Four signs distinct, readable, correctly spelled, front facing, within central 80 percent. No other text, no English, no people, no watermark. Tactile documentary street photograph, charming but realistic. Prototype educational asset.

## 2026-10-12: 실제 여행 간판 사진 추가

현재 활성 시안은 실제 사진 5장(새 표현 12개)과 초기 AI 사진 3장(기존 표현 10개)을 구분해 사용합니다. 실제 사진의 기록은 real-photos.json이 기준입니다. Commons API에서 LicenseShortName·Artist·descriptionurl을 확인하고 공식 제공 축소본을 다운로드했습니다. 실제 이미지의 글자·내용은 생성하거나 수정하지 않았습니다. 화면 확대·표시 영역 자르기를 적용합니다. 사진에는 각 원본의 CC BY-SA 4.0, CC BY 2.0 또는 CC0 조건을 적용하며, 앱 코드 전체의 라이선스를 바꾸는 의미는 아닙니다. CC BY-SA 사진을 별도로 가공해 배포할 때도 동일 라이선스 조건을 유지해야 합니다. 촬영자와 라이선스 링크는 앱의 사진 출처 화면에서 제공합니다.
# 자연스러운 간판 예시 9장 교체

세탁소·약국·휴게소·은행·흡연구역·영업 중·환전·품절·당기세요의 학습 사진을 OpenAI ImageGen 내장 도구로 각각 생성했습니다. 실제 매장 촬영 사진이 아닙니다. 정확한 단어, 자연광, 사용감 있는 표면, 주변 맥락이 보이는 휴대폰 거리 사진 느낌을 요청했습니다. 전체 최종 프롬프트와 표시 영역은 `generated-signs.json`에 기록했습니다.

앱용 최종 파일은 `assets/generated/natural-*.jpg`입니다. 생성 결과를 JPEG 품질 92로 인코딩했으며 글자나 장면을 덧그리거나 합성하지 않았습니다. 원본 PNG는 Codex의 generated_images 출력에 남겨두었습니다. 기존 실제 사진은 다른 학습 카드에서 계속 사용하며 기존 출처와 라이선스 표기를 유지합니다. 새 카드에는 AI 생성 예시를 표시합니다.
# 휴게소 실제 사진 교체

휴게소 카드는 기존 AI 생성 예시 대신 Wikimedia의 `File:Cheongwon Service Area.jpg` 실제 사진을 사용합니다. 사진 간판에는 청주휴게소로 쓰여 있으며 S099001이 2017년 7월 9일 촬영했습니다. CC BY-SA 4.0, 원본 출처 https://commons.wikimedia.org/wiki/File:Cheongwon_Service_Area.jpg . 공식 1280px 축소본은 assets/cheongwon-rest-area.jpg에 저장하고 글자·내용을 수정하지 않았습니다. 앱 화면에서 크기와 표시 영역만 조정합니다. 라이선스는 해당 사진에 적용되며 앱 코드 전체의 라이선스를 바꾸지 않습니다. 이전 AI 생성 파일은 기록용으로 남아 있지만 활성 휴게소 카드에서는 사용하지 않습니다.

## 2026-10-14: 여행 안내 표현 사진 17장 추가

입구, 환승, 타는 곳, 내리는 곳, 매표소, 막차, 운행 종료, 영업 종료, 브레이크 타임, 선불, 후불, 셀프바, 무인, 출입금지, 관계자 외 출입금지, 외부 음식 반입금지, 신발을 벗고 들어오세요 사진을 내장 OpenAI ImageGen 도구로 각각 생성했습니다. 실제 장소를 촬영한 사진이 아닌 학습용 생성 예시이며 앱에서도 이를 표시합니다. 종이 안내문·역 안내판·계산대·셀프바 등 일상적인 재질과 사용 흔적을 요청하고 한글 표기를 시각적으로 확인했습니다.

최종 파일은 `assets/generated/travel-*.jpg`이며 원본 해상도를 유지하고 JPEG 품질 92로 인코딩했습니다. 장면·글자를 합성하거나 덧그리지 않았습니다. 각 사진의 전체 프롬프트, 표시 영역, 영어 뜻과 상황 설명은 `generated-signs.json`에 보관합니다. 각 사진은 한 종류에만 포함되며 전체 간판에서는 모든 종류를 모아 볼 수 있습니다. 원본 PNG는 Codex generated_images 출력에 보존했습니다.

## 오늘 휴무·수선·현금 결제·휴게소 사진 재생성

사용자 요청에 따라 네 표현의 사진을 내장 OpenAI ImageGen 도구로 각각 새로 생성했습니다. 출입문의 종이 안내문, 동네 수선집, 시장 계산대, 고속도로 휴게소 건물 등 사용 상황을 보여주는 학습용 예시입니다. 실제 장소를 촬영한 사진이 아니며 특정 실제 휴게소를 재현했다고 주장하지 않습니다. 이전 청주휴게소 실제 사진은 파일과 원본 출처 기록을 유지하지만 활성 휴게소 카드에서는 새로운 생성 예시를 사용합니다.

최종 파일은 `assets/generated/natural-closed.jpg`, `natural-repairs.jpg`, `natural-cash.jpg`, `natural-rest-area-v2.jpg`입니다. 생성 원본을 JPEG 품질 92로 인코딩했으며 글자를 덧그리거나 장면을 합성하지 않았습니다. 최종 프롬프트와 글자 표시 영역은 `generated-signs.json`에 기록했습니다. 한글 표기 및 학습 카드·확대 이미지·다음 카드 표시를 확인합니다.

## 실제 유명 브랜드 사진 4장

Wikimedia Commons imageinfo API에서 원본 출처·촬영자·라이선스를 확인해 실제 브랜드 사진을 사용합니다. 올리브영은 `File:OliveYoung store.png`, Pkccccj, CC BY-SA 4.0이며 PNG를 원래 해상도에서 JPEG 품질 92로 인코딩했습니다. 다이소는 `File:Daiso Myeongdong, Seoul.jpg`, Izzatfikry99, CC BY 4.0의 공식 960px 축소본입니다. CU는 `File:CU Namdaemun-ro-5ga branch 20181122 072838.jpg`, GS25는 `File:GS25 Gwangun-town branch 20181126 135418.jpg`이며 둘 모두 LERK, CC BY-SA 4.0의 공식 1280px 축소본입니다. 사진 내용이나 로고·글자는 생성 또는 합성하지 않았습니다. JPEG 인코딩 외에 화면에서 크기와 표시 영역만 조정합니다. 각 사진은 기록된 라이선스 조건을 유지합니다.

최종 파일은 `assets/brand-*.jpg`이며 전체 출처·라이선스 링크·콘텐츠 설명의 공식 참고 자료는 `real-photos.json`에 기록했습니다. 브랜드는 식별·읽기 학습을 위한 예시이며 앱과의 제휴·후원을 의미하지 않습니다. 상품·가격·재고·영업시간은 현재 정보로 단정하지 않습니다. 오프라인 파일에도 사진 출처를 유지합니다.

## 정면 구도의 브랜드 3곳 추가

유니클로는 Wikimedia `File:Lotte World Mall Uniqlo 2016.jpg`의 공식 1280px 축소본, Wikipedia user -Wpcpey, CC BY 4.0입니다. 정면 매장 출입구 위 UNIQLO 로고를 표시하며 요청된 저작자 표기를 카드·출처·오프라인 파일에서 유지합니다.

무지는 Wikimedia `File:Muji store in the Canberra Centre April 2021.jpg`의 공식 1280px 축소본을 사용합니다. 원본 메타데이터의 촬영자·라이선스는 `real-photos.json`에 기록했습니다. 한국 매장 후보는 내부 사진 위주였고 정면 간판 조건에 맞는 호주 캔버라 매장을 선택했습니다. 한국 매장이라고 주장하지 않으며 카드의 상황 설명과 출처에 해외 매장 예시임을 명시합니다.

메가커피는 공식 인테리어 페이지 `https://www.mega-mgccoffee.com/startup/interior/`의 외관 사진 `https://img.79plus.co.kr/megahp/common/img/interior02_3_250822.jpg`를 사용합니다. 정면 사진의 실제 간판을 그대로 표시합니다. 저작자는 메가MGC커피 공식 사이트로 표시하며 공개 CC 라이선스나 별도의 재배포 이용허락을 확보했다고 주장하지 않습니다. 현 단계의 로컬 학습 시안에 사용하는 공식 참고 자료이며, 공개 서비스 배포 전에는 이 사진의 이용허락 확인 또는 허락된 촬영본으로 교체가 필요합니다.

사진의 로고·글자·구도를 AI로 생성하거나 변형하지 않았습니다. 원본 출처·촬영자·권리 표시는 각 사진별로 다르며 모두 자유 재배포 사진이라고 일반화하지 않습니다.

## 다이소 정면 사진 교체와 브랜드 10곳 확장

다이소는 `File:Daiso Namdaemun-ro No.1 store.JPG`의 Wikimedia 공식 1280px 축소본으로 교체했습니다. 원본문서의 Author 필드는 Own work로 되어 있고 최초 업로드 기록은 Kirakirameister입니다. 원본 업로더 Kirakirameister와 출처를 표기하고 CC BY-SA 3.0을 적용합니다. 실제 간판·내용을 합성하거나 바꾸지 않았습니다. 최종 파일은 `assets/brand-daiso.jpg`입니다. 이전 명동 고층 건물 사진 대신 한글 다이소와 출입구가 정면에서 보이는 사진입니다.

파리바게뜨는 `File:Paris Baguette in Sokcho.jpg`, Bernard Gagnon, CC0의 Wikimedia 공식 1280px 축소본을 사용합니다. 최종 파일은 `assets/brand-parisbaguette.jpg`입니다. 원본 간판과 내용은 수정하지 않았습니다.

스타벅스·이디야커피·컴포즈커피·빽다방·뚜레쥬르·써브웨이·맥도날드·롯데리아·세븐일레븐은 내장 OpenAI ImageGen 도구로 정면 구도의 실사형 학습용 예시를 각각 생성했습니다. 실제 특정 지점의 촬영 사진이 아니며 로고·표기의 정확한 공식 가이드 재현이나 브랜드 후원·제휴를 주장하지 않습니다. 앱과 오프라인 파일에서 AI 생성 예시임을 구분합니다. 자연광, 유리 반사, 보도와 출입구, 일상적 재질을 요청하고 간판 철자를 시각적으로 확인했습니다.

최종 파일은 `assets/generated/brand-*-front.jpg` 9장이며 JPEG 품질 92로 인코딩했습니다. 원본 PNG는 Codex generated_images 출력에 보존합니다. 전체 최종 프롬프트, 표시 영역, 한국어 읽기와 영어 설명은 `assets/generated-signs.json`에 기록했습니다. 브랜드 이미지의 실제/생성 구분과 사진별 권리 표기는 유지합니다.

## 여행 안내 15개 추가 · 2026-10-15

물품보관함: Mobius6, File:Gangneung Station 20220502 013.jpg, CC BY-SA 4.0.
원본·이용조건: https://commons.wikimedia.org/wiki/File:Gangneung_Station_20220502_013.jpg
Wikimedia 공식 1920px 축소본을 `assets/travel-storage-lockers.jpg`로 저장했습니다. 사진 내용·글자를 수정하지 않았으며 앱에서 표시 영역을 지정합니다.

나머지 요청 문구 14개는 정면 실사진의 정확한 문구·구도·재사용 조건을 확보하기 어려워 사용자 허락에 따라 내장 OpenAI ImageGen으로 각각 생성했습니다. 정면 구도, 자연스러운 빛과 재질, 실제 부착물 같은 한글을 요청했으며 실제 장소를 촬영했다고 주장하지 않습니다. 파일은 `assets/generated/travel-*-front.jpg`이며 JPEG 품질 90으로 인코딩했습니다. 전체 최종 프롬프트와 문구별 파일명·좌표는 `assets/generated-signs.json`에 영속 기록합니다. 앱과 오프라인 파일에서 AI 생성 예시를 표시합니다.

## 2026-10-21 — 학습 간판 100개 확장

신규 31개는 실사 3장과 생성 예시 28장이다. 정면 구도와 정확한 한글 표기를 검수했다. 실사 사진에는 새 문구를 합성하지 않았다. 실사 3장의 저작자·원본·라이선스는 assets/real-photos.json에 기록했고, 나머지 개별 생성 프롬프트는 assets/generated-signs.json에 기록했다. 전체 추가 자료와 저장 경로는 assets/expansion-100.json 및 docs/signs-100-expansion.md를 참고한다. 생성 예시는 실제 영업장이나 운영 상태의 증거로 쓰지 않는다.

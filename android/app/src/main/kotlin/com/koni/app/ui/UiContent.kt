package com.koni.app.ui

import com.koni.core.AppLanguage
import com.koni.core.Sign
import com.koni.core.SignCatalog

internal fun generatedPhotoDescription(sign: Sign, language: AppLanguage): String = listOf(
    "간판 읽기 연습을 위해 AI로 만든 예시입니다. 실제 장소를 촬영한 사진이 아닙니다.",
    "An AI-generated example for practising Korean signs, not a photograph of a real location.",
    "看板を読む練習用にAIで作成した例です。実在の場所を撮影した写真ではありません。",
    "这是为练习阅读韩语招牌而制作的 AI 示例，并非真实地点的实拍照片。",
    "這是為練習閱讀韓語招牌而製作的 AI 範例，並非真實地點的實拍相片。",
    "Ảnh minh họa do AI tạo để luyện đọc biển hiệu tiếng Hàn, không phải ảnh chụp địa điểm có thật."
)[language.ordinal]

internal fun journalReviewHeading(catalog: SignCatalog?, language: AppLanguage, saved: Boolean): String =
    catalog?.label(language, if (saved) "review_title_edit" else "review_title_write").orEmpty()

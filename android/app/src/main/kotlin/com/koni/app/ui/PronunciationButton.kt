package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*

private val speaker = ImageVector.Builder("Speaker", 24.dp, 24.dp, 24f, 24f).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 5f); lineTo(12f, 19f); lineTo(7f, 15f); lineTo(3f, 15f); close()
        moveTo(15f, 8f); lineTo(15f, 10f); curveTo(17f, 11f, 17f, 13f, 15f, 14f); lineTo(15f, 16f)
        curveTo(20f, 14f, 20f, 10f, 15f, 8f); close()
        moveTo(18f, 4f); lineTo(18f, 6f); curveTo(23f, 9f, 23f, 15f, 18f, 18f); lineTo(18f, 20f)
        curveTo(25f, 16f, 25f, 8f, 18f, 4f); close()
    }
}.build()

@Composable
internal fun PronunciationButton(audio: PronunciationViewModel?, sign: Sign, catalog: SignCatalog, language: AppLanguage,
    tag: String = "play_pronunciation") {
    if (audio == null) return
    val state by audio.state.collectAsStateWithLifecycle()
    DisposableEffect(audio, sign.id) { onDispose { audio.stop() } }
    val playing = state.signId == sign.id && state.playing
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 180.dp)) {
        FilledTonalIconButton(shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), onClick = { if (playing) audio.stop() else audio.play(sign) }, modifier = Modifier.size(56.dp)
            .testTag(tag).semantics { contentDescription = catalog.label(language, if (playing) "pronounce_stop" else "pronounce") }) {
            Icon(speaker, contentDescription = null, modifier = Modifier.size(24.dp))
        }
        if (state.signId == sign.id && state.error != null) Text(audioText(language,
            if (state.error == SpeechResult.UNAVAILABLE) "unavailable" else "failed"), color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("pronunciation_error"))
    }
}

internal fun audioText(language: AppLanguage, key: String): String = when (key) {
    "device" -> listOf("기기 한국어 음성", "Device Korean voice", "端末の韓国語音声", "设备韩语语音", "裝置韓語語音", "Giọng tiếng Hàn trên thiết bị")
    "unavailable" -> listOf("한국어 음성을 사용할 수 없어요. 기기의 텍스트 음성 변환 설정에서 한국어 오프라인 음성을 확인해 주세요.",
        "Korean speech is unavailable. Check the offline Korean voice in your device’s text-to-speech settings.",
        "韓国語音声を利用できません。端末の読み上げ設定で韓国語のオフライン音声を確認してください。",
        "无法使用韩语语音。请在设备的文字转语音设置中检查离线韩语语音。", "無法使用韓語語音。請在裝置的文字轉語音設定中檢查離線韓語語音。",
        "Không dùng được giọng tiếng Hàn. Hãy kiểm tra giọng tiếng Hàn ngoại tuyến trong phần cài đặt chuyển văn bản thành giọng nói của thiết bị.")
    "failed" -> listOf("음성을 재생하지 못했어요. 다시 눌러 주세요.", "Audio could not be played. Tap again to retry.", "音声を再生できませんでした。もう一度押してください。",
        "无法播放语音，请再次点击。", "無法播放語音，請再次點選。", "Không phát được âm thanh. Hãy nhấn lại để thử.")
    else -> error("Unknown audio copy")
}[language.ordinal]

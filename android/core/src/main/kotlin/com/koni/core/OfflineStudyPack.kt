package com.koni.core

/** A self-contained, non-personal snapshot intended for a standalone HTML file. */
data class OfflineStudyCard(
    val id: String,
    val korean: String,
    val reading: String,
    val meaning: String,
    val context: String,
    val tip: String,
    val phrase: String,
    val imageDataUri: String,
    val credit: String,
    val source: String,
    val license: String,
    val generated: Boolean,
    val region: SignRegion,
    val comparison: String,
    val phraseTranslation: String = "",
)

data class OfflineStudyPack(
    val locale: String,
    val title: String,
    val category: String,
    val generatedOn: String,
    val strings: Map<String, String>,
    val cards: List<OfflineStudyCard>,
)

enum class OfflineStudyScope { ALL, FOOD, SHOPS, TRANSPORT, PLACES, NOTICES, LAST_REVIEW }

sealed interface OfflinePackResult {
    data class Ready(val html: String, val cardCount: Int, val byteCount: Int) : OfflinePackResult
    data object Empty : OfflinePackResult
}

sealed interface OfflineWriteResult {
    data object Saved : OfflineWriteResult
    data object Failed : OfflineWriteResult
}

fun interface OfflineDocumentPort { suspend fun write(uri: String, html: String): OfflineWriteResult }

/** Pure renderer; all values are JSON-escaped and '<' is escaped before embedding in a script element. */
object OfflineStudyHtml {
    fun render(pack: OfflineStudyPack): String {
        require(pack.cards.isNotEmpty())
        // Growing a UTF-16 builder geometrically can retain twice the final payload.
        val capacity = 16_384L + pack.cards.sumOf { c ->
            c.imageDataUri.length.toLong() + 512L + 6L * listOf(c.id, c.korean, c.reading, c.meaning,
                c.context, c.tip, c.phrase, c.credit, c.source, c.license, c.comparison).sumOf { it.length }
        } + 6L * (pack.title.length + pack.category.length + pack.locale.length + pack.generatedOn.length +
            pack.strings.entries.sumOf { it.key.length + it.value.length })
        require(capacity <= 24L * 1024 * 1024) { "Offline pack is too large; select a smaller category" }
        return buildString(capacity.toInt()) {
        append("""<!doctype html><html lang="${attr(pack.locale)}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(pack.title)}</title><style>
*{box-sizing:border-box}body{margin:0;background:#f4f6fb;color:#24272b;font:16px system-ui,-apple-system,sans-serif}main{max-width:480px;margin:auto;padding:20px 16px 36px}header{display:flex;justify-content:space-between;gap:8px;align-items:center}h1{font-size:20px}.badge{background:#e9efff;color:#3456ae;border-radius:20px;padding:7px 10px;font-size:12px}.muted{color:#66717e;font-size:13px}progress{width:100%;height:6px;accent-color:#627ce5}.card{margin-top:14px;background:white;border-radius:22px;overflow:hidden;box-shadow:0 8px 30px #263b4c12;touch-action:pan-y}.picture{height:min(58vh,480px);min-height:280px;background:#e8e7e0;position:relative}.picture img{width:100%;height:100%;object-fit:contain}.copy{padding:18px}.copy h2{font-size:32px;margin:6px 0}.meaning{border-top:1px solid #e5e9f0;margin-top:14px;padding-top:12px}.meaning h3{color:#3456ae;font-size:22px}.tip{background:#f5f7fc;border-radius:14px;padding:12px}.comparison{border:1px solid #d9e2fa;border-radius:14px;padding:12px;margin-top:10px}button{font:inherit;border:0;border-radius:14px;padding:14px;min-height:48px;background:#e9efff;color:#3456ae}button:focus-visible{outline:3px solid #3456ae}.actions{display:flex;gap:10px;margin-top:14px}.actions button{flex:1}.review{background:#fff0da;color:#78552c}.known{background:#dff3ea;color:#20604c}.credit{font-size:11px;line-height:1.6;color:#66717e;margin:14px 0}.result{text-align:center;padding:24px;background:white;border-radius:22px}.notice{font-size:12px;line-height:1.6;color:#66717e}.sr{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0)}
</style></head><body><main id="app"></main><p id="status" class="sr" role="status" aria-live="polite"></p><script type="application/json" id="pack">""")
        append("""{"locale":${q(pack.locale)},"title":${q(pack.title)},"category":${q(pack.category)},"date":${q(pack.generatedOn)},"strings":${obj(pack.strings)},"cards":[""")
        pack.cards.forEachIndexed { index, item ->
            if (index > 0) append(',')
            append(card(item))
        }
        append("]}")
        append("""</script><script>
(()=>{const d=JSON.parse(document.getElementById('pack').textContent),s=d.strings,cards=d.cards,root=document.getElementById('app'),key='koni-offline-v1-'+d.locale+'-'+cards.map(x=>x.id).join('-');document.documentElement.lang=d.locale;let state={i:0,a:[]};try{const v=JSON.parse(localStorage.getItem(key));if(v&&Number.isInteger(v.i)&&v.i>=0&&v.i<=cards.length&&Array.isArray(v.a)&&v.a.length===v.i&&v.a.every((x,i)=>x.id===cards[i].id&&['review','known'].includes(x.r)))state=v}catch{}function save(){try{localStorage.setItem(key,JSON.stringify(state))}catch{}}function render(){const c=cards[state.i];root.innerHTML='<header><h1>'+esc(s.brand)+'</h1><span class="badge">'+esc(s.heading)+'</span></header><p class="muted">'+esc(d.category)+' · '+cards.length+' · '+esc(d.date)+'</p><progress max="'+cards.length+'" value="'+state.i+'" aria-label="'+esc(s.progress)+'"></progress>'+ (c?'<article class="card"><div class="picture"><img alt="" src="'+c.image+'"></div><div class="copy"><span class="muted">'+esc(s.prompt)+' · '+(state.i+1)+'/'+cards.length+'</span><h2 lang="ko">'+esc(c.ko)+'</h2><p>'+esc(s.reading)+' · '+esc(c.reading)+'</p><div class="meaning"><span class="muted">'+esc(s.meaning)+'</span><h3>'+esc(c.meaning)+'</h3><p>'+esc(c.context)+'</p>'+(c.tip?'<section class="tip"><strong>'+esc(s.tip)+'</strong><p>'+esc(c.tip)+'</p>'+(c.phrase?'<p>'+esc(s.say)+' <span lang="ko">“'+esc(c.phrase)+'”</span></p>'+(c.phraseTranslation?'<p>'+esc(c.phraseTranslation)+'</p>':''):'')+'</section>':'')+(c.comparison?'<section class="comparison"><strong>'+esc(s.compare)+'</strong><p>'+esc(c.comparison)+'</p></section>':'')+'</div></div></article><div class="actions"><button class="review" data-a="review">← '+esc(s.review)+'</button><button class="known" data-a="known">'+esc(s.known)+' →</button></div><p class="muted">'+esc(s.swipe)+'</p><p class="credit">'+esc(c.credit)+(c.generated?' · '+esc(s.generated):'')+(c.source?' · <a rel="noopener noreferrer" href="'+esc(c.source)+'">'+esc(s.source)+'</a>':'')+(c.license?' · <a rel="noopener noreferrer" href="'+esc(c.license)+'">'+esc(s.license)+'</a>':'')+'</p>':'<section class="result"><h2>'+esc(s.complete)+'</h2><p>'+esc(s.review)+': '+state.a.filter(x=>x.r==='review').length+' · '+esc(s.known)+': '+state.a.filter(x=>x.r==='known').length+'</p><button data-a="restart">'+esc(s.restart)+'</button></section>')+'<div class="actions"><button data-a="undo" '+(!state.i?'disabled':'')+'>↶ '+esc(s.undo)+'</button></div><p class="notice">'+esc(s.limit)+' '+esc(s.local)+'</p>';root.querySelectorAll('[data-a]').forEach(b=>b.onclick=()=>act(b.dataset.a));const card=root.querySelector('.card');if(card){let x=null;card.ontouchstart=e=>{x=e.touches[0].clientX};card.ontouchend=e=>{if(x!==null&&Math.abs(e.changedTouches[0].clientX-x)>72)act(e.changedTouches[0].clientX>x?'known':'review');x=null}}}function act(a){if(a==='restart'){state={i:0,a:[]}}else if(a==='undo'&&state.i>0){state.i--;state.a.pop()}else if(['review','known'].includes(a)&&state.i<cards.length){state.a.push({id:cards[state.i].id,r:a});state.i++}else return;save();render();document.getElementById('status').textContent=state.i+'/'+cards.length}function esc(v){return String(v).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}render()})();
</script></main></body></html>""")
        }
    }

    private fun card(c: OfflineStudyCard): String {
        require(c.imageDataUri.matches(Regex("data:image/(jpeg|png);base64,[A-Za-z0-9+/=]+")))
        val source = c.source.takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()
        val license = c.license.takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()
        return """{"id":${q(c.id)},"ko":${q(c.korean)},"reading":${q(c.reading)},"meaning":${q(c.meaning)},"context":${q(c.context)},"tip":${q(c.tip)},"phrase":${q(c.phrase)},"phraseTranslation":${q(c.phraseTranslation)},"image":${q(c.imageDataUri)},"credit":${q(c.credit)},"source":${q(source)},"license":${q(license)},"generated":${c.generated},"comparison":${q(c.comparison)}}"""
    }
    private fun obj(v: Map<String, String>) = v.entries.joinToString(",", "{", "}") { q(it.key) + ":" + q(it.value) }
    private fun q(v: String): String = buildString(v.length + 2) {
        append('"')
        for (ch in v) when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '<' -> append("\\u003c")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
        }
        append('"')
    }

    private fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    private fun attr(v: String) = v.replace("\"", "")
}

class BuildOfflineStudyHtml(private val images: BundledImagePort, private val clock: java.time.Clock) {
    suspend operator fun invoke(catalog: SignCatalog, language: AppLanguage, learning: LearningSnapshot,
        scope: OfflineStudyScope): OfflinePackResult {
        val signs = when (scope) {
            OfflineStudyScope.ALL -> catalog.signs
            OfflineStudyScope.FOOD -> catalog.select(SignScope.FOOD)
            OfflineStudyScope.SHOPS -> catalog.select(SignScope.SHOPS)
            OfflineStudyScope.TRANSPORT -> catalog.select(SignScope.TRANSPORT)
            OfflineStudyScope.PLACES -> catalog.select(SignScope.PLACES)
            OfflineStudyScope.NOTICES -> catalog.select(SignScope.NOTICES)
            OfflineStudyScope.LAST_REVIEW -> catalog.signs.filter { learning.progress[it.id]?.last == Rating.REVIEW_AGAIN }
        }
        if (signs.isEmpty()) return OfflinePackResult.Empty
        val scopeName = when (scope) {
            OfflineStudyScope.ALL -> catalog.label(language, "all_signs")
            OfflineStudyScope.FOOD -> catalog.label(language, "food")
            OfflineStudyScope.SHOPS -> catalog.label(language, "shops")
            OfflineStudyScope.TRANSPORT -> catalog.label(language, "transport")
            OfflineStudyScope.PLACES -> catalog.label(language, "places")
            OfflineStudyScope.NOTICES -> catalog.label(language, "notices")
            OfflineStudyScope.LAST_REVIEW -> catalog.label(language, "offline_review")
        }
        val strings = mapOf(
            "brand" to catalog.label(language, "offline_brand_title"),
            "heading" to catalog.label(language, "offline_review"),
            "progress" to catalog.label(language, "offline_review"),
            "prompt" to catalog.label(language, "look_sign"),
            "reading" to catalog.label(language, "read_as"),
            "meaning" to catalog.label(language, "english_meaning"),
            "tip" to catalog.label(language, "travel_tip"),
            "say" to catalog.label(language, "tip_phrase"),
            "compare" to catalog.label(language, "compare"),
            "review" to catalog.label(language, "review_again"),
            "known" to catalog.label(language, "know_it"),
            "swipe" to catalog.label(language, "offline_swipe_hint"),
            "complete" to catalog.label(language, "offline_complete"),
            "restart" to catalog.label(language, "offline_restart"),
            "undo" to catalog.label(language, "offline_undo"),
            "local" to catalog.label(language, "offline_step3"),
            "limit" to catalog.label(language, "offline_limit"),
            "generated" to listOf("AI 생성 학습 예시", "AI-generated learning example", "AI生成の学習例", "AI生成的学习示例", "AI 生成的學習範例", "Ví dụ học tập do AI tạo")[language.ordinal],
            "source" to catalog.label(language, "photo_credits"),
            "license" to listOf("라이선스", "License", "ライセンス", "许可", "授權", "Giấy phép")[language.ordinal],
        )
        val cards = signs.map { sign ->
            val bytes = images.read(sign.imagePath)
            val mime = if (bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte()) "image/jpeg"
                else if (sign.imagePath.lowercase().endsWith(".png")) "image/png" else "image/jpeg"
            val comparison = catalog.comparisons.firstOrNull { sign.id in it.ids }?.ids.orEmpty()
                .filterNot { it == sign.id }.mapNotNull { id -> catalog.signs.firstOrNull { it.id == id } }
                .joinToString(" · ") { "${it.ko} — ${it.localized(language).meaning}" }
            OfflineStudyCard(sign.id, sign.ko, sign.reading, sign.localized(language).meaning,
                sign.localized(language).context, sign.localized(language).tip, sign.phrase,
                "data:$mime;base64," + java.util.Base64.getEncoder().encodeToString(bytes),
                sign.photoCredit, sign.photoSource, sign.photoLicenseUrl, sign.generated, sign.region, comparison,
                phraseTranslation = if (language == AppLanguage.KO) "" else sign.localized(language).phrase)
        }
        val date = java.time.LocalDate.now(clock.withZone(java.time.ZoneId.of("Asia/Seoul"))).toString()
        val html = OfflineStudyHtml.render(OfflineStudyPack(language.code, catalog.label(language, "offline_brand_title"), scopeName, date, strings, cards))
        return OfflinePackResult.Ready(html, cards.size, html.toByteArray(Charsets.UTF_8).size)
    }
}

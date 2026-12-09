package com.koni.core

data class ReviewSubject(val kind: String, val id: String, val title: String, val address: String = "") {
    init { require(kind in setOf("expression", "place") && id.isNotBlank() && title.isNotBlank()) }
}
data class SharedReview(val id: String, val author: String, val text: String, val rating: Int,
    val language: String, val updatedAt: Long, val mine: Boolean)
data class SharedReviewPage(val reviews: List<SharedReview>, val mine: SharedReview?, val cursor: String?)
class CommunityFailure(val code: String) : Exception(code)
interface CommunityReviewsPort {
    val configured: Boolean
    suspend fun list(subject: ReviewSubject, cursor: String? = null): SharedReviewPage
    suspend fun publish(subject: ReviewSubject, text: String, rating: Int, language: AppLanguage): SharedReview
    suspend fun remove(id: String)
    suspend fun report(id: String)
}

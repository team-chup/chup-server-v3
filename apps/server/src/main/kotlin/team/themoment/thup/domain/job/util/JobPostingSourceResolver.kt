package team.themoment.thup.domain.job.util

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import java.net.URI
import java.net.URISyntaxException

/**
 * 공고 등록·수정 요청의 출처(교내/외부) 값을 검증해 저장할 값으로 정리한다.
 * 외부 공고는 플랫폼과 원문 링크가 모두 필요하고, 교내 공고는 두 값을 저장하지 않는다.
 */
object JobPostingSourceResolver {
    const val MAX_URL_LENGTH = 500

    data class ResolvedSource(
        val source: JobPostingSource,
        val sourcePlatform: ExternalPlatform?,
        val externalUrl: String?,
    )

    fun resolve(
        source: JobPostingSource,
        sourcePlatform: ExternalPlatform?,
        externalUrl: String?,
    ): ResolvedSource {
        if (source == JobPostingSource.INTERNAL) {
            return ResolvedSource(source, null, null)
        }

        if (sourcePlatform == null) {
            throw ExpectedException("외부 공고는 출처 플랫폼을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val url = externalUrl?.trim()
        if (url.isNullOrEmpty()) {
            throw ExpectedException("외부 공고는 원문 링크를 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (url.length > MAX_URL_LENGTH || !isHttpUrl(url)) {
            throw ExpectedException("원문 링크는 ${MAX_URL_LENGTH}자 이하의 http(s) 주소여야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return ResolvedSource(source, sourcePlatform, url)
    }

    private fun isHttpUrl(url: String): Boolean =
        try {
            val uri = URI(url)
            (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
                !uri.host.isNullOrBlank()
        } catch (e: URISyntaxException) {
            false
        }
}

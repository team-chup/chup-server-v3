package team.themoment.thup.domain.company.util

import team.themoment.thup.domain.company.entity.CompanyJpaEntity

/**
 * 로고 조회 API 경로를 만든다.
 * 로고는 브라우저에 오래 캐시하므로, 파일이 바뀌면 주소도 바뀌도록 저장 파일명을 v로 붙인다.
 */
object CompanyLogoUrl {
    fun of(company: CompanyJpaEntity): String? =
        company.logoKey?.let { key ->
            val version = key.substringAfterLast('/').substringBefore('.')
            "/api/companies/${company.id}/logo?v=$version"
        }
}

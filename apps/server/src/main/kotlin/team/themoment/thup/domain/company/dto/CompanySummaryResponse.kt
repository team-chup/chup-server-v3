package team.themoment.thup.domain.company.dto

import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.util.CompanyLogoUrl
import team.themoment.thup.domain.job.entity.constant.CompanyType

data class CompanySummaryResponse(
    val id: Long?,
    val name: String,
    val type: CompanyType,
    val logoUrl: String?,
    val recruitingJobCount: Long,
) {
    companion object {
        fun of(
            company: CompanyJpaEntity,
            recruitingJobCount: Long,
        ): CompanySummaryResponse =
            CompanySummaryResponse(
                id = company.id,
                name = company.name,
                type = company.type,
                logoUrl = CompanyLogoUrl.of(company),
                recruitingJobCount = recruitingJobCount,
            )
    }
}

package team.themoment.thup.domain.company.dto

import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.util.CompanyLogoUrl
import team.themoment.thup.domain.job.dto.JobPostingSummaryResponse
import java.time.LocalDate

data class CompanyDetailResponse(
    val id: Long?,
    val name: String,
    val type: CompanyType,
    val introduction: String?,
    val homepageUrl: String?,
    val logoUrl: String?,
    // MOU 협약 기간. MOU 기업이 아니거나 입력하지 않았으면 null
    val mouStart: LocalDate?,
    val mouEnd: LocalDate?,
    val recruitingJobs: List<JobPostingSummaryResponse>,
    // 마감 공고는 최근 일부만 담고, 전체 개수는 closedJobCount로 따로 알려준다
    val closedJobs: List<JobPostingSummaryResponse>,
    val closedJobCount: Long,
) {
    companion object {
        fun of(
            company: CompanyJpaEntity,
            recruitingJobs: List<JobPostingSummaryResponse>,
            closedJobs: List<JobPostingSummaryResponse>,
            closedJobCount: Long,
        ): CompanyDetailResponse =
            CompanyDetailResponse(
                id = company.id,
                name = company.name,
                type = company.type,
                introduction = company.introduction,
                homepageUrl = company.homepageUrl,
                logoUrl = CompanyLogoUrl.of(company),
                mouStart = company.mouStart,
                mouEnd = company.mouEnd,
                recruitingJobs = recruitingJobs,
                closedJobs = closedJobs,
                closedJobCount = closedJobCount,
            )
    }
}

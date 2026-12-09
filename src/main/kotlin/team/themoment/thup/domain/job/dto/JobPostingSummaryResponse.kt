package team.themoment.thup.domain.job.dto

import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import java.time.LocalDate

data class JobPostingSummaryResponse(
    val id: Long?,
    val companyName: String,
    val companyType: CompanyType,
    val source: JobPostingSource,
    val sourcePlatform: ExternalPlatform?,
    val externalUrl: String?,
    val employmentType: EmploymentType,
    val recruitEnd: LocalDate,
    val positions: List<PositionResponse>,
) {
    companion object {
        fun of(
            jobPosting: JobPostingJpaEntity,
            positions: List<JobPositionJpaEntity>,
        ): JobPostingSummaryResponse =
            JobPostingSummaryResponse(
                id = jobPosting.id,
                companyName = jobPosting.companyName,
                companyType = jobPosting.companyType,
                source = jobPosting.source,
                sourcePlatform = jobPosting.sourcePlatform,
                externalUrl = jobPosting.externalUrl,
                employmentType = jobPosting.employmentType,
                recruitEnd = jobPosting.recruitEnd,
                positions = positions.map(PositionResponse::from),
            )
    }
}

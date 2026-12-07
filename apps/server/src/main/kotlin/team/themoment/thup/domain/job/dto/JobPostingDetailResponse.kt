package team.themoment.thup.domain.job.dto

import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.AttachmentJpaEntity
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import java.time.LocalDate
import java.time.LocalDateTime

data class JobPostingDetailResponse(
    val id: Long?,
    val companyName: String,
    val companyType: CompanyType,
    val source: JobPostingSource,
    val sourcePlatform: ExternalPlatform?,
    val externalUrl: String?,
    // 외부 공고 수집일. 교내 공고는 null
    val collectedAt: LocalDate?,
    val description: String,
    val employmentType: EmploymentType,
    val recruitStart: LocalDate,
    val recruitEnd: LocalDate,
    val status: JobPostingStatus,
    val createdAt: LocalDateTime?,
    // 연결된 기업 정보가 없으면 null
    val company: CompanyInfoResponse?,
    val positions: List<PositionResponse>,
    val attachments: List<AttachmentResponse>,
) {
    data class CompanyInfoResponse(
        val id: Long?,
        val introduction: String?,
        val homepageUrl: String?,
    ) {
        companion object {
            fun from(company: CompanyJpaEntity): CompanyInfoResponse =
                CompanyInfoResponse(company.id, company.introduction, company.homepageUrl)
        }
    }

    data class AttachmentResponse(
        val id: Long?,
        val fileName: String,
    ) {
        companion object {
            fun from(attachment: AttachmentJpaEntity): AttachmentResponse = AttachmentResponse(attachment.id, attachment.fileName)
        }
    }

    companion object {
        fun of(
            jobPosting: JobPostingJpaEntity,
            positions: List<JobPositionJpaEntity>,
            attachments: List<AttachmentJpaEntity>,
        ): JobPostingDetailResponse =
            JobPostingDetailResponse(
                id = jobPosting.id,
                companyName = jobPosting.companyName,
                companyType = jobPosting.companyType,
                source = jobPosting.source,
                sourcePlatform = jobPosting.sourcePlatform,
                externalUrl = jobPosting.externalUrl,
                collectedAt = jobPosting.collectedAt,
                description = jobPosting.description,
                employmentType = jobPosting.employmentType,
                recruitStart = jobPosting.recruitStart,
                recruitEnd = jobPosting.recruitEnd,
                status = jobPosting.status,
                createdAt = jobPosting.createdAt,
                company = jobPosting.company?.let(CompanyInfoResponse::from),
                positions = positions.map(PositionResponse::from),
                attachments = attachments.map(AttachmentResponse::from),
            )
    }
}

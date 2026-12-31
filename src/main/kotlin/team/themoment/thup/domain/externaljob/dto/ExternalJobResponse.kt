package team.themoment.thup.domain.externaljob.dto

import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import java.time.LocalDate

data class ExternalJobResponse(
    val id: Long?,
    val platform: ExternalPlatform?,
    val companyName: String,
    // 연결된 기업이 없으면 null
    val companyId: Long?,
    // 직접 등록한 외부 공고는 제목이 없어 null
    val title: String?,
    val externalUrl: String?,
    val recruitEnd: LocalDate,
    val collectedAt: LocalDate?,
    val status: JobPostingStatus,
    val visible: Boolean,
) {
    companion object {
        fun from(jobPosting: JobPostingJpaEntity): ExternalJobResponse =
            ExternalJobResponse(
                id = jobPosting.id,
                platform = jobPosting.sourcePlatform,
                companyName = jobPosting.companyName,
                companyId = jobPosting.company?.id,
                title = jobPosting.title,
                externalUrl = jobPosting.externalUrl,
                recruitEnd = jobPosting.recruitEnd,
                collectedAt = jobPosting.collectedAt,
                status = jobPosting.status,
                visible = jobPosting.visible,
            )
    }
}

data class ExternalJobPageResponse(
    val totalCount: Long,
    val jobs: List<ExternalJobResponse>,
)

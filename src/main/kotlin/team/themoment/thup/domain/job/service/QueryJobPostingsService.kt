package team.themoment.thup.domain.job.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.dto.JobPostingSummaryResponse
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class QueryJobPostingsService(
    private val jobPostingRepository: JobPostingRepository,
    private val jobPositionRepository: JobPositionRepository,
) {
    @Transactional(readOnly = true)
    fun execute(
        q: String?,
        position: String?,
        employmentType: EmploymentType?,
        sort: String?,
        companyTypes: List<CompanyType>?,
        source: JobPostingSource?,
    ): List<JobPostingSummaryResponse> {
        val jobPostings = jobPostingRepository.findAllByStatusAndVisibleTrue(JobPostingStatus.RECRUITING)

        val positionsByJobId =
            jobPositionRepository
                .findAllByJobPostingIdIn(jobPostings.map { it.id!! })
                .groupBy { it.jobPosting.id }

        val keyword = normalize(q)
        val positionFilter = normalize(position)
        // 비어 있으면(전체 선택과 같음) 기업 유형으로 거르지 않는다
        val companyTypeFilter = companyTypes.orEmpty().toSet()

        val filtered =
            jobPostings
                .filter { job -> source == null || job.source == source }
                .filter { job -> companyTypeFilter.isEmpty() || job.companyType in companyTypeFilter }
                .filter { job -> employmentType == null || job.employmentType == employmentType }
                .filter { job ->
                    positionFilter == null ||
                        positionsByJobId[job.id].orEmpty().any { it.name.equals(positionFilter, ignoreCase = true) }
                }.filter { job ->
                    keyword == null ||
                        job.companyName.lowercase().contains(keyword) ||
                        positionsByJobId[job.id].orEmpty().any { it.name.lowercase().contains(keyword) }
                }

        val sorted =
            if (sort.isNullOrBlank()) {
                // 기본 정렬에서는 MOU 기업 공고를 위에 고정한다. sortedBy는 안정 정렬이라 그 외 순서는 유지된다
                filtered.sortedBy { if (it.companyType == CompanyType.MOU) 0 else 1 }
            } else {
                if (!SORT_DEADLINE_ASC.equals(sort, ignoreCase = true)) {
                    throw ExpectedException("지원하지 않는 정렬 옵션입니다. (deadline_asc만 가능)", HttpStatus.BAD_REQUEST)
                }
                // 사용자가 정렬을 고르면 MOU 고정 없이 마감일 순으로만 정렬한다
                filtered.sortedBy { it.recruitEnd }
            }

        return sorted.map { job -> JobPostingSummaryResponse.of(job, positionsByJobId[job.id].orEmpty()) }
    }

    private fun normalize(value: String?): String? = if (value.isNullOrBlank()) null else value.trim().lowercase()

    companion object {
        private const val SORT_DEADLINE_ASC = "deadline_asc"
    }
}

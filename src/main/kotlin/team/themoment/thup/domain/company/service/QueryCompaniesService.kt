package team.themoment.thup.domain.company.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.company.dto.CompanySummaryResponse
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class QueryCompaniesService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
) {
    @Transactional(readOnly = true)
    fun execute(
        q: String?,
        type: CompanyType?,
    ): List<CompanySummaryResponse> {
        val keyword = q?.trim().orEmpty()
        val companies =
            if (type == null) {
                companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc(keyword)
            } else {
                companyRepository.findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(type, keyword)
            }
        if (companies.isEmpty()) {
            return emptyList()
        }

        // 기업마다 공고를 세지 않도록 한 번에 집계한다. 모집중 공고가 없는 기업은 결과에 없다
        val recruitingJobCounts =
            jobPostingRepository
                .countByStatusGroupByCompany(JobPostingStatus.RECRUITING)
                .associate { it.companyId to it.jobCount }
        return companies.map { CompanySummaryResponse.of(it, recruitingJobCounts[it.id] ?: 0) }
    }
}

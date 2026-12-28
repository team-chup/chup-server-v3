package team.themoment.thup.domain.company.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.company.dto.AdminCompanyResponse
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import java.time.Clock
import java.time.LocalDate

@Service
class QueryAdminCompaniesService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun execute(
        q: String?,
        type: CompanyType?,
    ): List<AdminCompanyResponse> {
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

        // 기업마다 공고를 세지 않도록 한 번에 집계한다. 연결된 공고가 없는 기업은 결과에 없다
        val jobCounts = jobPostingRepository.countGroupByCompany().associate { it.companyId to it.jobCount }
        val today = LocalDate.now(clock)
        return companies.map { AdminCompanyResponse.of(it, jobCounts[it.id] ?: 0, today) }
    }
}

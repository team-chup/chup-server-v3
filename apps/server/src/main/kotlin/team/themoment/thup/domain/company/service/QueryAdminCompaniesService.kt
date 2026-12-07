package team.themoment.thup.domain.company.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.repository.CompanyRepository

@Service
class QueryAdminCompaniesService(
    private val companyRepository: CompanyRepository,
) {
    @Transactional(readOnly = true)
    fun execute(q: String?): List<CompanyResponse> {
        val companies =
            if (q.isNullOrBlank()) {
                companyRepository.findAllByOrderByNameAsc()
            } else {
                companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc(q.trim())
            }
        return companies.map(CompanyResponse::from)
    }
}

package team.themoment.thup.domain.company.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.repository.JobPostingRepository

@Service
class MigrateJobPostingCompaniesService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
) {
    /**
     * 기업명만 있고 기업이 연결되지 않은 공고를 기업 데이터로 옮긴다.
     * 이름이 같은 기업이 있으면 그 기업에 연결하고, 없으면 새로 등록해 연결한다.
     * 연결된 공고는 대상에서 빠지므로 여러 번 실행해도 결과가 같다.
     */
    @Transactional
    fun execute(): MigrationResult {
        val createdCompanyNames = mutableListOf<String>()
        // 기업명 유니크 제약이 대소문자를 구분하지 않으므로 같은 기준으로 묶는다
        val postingsByName =
            jobPostingRepository
                .findAllByCompanyIsNull()
                .filter { it.companyName.isNotBlank() }
                .groupBy { it.companyName.trim().lowercase() }

        postingsByName.values.forEach { group ->
            val postings = group.sortedByDescending { it.id }
            val name = postings.first().companyName.trim()
            val company =
                companyRepository.findByName(name)
                    ?: companyRepository
                        .save(CompanyJpaEntity(name = name, type = resolveType(postings)))
                        .also { createdCompanyNames += it.name }
            postings.forEach { it.linkCompany(company) }
        }

        return MigrationResult(
            linkedPostingCount = postingsByName.values.sumOf { it.size },
            createdCompanyNames = createdCompanyNames,
        )
    }

    /**
     * 유형을 고르지 않은 공고는 GENERAL로 저장돼 있어 실제 일반 기업인지 알 수 없으므로 기타로 등록한다.
     * 관리자가 고른 다른 유형이 있으면 공고의 기업 유형이 바뀌지 않도록 가장 최근 공고의 유형을 따른다.
     */
    private fun resolveType(latestFirst: List<JobPostingJpaEntity>): CompanyType =
        latestFirst.map { it.companyType }.firstOrNull { it != CompanyType.GENERAL } ?: CompanyType.ETC

    data class MigrationResult(
        val linkedPostingCount: Int,
        val createdCompanyNames: List<String>,
    )
}

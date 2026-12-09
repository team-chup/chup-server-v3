package team.themoment.thup.domain.company.repository

import org.springframework.data.jpa.repository.JpaRepository
import team.themoment.thup.domain.company.entity.CompanyJpaEntity

interface CompanyRepository : JpaRepository<CompanyJpaEntity, Long> {
    fun findAllByOrderByNameAsc(): List<CompanyJpaEntity>

    fun findAllByNameContainingIgnoreCaseOrderByNameAsc(name: String): List<CompanyJpaEntity>

    fun existsByName(name: String): Boolean

    fun existsByNameAndIdNot(
        name: String,
        id: Long,
    ): Boolean
}

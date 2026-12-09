package team.themoment.thup.domain.company.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType

interface CompanyRepository : JpaRepository<CompanyJpaEntity, Long> {
    fun findAllByOrderByNameAsc(): List<CompanyJpaEntity>

    fun findAllByNameContainingIgnoreCaseOrderByNameAsc(name: String): List<CompanyJpaEntity>

    fun findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(
        type: CompanyType,
        name: String,
    ): List<CompanyJpaEntity>

    fun findByName(name: String): CompanyJpaEntity?

    fun existsByName(name: String): Boolean

    fun existsByNameAndIdNot(
        name: String,
        id: Long,
    ): Boolean

    // 기업 정보 수정과 로고 변경이 겹쳐도 서로의 변경을 이전 값으로 덮어쓰지 않도록 기업 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CompanyJpaEntity c where c.id = :id")
    fun findByIdForUpdate(
        @Param("id") id: Long,
    ): CompanyJpaEntity?
}

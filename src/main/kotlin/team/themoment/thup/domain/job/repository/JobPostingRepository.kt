package team.themoment.thup.domain.job.repository

import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import java.time.LocalDate

interface JobPostingRepository : JpaRepository<JobPostingJpaEntity, Long> {
    fun findAllByStatus(status: JobPostingStatus): List<JobPostingJpaEntity>

    fun findAllByStatusAndRecruitEndBefore(
        status: JobPostingStatus,
        date: LocalDate,
    ): List<JobPostingJpaEntity>

    fun findAllByCompanyNameContainingIgnoreCase(companyName: String): List<JobPostingJpaEntity>

    fun findAllByStatusOrderByRecruitEndAsc(status: JobPostingStatus): List<JobPostingJpaEntity>

    fun findAllByCompanyId(companyId: Long): List<JobPostingJpaEntity>

    fun existsByCompanyId(companyId: Long): Boolean

    fun findAllByCompanyIdAndStatusOrderByRecruitEndAscIdAsc(
        companyId: Long,
        status: JobPostingStatus,
    ): List<JobPostingJpaEntity>

    fun findAllByCompanyIdAndStatusOrderByRecruitEndDescIdDesc(
        companyId: Long,
        status: JobPostingStatus,
        limit: Limit,
    ): List<JobPostingJpaEntity>

    fun countByCompanyIdAndStatus(
        companyId: Long,
        status: JobPostingStatus,
    ): Long

    fun findAllByCompanyIsNull(): List<JobPostingJpaEntity>

    fun findAllByCompanyIsNullAndCompanyName(companyName: String): List<JobPostingJpaEntity>

    fun countByStatus(status: JobPostingStatus): Long

    @Query(
        "select jp.company.id as companyId, count(jp) as jobCount from JobPostingJpaEntity jp " +
            "where jp.status = :status and jp.company is not null group by jp.company.id",
    )
    fun countByStatusGroupByCompany(
        @Param("status") status: JobPostingStatus,
    ): List<CompanyJobCount>

    @Query(
        "select jp.company.id as companyId, count(jp) as jobCount from JobPostingJpaEntity jp " +
            "where jp.company is not null group by jp.company.id",
    )
    fun countGroupByCompany(): List<CompanyJobCount>

    interface CompanyJobCount {
        val companyId: Long
        val jobCount: Long
    }
}

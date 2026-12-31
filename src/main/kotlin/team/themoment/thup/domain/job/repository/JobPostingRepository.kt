package team.themoment.thup.domain.job.repository

import org.springframework.data.domain.Limit
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import java.time.LocalDate
import java.time.LocalDateTime

interface JobPostingRepository : JpaRepository<JobPostingJpaEntity, Long> {
    fun findAllByStatusAndVisibleTrue(status: JobPostingStatus): List<JobPostingJpaEntity>

    fun findAllByStatusAndRecruitEndBefore(
        status: JobPostingStatus,
        date: LocalDate,
    ): List<JobPostingJpaEntity>

    fun findAllByCompanyNameContainingIgnoreCase(companyName: String): List<JobPostingJpaEntity>

    fun findAllByStatusAndVisibleTrueOrderByRecruitEndAsc(status: JobPostingStatus): List<JobPostingJpaEntity>

    fun findAllByCompanyId(companyId: Long): List<JobPostingJpaEntity>

    fun findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndAscIdAsc(
        companyId: Long,
        status: JobPostingStatus,
    ): List<JobPostingJpaEntity>

    fun findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndDescIdDesc(
        companyId: Long,
        status: JobPostingStatus,
        limit: Limit,
    ): List<JobPostingJpaEntity>

    fun countByCompanyIdAndStatusAndVisibleTrue(
        companyId: Long,
        status: JobPostingStatus,
    ): Long

    fun findAllByCompanyIsNull(): List<JobPostingJpaEntity>

    fun findAllByCompanyIsNullAndCompanyName(companyName: String): List<JobPostingJpaEntity>

    fun countByStatus(status: JobPostingStatus): Long

    fun countByStatusAndVisibleTrue(status: JobPostingStatus): Long

    fun findBySourcePlatformAndExternalId(
        sourcePlatform: ExternalPlatform,
        externalId: String,
    ): JobPostingJpaEntity?

    fun findAllBySourcePlatformAndExternalIdIsNull(sourcePlatform: ExternalPlatform): List<JobPostingJpaEntity>

    // MySQL은 오름차순에서 null을 먼저 정렬하므로 아직 확인하지 않은 공고가 맨 앞에 온다
    @Query(
        "select jp.externalId from JobPostingJpaEntity jp " +
            "where jp.sourcePlatform = :platform and jp.externalId is not null and jp.status = :status " +
            "and (jp.lastCheckedAt is null or jp.lastCheckedAt < :checkedBefore) " +
            "order by jp.lastCheckedAt asc, jp.id asc",
    )
    fun findExternalIdsToCheck(
        @Param("platform") platform: ExternalPlatform,
        @Param("status") status: JobPostingStatus,
        @Param("checkedBefore") checkedBefore: LocalDateTime,
        limit: Limit,
    ): List<String>

    @Query(
        value =
            "select jp from JobPostingJpaEntity jp left join fetch jp.company " +
                "where jp.source = team.themoment.thup.domain.job.entity.constant.JobPostingSource.EXTERNAL " +
                "and (:platform is null or jp.sourcePlatform = :platform) " +
                "and (:visible is null or jp.visible = :visible) " +
                "order by jp.collectedAt desc, jp.id desc",
        countQuery =
            "select count(jp) from JobPostingJpaEntity jp " +
                "where jp.source = team.themoment.thup.domain.job.entity.constant.JobPostingSource.EXTERNAL " +
                "and (:platform is null or jp.sourcePlatform = :platform) " +
                "and (:visible is null or jp.visible = :visible)",
    )
    fun searchExternal(
        @Param("platform") platform: ExternalPlatform?,
        @Param("visible") visible: Boolean?,
        pageable: Pageable,
    ): Page<JobPostingJpaEntity>

    @Query(
        "select jp.company.id as companyId, count(jp) as jobCount from JobPostingJpaEntity jp " +
            "where jp.status = :status and jp.visible = true and jp.company is not null group by jp.company.id",
    )
    fun countByStatusGroupByCompany(
        @Param("status") status: JobPostingStatus,
    ): List<CompanyJobCount>

    interface CompanyJobCount {
        val companyId: Long
        val jobCount: Long
    }
}

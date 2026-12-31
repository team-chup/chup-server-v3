package team.themoment.thup.domain.externaljob.repository

import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform

interface ExternalJobCollectionRepository : JpaRepository<ExternalJobCollectionJpaEntity, Long> {
    fun findAllByOrderByIdDesc(limit: Limit): List<ExternalJobCollectionJpaEntity>

    fun findAllByPlatformOrderByIdDesc(
        platform: ExternalPlatform,
        limit: Limit,
    ): List<ExternalJobCollectionJpaEntity>

    fun findFirstByPlatformOrderByIdDesc(platform: ExternalPlatform): ExternalJobCollectionJpaEntity?

    fun findAllByPlatformAndStatus(
        platform: ExternalPlatform,
        status: CollectionStatus,
    ): List<ExternalJobCollectionJpaEntity>
}

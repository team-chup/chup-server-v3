package team.themoment.thup.domain.externaljob.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import team.themoment.thup.domain.externaljob.entity.ExternalJobSettingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform

interface ExternalJobSettingRepository : JpaRepository<ExternalJobSettingJpaEntity, Long> {
    fun findByPlatform(platform: ExternalPlatform): ExternalJobSettingJpaEntity?

    fun findAllByEnabledTrue(): List<ExternalJobSettingJpaEntity>

    // 같은 플랫폼의 수집이 동시에 두 번 시작되지 않도록 설정 행을 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ExternalJobSettingJpaEntity s where s.platform = :platform")
    fun findByPlatformForUpdate(
        @Param("platform") platform: ExternalPlatform,
    ): ExternalJobSettingJpaEntity?
}

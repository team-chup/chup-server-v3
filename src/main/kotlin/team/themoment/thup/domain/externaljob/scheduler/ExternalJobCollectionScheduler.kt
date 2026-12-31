package team.themoment.thup.domain.externaljob.scheduler

import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.externaljob.service.StartExternalJobCollectionService
import java.time.Clock
import java.time.LocalDateTime

/** 플랫폼마다 수집 주기가 달라 짧은 간격으로 돌면서 주기가 지난 플랫폼만 수집한다. */
@Component
class ExternalJobCollectionScheduler(
    private val settingRepository: ExternalJobSettingRepository,
    private val collectionRepository: ExternalJobCollectionRepository,
    private val clients: ExternalJobClients,
    private val startExternalJobCollectionService: StartExternalJobCollectionService,
    private val clock: Clock,
) {
    @Scheduled(cron = "0 */10 * * * *")
    fun collectDuePlatforms() {
        val now = LocalDateTime.now(clock)
        settingRepository
            .findAllByEnabledTrue()
            .filter { clients.findAvailable(it.platform) != null }
            .filter { setting ->
                val lastStartedAt = collectionRepository.findFirstByPlatformOrderByIdDesc(setting.platform)?.startedAt
                lastStartedAt == null || !lastStartedAt.plusHours(setting.intervalHours.toLong()).isAfter(now)
            }.forEach { setting ->
                try {
                    startExternalJobCollectionService.execute(setting.platform, CollectionTrigger.SCHEDULED)
                } catch (e: ExpectedException) {
                    // 확인하는 사이 관리자가 수동으로 실행했거나 설정을 끈 경우
                    log.info("Skipped scheduled external job collection. platform={}, reason={}", setting.platform, e.message)
                }
            }
    }

    companion object {
        private val log = LoggerFactory.getLogger(ExternalJobCollectionScheduler::class.java)
    }
}

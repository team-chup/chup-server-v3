package team.themoment.thup.domain.externaljob.service

import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.dto.ExternalJobCollectionResponse
import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

/** 수집 실행을 기록하고, 커밋된 뒤 [CollectExternalJobsService]가 다른 스레드에서 이어받게 한다. */
@Service
class StartExternalJobCollectionService(
    private val settingRepository: ExternalJobSettingRepository,
    private val collectionRepository: ExternalJobCollectionRepository,
    private val clients: ExternalJobClients,
    private val events: ApplicationEventPublisher,
    private val clock: Clock,
) {
    /** @param requesterId 수집한 공고의 등록자. 자동 실행이면 null이고, 마지막으로 설정을 저장한 관리자를 등록자로 쓴다 */
    @Transactional
    fun execute(
        platform: ExternalPlatform,
        trigger: CollectionTrigger,
        requesterId: Long? = null,
    ): ExternalJobCollectionResponse {
        val setting = settingRepository.findByPlatformForUpdate(platform)
        if (setting == null || !setting.enabled) {
            throw ExpectedException("수집이 꺼져 있는 플랫폼입니다.", HttpStatus.CONFLICT)
        }
        if (clients.findAvailable(platform) == null) {
            throw ExpectedException("연동이 준비되지 않은 플랫폼입니다.", HttpStatus.CONFLICT)
        }

        val now = LocalDateTime.now(clock)
        val running = collectionRepository.findAllByPlatformAndStatus(platform, CollectionStatus.RUNNING)
        if (running.any { it.startedAt.isAfter(now.minus(STALE_AFTER)) }) {
            throw ExpectedException("이미 수집 중인 플랫폼입니다.", HttpStatus.CONFLICT)
        }
        // 수집 중에 서버가 꺼지면 수집 중 상태로 남으므로 오래된 기록은 실패로 정리한다
        running.forEach { it.finish(ExternalJobCollectionJpaEntity.Counts(), "서버가 재시작되어 수집이 중단되었습니다.", now) }

        val collection =
            collectionRepository.save(
                ExternalJobCollectionJpaEntity(platform = platform, trigger = trigger, startedAt = now),
            )
        events.publishEvent(
            ExternalJobCollectionStarted(
                collectionId = requireNotNull(collection.id),
                platform = platform,
                requesterId = requesterId ?: requireNotNull(setting.updatedBy.id),
            ),
        )
        return ExternalJobCollectionResponse.from(collection)
    }

    companion object {
        private val STALE_AFTER: Duration = Duration.ofMinutes(30)
    }
}

data class ExternalJobCollectionStarted(
    val collectionId: Long,
    val platform: ExternalPlatform,
    val requesterId: Long,
)

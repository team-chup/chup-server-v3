package team.themoment.thup.domain.externaljob.service

import org.slf4j.LoggerFactory
import org.springframework.data.domain.Limit
import org.springframework.data.repository.findByIdOrNull
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import org.springframework.transaction.event.TransactionalEventListener
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.externaljob.client.ExternalJob
import team.themoment.thup.domain.externaljob.client.ExternalJobClient
import team.themoment.thup.domain.externaljob.client.ExternalJobClientException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.client.ExternalJobSearchCondition
import team.themoment.thup.domain.externaljob.discord.ExternalJobDiscordNotifier
import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity.Counts
import team.themoment.thup.domain.externaljob.entity.ExternalJobSettingJpaEntity
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.externaljob.util.CompanyNameNormalizer
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPostingRepository
import java.time.Clock
import java.time.LocalDateTime

/**
 * 외부 공고 수집을 실행한다. 외부 호출이 길어질 수 있어 요청과 분리된 스레드에서 돌고,
 * 외부 호출 동안 DB 커넥션을 잡지 않도록 전체를 하나의 트랜잭션으로 묶지 않는다.
 */
@Service
class CollectExternalJobsService(
    private val settingRepository: ExternalJobSettingRepository,
    private val collectionRepository: ExternalJobCollectionRepository,
    private val jobPostingRepository: JobPostingRepository,
    private val companyRepository: CompanyRepository,
    private val saveExternalJobService: SaveExternalJobService,
    private val clients: ExternalJobClients,
    private val notifier: ExternalJobDiscordNotifier,
    private val clock: Clock,
) {
    @Async
    @TransactionalEventListener
    fun execute(event: ExternalJobCollectionStarted) {
        val startedAt = LocalDateTime.now(clock)
        val progress = Progress()
        val errorMessage =
            try {
                collect(event, startedAt, progress)
                null
            } catch (e: ExternalJobClientException) {
                log.warn("Stopped collecting external jobs. platform={}, reason={}", event.platform, e.message)
                e.message
            } catch (e: Exception) {
                log.error("Failed to collect external jobs. platform={}", event.platform, e)
                "수집 중 오류가 발생했습니다."
            }

        val counts = progress.toCounts()
        collectionRepository.findByIdOrNull(event.collectionId)?.let {
            it.finish(counts, errorMessage, LocalDateTime.now(clock))
            collectionRepository.save(it)
        }
        log.info("Finished collecting external jobs. platform={}, counts={}", event.platform, counts)

        if (counts.created > 0 && settingRepository.findByPlatform(event.platform)?.notifyDiscord == true) {
            notifier.notifyCollected(event.platform, counts.created)
        }
    }

    private fun collect(
        event: ExternalJobCollectionStarted,
        startedAt: LocalDateTime,
        progress: Progress,
    ) {
        val platform = event.platform
        val setting = settingRepository.findByPlatform(platform) ?: return
        val client = clients.findAvailable(platform) ?: throw ExternalJobClientException("연동이 준비되지 않은 플랫폼입니다.")
        val companyIdByName = loadCompanyIds()
        // 관리자가 직접 등록한 공고와 같은 공고는 새로 등록하지 않는다. 직접 쓴 내용도 덮어쓰지 않는다
        val manualIds =
            jobPostingRepository
                .findAllBySourcePlatformAndExternalIdIsNull(platform)
                .mapNotNull { it.externalUrl?.let(client::extractExternalId) }
                .toSet()
        val handledIds = mutableSetOf<String>()

        fun save(job: ExternalJob) {
            // 여러 키워드에 함께 걸린 공고는 한 번만 저장한다
            if (!handledIds.add(job.externalId)) return
            progress.run(platform, job.externalId) {
                saveExternalJobService.save(
                    platform = platform,
                    job = job,
                    requesterId = event.requesterId,
                    companyId = companyIdByName[CompanyNameNormalizer.normalize(job.companyName)],
                    registrable = job.externalId !in manualIds && setting.accepts(job),
                )
            }
        }

        // 한 요청에 키워드를 여러 개 넣으면 모두 포함한 공고만 나오므로 키워드마다 따로 검색한다
        val keywords: List<String?> = setting.keywords.ifEmpty { listOf(null) }
        keywords.forEach { keyword ->
            val result =
                client.search(
                    ExternalJobSearchCondition(
                        keyword = keyword,
                        jobCodes = setting.jobCodes,
                        regionCodes = setting.regionCodes,
                        internOnly = setting.intern && !setting.entryLevel,
                    ),
                )
            progress.failed += result.invalidCount
            result.jobs.forEach(::save)
        }

        checkMissingJobs(client, platform, startedAt, progress, ::save)
    }

    /**
     * 이번 검색에 나오지 않은 모집중 공고의 원문을 다시 확인한다.
     * 검색 결과에 없다고 바로 마감하지 않는 이유는 최신순으로 일부 페이지만 읽기 때문이다.
     */
    private fun checkMissingJobs(
        client: ExternalJobClient,
        platform: ExternalPlatform,
        startedAt: LocalDateTime,
        progress: Progress,
        save: (ExternalJob) -> Unit,
    ) {
        jobPostingRepository
            .findExternalIdsToCheck(platform, JobPostingStatus.RECRUITING, startedAt, Limit.of(MAX_CHECKS))
            .forEach { externalId ->
                val job = client.findById(externalId)
                if (job != null) {
                    save(job)
                } else {
                    progress.run(platform, externalId) {
                        saveExternalJobService.close(platform, externalId)
                        SaveExternalJobService.Result.CLOSED
                    }
                }
            }
    }

    /** 법인 표기를 지운 이름이 여러 기업과 겹치면 잘못 연결하지 않도록 제외한다. */
    private fun loadCompanyIds(): Map<String, Long> =
        companyRepository
            .findAll()
            .groupBy { CompanyNameNormalizer.normalize(it.name) }
            .filterValues { it.size == 1 }
            .mapValues { (_, companies) -> companies.single().id!! }

    /** 신입·인턴을 모두 고르지 않으면 경력 조건으로 거르지 않고, 둘 다 고르면 하나에만 해당해도 수집한다. */
    private fun ExternalJobSettingJpaEntity.accepts(job: ExternalJob): Boolean =
        (!entryLevel && !intern) ||
            (entryLevel && job.entryLevel) ||
            (intern && job.employmentType == EmploymentType.INTERN)

    private class Progress {
        var created = 0
        var updated = 0
        var closed = 0
        var failed = 0

        fun run(
            platform: ExternalPlatform,
            externalId: String,
            block: () -> SaveExternalJobService.Result,
        ) {
            try {
                when (block()) {
                    SaveExternalJobService.Result.CREATED -> created++
                    SaveExternalJobService.Result.UPDATED -> updated++
                    SaveExternalJobService.Result.CLOSED -> closed++
                    SaveExternalJobService.Result.SKIPPED -> Unit
                }
            } catch (e: Exception) {
                failed++
                log.warn("Failed to save external job. platform={}, externalId={}", platform, externalId, e)
            }
        }

        fun toCounts() = Counts(created = created, updated = updated, closed = closed, failed = failed)
    }

    companion object {
        // 공고 번호 조회는 한 번에 한 건만 가능해 일일 호출 한도를 넘지 않도록 나눠 확인한다
        private const val MAX_CHECKS = 20
        private val log = LoggerFactory.getLogger(CollectExternalJobsService::class.java)
    }
}

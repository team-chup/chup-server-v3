package team.themoment.thup.domain.externaljob.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.externaljob.scheduler.ExternalJobCollectionScheduler
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.externalJobSetting
import team.themoment.thup.support.withId
import java.time.Clock
import java.time.LocalDateTime

class StartExternalJobCollectionServiceTest :
    DescribeSpec({
        val platform = ExternalPlatform.SARAMIN
        val settingRepository = mockk<ExternalJobSettingRepository>()
        val collectionRepository = mockk<ExternalJobCollectionRepository>()
        val clients = mockk<ExternalJobClients>()
        val events = mockk<ApplicationEventPublisher>()
        val now = LocalDateTime.of(2026, 12, 20, 10, 0)
        val clock = Clock.fixed(now.atZone(AppTimeZone.KST).toInstant(), AppTimeZone.KST)
        val service = StartExternalJobCollectionService(settingRepository, collectionRepository, clients, events, clock)

        fun collection(startedAt: LocalDateTime) =
            ExternalJobCollectionJpaEntity(platform, CollectionTrigger.SCHEDULED, startedAt).withId(1L)

        beforeEach {
            clearAllMocks()
            every { settingRepository.findByPlatformForUpdate(platform) } returns externalJobSetting()
            every { clients.findAvailable(platform) } returns mockk()
            every { collectionRepository.findAllByPlatformAndStatus(platform, CollectionStatus.RUNNING) } returns emptyList()
            every { collectionRepository.save(any()) } answers { firstArg<ExternalJobCollectionJpaEntity>().withId(2L) }
            justRun { events.publishEvent(any<Any>()) }
        }

        describe("수집 시작") {
            it("수동 실행은 실행한 관리자를, 자동 실행은 설정을 저장한 관리자를 등록자로 넘긴다") {
                service.execute(platform, CollectionTrigger.MANUAL, 1L).status shouldBe CollectionStatus.RUNNING
                service.execute(platform, CollectionTrigger.SCHEDULED)

                verify { events.publishEvent(ExternalJobCollectionStarted(2L, platform, 1L)) }
                verify { events.publishEvent(ExternalJobCollectionStarted(2L, platform, 99L)) }
            }

            it("꺼져 있거나, 연동이 없거나, 이미 수집 중이면 409를 던진다") {
                fun shouldConflict() {
                    shouldThrow<ExpectedException> { service.execute(platform, CollectionTrigger.MANUAL, 1L) }
                        .statusCode shouldBe HttpStatus.CONFLICT
                }

                every { settingRepository.findByPlatformForUpdate(platform) } returns externalJobSetting(enabled = false)
                shouldConflict()

                every { settingRepository.findByPlatformForUpdate(platform) } returns externalJobSetting()
                every { clients.findAvailable(platform) } returns null
                shouldConflict()

                every { clients.findAvailable(platform) } returns mockk()
                every { collectionRepository.findAllByPlatformAndStatus(platform, CollectionStatus.RUNNING) } returns
                    listOf(collection(now.minusMinutes(29)))
                shouldConflict()

                verify(exactly = 0) { events.publishEvent(any<Any>()) }
            }

            it("서버가 꺼져 수집 중으로 남은 오래된 이력은 실패로 정리하고 새로 시작한다") {
                val stale = collection(now.minusMinutes(31))
                every { collectionRepository.findAllByPlatformAndStatus(platform, CollectionStatus.RUNNING) } returns listOf(stale)

                service.execute(platform, CollectionTrigger.MANUAL, 1L).id shouldBe 2L

                stale.status shouldBe CollectionStatus.FAILED
            }
        }

        describe("자동 수집") {
            val startService = mockk<StartExternalJobCollectionService>()
            val scheduler = ExternalJobCollectionScheduler(settingRepository, collectionRepository, clients, startService, clock)

            fun startedCount(lastStartedAt: LocalDateTime?): Int {
                clearAllMocks(answers = false)
                every { settingRepository.findAllByEnabledTrue() } returns listOf(externalJobSetting(intervalHours = 6))
                every { collectionRepository.findFirstByPlatformOrderByIdDesc(platform) } returns lastStartedAt?.let(::collection)
                var count = 0
                every { startService.execute(platform, CollectionTrigger.SCHEDULED) } answers {
                    count++
                    mockk()
                }
                scheduler.collectDuePlatforms()
                return count
            }

            it("수집한 적이 없거나 주기가 지난 플랫폼만 수집한다") {
                startedCount(null) shouldBe 1
                startedCount(now.minusHours(6)) shouldBe 1
                startedCount(now.minusHours(6).plusSeconds(1)) shouldBe 0
            }

            it("연동이 없는 플랫폼은 건너뛴다") {
                every { clients.findAvailable(platform) } returns null

                startedCount(null) shouldBe 0
            }
        }
    })

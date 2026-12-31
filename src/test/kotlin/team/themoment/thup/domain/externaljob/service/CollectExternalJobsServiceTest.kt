package team.themoment.thup.domain.externaljob.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.externaljob.client.ExternalJobClient
import team.themoment.thup.domain.externaljob.client.ExternalJobClientException
import team.themoment.thup.domain.externaljob.client.ExternalJobClients
import team.themoment.thup.domain.externaljob.client.ExternalJobSearchCondition
import team.themoment.thup.domain.externaljob.client.ExternalJobSearchResult
import team.themoment.thup.domain.externaljob.discord.ExternalJobDiscordNotifier
import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.externaljob.repository.ExternalJobCollectionRepository
import team.themoment.thup.domain.externaljob.repository.ExternalJobSettingRepository
import team.themoment.thup.domain.externaljob.service.SaveExternalJobService.Result
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company
import team.themoment.thup.support.externalJob
import team.themoment.thup.support.externalJobSetting
import team.themoment.thup.support.jobPosting
import team.themoment.thup.support.withId
import java.time.Clock
import java.time.LocalDateTime
import java.util.Optional

class CollectExternalJobsServiceTest :
    DescribeSpec({
        val platform = ExternalPlatform.SARAMIN
        val settingRepository = mockk<ExternalJobSettingRepository>()
        val collectionRepository = mockk<ExternalJobCollectionRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val companyRepository = mockk<CompanyRepository>()
        val saveService = mockk<SaveExternalJobService>()
        val clients = mockk<ExternalJobClients>()
        val client = mockk<ExternalJobClient>()
        val notifier = mockk<ExternalJobDiscordNotifier>()
        val service =
            CollectExternalJobsService(
                settingRepository,
                collectionRepository,
                jobPostingRepository,
                companyRepository,
                saveService,
                clients,
                notifier,
                Clock.systemUTC(),
            )
        lateinit var collection: ExternalJobCollectionJpaEntity
        val conditions = mutableListOf<ExternalJobSearchCondition>()

        beforeEach {
            clearAllMocks()
            conditions.clear()
            collection =
                ExternalJobCollectionJpaEntity(platform, CollectionTrigger.MANUAL, LocalDateTime.now()).withId(3L)
            every { collectionRepository.findById(3L) } returns Optional.of(collection)
            every { collectionRepository.save(any()) } answers { firstArg() }
            every { settingRepository.findByPlatform(platform) } returns externalJobSetting()
            every { clients.findAvailable(platform) } returns client
            every { client.extractExternalId(any()) } returns null
            every { client.search(capture(conditions)) } returns ExternalJobSearchResult(listOf(externalJob()), 0)
            every { companyRepository.findAll() } returns emptyList()
            every { jobPostingRepository.findAllBySourcePlatformAndExternalIdIsNull(platform) } returns emptyList()
            every { jobPostingRepository.findExternalIdsToCheck(platform, any(), any(), any()) } returns emptyList()
            every { saveService.save(any(), any(), any(), any(), any()) } returns Result.CREATED
            justRun { saveService.close(any(), any()) }
            justRun { notifier.notifyCollected(any(), any()) }
        }

        fun run() = service.execute(ExternalJobCollectionStarted(3L, platform, 99L))

        it("키워드마다 검색하고 여러 키워드에 걸린 공고는 한 번만 저장한다") {
            every { settingRepository.findByPlatform(platform) } returns externalJobSetting(keywords = listOf("백엔드", "서버"))

            run()

            conditions.map { it.keyword } shouldContainExactly listOf("백엔드", "서버")
            verify(exactly = 1) { saveService.save(any(), any(), any(), any(), any()) }
            collection.status shouldBe CollectionStatus.SUCCESS
            collection.createdCount shouldBe 1
        }

        it("법인 표기를 빼고 이름이 같은 기업을 연결하고, 여러 기업과 겹치면 연결하지 않는다") {
            every { companyRepository.findAll() } returns listOf(company(id = 5L, name = "더모먼트"))
            run()
            verify { saveService.save(platform, any(), 99L, 5L, true) }

            every { companyRepository.findAll() } returns
                listOf(company(id = 5L, name = "더모먼트"), company(id = 6L, name = "주식회사 더모먼트"))
            run()
            verify { saveService.save(platform, any(), 99L, null, true) }
        }

        it("신입·인턴 조건에 맞는 공고만 새로 등록할 수 있게 한다") {
            val experienced = externalJob(externalId = "1", entryLevel = false)
            val entry = externalJob(externalId = "2", entryLevel = true)
            val intern = externalJob(externalId = "3", entryLevel = false, employmentType = EmploymentType.INTERN)
            every { client.search(any()) } returns ExternalJobSearchResult(listOf(experienced, entry, intern), 0)
            every { settingRepository.findByPlatform(platform) } returns externalJobSetting(entryLevel = true, intern = true)

            run()

            verify { saveService.save(platform, experienced, 99L, null, false) }
            verify { saveService.save(platform, entry, 99L, null, true) }
            verify { saveService.save(platform, intern, 99L, null, true) }
        }

        it("관리자가 직접 등록한 공고와 같은 공고는 새로 등록하지 않는다") {
            every { jobPostingRepository.findAllBySourcePlatformAndExternalIdIsNull(platform) } returns
                listOf(jobPosting(source = JobPostingSource.EXTERNAL))
            every { client.extractExternalId("https://www.wanted.co.kr/wd/1") } returns "100"

            run()

            verify { saveService.save(platform, any(), 99L, null, false) }
        }

        it("검색에 나오지 않은 공고는 원문을 확인해 내려갔으면 마감하고, 남아 있으면 갱신한다") {
            val alive = externalJob(externalId = "8")
            every { jobPostingRepository.findExternalIdsToCheck(platform, any(), any(), any()) } returns listOf("7", "8")
            every { client.findById("7") } returns null
            every { client.findById("8") } returns alive
            every { saveService.save(platform, alive, any(), any(), any()) } returns Result.UPDATED

            run()

            verify(exactly = 1) { saveService.close(platform, "7") }
            verify(exactly = 0) { saveService.close(platform, "8") }
            collection.closedCount shouldBe 1
            collection.updatedCount shouldBe 1
        }

        it("한 건이 실패해도 나머지를 저장하고 실패 건수를 남긴다") {
            val broken = externalJob(externalId = "1")
            every { client.search(any()) } returns ExternalJobSearchResult(listOf(broken, externalJob(externalId = "2")), 2)
            every { saveService.save(platform, broken, any(), any(), any()) } throws IllegalStateException("DB 오류")

            run()

            collection.status shouldBe CollectionStatus.SUCCESS
            collection.createdCount shouldBe 1
            collection.failedCount shouldBe 3
        }

        it("플랫폼 호출이 실패하면 저장한 건수와 사유를 남기고, 원문 확인으로 공고를 마감하지 않는다") {
            every { settingRepository.findByPlatform(platform) } returns externalJobSetting(keywords = listOf("백엔드", "서버"))
            every { client.search(match { it.keyword == "서버" }) } throws ExternalJobClientException("호출 한도 초과")
            every { jobPostingRepository.findExternalIdsToCheck(platform, any(), any(), any()) } returns listOf("7")

            run()

            collection.status shouldBe CollectionStatus.FAILED
            collection.errorMessage shouldBe "호출 한도 초과"
            collection.createdCount shouldBe 1
            verify(exactly = 0) { client.findById(any()) }
            verify(exactly = 0) { saveService.close(any(), any()) }
        }

        it("알림을 켰고 새 공고가 있을 때만 디스코드로 알린다") {
            run()
            verify(exactly = 0) { notifier.notifyCollected(any(), any()) }

            every { settingRepository.findByPlatform(platform) } returns externalJobSetting(notifyDiscord = true)
            run()
            verify(exactly = 1) { notifier.notifyCollected(platform, 1) }

            every { saveService.save(any(), any(), any(), any(), any()) } returns Result.UPDATED
            run()
            verify(exactly = 1) { notifier.notifyCollected(any(), any()) }
        }
    })

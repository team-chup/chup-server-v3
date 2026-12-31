package team.themoment.thup.domain.externaljob.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import team.themoment.thup.domain.application.repository.ApplicationRepository
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.externaljob.client.ExternalJob
import team.themoment.thup.domain.externaljob.service.SaveExternalJobService.Result
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.company
import team.themoment.thup.support.externalJob
import team.themoment.thup.support.jobPosition
import team.themoment.thup.support.jobPosting
import team.themoment.thup.support.user
import team.themoment.thup.support.withId
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

class SaveExternalJobServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val applicationRepository = mockk<ApplicationRepository>()
        val companyRepository = mockk<CompanyRepository>()
        val userRepository = mockk<UserRepository>()
        val now = LocalDateTime.of(2026, 12, 20, 10, 0)
        val today = now.toLocalDate()
        val service =
            SaveExternalJobService(
                jobPostingRepository,
                jobPositionRepository,
                applicationRepository,
                companyRepository,
                userRepository,
                Clock.fixed(now.atZone(AppTimeZone.KST).toInstant(), AppTimeZone.KST),
            )

        val savedPosting = slot<JobPostingJpaEntity>()
        val savedPositions = mutableListOf<JobPositionJpaEntity>()

        beforeEach {
            clearAllMocks()
            savedPosting.clear()
            savedPositions.clear()
            every { jobPostingRepository.findBySourcePlatformAndExternalId(any(), any()) } returns null
            every { jobPostingRepository.save(capture(savedPosting)) } answers { firstArg<JobPostingJpaEntity>().withId(10L) }
            every { jobPositionRepository.save(capture(savedPositions)) } answers { firstArg() }
            every { jobPositionRepository.findAllByJobPostingId(any()) } returns emptyList()
            justRun { jobPositionRepository.delete(any()) }
            every { applicationRepository.existsByJobPositionId(any()) } returns false
            every { companyRepository.findById(5L) } returns Optional.of(company(id = 5L, name = "더모먼트"))
            every { userRepository.findById(99L) } returns Optional.of(user(id = 99L))
        }

        fun save(
            job: ExternalJob = externalJob(),
            companyId: Long? = null,
            registrable: Boolean = true,
        ) = service.save(ExternalPlatform.SARAMIN, job, 99L, companyId, registrable)

        fun existing(posting: JobPostingJpaEntity) =
            posting.also { every { jobPostingRepository.findBySourcePlatformAndExternalId(ExternalPlatform.SARAMIN, "100") } returns it }

        describe("새 공고") {
            it("외부 공고로 등록하고 이름으로 찾은 기업을 연결한다") {
                save(externalJob(positionNames = listOf("백엔드", "인프라")), companyId = 5L) shouldBe Result.CREATED

                val posting = savedPosting.captured
                posting.source shouldBe JobPostingSource.EXTERNAL
                posting.sourcePlatform shouldBe ExternalPlatform.SARAMIN
                posting.externalId shouldBe "100"
                posting.collectedAt shouldBe today
                posting.visible shouldBe true
                posting.companyName shouldBe "더모먼트"
                posting.company?.id shouldBe 5L
                savedPositions.map { it.name } shouldContainExactly listOf("백엔드", "인프라")
            }

            it("조건에 맞지 않거나, 마감됐거나, 서비스에 없는 고용 형태이면 등록하지 않는다") {
                save(registrable = false) shouldBe Result.SKIPPED
                save(externalJob(active = false)) shouldBe Result.SKIPPED
                save(externalJob(recruitEnd = today.minusDays(1))) shouldBe Result.SKIPPED
                save(externalJob(employmentType = null)) shouldBe Result.SKIPPED

                verify(exactly = 0) { jobPostingRepository.save(any()) }
            }

            it("마감일 당일인 공고는 등록한다") {
                save(externalJob(recruitEnd = today)) shouldBe Result.CREATED
            }
        }

        describe("이미 수집한 공고") {
            it("새로 등록하지 않고 갱신하며 관리자가 정한 기업과 숨김 상태를 유지한다") {
                val posting =
                    existing(
                        jobPosting(
                            companyName = "관리자가 고른 기업",
                            source = JobPostingSource.EXTERNAL,
                            company = company(id = 7L, name = "관리자가 고른 기업"),
                            externalId = "100",
                        ).apply { changeVisibility(false) },
                    )

                save(externalJob(title = "바뀐 제목"), companyId = 5L, registrable = false) shouldBe Result.UPDATED

                posting.title shouldBe "바뀐 제목"
                posting.company?.id shouldBe 7L
                posting.companyName shouldBe "관리자가 고른 기업"
                posting.visible shouldBe false
                posting.lastCheckedAt shouldBe now
                verify(exactly = 0) { jobPostingRepository.save(any()) }
            }

            it("원문이 마감되면 마감한다") {
                val posting = existing(jobPosting(source = JobPostingSource.EXTERNAL, externalId = "100"))

                save(externalJob(active = false)) shouldBe Result.CLOSED

                posting.status shouldBe JobPostingStatus.CLOSED
            }

            it("마감일이 지난 공고의 마감일이 연장되면 다시 모집중으로 바꾼다") {
                val posting =
                    existing(
                        jobPosting(
                            source = JobPostingSource.EXTERNAL,
                            recruitEnd = today.minusDays(1),
                            status = JobPostingStatus.CLOSED,
                            externalId = "100",
                        ),
                    )

                save() shouldBe Result.UPDATED

                posting.status shouldBe JobPostingStatus.RECRUITING
            }

            it("마감일 전에 관리자가 마감한 공고는 다시 열지 않는다") {
                val posting =
                    existing(
                        jobPosting(
                            source = JobPostingSource.EXTERNAL,
                            recruitEnd = LocalDate.of(2026, 12, 25),
                            status = JobPostingStatus.CLOSED,
                            externalId = "100",
                        ),
                    )

                save()

                posting.status shouldBe JobPostingStatus.CLOSED
            }

            it("포지션을 맞추되 지원자가 있는 포지션은 지우지 않는다") {
                val posting = existing(jobPosting(source = JobPostingSource.EXTERNAL, externalId = "100"))
                val applied = jobPosition(1L, posting, "지원자 있음")
                val removed = jobPosition(2L, posting, "빠진 포지션")
                val kept = jobPosition(3L, posting, "백엔드")
                every { jobPositionRepository.findAllByJobPostingId(10L) } returns listOf(applied, removed, kept)
                every { applicationRepository.existsByJobPositionId(1L) } returns true

                save(externalJob(positionNames = listOf("백엔드", "인프라")))

                verify(exactly = 1) { jobPositionRepository.delete(any()) }
                verify { jobPositionRepository.delete(removed) }
                savedPositions.map { it.name } shouldContainExactly listOf("인프라")
            }
        }
    })

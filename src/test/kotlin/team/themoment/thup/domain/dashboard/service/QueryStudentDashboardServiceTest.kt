package team.themoment.thup.domain.dashboard.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.springframework.data.domain.Limit
import team.themoment.thup.domain.application.entity.constant.ApplicationStatus
import team.themoment.thup.domain.application.repository.ApplicationRepository
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.jobPosting
import team.themoment.thup.support.oAuth2User
import team.themoment.thup.support.program
import java.time.LocalDate
import java.time.LocalDateTime
import team.themoment.thup.support.user as userEntity

class QueryStudentDashboardServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val applicationRepository = mockk<ApplicationRepository>()
        val programRepository = mockk<ProgramRepository>()
        val programApplicationRepository = mockk<ProgramApplicationRepository>()

        val service =
            QueryStudentDashboardService(jobPostingRepository, applicationRepository, programRepository, programApplicationRepository)

        val user = oAuth2User(1L)

        beforeEach {
            clearAllMocks(answers = false)
            every { jobPostingRepository.countByStatusAndVisibleTrue(JobPostingStatus.RECRUITING) } returns 0L
            every { applicationRepository.countByUserId(1L) } returns 0L
            every { applicationRepository.countByUserIdAndStatus(1L, ApplicationStatus.PASSED) } returns 0L
            every { applicationRepository.findJobPostingIdsByUserId(1L) } returns emptyList()
            every { jobPostingRepository.findAllByStatusAndVisibleTrueOrderByRecruitEndAsc(JobPostingStatus.RECRUITING) } returns
                emptyList()
            every { programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(ProgramStatus.OPEN, any(), any()) } returns
                emptyList()
            every { programApplicationRepository.findAllByUserIdAndProgramIdIn(1L, any()) } returns emptyList()
        }

        describe("추천 공고") {
            it("기업 유형을 함께 반환한다") {
                val today = LocalDate.now(AppTimeZone.KST)
                val mou = jobPosting(id = 10L, recruitEnd = today.plusDays(2), companyType = CompanyType.MOU)
                val general = jobPosting(id = 11L, recruitEnd = today.plusDays(5))
                every { jobPostingRepository.findAllByStatusAndVisibleTrueOrderByRecruitEndAsc(JobPostingStatus.RECRUITING) } returns
                    listOf(mou, general)

                val recommended = service.execute(user).recommendedJobs

                recommended.map { it.companyType } shouldBe listOf(CompanyType.MOU, CompanyType.GENERAL)
                recommended.map { it.dDay } shouldBe listOf(2L, 5L)
            }
        }

        describe("다가오는 교내 취업 프로그램") {
            it("일시, D-day, 정원, 남은자리를 반환한다") {
                val startAt = LocalDate.now(AppTimeZone.KST).plusDays(4).atTime(14, 0)
                every {
                    programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                        ProgramStatus.OPEN,
                        any(),
                        any(),
                    )
                } returns
                    listOf(program(id = 30L, title = "모의면접", startAt = startAt, capacity = 20, enrolledCount = 13))

                val programs = service.execute(user).upcomingPrograms

                programs.size shouldBe 1
                with(programs.first()) {
                    id shouldBe 30L
                    title shouldBe "모의면접"
                    this.startAt shouldBe startAt
                    dDay shouldBe 4L
                    capacity shouldBe 20
                    remainingSeats shouldBe 7
                    applied shouldBe false
                }
            }

            it("로그인한 학생이 신청한 프로그램은 applied와 신청 상태를 반환한다") {
                val applied = program(id = 31L, selectionType = ProgramSelectionType.REVIEW)
                every {
                    programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                        ProgramStatus.OPEN,
                        any(),
                        any(),
                    )
                } returns
                    listOf(program(id = 30L), applied)
                every { programApplicationRepository.findAllByUserIdAndProgramIdIn(1L, listOf(30L, 31L)) } returns
                    listOf(
                        ProgramApplicationJpaEntity(
                            program = applied,
                            user = userEntity(id = 1L),
                            status = ProgramApplicationStatus.PENDING,
                        ),
                    )

                val programs = service.execute(user).upcomingPrograms

                programs.map { it.applied } shouldBe listOf(false, true)
                programs.map { it.applicationStatus } shouldBe listOf(null, ProgramApplicationStatus.PENDING)
                programs.map { it.selectionType } shouldBe listOf(ProgramSelectionType.FIRST_COME, ProgramSelectionType.REVIEW)
            }

            it("현재 시각(KST) 이후 프로그램을 최대 3개까지 조회한다") {
                val from = slot<LocalDateTime>()
                val limit = slot<Limit>()
                every {
                    programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                        ProgramStatus.OPEN,
                        capture(from),
                        capture(limit),
                    )
                } returns
                    emptyList()

                val before = LocalDateTime.now(AppTimeZone.KST)
                service.execute(user).upcomingPrograms.shouldBeEmpty()
                val after = LocalDateTime.now(AppTimeZone.KST)

                (from.captured >= before && from.captured <= after) shouldBe true
                limit.captured.max() shouldBe 3
            }

            it("정원이 다 찬 프로그램은 남은자리 0으로 반환한다") {
                every {
                    programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                        ProgramStatus.OPEN,
                        any(),
                        any(),
                    )
                } returns
                    listOf(program(capacity = 10, enrolledCount = 10))

                service
                    .execute(user)
                    .upcomingPrograms
                    .first()
                    .remainingSeats shouldBe 0
            }
        }
    })

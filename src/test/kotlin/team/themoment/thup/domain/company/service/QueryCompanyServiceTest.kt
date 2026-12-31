package team.themoment.thup.domain.company.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.data.domain.Limit
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosition
import team.themoment.thup.support.jobPosting
import java.time.LocalDate
import java.util.Optional

class QueryCompanyServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val service = QueryCompanyService(companyRepository, jobPostingRepository, jobPositionRepository)

        val today = LocalDate.now()
        val mouStart = LocalDate.of(2026, 3, 1)
        val mouEnd = LocalDate.of(2028, 2, 29)

        beforeEach {
            every { companyRepository.findById(5L) } returns
                Optional.of(company(id = 5L, mouStart = mouStart, mouEnd = mouEnd))
            every {
                jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndAscIdAsc(5L, JobPostingStatus.RECRUITING)
            } returns emptyList()
            every {
                jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndDescIdDesc(
                    5L,
                    JobPostingStatus.CLOSED,
                    any(),
                )
            } returns emptyList()
            every { jobPostingRepository.countByCompanyIdAndStatusAndVisibleTrue(5L, JobPostingStatus.CLOSED) } returns 0L
            every { jobPositionRepository.findAllByJobPostingIdIn(any()) } returns emptyList()
        }

        describe("기업 상세 조회") {
            it("기업 정보와 협약 기간을 반환하고, 공고가 없으면 빈 목록을 반환한다") {
                val response = service.execute(5L)

                response.name shouldBe "더모먼트"
                response.introduction shouldBe "기업 소개"
                response.homepageUrl shouldBe "https://themoment.team"
                response.mouStart shouldBe mouStart
                response.mouEnd shouldBe mouEnd
                response.recruitingJobs.shouldBeEmpty()
                response.closedJobs.shouldBeEmpty()
                response.closedJobCount shouldBe 0L
            }

            it("교내·외부 공고를 모집중·마감으로 나누고, 조회한 순서와 포지션을 그대로 담는다") {
                val later = jobPosting(id = 1L, recruitEnd = today.plusDays(9))
                val sooner = jobPosting(id = 2L, recruitEnd = today.plusDays(2), source = JobPostingSource.EXTERNAL)
                val oldClosed = jobPosting(id = 3L, recruitEnd = today.minusDays(30), status = JobPostingStatus.CLOSED)
                val recentClosed =
                    jobPosting(
                        id = 4L,
                        recruitEnd = today.minusDays(1),
                        status = JobPostingStatus.CLOSED,
                        source = JobPostingSource.EXTERNAL,
                    )
                every {
                    jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndAscIdAsc(5L, JobPostingStatus.RECRUITING)
                } returns listOf(sooner, later)
                every {
                    jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndDescIdDesc(
                        5L,
                        JobPostingStatus.CLOSED,
                        any(),
                    )
                } returns listOf(recentClosed, oldClosed)
                every { jobPostingRepository.countByCompanyIdAndStatusAndVisibleTrue(5L, JobPostingStatus.CLOSED) } returns 2L
                every { jobPositionRepository.findAllByJobPostingIdIn(listOf(2L, 1L, 4L, 3L)) } returns
                    listOf(jobPosition(100L, sooner, "백엔드"), jobPosition(101L, oldClosed, "프론트엔드"))

                val response = service.execute(5L)

                response.recruitingJobs.map { it.id } shouldContainExactly listOf(2L, 1L)
                response.closedJobs.map { it.id } shouldContainExactly listOf(4L, 3L)
                response.closedJobCount shouldBe 2L
                response.recruitingJobs
                    .first()
                    .positions
                    .map { it.name } shouldContainExactly listOf("백엔드")
                response.closedJobs
                    .last()
                    .positions
                    .map { it.name } shouldContainExactly listOf("프론트엔드")
            }

            it("마감 공고는 최근 10개만 조회하고, 전체 개수는 따로 반환한다") {
                val closed =
                    (1L..10L).map { jobPosting(id = it, recruitEnd = today.minusDays(it), status = JobPostingStatus.CLOSED) }
                every {
                    jobPostingRepository.findAllByCompanyIdAndStatusAndVisibleTrueOrderByRecruitEndDescIdDesc(
                        5L,
                        JobPostingStatus.CLOSED,
                        Limit.of(10),
                    )
                } returns closed
                every { jobPostingRepository.countByCompanyIdAndStatusAndVisibleTrue(5L, JobPostingStatus.CLOSED) } returns 25L

                val response = service.execute(5L)

                response.closedJobs.map { it.id } shouldContainExactly (1L..10L).toList()
                response.closedJobCount shouldBe 25L
            }

            it("없는 기업이면 404를 반환한다") {
                every { companyRepository.findById(404L) } returns Optional.empty()

                shouldThrow<ExpectedException> { service.execute(404L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }
    })

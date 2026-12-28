package team.themoment.thup.domain.company.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.entity.constant.MouStatus
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.company
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

class QueryAdminCompaniesServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        // UTC로는 12월 27일이지만 한국 시간으로는 12월 28일이다
        val clock = Clock.fixed(Instant.parse("2026-12-27T15:30:00Z"), AppTimeZone.KST)
        val service = QueryAdminCompaniesService(companyRepository, jobPostingRepository, clock)

        val mou =
            company(
                id = 1L,
                name = "Alpha",
                type = CompanyType.MOU,
                mouStart = LocalDate.of(2025, 12, 28),
                mouEnd = LocalDate.of(2026, 12, 27),
            )
        val foreign = company(id = 2L, name = "Beta", type = CompanyType.FOREIGN)

        beforeEach {
            clearAllMocks(answers = false)
            every { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc("") } returns listOf(mou, foreign)
            every { jobPostingRepository.countGroupByCompany() } returns
                listOf(
                    object : JobPostingRepository.CompanyJobCount {
                        override val companyId = 1L
                        override val jobCount = 3L
                    },
                )
        }

        describe("관리자 기업 목록 조회") {
            it("조건이 없으면 전체 기업을 공고 수와 함께 반환하고, 공고가 없으면 0으로 센다") {
                service.execute(null, null).map { it.id to it.jobCount } shouldContainExactly listOf(1L to 3L, 2L to 0L)
            }

            it("한국 날짜 기준으로 MOU 만료 상태를 반환한다") {
                service.execute(null, null).map { it.mouStatus } shouldContainExactly listOf(MouStatus.EXPIRED, null)
            }

            it("기업명 검색어의 앞뒤 공백을 지우고 조회 쿼리로 넘긴다") {
                every { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc("ALP") } returns listOf(mou)

                service.execute(" ", null).map { it.id } shouldContainExactly listOf(1L, 2L)
                service.execute(" ALP ", null).map { it.id } shouldContainExactly listOf(1L)
            }

            it("기업 유형을 보내면 유형과 기업명 조건을 함께 조회 쿼리로 넘긴다") {
                every {
                    companyRepository.findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(CompanyType.MOU, "")
                } returns listOf(mou)
                every {
                    companyRepository.findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(CompanyType.MOU, "beta")
                } returns emptyList()

                service.execute(null, CompanyType.MOU).map { it.id } shouldContainExactly listOf(1L)
                service.execute("beta", CompanyType.MOU).shouldBeEmpty()
                verify(exactly = 0) { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc(any()) }
            }
        }
    })

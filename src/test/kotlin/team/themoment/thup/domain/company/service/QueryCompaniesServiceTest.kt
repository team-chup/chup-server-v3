package team.themoment.thup.domain.company.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company

class QueryCompaniesServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val service = QueryCompaniesService(companyRepository, jobPostingRepository)

        val mou = company(id = 1L, name = "Alpha", type = CompanyType.MOU)
        val foreign = company(id = 2L, name = "Beta", type = CompanyType.FOREIGN)
        val otherMou = company(id = 3L, name = "Gamma", type = CompanyType.MOU)

        beforeEach {
            clearAllMocks(answers = false)
            every { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc("") } returns listOf(mou, foreign, otherMou)
            every { jobPostingRepository.countByStatusGroupByCompany(JobPostingStatus.RECRUITING) } returns
                listOf(
                    object : JobPostingRepository.CompanyJobCount {
                        override val companyId = 1L
                        override val jobCount = 2L
                    },
                )
        }

        describe("기업 목록 조회") {
            it("조건이 없으면 전체 기업을 모집중 공고 수와 함께 반환하고, 공고가 없으면 0으로 센다") {
                val response = service.execute(null, null)

                response.map { it.id to it.recruitingJobCount } shouldContainExactly listOf(1L to 2L, 2L to 0L, 3L to 0L)
            }

            it("기업명 검색어의 앞뒤 공백을 지우고 조회 쿼리로 넘긴다") {
                every { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc("ALP") } returns listOf(mou)

                service.execute(" ", null).size shouldBe 3
                service.execute(" ALP ", null).map { it.id } shouldContainExactly listOf(1L)
            }

            it("기업 유형을 보내면 유형과 기업명 조건을 함께 조회 쿼리로 넘긴다") {
                every {
                    companyRepository.findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(CompanyType.MOU, "")
                } returns listOf(mou, otherMou)
                every {
                    companyRepository.findAllByTypeAndNameContainingIgnoreCaseOrderByNameAsc(CompanyType.MOU, "beta")
                } returns emptyList()

                service.execute(null, CompanyType.MOU).map { it.id } shouldContainExactly listOf(1L, 3L)
                service.execute("beta", CompanyType.MOU).shouldBeEmpty()
                verify(exactly = 0) { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc(any()) }
            }

            it("로고가 있는 기업만 logoUrl을 반환한다") {
                val withLogo = company(id = 4L).apply { changeLogo("company-logos/4/abc.png", "image/png") }
                every { companyRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc("") } returns listOf(mou, withLogo)

                service.execute(null, null).map { it.logoUrl } shouldContainExactly
                    listOf(null, "/api/companies/4/logo?v=abc")
            }
        }
    })

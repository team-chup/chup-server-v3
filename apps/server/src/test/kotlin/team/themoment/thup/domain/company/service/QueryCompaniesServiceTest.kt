package team.themoment.thup.domain.company.service

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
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
            every { companyRepository.findAllByOrderByNameAsc() } returns listOf(mou, foreign, otherMou)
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

            it("기업 유형과 기업명 조건을 함께 적용하고, 기업명은 공백과 대소문자를 무시한다") {
                service.execute(null, CompanyType.MOU).map { it.id } shouldContainExactly listOf(1L, 3L)
                service.execute(" ", null).size shouldBe 3
                service.execute(" ALP ", null).map { it.id } shouldContainExactly listOf(1L)
                service.execute("beta", CompanyType.MOU).shouldBeEmpty()
            }

            it("로고가 있는 기업만 logoUrl을 반환한다") {
                val withLogo = company(id = 4L).apply { changeLogo("company-logos/4/abc.png", "image/png") }
                every { companyRepository.findAllByOrderByNameAsc() } returns listOf(mou, withLogo)

                service.execute(null, null).map { it.logoUrl } shouldContainExactly
                    listOf(null, "/api/companies/4/logo?v=abc")
            }
        }
    })

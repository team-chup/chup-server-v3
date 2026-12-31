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
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosting

class MigrateJobPostingCompaniesServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val service = MigrateJobPostingCompaniesService(companyRepository, jobPostingRepository)

        beforeEach {
            clearAllMocks(answers = false)
            every { companyRepository.findByName(any()) } returns null
            every { companyRepository.save(any()) } answers { firstArg() }
        }

        it("이름이 같은 공고를 묶어 기타 유형의 기업 하나로 등록하고 모두 연결한다") {
            val postings =
                listOf(
                    jobPosting(id = 1L, companyName = " acme"),
                    jobPosting(id = 2L, companyName = "Acme"),
                )
            every { jobPostingRepository.findAllByCompanyIsNull() } returns postings

            val result = service.execute()

            result.linkedPostingCount shouldBe 2
            result.createdCompanyNames shouldContainExactly listOf("Acme")
            result.createdMouCompanyNames.shouldBeEmpty()
            postings.map { it.company?.name } shouldContainExactly listOf("Acme", "Acme")
            postings.map { it.companyName } shouldContainExactly listOf("Acme", "Acme")
            postings.map { it.companyType } shouldContainExactly listOf(CompanyType.ETC, CompanyType.ETC)
        }

        it("공고에 고른 유형이 있으면 가장 최근에 고른 유형으로 등록하고, MOU이면 협약 기간 입력 대상으로 알린다") {
            every { jobPostingRepository.findAllByCompanyIsNull() } returns
                listOf(
                    jobPosting(id = 1L, companyType = CompanyType.FOREIGN),
                    jobPosting(id = 2L, companyType = CompanyType.MOU),
                    jobPosting(id = 3L, companyType = CompanyType.GENERAL),
                )

            service.execute().createdMouCompanyNames shouldContainExactly listOf("더모먼트")

            verify(exactly = 1) { companyRepository.save(match { it.type == CompanyType.MOU }) }
        }

        it("자동 수집한 외부 공고는 기업으로 등록하지 않는다") {
            every { jobPostingRepository.findAllByCompanyIsNull() } returns
                listOf(jobPosting(source = JobPostingSource.EXTERNAL, externalId = "100"))

            service.execute().linkedPostingCount shouldBe 0

            verify(exactly = 0) { companyRepository.save(any()) }
        }

        it("이름이 같은 기업이 이미 있으면 새로 등록하지 않고 연결하며 유형은 기업 정보를 따른다") {
            val posting = jobPosting(companyType = CompanyType.GENERAL)
            every { jobPostingRepository.findAllByCompanyIsNull() } returns listOf(posting)
            every { companyRepository.findByName("더모먼트") } returns company(id = 5L, type = CompanyType.FOREIGN)

            service.execute().createdCompanyNames.shouldBeEmpty()

            posting.company?.id shouldBe 5L
            posting.companyType shouldBe CompanyType.FOREIGN
            verify(exactly = 0) { companyRepository.save(any()) }
        }

        it("회사명이 비어 있는 공고는 건너뛴다") {
            val posting = jobPosting(companyName = " ")
            every { jobPostingRepository.findAllByCompanyIsNull() } returns listOf(posting)

            service.execute().linkedPostingCount shouldBe 0

            posting.company shouldBe null
            verify(exactly = 0) { companyRepository.save(any()) }
        }
    })

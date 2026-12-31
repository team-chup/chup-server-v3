package team.themoment.thup.domain.externaljob.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosting
import java.time.LocalDate
import java.util.Optional

class ModifyExternalJobServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val companyRepository = mockk<CompanyRepository>()
        val service = ModifyExternalJobService(jobPostingRepository, companyRepository)

        fun external() = jobPosting(source = JobPostingSource.EXTERNAL, externalId = "100")

        it("외부 공고를 숨기고 다시 노출한다") {
            every { jobPostingRepository.findById(10L) } returns Optional.of(external())

            service.changeVisibility(10L, false).visible shouldBe false
            service.changeVisibility(10L, true).visible shouldBe true
        }

        it("기업을 바꾸면 기업명과 유형도 기업 정보를 따른다") {
            val posting = external()
            every { jobPostingRepository.findById(10L) } returns Optional.of(posting)
            every { companyRepository.findById(5L) } returns Optional.of(company(id = 5L, name = "새 기업"))

            val response = service.changeCompany(10L, 5L)

            response.companyId shouldBe 5L
            response.companyName shouldBe "새 기업"
            posting.companyType shouldBe posting.company?.type
        }

        it("교내 공고이거나 값이 없으면 바꾸지 않는다") {
            every { jobPostingRepository.findById(10L) } returns Optional.of(jobPosting())

            shouldThrow<ExpectedException> { service.changeVisibility(10L, false) }.statusCode shouldBe HttpStatus.NOT_FOUND
            shouldThrow<ExpectedException> { service.changeCompany(10L, 5L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            shouldThrow<ExpectedException> { service.changeVisibility(10L, null) }.statusCode shouldBe HttpStatus.BAD_REQUEST
            shouldThrow<ExpectedException> { service.changeCompany(10L, null) }.statusCode shouldBe HttpStatus.BAD_REQUEST
        }

        it("숨긴 외부 공고를 교내 공고로 바꾸면 다시 노출하고, 플랫폼을 바꾸면 기존 공고 ID를 지운다") {
            val today = LocalDate.of(2026, 12, 20)
            val toInternal = external().apply { changeVisibility(false) }
            toInternal.updateSource(JobPostingSource.INTERNAL, null, null, today)
            toInternal.visible shouldBe true
            toInternal.externalId shouldBe null

            val samePlatform = external()
            samePlatform.updateSource(JobPostingSource.EXTERNAL, ExternalPlatform.WANTED, "https://www.wanted.co.kr/wd/2", today)
            samePlatform.externalId shouldBe "100"

            val otherPlatform = external()
            otherPlatform.updateSource(JobPostingSource.EXTERNAL, ExternalPlatform.JOBKOREA, "https://www.jobkorea.co.kr/1", today)
            otherPlatform.externalId shouldBe null
        }
    })

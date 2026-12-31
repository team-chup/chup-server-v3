package team.themoment.thup.domain.job.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.dto.JobPostingDetailResponse.CompanyInfoResponse
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.AttachmentRepository
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosting
import team.themoment.thup.support.oAuth2User
import java.time.LocalDate
import java.util.Optional

class QueryJobPostingServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val attachmentRepository = mockk<AttachmentRepository>()
        val service = QueryJobPostingService(jobPostingRepository, jobPositionRepository, attachmentRepository)

        val student = oAuth2User(1L)

        beforeEach {
            every { jobPositionRepository.findAllByJobPostingId(10L) } returns emptyList()
            every { attachmentRepository.findAllByJobPostingId(10L) } returns emptyList()
        }

        describe("채용 공고 상세") {
            it("연결된 기업의 유형, 소개, 홈페이지를 반환한다") {
                every { jobPostingRepository.findById(10L) } returns
                    Optional.of(jobPosting(companyType = CompanyType.MOU, company = company(id = 5L)))

                val response = service.execute(student, 10L)

                response.companyType shouldBe CompanyType.MOU
                response.company shouldBe CompanyInfoResponse(5L, "기업 소개", "https://themoment.team")
            }

            it("외부 공고는 출처, 원문 링크, 수집일을 반환한다") {
                val collectedAt = LocalDate.of(2026, 12, 1)
                every { jobPostingRepository.findById(10L) } returns
                    Optional.of(jobPosting(source = JobPostingSource.EXTERNAL, collectedAt = collectedAt))

                val response = service.execute(student, 10L)

                response.source shouldBe JobPostingSource.EXTERNAL
                response.sourcePlatform shouldBe ExternalPlatform.WANTED
                response.externalUrl shouldBe "https://www.wanted.co.kr/wd/1"
                response.collectedAt shouldBe collectedAt
            }

            it("기업이 연결되지 않은 교내 공고는 기업 정보와 수집일이 null이다") {
                every { jobPostingRepository.findById(10L) } returns Optional.of(jobPosting())

                val response = service.execute(student, 10L)

                response.company shouldBe null
                response.collectedAt shouldBe null
            }

            it("숨긴 공고는 학생에게 404를 반환하고 관리자에게는 보여준다") {
                val hidden = jobPosting(source = JobPostingSource.EXTERNAL).apply { changeVisibility(false) }
                every { jobPostingRepository.findById(10L) } returns Optional.of(hidden)

                shouldThrow<ExpectedException> { service.execute(student, 10L) }.statusCode shouldBe HttpStatus.NOT_FOUND
                service.execute(oAuth2User(99L, Role.ADMIN), 10L).id shouldBe 10L
            }

            it("공고가 없으면 404를 반환한다") {
                every { jobPostingRepository.findById(10L) } returns Optional.empty()

                shouldThrow<ExpectedException> { service.execute(student, 10L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }
    })

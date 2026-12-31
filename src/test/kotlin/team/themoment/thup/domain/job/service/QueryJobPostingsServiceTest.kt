package team.themoment.thup.domain.job.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.jobPosition
import team.themoment.thup.support.jobPosting
import java.time.LocalDate

class QueryJobPostingsServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val service = QueryJobPostingsService(jobPostingRepository, jobPositionRepository)

        val later =
            jobPosting(id = 1L, companyName = "Later Corp", recruitEnd = LocalDate.now().plusDays(10))
        val sooner =
            jobPosting(
                id = 2L,
                companyName = "Sooner Inc",
                employmentType = EmploymentType.INTERN,
                recruitEnd = LocalDate.now().plusDays(2),
                companyType = CompanyType.FOREIGN,
                source = JobPostingSource.EXTERNAL,
            )
        val mou =
            jobPosting(
                id = 3L,
                companyName = "Mou Co",
                recruitEnd = LocalDate.now().plusDays(20),
                companyType = CompanyType.MOU,
            )

        every { jobPostingRepository.findAllByStatusAndVisibleTrue(JobPostingStatus.RECRUITING) } returns listOf(later, sooner, mou)
        every { jobPositionRepository.findAllByJobPostingIdIn(listOf(1L, 2L, 3L)) } returns
            listOf(
                jobPosition(11L, later, "Backend"),
                jobPosition(21L, sooner, "Frontend"),
                jobPosition(31L, mou, "Backend"),
            )

        fun query(
            q: String? = null,
            position: String? = null,
            employmentType: EmploymentType? = null,
            sort: String? = null,
            companyTypes: List<CompanyType>? = null,
            source: JobPostingSource? = null,
        ) = service.execute(q, position, employmentType, sort, companyTypes, source)

        describe("기본 정렬") {
            it("조건이 없으면 MOU 공고를 맨 위에 두고 나머지는 조회 순서를 유지한다") {
                query().map { it.id } shouldContainExactly listOf(3L, 1L, 2L)
            }

            it("deadline_asc를 고르면 MOU 고정 없이 마감일 오름차순으로 정렬한다") {
                query(sort = "DEADLINE_ASC").map { it.id } shouldContainExactly listOf(2L, 1L, 3L)
            }

            it("지원하지 않는 정렬 옵션이면 400을 던진다") {
                val exception = shouldThrow<ExpectedException> { query(sort = "latest") }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
        }

        describe("기존 필터") {
            it("고용 형태로 필터링한다") {
                query(employmentType = EmploymentType.INTERN).map { it.id } shouldContainExactly listOf(2L)
            }

            it("포지션명은 대소문자를 무시하고 정확히 일치해야 한다") {
                query(position = "backend").map { it.id } shouldContainExactly listOf(3L, 1L)
                query(position = "back") shouldBe emptyList()
            }

            it("검색어는 회사명 또는 포지션명에 부분 일치하면 된다") {
                query(q = " sooner ").map { it.id } shouldContainExactly listOf(2L)
                query(q = "END").map { it.id } shouldContainExactly listOf(3L, 1L, 2L)
            }
        }

        describe("기업 유형 필터") {
            it("여러 기업 유형 중 하나에 해당하는 공고를 반환한다") {
                query(companyTypes = listOf(CompanyType.MOU, CompanyType.FOREIGN)).map { it.id } shouldContainExactly
                    listOf(3L, 2L)
            }

            it("빈 목록이면 기업 유형으로 거르지 않는다") {
                query(companyTypes = emptyList()).map { it.id } shouldContainExactly listOf(3L, 1L, 2L)
            }
        }

        describe("공고 출처 탭") {
            it("교내 공고만 조회한다") {
                query(source = JobPostingSource.INTERNAL).map { it.id } shouldContainExactly listOf(3L, 1L)
            }

            it("외부 공고만 조회하고 출처 플랫폼을 함께 반환한다") {
                val result = query(source = JobPostingSource.EXTERNAL)

                result.map { it.id } shouldContainExactly listOf(2L)
                result.first().sourcePlatform shouldBe ExternalPlatform.WANTED
                result.first().companyType shouldBe CompanyType.FOREIGN
            }
        }

        describe("필터 조합") {
            it("출처, 기업 유형, 검색어, 포지션 필터를 함께 적용한다") {
                query(
                    q = "co",
                    position = "Backend",
                    companyTypes = listOf(CompanyType.MOU, CompanyType.GENERAL),
                    source = JobPostingSource.INTERNAL,
                ).map { it.id } shouldContainExactly listOf(3L, 1L)

                query(
                    position = "Backend",
                    companyTypes = listOf(CompanyType.MOU),
                    source = JobPostingSource.EXTERNAL,
                ) shouldBe emptyList()
            }
        }
    })

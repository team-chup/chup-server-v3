package team.themoment.thup.domain.company.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosting

class CompanyServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val createService = CreateCompanyService(companyRepository, jobPostingRepository)
        val modifyService = ModifyCompanyService(companyRepository, jobPostingRepository)

        beforeEach {
            clearAllMocks(answers = false)
            every { companyRepository.existsByName(any()) } returns false
            every { companyRepository.existsByNameAndIdNot(any(), any()) } returns false
            every { companyRepository.saveAndFlush(any()) } answers { firstArg() }
            every { companyRepository.findByIdForUpdate(5L) } answers { company(id = 5L) }
            every { jobPostingRepository.findAllByCompanyId(5L) } returns emptyList()
            every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName(any()) } returns emptyList()
        }

        describe("기업 등록") {
            it("앞뒤 공백을 지우고, 비어 있는 선택 값은 null로 저장한다") {
                val response = createService.execute(" 더모먼트 ", CompanyType.MOU, "  ", "")

                response.name shouldBe "더모먼트"
                response.type shouldBe CompanyType.MOU
                response.introduction shouldBe null
                response.homepageUrl shouldBe null
            }

            it("기업명이나 유형이 없거나, 홈페이지가 http(s) 주소가 아니면 400을 반환한다") {
                listOf(
                    { createService.execute(" ", CompanyType.MOU, null, null) },
                    { createService.execute("더모먼트", null, null, null) },
                    { createService.execute("더모먼트", CompanyType.MOU, "가".repeat(2001), null) },
                    { createService.execute("더모먼트", CompanyType.MOU, null, "javascript:alert(1)") },
                ).forEach { create ->
                    shouldThrow<ExpectedException> { create() }.statusCode shouldBe HttpStatus.BAD_REQUEST
                }
                verify(exactly = 0) { companyRepository.saveAndFlush(any()) }
            }

            it("이미 등록된 기업명이면 409를 반환한다") {
                every { companyRepository.existsByName("더모먼트") } returns true

                shouldThrow<ExpectedException> {
                    createService.execute("더모먼트", CompanyType.MOU, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("중복 확인을 통과한 뒤 DB 유니크 제약에 걸려도 409를 반환한다") {
                every { companyRepository.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate")

                shouldThrow<ExpectedException> {
                    createService.execute("더모먼트", CompanyType.MOU, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("기업명이 같고 아직 연결되지 않은 공고를 이 기업에 연결한다") {
                val posting = jobPosting(companyType = CompanyType.GENERAL)
                every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName("더모먼트") } returns listOf(posting)

                createService.execute(" 더모먼트 ", CompanyType.MOU, null, null)

                posting.company?.name shouldBe "더모먼트"
                posting.companyType shouldBe CompanyType.MOU
            }
        }

        describe("기업 수정") {
            it("생략한 값은 유지하고 빈 문자열은 지운다") {
                val response = modifyService.execute(5L, null, null, null, "")

                response.name shouldBe "더모먼트"
                response.type shouldBe CompanyType.MOU
                response.introduction shouldBe "기업 소개"
                response.homepageUrl shouldBe null
            }

            it("연결된 공고의 기업명과 유형도 함께 바꾼다") {
                val posting = jobPosting(companyType = CompanyType.MOU)
                every { jobPostingRepository.findAllByCompanyId(5L) } returns listOf(posting)

                modifyService.execute(5L, "새 이름", CompanyType.GENERAL, null, null)

                posting.companyName shouldBe "새 이름"
                posting.companyType shouldBe CompanyType.GENERAL
            }

            it("바꾼 기업명과 이름이 같고 아직 연결되지 않은 공고를 이 기업에 연결한다") {
                val posting = jobPosting(companyName = "새 이름", companyType = CompanyType.GENERAL)
                every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName("새 이름") } returns listOf(posting)

                modifyService.execute(5L, " 새 이름 ", null, null, null)

                posting.company?.id shouldBe 5L
                posting.companyType shouldBe CompanyType.MOU
            }

            it("다른 기업이 쓰는 이름이면 409를 반환한다") {
                every { companyRepository.existsByNameAndIdNot("다른 기업", 5L) } returns true

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, "다른 기업", null, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("중복 확인을 통과한 뒤 DB 유니크 제약에 걸려도 409를 반환한다") {
                every { companyRepository.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate")

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, "다른 기업", null, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("없는 기업이면 404를 반환한다") {
                every { companyRepository.findByIdForUpdate(404L) } returns null

                shouldThrow<ExpectedException> {
                    modifyService.execute(404L, "이름", null, null, null)
                }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }
    })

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
import java.time.LocalDate

class CompanyServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val createService = CreateCompanyService(companyRepository, jobPostingRepository)
        val modifyService = ModifyCompanyService(companyRepository, jobPostingRepository)

        val start = LocalDate.of(2026, 3, 1)
        val end = LocalDate.of(2028, 2, 29)

        beforeEach {
            clearAllMocks(answers = false)
            every { companyRepository.existsByName(any()) } returns false
            every { companyRepository.existsByNameAndIdNot(any(), any()) } returns false
            every { companyRepository.saveAndFlush(any()) } answers { firstArg() }
            every { companyRepository.findByIdForUpdate(5L) } answers { company(id = 5L, mouStart = start, mouEnd = end) }
            every { jobPostingRepository.findAllByCompanyId(5L) } returns emptyList()
            every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName(any()) } returns emptyList()
        }

        describe("기업 등록") {
            it("앞뒤 공백을 지우고, 비어 있는 선택 값은 null로 저장한다") {
                val response = createService.execute(" 더모먼트 ", CompanyType.MOU, "  ", "", start, end)

                response.name shouldBe "더모먼트"
                response.type shouldBe CompanyType.MOU
                response.introduction shouldBe null
                response.homepageUrl shouldBe null
            }

            it("기업명이나 유형이 없거나, 홈페이지가 http(s) 주소가 아니면 400을 반환한다") {
                listOf(
                    { createService.execute(" ", CompanyType.MOU, null, null, start, end) },
                    { createService.execute("더모먼트", null, null, null, null, null) },
                    { createService.execute("더모먼트", CompanyType.MOU, "가".repeat(2001), null, start, end) },
                    { createService.execute("더모먼트", CompanyType.MOU, null, "javascript:alert(1)", start, end) },
                ).forEach { create ->
                    shouldThrow<ExpectedException> { create() }.statusCode shouldBe HttpStatus.BAD_REQUEST
                }
                verify(exactly = 0) { companyRepository.saveAndFlush(any()) }
            }

            it("이미 등록된 기업명이면 409를 반환한다") {
                every { companyRepository.existsByName("더모먼트") } returns true

                shouldThrow<ExpectedException> {
                    createService.execute("더모먼트", CompanyType.MOU, null, null, start, end)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("중복 확인을 통과한 뒤 DB 유니크 제약에 걸려도 409를 반환한다") {
                every { companyRepository.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate")

                shouldThrow<ExpectedException> {
                    createService.execute("더모먼트", CompanyType.MOU, null, null, start, end)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("기업명이 같고 아직 연결되지 않은 공고를 이 기업에 연결한다") {
                val posting = jobPosting(companyType = CompanyType.GENERAL)
                every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName("더모먼트") } returns listOf(posting)

                createService.execute(" 더모먼트 ", CompanyType.MOU, null, null, start, end)

                posting.company?.name shouldBe "더모먼트"
                posting.companyType shouldBe CompanyType.MOU
            }
        }

        describe("기업 등록 - 협약 기간") {
            it("MOU 기업은 협약 기간을 저장하고, 시작일과 종료일이 같아도 된다") {
                val response = createService.execute("더모먼트", CompanyType.MOU, null, null, start, end)
                response.mouStart shouldBe start
                response.mouEnd shouldBe end

                createService.execute("더모먼트", CompanyType.MOU, null, null, start, start).mouEnd shouldBe start
            }

            it("MOU 기업이 아닌데 날짜가 있거나, MOU 기업인데 날짜가 빠졌거나, 종료일이 시작일보다 빠르면 400을 반환한다") {
                listOf(
                    { createService.execute("더모먼트", CompanyType.MOU, null, null, null, null) },
                    { createService.execute("더모먼트", CompanyType.GENERAL, null, null, start, end) },
                    { createService.execute("더모먼트", CompanyType.MOU, null, null, start, null) },
                    { createService.execute("더모먼트", CompanyType.MOU, null, null, null, end) },
                    { createService.execute("더모먼트", CompanyType.MOU, null, null, end, start) },
                ).forEach { create ->
                    shouldThrow<ExpectedException> { create() }.statusCode shouldBe HttpStatus.BAD_REQUEST
                }
                verify(exactly = 0) { companyRepository.saveAndFlush(any()) }
            }
        }

        describe("기업 수정 - 협약 기간") {
            it("생략한 날짜는 유지하므로 종료일만 보내 협약을 연장할 수 있다") {
                val extended = end.plusYears(1)

                val response = modifyService.execute(5L, null, null, null, null, null, extended)

                response.mouStart shouldBe start
                response.mouEnd shouldBe extended
            }

            it("MOU 유형으로 바꿀 때 협약 기간을 보내지 않으면 400을 반환하고, 보내면 저장한다") {
                every { companyRepository.findByIdForUpdate(5L) } answers { company(id = 5L, type = CompanyType.GENERAL) }

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, null, CompanyType.MOU, null, null, null, null)
                }.statusCode shouldBe HttpStatus.BAD_REQUEST
                verify(exactly = 0) { companyRepository.saveAndFlush(any()) }

                modifyService.execute(5L, null, CompanyType.MOU, null, null, start, end).mouEnd shouldBe end
            }

            it("협약 기간이 비어 있는 기존 MOU 기업은 협약 기간을 함께 보내야 수정할 수 있다") {
                every { companyRepository.findByIdForUpdate(5L) } answers { company(id = 5L) }

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, "새 이름", null, null, null, null, null)
                }.statusCode shouldBe HttpStatus.BAD_REQUEST

                modifyService.execute(5L, "새 이름", null, null, null, start, end).name shouldBe "새 이름"
            }

            it("MOU가 아닌 유형으로 바꾸면 협약 기간을 지운다") {
                val response = modifyService.execute(5L, null, CompanyType.GENERAL, null, null, null, null)

                response.mouStart shouldBe null
                response.mouEnd shouldBe null
            }

            it("MOU가 아닌 유형으로 바꾸면서 협약 기간을 보내면 400을 반환한다") {
                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, null, CompanyType.GENERAL, null, null, start, end)
                }.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
        }

        describe("기업 수정") {
            it("생략한 값은 유지하고 빈 문자열은 지운다") {
                val response = modifyService.execute(5L, null, null, null, "", null, null)

                response.name shouldBe "더모먼트"
                response.type shouldBe CompanyType.MOU
                response.introduction shouldBe "기업 소개"
                response.homepageUrl shouldBe null
            }

            it("연결된 공고의 기업명과 유형도 함께 바꾼다") {
                val posting = jobPosting(companyType = CompanyType.MOU)
                every { jobPostingRepository.findAllByCompanyId(5L) } returns listOf(posting)

                modifyService.execute(5L, "새 이름", CompanyType.GENERAL, null, null, null, null)

                posting.companyName shouldBe "새 이름"
                posting.companyType shouldBe CompanyType.GENERAL
            }

            it("바꾼 기업명과 이름이 같고 아직 연결되지 않은 공고를 이 기업에 연결한다") {
                val posting = jobPosting(companyName = "새 이름", companyType = CompanyType.GENERAL)
                every { jobPostingRepository.findAllByCompanyIsNullAndCompanyName("새 이름") } returns listOf(posting)

                modifyService.execute(5L, " 새 이름 ", null, null, null, null, null)

                posting.company?.id shouldBe 5L
                posting.companyType shouldBe CompanyType.MOU
            }

            it("다른 기업이 쓰는 이름이면 409를 반환한다") {
                every { companyRepository.existsByNameAndIdNot("다른 기업", 5L) } returns true

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, "다른 기업", null, null, null, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("중복 확인을 통과한 뒤 DB 유니크 제약에 걸려도 409를 반환한다") {
                every { companyRepository.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate")

                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, "다른 기업", null, null, null, null, null)
                }.statusCode shouldBe HttpStatus.CONFLICT
            }

            it("없는 기업이면 404를 반환한다") {
                every { companyRepository.findByIdForUpdate(404L) } returns null

                shouldThrow<ExpectedException> {
                    modifyService.execute(404L, "이름", null, null, null, null, null)
                }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }
    })

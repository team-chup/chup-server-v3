package team.themoment.thup.domain.company.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.springframework.http.HttpStatus
import org.springframework.transaction.support.TransactionTemplate
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.support.FakeTransactionManager
import team.themoment.thup.support.company

class DeleteCompanyServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val jobPostingRepository = mockk<JobPostingRepository>()
        val fileStorageService = mockk<FileStorageService>()
        val service = DeleteCompanyService(companyRepository, jobPostingRepository, fileStorageService)
        val transaction = TransactionTemplate(FakeTransactionManager())

        beforeEach {
            clearAllMocks()
            every { jobPostingRepository.existsByCompanyId(5L) } returns false
            justRun { companyRepository.delete(any()) }
            justRun { fileStorageService.delete(any()) }
        }

        describe("기업 삭제") {
            it("기업 행을 잠근 뒤 연결된 공고가 없는지 확인하고 삭제한다") {
                val target = company(id = 5L)
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult { service.execute(5L) }

                verifyOrder {
                    companyRepository.findByIdForUpdate(5L)
                    jobPostingRepository.existsByCompanyId(5L)
                    companyRepository.delete(target)
                }
                verify(exactly = 0) { fileStorageService.delete(any()) }
            }

            it("로고 파일은 커밋된 뒤에 지운다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/logo.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    service.execute(5L)
                    verify(exactly = 0) { fileStorageService.delete(any()) }
                }

                verify(exactly = 1) { fileStorageService.delete("company-logos/5/logo.png") }
            }

            it("롤백되면 로고 파일을 지우지 않는다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/logo.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    service.execute(5L)
                    it.setRollbackOnly()
                }

                verify(exactly = 0) { fileStorageService.delete(any()) }
            }

            it("공고가 연결된 기업이면 409를 반환하고 기업과 로고를 남긴다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/logo.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target
                every { jobPostingRepository.existsByCompanyId(5L) } returns true

                shouldThrow<ExpectedException> {
                    transaction.executeWithoutResult { service.execute(5L) }
                }.statusCode shouldBe HttpStatus.CONFLICT
                verify(exactly = 0) { companyRepository.delete(any()) }
                verify(exactly = 0) { fileStorageService.delete(any()) }
            }

            it("없는 기업이면 404를 반환한다") {
                every { companyRepository.findByIdForUpdate(404L) } returns null

                shouldThrow<ExpectedException> { service.execute(404L) }.statusCode shouldBe HttpStatus.NOT_FOUND
                verify(exactly = 0) { companyRepository.delete(any()) }
            }
        }
    })

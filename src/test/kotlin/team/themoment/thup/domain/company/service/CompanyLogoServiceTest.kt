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
import org.springframework.core.io.ByteArrayResource
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.transaction.support.TransactionTemplate
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.storage.StoredFile
import team.themoment.thup.support.FakeTransactionManager
import team.themoment.thup.support.company
import java.util.Optional

class CompanyLogoServiceTest :
    DescribeSpec({
        val companyRepository = mockk<CompanyRepository>()
        val fileStorageService = mockk<FileStorageService>()
        val modifyService = ModifyCompanyLogoService(companyRepository, fileStorageService)
        val deleteService = DeleteCompanyLogoService(companyRepository, fileStorageService)
        val queryService = QueryCompanyLogoService(companyRepository, fileStorageService)
        val transaction = TransactionTemplate(FakeTransactionManager())

        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val webp = "RIFF".toByteArray() + byteArrayOf(1, 0, 0, 0) + "WEBP".toByteArray()

        fun file(
            content: ByteArray,
            contentType: String = "image/png",
        ) = MockMultipartFile("file", "logo.png", contentType, content)

        beforeEach {
            clearAllMocks()
            every { companyRepository.findById(404L) } returns Optional.empty()
            every { companyRepository.findByIdForUpdate(404L) } returns null
            every { companyRepository.existsById(404L) } returns false
            every { companyRepository.existsById(5L) } returns true
            justRun { fileStorageService.delete(any()) }
            every { fileStorageService.store(any(), "company-logos/5") } returns
                StoredFile("company-logos/5/new.png", "logo.png", 8)
        }

        describe("로고 등록") {
            it("파일 내용으로 형식을 판별해 저장한다") {
                listOf(png to "image/png", jpeg to "image/jpeg", webp to "image/webp").forEach { (content, expected) ->
                    val target = company(id = 5L)
                    every { companyRepository.findByIdForUpdate(5L) } returns target

                    val response = transaction.execute { modifyService.execute(5L, file(content)) }

                    response.logoUrl shouldBe "/api/companies/5/logo?v=new"

                    target.logoContentType shouldBe expected
                }
                verify(exactly = 0) { fileStorageService.delete(any()) }
            }

            it("기업 행을 잠그기 전에 파일 저장을 끝낸다") {
                every { companyRepository.findByIdForUpdate(5L) } returns company(id = 5L)

                transaction.execute { modifyService.execute(5L, file(png)) }

                verifyOrder {
                    fileStorageService.store(any(), "company-logos/5")
                    companyRepository.findByIdForUpdate(5L)
                }
            }

            it("파일을 저장한 뒤 기업을 찾지 못하면 404를 반환하고 저장한 파일을 지운다") {
                every { companyRepository.findByIdForUpdate(5L) } returns null

                shouldThrow<ExpectedException> {
                    transaction.execute { modifyService.execute(5L, file(png)) }
                }.statusCode shouldBe HttpStatus.NOT_FOUND
                verify(exactly = 1) { fileStorageService.delete("company-logos/5/new.png") }
            }

            it("이미 로고가 있으면 커밋된 뒤에 이전 파일만 지운다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/old.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    modifyService.execute(5L, file(png))
                    verify(exactly = 0) { fileStorageService.delete(any()) }
                }

                target.logoKey shouldBe "company-logos/5/new.png"
                verify(exactly = 1) { fileStorageService.delete("company-logos/5/old.png") }
                verify(exactly = 0) { fileStorageService.delete("company-logos/5/new.png") }
            }

            it("롤백되면 이전 파일은 남기고 새로 저장한 파일을 지운다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/old.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    modifyService.execute(5L, file(png))
                    it.setRollbackOnly()
                }

                verify(exactly = 1) { fileStorageService.delete("company-logos/5/new.png") }
                verify(exactly = 0) { fileStorageService.delete("company-logos/5/old.png") }
            }

            it("이미지라고 보냈어도 내용이 PNG, JPG, WebP가 아니면 400을 반환한다") {
                listOf(
                    file(ByteArray(0)),
                    file("<svg xmlns='http://www.w3.org/2000/svg'/>".toByteArray(), "image/svg+xml"),
                    file("<html><script>alert(1)</script></html>".toByteArray()),
                ).forEach { invalid ->
                    shouldThrow<ExpectedException> { modifyService.execute(5L, invalid) }.statusCode shouldBe HttpStatus.BAD_REQUEST
                }
                verify(exactly = 0) { fileStorageService.store(any(), any()) }
            }

            it("5MB를 넘으면 413, 없는 기업이면 404를 반환한다") {
                shouldThrow<ExpectedException> {
                    modifyService.execute(5L, file(png + ByteArray(5 * 1024 * 1024)))
                }.statusCode shouldBe HttpStatus.PAYLOAD_TOO_LARGE
                shouldThrow<ExpectedException> {
                    modifyService.execute(404L, file(png))
                }.statusCode shouldBe HttpStatus.NOT_FOUND
                verify(exactly = 0) { fileStorageService.store(any(), any()) }
            }
        }

        describe("로고 삭제") {
            it("로고 정보를 지우고 커밋된 뒤에 파일을 지운다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/old.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    deleteService.execute(5L).logoUrl shouldBe null
                    verify(exactly = 0) { fileStorageService.delete(any()) }
                }

                target.logoContentType shouldBe null
                verify(exactly = 1) { fileStorageService.delete("company-logos/5/old.png") }
            }

            it("롤백되면 파일을 지우지 않는다") {
                val target = company(id = 5L).apply { changeLogo("company-logos/5/old.png", "image/png") }
                every { companyRepository.findByIdForUpdate(5L) } returns target

                transaction.executeWithoutResult {
                    deleteService.execute(5L)
                    it.setRollbackOnly()
                }

                verify(exactly = 0) { fileStorageService.delete(any()) }
            }
        }

        describe("로고 조회") {
            it("저장할 때 판별한 형식으로 반환한다") {
                val resource = ByteArrayResource(webp)
                val target = company(id = 5L).apply { changeLogo("company-logos/5/old.png", "image/webp") }
                every { companyRepository.findById(5L) } returns Optional.of(target)
                every { fileStorageService.loadAsResource("company-logos/5/old.png") } returns resource

                queryService.execute(5L) shouldBe QueryCompanyLogoService.Logo(resource, MediaType.parseMediaType("image/webp"))
            }

            it("기업이나 로고가 없으면 404를 반환한다") {
                every { companyRepository.findById(5L) } returns Optional.of(company(id = 5L))

                listOf(5L, 404L).forEach { id ->
                    shouldThrow<ExpectedException> { queryService.execute(id) }.statusCode shouldBe HttpStatus.NOT_FOUND
                }
            }
        }
    })

package team.themoment.thup.domain.job.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.discord.JobPostingDiscordNotifier
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.AttachmentRepository
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.company
import team.themoment.thup.support.oAuth2User
import team.themoment.thup.support.user
import java.time.LocalDate
import java.util.Optional

class CreateJobPostingServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val attachmentRepository = mockk<AttachmentRepository>()
        val userRepository = mockk<UserRepository>()
        val companyRepository = mockk<CompanyRepository>()
        val fileStorageService = mockk<FileStorageService>()
        val jobPostingDiscordNotifier = mockk<JobPostingDiscordNotifier>()

        val service =
            CreateJobPostingService(
                jobPostingRepository,
                jobPositionRepository,
                attachmentRepository,
                userRepository,
                companyRepository,
                fileStorageService,
                jobPostingDiscordNotifier,
            )

        val admin = oAuth2User(99L)

        fun create(
            source: JobPostingSource? = null,
            sourcePlatform: ExternalPlatform? = null,
            externalUrl: String? = null,
            companyId: Long? = null,
            companyName: String? = "입력한 회사명",
        ) = service.execute(
            admin,
            companyName,
            null,
            "설명",
            EmploymentType.FULL_TIME,
            LocalDate.now(),
            LocalDate.now().plusDays(7),
            listOf("백엔드"),
            null,
            source,
            sourcePlatform,
            externalUrl,
            companyId,
        )

        beforeEach {
            clearAllMocks(answers = false)
            every { userRepository.findById(99L) } returns Optional.of(user(id = 99L, role = Role.ADMIN))
            every { jobPostingRepository.save(any()) } answers { firstArg() }
            every { jobPositionRepository.save(any()) } answers { firstArg() }
            every { companyRepository.findByName(any()) } returns null
            justRun { jobPostingDiscordNotifier.notifyCreated(any()) }
        }

        it("기업을 선택하지 않은 교내 공고는 입력한 회사명으로 등록하고 수집일은 비운다") {
            val response = create()

            response.companyName shouldBe "입력한 회사명"
            response.companyType shouldBe CompanyType.GENERAL
            response.company shouldBe null
            response.collectedAt shouldBe null
        }

        it("입력한 회사명의 앞뒤 공백을 지운다") {
            create(companyName = " 더모먼트 ").companyName shouldBe "더모먼트"
        }

        it("기업을 선택하면 기업명과 유형은 기업 정보를 따른다") {
            every { companyRepository.findById(5L) } returns Optional.of(company(id = 5L))

            val response = create(companyId = 5L, companyName = null)

            response.companyName shouldBe "더모먼트"
            response.companyType shouldBe CompanyType.MOU
            response.company?.id shouldBe 5L
        }

        it("기업을 선택하지 않고 회사명도 없으면 400을 반환하고 공고를 저장하지 않는다") {
            listOf(null, " ").forEach { name ->
                shouldThrow<ExpectedException> { create(companyName = name) }.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
            verify(exactly = 0) { jobPostingRepository.save(any()) }
        }

        it("기업을 선택하지 않아도 이름이 같은 기업이 있으면 연결한다") {
            every { companyRepository.findByName("등록된 기업") } returns
                company(id = 7L, name = "등록된 기업", type = CompanyType.FOREIGN)

            val response = create(companyName = " 등록된 기업 ")

            response.company?.id shouldBe 7L
            response.companyType shouldBe CompanyType.FOREIGN
        }

        it("외부 공고는 출처와 오늘 수집일을 저장한다") {
            val response = create(JobPostingSource.EXTERNAL, ExternalPlatform.WANTED, "https://a.com")

            response.source shouldBe JobPostingSource.EXTERNAL
            response.sourcePlatform shouldBe ExternalPlatform.WANTED
            response.externalUrl shouldBe "https://a.com"
            response.collectedAt shouldBe LocalDate.now(AppTimeZone.KST)
        }

        it("없는 기업이면 404를 반환하고 공고를 저장하지 않는다") {
            every { companyRepository.findById(404L) } returns Optional.empty()

            shouldThrow<ExpectedException> { create(companyId = 404L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            verify(exactly = 0) { jobPostingRepository.save(any()) }
        }
    })

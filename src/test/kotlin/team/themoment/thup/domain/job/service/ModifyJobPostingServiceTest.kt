package team.themoment.thup.domain.job.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.application.repository.ApplicationRepository
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.entity.AttachmentJpaEntity
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.constant.AttachmentFileType
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.AttachmentRepository
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.storage.StoredFile
import team.themoment.thup.global.time.AppTimeZone
import team.themoment.thup.support.company
import team.themoment.thup.support.jobPosition
import team.themoment.thup.support.jobPosting
import team.themoment.thup.support.withId
import java.time.LocalDate
import java.util.Optional

class ModifyJobPostingServiceTest :
    DescribeSpec({
        val jobPostingRepository = mockk<JobPostingRepository>()
        val jobPositionRepository = mockk<JobPositionRepository>()
        val attachmentRepository = mockk<AttachmentRepository>()
        val applicationRepository = mockk<ApplicationRepository>()
        val companyRepository = mockk<CompanyRepository>()
        val fileStorageService = mockk<FileStorageService>()

        val service =
            ModifyJobPostingService(
                jobPostingRepository,
                jobPositionRepository,
                attachmentRepository,
                applicationRepository,
                companyRepository,
                fileStorageService,
            )

        var posting = jobPosting(id = 10L)

        fun attachment(id: Long) =
            AttachmentJpaEntity(posting, "file$id.pdf", "job-attachments/10/$id.pdf", AttachmentFileType.PDF, 1).withId(id)

        fun pdf(name: String) = MockMultipartFile("attachments", name, "application/pdf", byteArrayOf(1))

        fun modify(
            positionNames: List<String>? = null,
            retainedAttachmentIds: List<Long>? = null,
            attachments: List<MockMultipartFile>? = null,
            companyType: CompanyType? = null,
            source: JobPostingSource? = null,
            sourcePlatform: ExternalPlatform? = null,
            externalUrl: String? = null,
            companyId: Long? = null,
            companyName: String? = "더모먼트",
        ) = service.execute(
            10L,
            companyName,
            companyType,
            "설명",
            EmploymentType.FULL_TIME,
            LocalDate.now(),
            LocalDate.now().plusDays(7),
            positionNames,
            retainedAttachmentIds,
            attachments,
            source,
            sourcePlatform,
            externalUrl,
            companyId,
        )

        beforeEach {
            clearAllMocks(answers = false)
            posting = jobPosting(id = 10L)
            every { jobPostingRepository.findById(10L) } returns Optional.of(posting)
            every { companyRepository.findByName(any()) } returns null
            every { jobPositionRepository.findAllByJobPostingId(10L) } returns emptyList()
            every { attachmentRepository.findAllByJobPostingId(10L) } returns listOf(attachment(1L), attachment(2L))
            justRun { attachmentRepository.deleteAll(any<Iterable<AttachmentJpaEntity>>()) }
            justRun { fileStorageService.delete(any()) }
            every { attachmentRepository.save(any()) } answers { firstArg() }
            every { fileStorageService.store(any(), any()) } answers {
                StoredFile("job-attachments/10/new.pdf", firstArg<MockMultipartFile>().originalFilename, 1L)
            }
        }

        it("회사명의 앞뒤 공백을 지운다") {
            modify(companyName = " 새 이름 ").companyName shouldBe "새 이름"
        }

        it("회사명을 생략하면 기존 회사명을 유지한다") {
            posting = jobPosting(id = 10L, companyName = "기존 이름")
            every { jobPostingRepository.findById(10L) } returns Optional.of(posting)

            modify(companyName = null).companyName shouldBe "기존 이름"
        }

        describe("기업 유형") {
            it("보낸 기업 유형으로 바꾼다") {
                val response = modify(companyType = CompanyType.MOU)

                posting.companyType shouldBe CompanyType.MOU
                response.companyType shouldBe CompanyType.MOU
            }

            it("생략하면 기존 기업 유형을 유지한다") {
                modify(companyType = CompanyType.FOREIGN)
                modify(companyType = null)

                posting.companyType shouldBe CompanyType.FOREIGN
            }
        }

        describe("기업 연결") {
            it("companyId를 보내면 기업을 연결하고 기업명과 유형은 기업 정보를 따른다") {
                every { companyRepository.findById(5L) } returns
                    Optional.of(company(id = 5L, name = "연결기업", type = CompanyType.FOREIGN))

                val response = modify(companyId = 5L, companyType = CompanyType.GENERAL)

                response.company?.id shouldBe 5L
                response.companyName shouldBe "연결기업"
                response.companyType shouldBe CompanyType.FOREIGN
            }

            it("companyId를 생략하면 기존 기업 연결을 유지한다") {
                posting = jobPosting(id = 10L, company = company(id = 5L, name = "연결기업", type = CompanyType.MOU))
                every { jobPostingRepository.findById(10L) } returns Optional.of(posting)

                val response = modify(companyType = CompanyType.GENERAL)

                response.company?.id shouldBe 5L
                response.companyName shouldBe "연결기업"
                response.companyType shouldBe CompanyType.MOU
            }

            it("연결된 기업이 없으면 companyId를 생략해도 이름이 같은 기업을 연결한다") {
                every { companyRepository.findByName("등록된 기업") } returns
                    company(id = 7L, name = "등록된 기업", type = CompanyType.FOREIGN)

                val response = modify(companyName = " 등록된 기업 ")

                response.company?.id shouldBe 7L
                response.companyType shouldBe CompanyType.FOREIGN
            }

            it("이미 연결된 기업이 있으면 이름이 같은 다른 기업으로 바꾸지 않는다") {
                posting = jobPosting(id = 10L, company = company(id = 5L, name = "연결기업", type = CompanyType.MOU))
                every { jobPostingRepository.findById(10L) } returns Optional.of(posting)
                every { companyRepository.findByName("등록된 기업") } returns company(id = 7L, name = "등록된 기업")

                modify(companyName = "등록된 기업").company?.id shouldBe 5L
            }

            it("없는 기업이면 404를 반환한다") {
                every { companyRepository.findById(404L) } returns Optional.empty()

                shouldThrow<ExpectedException> { modify(companyId = 404L) }.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }

        describe("수집일") {
            val external = JobPostingSource.EXTERNAL

            it("교내 공고를 외부 공고로 바꾸면 오늘 날짜를 수집일로 저장한다") {
                val response = modify(source = external, sourcePlatform = ExternalPlatform.WANTED, externalUrl = "https://a.com")

                response.collectedAt shouldBe LocalDate.now(AppTimeZone.KST)
            }

            it("이미 외부 공고면 원문 링크를 바꿔도 최초 수집일을 유지한다") {
                val collectedAt = LocalDate.of(2026, 1, 2)
                posting = jobPosting(id = 10L, source = external, collectedAt = collectedAt)
                every { jobPostingRepository.findById(10L) } returns Optional.of(posting)

                val response = modify(source = external, sourcePlatform = ExternalPlatform.WANTED, externalUrl = "https://b.com")

                response.externalUrl shouldBe "https://b.com"
                response.collectedAt shouldBe collectedAt
            }

            it("교내 공고로 바꾸면 수집일을 지운다") {
                posting = jobPosting(id = 10L, source = external, collectedAt = LocalDate.of(2026, 1, 2))
                every { jobPostingRepository.findById(10L) } returns Optional.of(posting)

                modify(source = JobPostingSource.INTERNAL).collectedAt shouldBe null
            }
        }

        describe("공고 출처") {
            it("외부 공고로 바꾸면 플랫폼과 원문 링크를 저장한다") {
                val response =
                    modify(
                        source = JobPostingSource.EXTERNAL,
                        sourcePlatform = ExternalPlatform.SARAMIN,
                        externalUrl = " https://www.saramin.co.kr/job/1 ",
                    )

                response.source shouldBe JobPostingSource.EXTERNAL
                response.sourcePlatform shouldBe ExternalPlatform.SARAMIN
                response.externalUrl shouldBe "https://www.saramin.co.kr/job/1"
            }

            it("source를 생략하면 출처 정보를 유지한다") {
                modify(source = JobPostingSource.EXTERNAL, sourcePlatform = ExternalPlatform.WANTED, externalUrl = "https://a.com")
                modify(source = null, sourcePlatform = ExternalPlatform.SARAMIN, externalUrl = "https://b.com")

                posting.source shouldBe JobPostingSource.EXTERNAL
                posting.sourcePlatform shouldBe ExternalPlatform.WANTED
                posting.externalUrl shouldBe "https://a.com"
            }

            it("교내 공고로 바꾸면 플랫폼과 원문 링크를 지운다") {
                modify(source = JobPostingSource.EXTERNAL, sourcePlatform = ExternalPlatform.WANTED, externalUrl = "https://a.com")
                modify(source = JobPostingSource.INTERNAL, sourcePlatform = ExternalPlatform.WANTED, externalUrl = "https://a.com")

                posting.source shouldBe JobPostingSource.INTERNAL
                posting.sourcePlatform shouldBe null
                posting.externalUrl shouldBe null
            }

            it("외부 공고인데 플랫폼이나 원문 링크가 없으면 400을 반환한다") {
                shouldThrow<ExpectedException> {
                    modify(source = JobPostingSource.EXTERNAL, externalUrl = "https://a.com")
                }.statusCode shouldBe HttpStatus.BAD_REQUEST
                shouldThrow<ExpectedException> {
                    modify(source = JobPostingSource.EXTERNAL, sourcePlatform = ExternalPlatform.WANTED)
                }.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("원문 링크가 http(s) 주소가 아니면 400을 반환한다") {
                val exception =
                    shouldThrow<ExpectedException> {
                        modify(
                            source = JobPostingSource.EXTERNAL,
                            sourcePlatform = ExternalPlatform.WANTED,
                            externalUrl = "javascript:alert(1)",
                        )
                    }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
        }

        describe("포지션 동기화") {
            it("지원자가 있는 포지션을 빼려고 하면 409와 함께 포지션명을 알려준다") {
                every { jobPositionRepository.findAllByJobPostingId(10L) } returns
                    listOf(jobPosition(11L, posting, "백엔드"), jobPosition(12L, posting, "프론트엔드"))
                every { applicationRepository.existsByJobPositionId(12L) } returns true

                val exception = shouldThrow<ExpectedException> { modify(positionNames = listOf("백엔드")) }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                exception.message!! shouldContain "프론트엔드"
            }

            it("새 이름만 추가하고 공백 이름은 무시한다") {
                every { jobPositionRepository.findAllByJobPostingId(10L) } returns listOf(jobPosition(11L, posting, "백엔드"))
                every { jobPositionRepository.save(any()) } answers { firstArg() }

                modify(positionNames = listOf(" 백엔드 ", "AI", "  "))

                verify(exactly = 1) { jobPositionRepository.save(match<JobPositionJpaEntity> { it.name == "AI" }) }
            }
        }

        describe("첨부파일 수정") {
            it("retainedAttachmentIds 없이 새 파일만 보내면 기존 파일은 유지한다") {
                modify(attachments = listOf(pdf("new.pdf")))

                verify { attachmentRepository.deleteAll(emptyList<AttachmentJpaEntity>()) }
                verify(exactly = 1) { attachmentRepository.save(any()) }
            }

            it("retainedAttachmentIds=[]이면 기존 파일을 모두 삭제한다") {
                modify(retainedAttachmentIds = emptyList())

                verify { fileStorageService.delete("job-attachments/10/1.pdf") }
                verify { fileStorageService.delete("job-attachments/10/2.pdf") }
            }

            it("유지할 파일과 새 파일 합계가 5개를 넘으면 413을 던진다") {
                val exception =
                    shouldThrow<ExpectedException> {
                        modify(attachments = (1..4).map { pdf("new$it.pdf") })
                    }

                exception.statusCode shouldBe HttpStatus.PAYLOAD_TOO_LARGE
                verify(exactly = 0) { fileStorageService.store(any(), any()) }
            }
        }
    })

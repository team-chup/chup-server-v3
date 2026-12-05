package team.themoment.thup.domain.program.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.mock.web.MockMultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramApplicantResponse
import team.themoment.thup.domain.program.entity.ProgramAttachmentJpaEntity
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.repository.ProgramAttachmentRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.support.program
import team.themoment.thup.support.withId
import java.time.LocalDateTime

class ProgramFilesTest :
    FunSpec({
        test("신청자 엑셀에서 학번과 연락처는 문자열로 보존한다") {
            val query = mockk<QueryProgramApplicantsService>()
            every { query.execute(30L) } returns
                listOf(
                    ProgramApplicantResponse(
                        id = 11L,
                        userId = 1L,
                        name = "학생",
                        studentId = "0101",
                        email = "student@example.com",
                        phoneNumber = "010-0000-0000",
                        appliedAt = LocalDateTime.of(2026, 12, 5, 13, 30),
                        status = ProgramApplicationStatus.CONFIRMED,
                        attendance = ProgramAttendance.PRESENT,
                    ),
                )

            val download = ExportProgramApplicantsService(query).execute(30L)

            download.fileName shouldBe "프로그램-30-신청자.xlsx"
            download.resource.inputStream.use { stream ->
                XSSFWorkbook(stream).use { workbook ->
                    val row = workbook.getSheetAt(0).getRow(1)
                    row.getCell(1).stringCellValue shouldBe "0101"
                    row.getCell(3).stringCellValue shouldBe "010-0000-0000"
                    row.getCell(5).stringCellValue shouldBe "확정"
                    row.getCell(6).stringCellValue shouldBe "출석"
                }
            }
        }

        test("첨부파일 한도는 기존 파일과 새 파일을 합쳐 계산한다") {
            val repository = mockk<ProgramAttachmentRepository>()
            val storage = mockk<FileStorageService>()
            val target = program(id = 30L)
            every { repository.findAllByProgramIdOrderByIdAsc(30L) } returns
                (1L..5L).map { ProgramAttachmentJpaEntity(target, "file-$it.txt", "key-$it", 1).withId(it) }

            val service = ProgramAttachments(repository, storage)
            val file = MockMultipartFile("attachments", "new.txt", "text/plain", byteArrayOf(1))
            shouldThrow<ExpectedException> { service.replace(target, emptySet(), listOf(file)) }

            verify(exactly = 0) { storage.store(any(), any()) }
        }
    })

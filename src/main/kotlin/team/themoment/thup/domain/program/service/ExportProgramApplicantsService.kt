package team.themoment.thup.domain.program.service

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.core.io.ByteArrayResource
import org.springframework.stereotype.Service
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.global.storage.FileDownload
import java.io.ByteArrayOutputStream
import java.time.format.DateTimeFormatter

@Service
class ExportProgramApplicantsService(
    private val queryApplicants: QueryProgramApplicantsService,
) {
    fun execute(programId: Long): FileDownload {
        val applicants = queryApplicants.execute(programId)
        val output = ByteArrayOutputStream()
        XSSFWorkbook().use { workbook ->
            val sheet = workbook.createSheet("신청자 명단")
            val headers = listOf("이름", "학번", "이메일", "전화번호", "신청 일시", "선발 상태", "출석")
            val header = sheet.createRow(0)
            headers.forEachIndexed { column, value -> header.createCell(column).setCellValue(value) }
            sheet.createFreezePane(0, 1)
            listOf(16, 12, 35, 20, 24, 14, 12).forEachIndexed { column, width -> sheet.setColumnWidth(column, width * 256) }

            applicants.forEachIndexed { index, applicant ->
                val selection =
                    when (applicant.status) {
                        ProgramApplicationStatus.PENDING -> "신청완료"
                        ProgramApplicationStatus.WAITLISTED -> "대기"
                        ProgramApplicationStatus.CONFIRMED -> "확정"
                        ProgramApplicationStatus.REJECTED -> "미선발"
                        ProgramApplicationStatus.CANCELLED -> "취소"
                    }
                val attendance =
                    when (applicant.attendance) {
                        ProgramAttendance.PRESENT -> "출석"
                        ProgramAttendance.ABSENT -> "불참"
                        null -> ""
                    }
                val values =
                    listOf(
                        applicant.name,
                        applicant.studentId.orEmpty(),
                        applicant.email,
                        applicant.phoneNumber.orEmpty(),
                        applicant.appliedAt?.format(dateTimeFormat).orEmpty(),
                        selection,
                        attendance,
                    )
                val row = sheet.createRow(index + 1)
                values.forEachIndexed { column, value -> row.createCell(column).setCellValue(value) }
            }
            workbook.write(output)
        }
        return FileDownload(ByteArrayResource(output.toByteArray()), "프로그램-$programId-신청자.xlsx")
    }

    companion object {
        private val dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}

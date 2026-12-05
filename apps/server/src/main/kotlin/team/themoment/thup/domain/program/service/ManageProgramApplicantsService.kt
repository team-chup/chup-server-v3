package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramApplicantResponse
import team.themoment.thup.domain.program.dto.ProgramAttendanceResponse
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class ManageProgramApplicantsService(
    private val programs: ProgramRepository,
    private val applications: ProgramApplicationRepository,
    private val users: UserRepository,
    private val enrollment: ProgramEnrollment,
) {
    @Transactional
    fun addStudent(
        programId: Long,
        userId: Long,
    ): ProgramApplicantResponse {
        val program = lockProgram(programId)
        requireSelectionOpen(program)
        val student =
            users.findByIdOrNull(userId)?.takeIf { it.role == Role.STUDENT }
                ?: throw ExpectedException("학생을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        return ProgramApplicantResponse.from(enrollment.register(program, student, ProgramApplicationStatus.CONFIRMED))
    }

    @Transactional
    fun select(
        programId: Long,
        applicationId: Long,
        selected: Boolean,
    ): ProgramApplicantResponse {
        requireSelectionOpen(lockProgram(programId))
        val application = findApplication(programId, applicationId)
        val status = if (selected) ProgramApplicationStatus.CONFIRMED else ProgramApplicationStatus.REJECTED
        enrollment.changeSelection(application, status)
        return ProgramApplicantResponse.from(application)
    }

    @Transactional
    fun recordAttendance(
        programId: Long,
        applicationId: Long,
        attendance: ProgramAttendance?,
    ): ProgramApplicantResponse {
        val program = lockProgram(programId)
        val application = findApplication(programId, applicationId)
        if (program.status == ProgramStatus.CANCELLED ||
            LocalDateTime.now(AppTimeZone.KST).isBefore(program.startAt) ||
            application.status != ProgramApplicationStatus.CONFIRMED
        ) {
            throw ExpectedException("진행을 시작한 프로그램의 확정 신청자만 출석을 기록할 수 있습니다.", HttpStatus.CONFLICT)
        }
        application.attendance = attendance
        return ProgramApplicantResponse.from(application)
    }

    @Transactional(readOnly = true)
    fun queryAttendance(userId: Long): List<ProgramAttendanceResponse> {
        if (!users.existsById(userId)) {
            throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        }
        return applications.findAttendanceHistory(userId).map(ProgramAttendanceResponse::from)
    }

    private fun lockProgram(programId: Long): ProgramJpaEntity =
        programs.findByIdForUpdate(programId)
            ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

    private fun findApplication(
        programId: Long,
        id: Long,
    ): ProgramApplicationJpaEntity =
        applications.findByProgramIdAndId(programId, id)
            ?: throw ExpectedException("프로그램 신청 내역을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

    private fun requireSelectionOpen(program: ProgramJpaEntity) {
        if (program.status in setOf(ProgramStatus.ENDED, ProgramStatus.CANCELLED)) {
            throw ExpectedException("종료되거나 취소된 프로그램의 선발 인원은 변경할 수 없습니다.", HttpStatus.CONFLICT)
        }
    }
}

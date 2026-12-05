package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.user.entity.UserJpaEntity
import team.themoment.thup.domain.user.entity.constant.Role

@Component
class ProgramEnrollment(
    private val applications: ProgramApplicationRepository,
) {
    // 호출자는 정원 검사부터 저장까지 프로그램 행 잠금을 유지한다.
    fun register(
        program: ProgramJpaEntity,
        student: UserJpaEntity,
        status: ProgramApplicationStatus,
    ): ProgramApplicationJpaEntity {
        if (student.role != Role.STUDENT) {
            throw ExpectedException("학생만 프로그램에 신청할 수 있습니다.", HttpStatus.FORBIDDEN)
        }
        val grades = program.details.grades()
        if (grades.isNotEmpty() && student.grade !in grades) {
            throw ExpectedException("프로그램 대상 학년에 해당하지 않습니다.", HttpStatus.FORBIDDEN)
        }
        if (applications.existsByProgramIdAndUserId(requireNotNull(program.id), requireNotNull(student.id))) {
            throw ExpectedException("이미 신청한 프로그램입니다.", HttpStatus.CONFLICT)
        }
        requireAvailableSeat(program)
        val application = ProgramApplicationJpaEntity(program, student, status)
        if (status == ProgramApplicationStatus.CONFIRMED) program.increaseEnrolledCount()
        return applications.save(application)
    }

    fun changeSelection(
        application: ProgramApplicationJpaEntity,
        status: ProgramApplicationStatus,
    ) {
        if (application.status == status) return
        if (application.status != ProgramApplicationStatus.PENDING) {
            throw ExpectedException("대기 중인 신청만 선발 여부를 변경할 수 있습니다.", HttpStatus.CONFLICT)
        }
        val program = application.program
        if (status == ProgramApplicationStatus.CONFIRMED) {
            requireAvailableSeat(program)
            program.increaseEnrolledCount()
        }
        application.recordSelection(status)
    }

    private fun requireAvailableSeat(program: ProgramJpaEntity) {
        if (program.isFull) {
            throw ExpectedException("정원이 마감된 프로그램입니다.", HttpStatus.CONFLICT)
        }
    }
}

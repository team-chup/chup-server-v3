package team.themoment.thup.domain.program.service

import org.springframework.data.domain.Limit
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
        val grades = program.details.targetGrades
        if (grades != null && student.grade !in grades) {
            throw ExpectedException("프로그램 대상 학년에 해당하지 않습니다.", HttpStatus.FORBIDDEN)
        }
        val previous = applications.findByProgramIdAndUserId(requireNotNull(program.id), requireNotNull(student.id))
        if (previous != null) {
            if (previous.status != ProgramApplicationStatus.CANCELLED) {
                throw ExpectedException("이미 신청한 프로그램입니다.", HttpStatus.CONFLICT)
            }
            // 취소한 신청은 지우고 새로 신청한다. 신청 일시가 새로 잡혀 대기 순서도 맨 뒤가 된다.
            // (프로그램, 학생) 유니크 제약 때문에 삭제를 먼저 반영해야 한다.
            applications.delete(previous)
            applications.flush()
        }
        when (status) {
            ProgramApplicationStatus.CONFIRMED -> program.enroll()
            ProgramApplicationStatus.PENDING -> program.requireAvailableSeat()
            else -> Unit
        }
        val application = ProgramApplicationJpaEntity(program, student, status)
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
            program.enroll()
        }
        application.recordSelection(status)
    }

    /**
     * 남은 자리만큼 대기 신청을 신청 순으로 확정한다.
     * 취소로 자리가 비거나 정원이 늘었을 때 호출한다. 호출자는 프로그램 행 잠금을 유지해야 한다.
     */
    fun promoteWaitlisted(program: ProgramJpaEntity) {
        val seats = program.remainingSeats
        if (program.isCancelled || seats == 0) return
        applications
            .findAllByProgramIdAndStatusOrderByAppliedAtAscIdAsc(
                requireNotNull(program.id),
                ProgramApplicationStatus.WAITLISTED,
                Limit.of(seats),
            ).forEach {
                program.enroll()
                it.recordSelection(ProgramApplicationStatus.CONFIRMED)
            }
    }
}

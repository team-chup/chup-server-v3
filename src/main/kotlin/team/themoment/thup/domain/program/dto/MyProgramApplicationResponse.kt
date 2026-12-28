package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramAttendance
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import java.time.LocalDateTime

/**
 * 학생에게 보이는 신청 상태. 선발 상태에 출석 기록이 있으면 출석 여부가 우선한다.
 */
enum class MyProgramApplicationStatus {
    APPLIED, // 신청완료
    WAITLISTED, // 대기
    CONFIRMED, // 확정
    REJECTED, // 미선발
    CANCELLED, // 취소
    ATTENDED, // 출석
    ABSENT, // 불참
    ;

    companion object {
        fun of(application: ProgramApplicationJpaEntity): MyProgramApplicationStatus =
            when (application.attendance) {
                ProgramAttendance.PRESENT -> ATTENDED
                ProgramAttendance.ABSENT -> ABSENT
                null ->
                    when (application.status) {
                        ProgramApplicationStatus.PENDING -> APPLIED
                        ProgramApplicationStatus.WAITLISTED -> WAITLISTED
                        ProgramApplicationStatus.CONFIRMED -> CONFIRMED
                        ProgramApplicationStatus.REJECTED -> REJECTED
                        ProgramApplicationStatus.CANCELLED -> CANCELLED
                    }
            }
    }
}

data class MyProgramApplicationResponse(
    val applicationId: Long?,
    val programId: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val location: String?,
    val appliedAt: LocalDateTime?,
    val status: MyProgramApplicationStatus,
    // 관리자가 취소한 프로그램인지 구분할 수 있게 함께 내려준다
    val programStatus: ProgramStatus,
) {
    companion object {
        fun from(application: ProgramApplicationJpaEntity): MyProgramApplicationResponse {
            val program = application.program
            return MyProgramApplicationResponse(
                applicationId = application.id,
                programId = program.id,
                title = program.title,
                startAt = program.startAt,
                location = program.details.location,
                appliedAt = application.appliedAt,
                status = MyProgramApplicationStatus.of(application),
                programStatus = program.status,
            )
        }
    }
}

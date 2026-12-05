package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.entity.ProgramAttendance
import java.time.LocalDateTime

data class ProgramAttendanceResponse(
    val programId: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val attendance: ProgramAttendance,
) {
    companion object {
        fun from(application: ProgramApplicationJpaEntity): ProgramAttendanceResponse =
            ProgramAttendanceResponse(
                application.program.id,
                application.program.title,
                application.program.startAt,
                requireNotNull(application.attendance),
            )
    }
}

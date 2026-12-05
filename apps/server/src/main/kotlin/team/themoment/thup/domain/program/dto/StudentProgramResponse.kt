package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import java.time.LocalDateTime

data class StudentProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    val remainingSeats: Int,
    val selectionType: ProgramSelectionType,
    // 로그인한 학생의 신청 여부
    val applied: Boolean,
    // 로그인한 학생의 신청 상태. 신청하지 않았으면 null
    val applicationStatus: ProgramApplicationStatus?,
) {
    companion object {
        fun from(
            program: ProgramJpaEntity,
            applicationStatus: ProgramApplicationStatus?,
        ): StudentProgramResponse =
            StudentProgramResponse(
                id = program.id,
                title = program.title,
                startAt = program.startAt,
                capacity = program.capacity,
                remainingSeats = program.remainingSeats,
                selectionType = program.selectionType,
                applied = applicationStatus != null,
                applicationStatus = applicationStatus,
            )
    }
}

package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import java.time.LocalDateTime

data class StudentProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    val remainingSeats: Int,
    // 로그인한 학생의 신청 여부
    val applied: Boolean,
) {
    companion object {
        fun from(
            program: ProgramJpaEntity,
            applied: Boolean,
        ): StudentProgramResponse =
            StudentProgramResponse(
                id = program.id,
                title = program.title,
                startAt = program.startAt,
                capacity = program.capacity,
                remainingSeats = program.remainingSeats,
                applied = applied,
            )
    }
}

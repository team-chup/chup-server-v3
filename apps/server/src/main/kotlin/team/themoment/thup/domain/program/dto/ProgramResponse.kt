package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import java.time.LocalDateTime

data class ProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    val enrolledCount: Int,
    val remainingSeats: Int,
    val createdAt: LocalDateTime?,
) {
    companion object {
        fun from(program: ProgramJpaEntity): ProgramResponse =
            ProgramResponse(
                id = program.id,
                title = program.title,
                startAt = program.startAt,
                capacity = program.capacity,
                enrolledCount = program.enrolledCount,
                remainingSeats = program.remainingSeats,
                createdAt = program.createdAt,
            )
    }
}

package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import java.time.LocalDateTime

data class ProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    val selectionType: ProgramSelectionType,
    val status: ProgramStatus,
    // 확정된 신청 수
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
                selectionType = program.selectionType,
                status = program.status,
                enrolledCount = program.enrolledCount,
                remainingSeats = program.remainingSeats,
                createdAt = program.createdAt,
            )
    }
}

package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime

data class ProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    val enrolledCount: Int,
    val remainingSeats: Int,
    val createdAt: LocalDateTime?,
    val type: ProgramType?,
    val description: String?,
    val speaker: String?,
    val relatedCompany: String?,
    val location: String?,
    val applicationStartAt: LocalDateTime?,
    val applicationEndAt: LocalDateTime?,
    val targetGrades: List<Int>,
    val selectionType: ProgramSelectionType,
    val status: ProgramStatus,
    val applicantCount: Long,
    val attachments: List<ProgramAttachmentResponse>,
) {
    companion object {
        fun from(
            program: ProgramJpaEntity,
            applicantCount: Long = 0,
            attachments: List<ProgramAttachmentResponse> = emptyList(),
        ): ProgramResponse =
            ProgramResponse(
                id = program.id,
                title = program.title,
                startAt = program.startAt,
                capacity = program.capacity,
                enrolledCount = program.enrolledCount,
                remainingSeats = program.remainingSeats,
                createdAt = program.createdAt,
                type = program.details.type,
                description = program.details.description,
                speaker = program.details.speaker,
                relatedCompany = program.details.relatedCompany,
                location = program.details.location,
                applicationStartAt = program.details.applicationStartAt,
                applicationEndAt = program.details.applicationEndAt,
                targetGrades = program.details.targetGrades.orEmpty(),
                selectionType = program.selectionType,
                status = program.status,
                applicantCount = applicantCount,
                attachments = attachments,
            )
    }
}
